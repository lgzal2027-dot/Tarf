package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object AuthInputValidator {
  private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
  const val MIN_PASSWORD_LENGTH = 8

  fun validateDisplayName(rawName: String): String? {
    val trimmed = rawName.trim()
    return when {
      trimmed.isEmpty() -> "يرجى إدخال الاسم المعروض."
      trimmed.length > FirestoreUserDataService.MAX_DISPLAY_NAME_LENGTH ->
        "يجب ألا يتجاوز الاسم ${FirestoreUserDataService.MAX_DISPLAY_NAME_LENGTH} حرفاً."
      else -> null
    }
  }

  fun validateEmail(rawEmail: String): String? {
    val trimmed = rawEmail.trim()
    return when {
      trimmed.isEmpty() -> "يرجى إدخال البريد الإلكتروني."
      trimmed.length > FirestoreUserDataService.MAX_EMAIL_LENGTH -> "البريد الإلكتروني طويل جداً."
      !EMAIL_REGEX.matches(trimmed) -> "صيغة البريد الإلكتروني غير صحيحة."
      else -> null
    }
  }

  fun validateNewPassword(password: String): String? {
    return when {
      password.length < MIN_PASSWORD_LENGTH ->
        "يجب أن تتكون كلمة المرور من $MIN_PASSWORD_LENGTH أحرف على الأقل."
      !password.any { it.isLetter() } || !password.any { it.isDigit() } ->
        "يجب أن تحتوي كلمة المرور على حروف وأرقام معاً."
      else -> null
    }
  }

  fun validateLoginPassword(password: String): String? {
    return if (password.isBlank()) "يرجى إدخال كلمة المرور." else null
  }
}

class AuthCancelledException(message: String) : Exception(message)

interface AuthService {
  val isAvailable: Boolean
  val currentUser: AuthUserSession?
  fun observeAuthState(): Flow<AuthUserSession?>
  suspend fun signInWithGoogle(activity: Activity): Result<AuthUserSession>
  suspend fun registerWithEmail(
    displayName: String,
    email: String,
    password: String,
  ): Result<AuthUserSession>
  suspend fun signInWithEmail(email: String, password: String): Result<AuthUserSession>
  suspend fun sendPasswordResetEmail(email: String): Result<Unit>
  suspend fun signOut(context: Context): Result<Unit>
}

class FirebaseAuthService : AuthService {

  private val firebaseAuth: FirebaseAuth? by lazy {
    runCatching { Firebase.auth }.onFailure { error ->
      Log.w(TAG, "FirebaseAuth unavailable", error)
    }.getOrNull()
  }

  @Volatile private var verifiedAdminByUid: Pair<String, Boolean>? = null

  override val isAvailable: Boolean
    get() = firebaseAuth != null

  override val currentUser: AuthUserSession?
    get() = firebaseAuth?.currentUser?.let { it.toSession(cachedAdminClaimFor(it.uid)) }

  private fun cachedAdminClaimFor(uid: String): Boolean =
    verifiedAdminByUid?.takeIf { it.first == uid }?.second ?: false

  private suspend fun resolveSessionWithClaims(
    user: FirebaseUser,
    forceRefresh: Boolean,
  ): AuthUserSession {
    val isAdmin =
      runCatching {
        val tokenResult = user.getIdToken(forceRefresh).await()
        val claims = tokenResult.claims
        val hasAdminClaim = claims["admin"] == true
        val tokenEmail = (claims["email"] as? String) ?: user.email
        val tokenEmailVerified = (claims["email_verified"] as? Boolean) ?: user.isEmailVerified
        isVerifiedAdminIdentity(
          email = tokenEmail,
          emailVerified = tokenEmailVerified,
          hasAdminCustomClaim = hasAdminClaim,
        )
      }.getOrElse {
        cachedAdminClaimFor(user.uid)
      }
    verifiedAdminByUid = user.uid to isAdmin
    return user.toSession(isAdmin)
  }

  override fun observeAuthState(): Flow<AuthUserSession?> {
    val auth = firebaseAuth ?: return flowOf(null)
    return callbackFlow {
      val listener = FirebaseAuth.AuthStateListener { stateAuth ->
        val user = stateAuth.currentUser
        if (user == null) {
          verifiedAdminByUid = null
          trySend(null)
        } else {
          trySend(user.toSession(cachedAdminClaimFor(user.uid)))
          launch {
            val verifiedSession =
              runCatching { resolveSessionWithClaims(user, forceRefresh = true) }
                .getOrElse { resolveSessionWithClaims(user, forceRefresh = false) }
            if (stateAuth.currentUser?.uid == user.uid) {
              trySend(verifiedSession)
            }
          }
        }
      }
      auth.addAuthStateListener(listener)
      awaitClose { auth.removeAuthStateListener(listener) }
    }
  }

  override suspend fun signInWithGoogle(activity: Activity): Result<AuthUserSession> {
    val auth =
      firebaseAuth
        ?: return Result.failure(IllegalStateException("تعذر تهيئة خدمة المصادقة حالياً."))

    val googleCredentialResult = fetchInteractiveGoogleCredential(activity)
    val googleIdTokenCredential =
      googleCredentialResult.getOrElse { error -> return Result.failure(error) }
    val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)

    return try {
      val authResult = auth.signInWithCredential(firebaseCredential).await()
      val user =
        authResult.user
          ?: return Result.failure(IllegalStateException("تعذر قراءة بيانات الحساب بعد المصادقة."))
      runCatching { user.reload().await() }
      val freshUser = auth.currentUser ?: user
      val fallbackName = googleIdTokenCredential.displayName?.trim()?.takeIf { it.isNotEmpty() }
      val resolvedSession = resolveSessionWithClaims(freshUser, forceRefresh = true)
      val session =
        if (freshUser.displayName.isNullOrBlank() && fallbackName != null) {
          resolvedSession.copy(
            displayName = fallbackName.take(FirestoreUserDataService.MAX_DISPLAY_NAME_LENGTH),
          )
        } else {
          resolvedSession
        }
      Result.success(session)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Google Sign-In failed", e)
      Result.failure(IllegalStateException(mapAuthErrorToArabic(e), e))
    }
  }

  override suspend fun registerWithEmail(
    displayName: String,
    email: String,
    password: String,
  ): Result<AuthUserSession> {
    val auth =
      firebaseAuth
        ?: return Result.failure(IllegalStateException("تعذر تهيئة خدمة المصادقة حالياً."))

    AuthInputValidator.validateDisplayName(displayName)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateEmail(email)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateNewPassword(password)?.let {
      return Result.failure(IllegalArgumentException(it))
    }

    val trimmedName = displayName.trim()
    val trimmedEmail = email.trim()

    return try {
      val authResult = auth.createUserWithEmailAndPassword(trimmedEmail, password).await()
      val user =
        authResult.user
          ?: return Result.failure(IllegalStateException("تعذر إنشاء الحساب في Firebase Authentication."))

      runCatching {
        user.updateProfile(userProfileChangeRequest { this.displayName = trimmedName }).await()
      }.onFailure { err ->
        Log.w(TAG, "Display name update after signup failed: ${err.message}")
      }

      runCatching { user.reload().await() }
      val freshUser = auth.currentUser ?: user
      val session =
        resolveSessionWithClaims(freshUser, forceRefresh = true).copy(
          displayName = freshUser.displayName?.takeIf { it.isNotBlank() } ?: trimmedName,
          emailVerified = freshUser.isEmailVerified,
        )
      Result.success(session)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Email registration failed", e)
      Result.failure(IllegalStateException(mapAuthErrorToArabic(e), e))
    }
  }

  override suspend fun signInWithEmail(email: String, password: String): Result<AuthUserSession> {
    val auth =
      firebaseAuth
        ?: return Result.failure(IllegalStateException("تعذر تهيئة خدمة المصادقة حالياً."))

    AuthInputValidator.validateEmail(email)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    AuthInputValidator.validateLoginPassword(password)?.let {
      return Result.failure(IllegalArgumentException(it))
    }

    val trimmedEmail = email.trim()
    return try {
      val authResult = auth.signInWithEmailAndPassword(trimmedEmail, password).await()
      val user =
        authResult.user
          ?: return Result.failure(IllegalStateException("تعذر إتمام تسجيل الدخول."))

      runCatching { user.reload().await() }
      val freshUser = auth.currentUser ?: user
      val session = resolveSessionWithClaims(freshUser, forceRefresh = true)
      Result.success(session)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Email sign-in failed", e)
      Result.failure(IllegalStateException(mapAuthErrorToArabic(e), e))
    }
  }

  override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
    val auth =
      firebaseAuth
        ?: return Result.failure(IllegalStateException("خدمة المصادقة غير متوفرة حالياً."))
    AuthInputValidator.validateEmail(email)?.let {
      return Result.failure(IllegalArgumentException(it))
    }
    return try {
      auth.sendPasswordResetEmail(email.trim()).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Failed to send password reset email", e)
      Result.failure(IllegalStateException(mapAuthErrorToArabic(e), e))
    }
  }

  override suspend fun signOut(context: Context): Result<Unit> {
    return withContext(NonCancellable) {
      try {
        verifiedAdminByUid = null
        runCatching {
          CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }.onFailure { error ->
          Log.w(TAG, "Failed to clear credential state: ${error.message}")
        }
        firebaseAuth?.signOut()
        Result.success(Unit)
      } catch (e: Exception) {
        Log.e(TAG, "Sign-out failed", e)
        Result.failure(IllegalStateException("تعذر تسجيل الخروج، حاول مرة أخرى.", e))
      }
    }
  }

  private fun resolveWebClientId(context: Context): String? {
    val packages = listOf(context.packageName, "com.example").distinct()
    for (pkg in packages) {
      val resId = context.resources.getIdentifier("default_web_client_id", "string", pkg)
      if (resId != 0) {
        val resolved =
          runCatching { context.getString(resId).trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
        if (resolved != null) return resolved
      }
    }
    return DEFAULT_WEB_CLIENT_ID
  }

  private suspend fun fetchInteractiveGoogleCredential(
    activity: Activity,
  ): Result<GoogleIdTokenCredential> {
    val clientId = resolveWebClientId(activity)
    if (clientId.isNullOrBlank()) {
      return Result.failure(
        IllegalStateException("إعدادات تسجيل الدخول عبر Google غير مكتملة (default_web_client_id)."),
      )
    }

    val credentialManager = CredentialManager.create(activity)
    return try {
      val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
      val signInRequest = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
      val response = credentialManager.getCredential(activity, signInRequest)
      parseGoogleIdTokenCredential(response.credential)
    } catch (primaryError: NoCredentialException) {
      Log.w(TAG, "GetSignInWithGoogleOption returned NoCredentialException; trying GetGoogleIdOption", primaryError)
      fetchFallbackGoogleIdCredential(activity, credentialManager, clientId, primaryError)
    } catch (primaryError: GetCredentialUnsupportedException) {
      Log.w(TAG, "GetSignInWithGoogleOption unsupported; trying GetGoogleIdOption", primaryError)
      fetchFallbackGoogleIdCredential(activity, credentialManager, clientId, primaryError)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      mapCredentialManagerFailure(e)
    }
  }

  private suspend fun fetchFallbackGoogleIdCredential(
    activity: Activity,
    credentialManager: CredentialManager,
    clientId: String,
    primaryError: Exception,
  ): Result<GoogleIdTokenCredential> {
    return try {
      val fallbackOption =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(false)
          .setServerClientId(clientId)
          .build()
      val fallbackRequest =
        GetCredentialRequest.Builder().addCredentialOption(fallbackOption).build()
      val response = credentialManager.getCredential(activity, fallbackRequest)
      parseGoogleIdTokenCredential(response.credential)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Fallback GetGoogleIdOption failed after ${primaryError.javaClass.simpleName}", e)
      mapCredentialManagerFailure(e)
    }
  }

  private fun parseGoogleIdTokenCredential(credential: Credential): Result<GoogleIdTokenCredential> {
    if (credential !is CustomCredential || credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
      return Result.failure(IllegalStateException("نوع بيانات اعتماد Google غير مدعوم."))
    }
    return try {
      Result.success(GoogleIdTokenCredential.createFrom(credential.data))
    } catch (e: GoogleIdTokenParsingException) {
      Log.e(TAG, "Failed to parse Google ID token credential", e)
      Result.failure(IllegalStateException("تعذر قراءة رمز مصادقة Google، يرجى المحاولة مرة أخرى.", e))
    }
  }

  private fun mapCredentialManagerFailure(error: Exception): Result<GoogleIdTokenCredential> {
    return when (error) {
      is GetCredentialCancellationException -> {
        Log.w(TAG, "Google Sign-In cancelled or rejected: ${error.message}", error)
        val raw = error.message?.lowercase().orEmpty()
        when {
          raw.contains("temporarily blocked") || raw.contains("cooldown") ->
            Result.failure(
              IllegalStateException(
                "تم إيقاف نافذة Google مؤقتاً بسبب تكرار الإلغاء. انتظر قليلاً ثم حاول مجدداً أو سجّل بالبريد الإلكتروني.",
                error,
              ),
            )
          isGoogleConfigFailureMessage(raw) ->
            Result.failure(
              IllegalStateException(
                "تعذر التحقق من إعدادات تسجيل الدخول بحساب Google. تأكد من إضافة بصمة SHA-1 لتوقيع Google Play في Firebase Console وتفعيل مزود Google.",
                error,
              ),
            )
          else -> Result.failure(AuthCancelledException("تم إلغاء عملية تسجيل الدخول."))
        }
      }
      is NoCredentialException -> {
        Log.w(TAG, "No Google credentials available: ${error.message}", error)
        Result.failure(
          IllegalStateException(
            "تعذر العثور على حساب Google جاهز للتسجيل على هذا الجهاز. تأكد من وجود حساب Google مضاف وتحديث خدمات Google Play، أو سجّل الدخول بالبريد الإلكتروني.",
            error,
          ),
        )
      }
      is GetCredentialProviderConfigurationException,
      is GetCredentialUnsupportedException -> {
        Log.e(TAG, "Credential Manager provider unavailable: ${error.message}", error)
        Result.failure(
          IllegalStateException(
            "خدمة تسجيل الدخول بحساب Google غير مهيأة على هذا الجهاز. يرجى تحديث خدمات Google Play أو استخدام البريد الإلكتروني.",
            error,
          ),
        )
      }
      is GetCredentialInterruptedException -> {
        Log.w(TAG, "Credential Manager interrupted: ${error.message}", error)
        Result.failure(
          IllegalStateException("انقطعت عملية تسجيل الدخول بحساب Google، يرجى المحاولة مرة أخرى.", error),
        )
      }
      is GetCredentialException -> {
        Log.e(TAG, "Credential Manager Google flow failed: ${error.type} - ${error.message}", error)
        val detail = error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
        val message =
          if (detail != null && isGoogleConfigFailureMessage(detail.lowercase())) {
            "تعذر التحقق من إعدادات Google Sign-In (تحقق من بصمة SHA-1 في Firebase Console)."
          } else {
            "تعذر تسجيل الدخول بحساب Google حالياً. تأكد من الاتصال بالإنترنت وحاول مرة أخرى أو استخدم البريد الإلكتروني."
          }
        Result.failure(IllegalStateException(message, error))
      }
      else -> {
        Log.e(TAG, "Unexpected Google Sign-In error", error)
        Result.failure(IllegalStateException(mapAuthErrorToArabic(error), error))
      }
    }
  }

  private fun isGoogleConfigFailureMessage(normalizedMessage: String): Boolean {
    return normalizedMessage.contains("[16]") ||
      normalizedMessage.contains("reauth failed") ||
      normalizedMessage.contains("developer") ||
      normalizedMessage.contains("configuration") ||
      normalizedMessage.contains("cannot find a matching credential") ||
      normalizedMessage.contains("sha") ||
      normalizedMessage.contains("client_id") ||
      normalizedMessage.contains("10:")
  }

  private fun FirebaseUser.toSession(isAdmin: Boolean = false): AuthUserSession {
    val resolvedName =
      displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: email?.substringBefore("@")?.takeIf { it.isNotEmpty() }
        ?: "مستخدم"
    return AuthUserSession(
      uid = uid,
      displayName = resolvedName.take(FirestoreUserDataService.MAX_DISPLAY_NAME_LENGTH),
      email = email.orEmpty(),
      emailVerified = isEmailVerified,
      isAdmin = isAdmin,
    )
  }

  private fun mapAuthErrorToArabic(error: Throwable): String {
    if (error is FirebaseNetworkException) {
      return "تعذر الاتصال بالإنترنت. يرجى التحقق من الشبكة والمحاولة مجدداً."
    }
    if (error is FirebaseAuthWeakPasswordException) {
      return "كلمة المرور ضعيفة جداً؛ يرجى اختيار كلمة مرور أقوى (8 أحرف على الأقل تتضمن حروفاً وأرقاماً)."
    }
    if (error is FirebaseAuthInvalidCredentialsException) {
      return when (error.errorCode) {
        "ERROR_INVALID_EMAIL" -> "صيغة البريد الإلكتروني غير صحيحة."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
          "البريد الإلكتروني أو كلمة المرور غير صحيحة."
        else -> "بيانات الدخول غير صحيحة، يرجى التحقق والمحاولة مرة أخرى."
      }
    }
    if (error is FirebaseAuthInvalidUserException) {
      return when (error.errorCode) {
        "ERROR_USER_DISABLED" -> "تم تعطيل هذا الحساب."
        "ERROR_USER_NOT_FOUND" -> "لم يتم العثور على حساب مرتبط بهذا البريد الإلكتروني."
        else -> "حالة الحساب غير صالحة، يرجى إعادة تسجيل الدخول."
      }
    }
    val code = (error as? FirebaseAuthException)?.errorCode
    return when (code) {
      "ERROR_INVALID_EMAIL" -> "صيغة البريد الإلكتروني غير صحيحة."
      "ERROR_USER_DISABLED" -> "تم تعطيل هذا الحساب."
      "ERROR_USER_NOT_FOUND" -> "لم يتم العثور على حساب مرتبط بهذا البريد الإلكتروني."
      "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
        "البريد الإلكتروني أو كلمة المرور غير صحيحة."
      "ERROR_EMAIL_ALREADY_IN_USE" ->
        "هذا البريد الإلكتروني مسجّل مسبقاً، يرجى تسجيل الدخول بدلاً من إنشاء حساب جديد."
      "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
        "هذا البريد الإلكتروني مسجّل بطريقة دخول أخرى، يرجى استخدام نفس الطريقة التي سجّلت بها."
      "ERROR_TOO_MANY_REQUESTS" ->
        "تم إجراء محاولات كثيرة، يرجى الانتظار قليلاً ثم المحاولة."
      "ERROR_OPERATION_NOT_ALLOWED" ->
        "طريقة تسجيل الدخول هذه غير مفعّلة حالياً في Firebase Console (Authentication → Sign-in method)."
      else -> error.localizedMessage ?: "حدث خطأ أثناء المصادقة، يرجى المحاولة مرة أخرى."
    }
  }

  companion object {
    private const val TAG = "Auth"
    const val BOOTSTRAP_ADMIN_EMAIL = "lgzal2027@gmail.com"
    private const val DEFAULT_WEB_CLIENT_ID =
      "295164427681-41ojhf4hpk5naqsm6pd4js8a2pnaohsn.apps.googleusercontent.com"

    fun isVerifiedAdminIdentity(
      email: String?,
      emailVerified: Boolean,
      hasAdminCustomClaim: Boolean,
    ): Boolean {
      if (hasAdminCustomClaim) return true
      val normalizedEmail = email?.trim().orEmpty()
      return emailVerified && normalizedEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
    }
  }
}
