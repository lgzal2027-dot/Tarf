package com.example.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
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
      val session = resolveSessionWithClaims(auth.currentUser ?: user, forceRefresh = true)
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

  @SuppressLint("DiscouragedApi")
  private suspend fun fetchInteractiveGoogleCredential(
    activity: Activity,
  ): Result<GoogleIdTokenCredential> {
    val clientId =
      runCatching {
        val resId =
          activity.resources.getIdentifier("default_web_client_id", "string", activity.packageName)
        if (resId != 0) activity.getString(resId) else null
      }.getOrNull()
    if (clientId.isNullOrBlank()) {
      return Result.failure(
        IllegalStateException("إعدادات تسجيل الدخول عبر Google غير مكتملة (default_web_client_id)."),
      )
    }

    return try {
      val credentialManager = CredentialManager.create(activity)
      val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
      val credential = credentialManager.getCredential(activity, request).credential
      if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        Result.success(GoogleIdTokenCredential.createFrom(credential.data))
      } else {
        Result.failure(IllegalStateException("نوع بيانات الاعتماد غير مدعوم."))
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      Result.failure(AuthCancelledException("تم إلغاء عملية تسجيل الدخول."))
    } catch (e: NoCredentialException) {
      Log.w(TAG, "No Google credentials available on device: ${e.message}", e)
      Result.failure(
        IllegalStateException(
          "لا يوجد حساب Google متاح على هذا الجهاز. أضف حساب Google من الإعدادات أو سجّل الدخول بالبريد الإلكتروني.",
          e,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Credential Manager Google flow failed", e)
      Result.failure(IllegalStateException(mapAuthErrorToArabic(e), e))
    }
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
        "تسجيل الدخول بالبريد وكلمة المرور غير مفعّل بعد في Firebase Console لمشروعك."
      else -> error.localizedMessage ?: "حدث خطأ أثناء المصادقة، يرجى المحاولة مرة أخرى."
    }
  }

  companion object {
    private const val TAG = "Auth"
    const val BOOTSTRAP_ADMIN_EMAIL = "lgzal2027@gmail.com"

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
