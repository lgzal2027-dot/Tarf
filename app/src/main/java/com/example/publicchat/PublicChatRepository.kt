package com.example.publicchat

import android.content.Context
import com.example.BuildConfig
import com.example.data.PhotoUploadCompressor
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class UploadedGuestAvatar(
  val publicUrl: String,
  val storagePath: String,
)

interface PublicChatRepository {
  suspend fun fetchRecentPublicMessages(
    limit: Int = PublicChatValidators.MAX_RETENTION_MESSAGES,
    beforeCreatedAt: String? = null,
  ): Result<List<PublicChatMessage>>

  suspend fun uploadGuestAvatar(
    sessionId: String,
    localPhotoUri: String,
  ): Result<UploadedGuestAvatar> =
    Result.failure(UnsupportedOperationException("رفع صورة الزائر غير متاح في هذه البيئة."))

  suspend fun registerOrUpdateGuestSession(
    session: GuestChatSession,
  ): Result<GuestChatSession>

  suspend fun fetchOrUpdateMemberChatSettings(
    displayName: String? = null,
    colorKey: String? = null,
    avatarUrl: String? = null,
    expectedUid: String? = null,
  ): Result<MemberChatSettings> =
    Result.success(
      MemberChatSettings(
        userUid = expectedUid.orEmpty(),
        displayName = displayName?.trim()?.takeIf { it.isNotEmpty() },
        colorKey = ChatColorOption.fromKey(colorKey).key,
        avatarUrl = avatarUrl,
      ),
    )

  suspend fun sendPublicMessageAsGuest(
    session: GuestChatSession,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage>

  suspend fun sendPublicMessageAsMember(
    identity: RegisteredChatIdentity,
    displayName: String,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage>

  suspend fun openOrCreatePrivateConversation(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateMemberConversation>

  suspend fun createPrivateChatRequest(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateChatRequest> =
    Result.failure(UnsupportedOperationException("طلبات المراسلة غير مدعومة في هذا المستودع."))

  suspend fun respondPrivateChatRequest(
    requestId: String,
    accept: Boolean,
  ): Result<PrivateChatRequest> =
    Result.failure(UnsupportedOperationException("الرد على طلبات المراسلة غير مدعوم في هذا المستودع."))

  suspend fun fetchPrivateChatRequests(
    currentUid: String,
  ): Result<List<PrivateChatRequest>> = Result.success(emptyList())

  suspend fun fetchPrivateInbox(
    currentUid: String,
  ): Result<List<PrivateMemberConversation>> = Result.success(emptyList())

  suspend fun markPrivateConversationRead(
    conversationId: String,
  ): Result<Int> = Result.success(0)

  suspend fun fetchPrivateMemberMessages(
    conversationId: String,
    currentUid: String,
    limit: Int = PublicChatValidators.MAX_RETENTION_MESSAGES,
    beforeCreatedAt: String? = null,
  ): Result<List<PrivateMemberMessage>>

  suspend fun sendPrivateMemberMessage(
    conversationId: String,
    currentUid: String,
    body: String,
    clientNonce: String,
  ): Result<PrivateMemberMessage>

  fun openPublicRealtime(
    presenceKey: String,
    senderType: PublicChatSenderType,
    initialActiveMember: OnlineChatMember? = null,
  ): PublicChatRealtimeHandle?

  fun openPrivateRealtime(
    conversationId: String,
    currentUid: String,
  ): PrivateChatRealtimeHandle?

  fun openUserInboxRealtime(
    currentUid: String,
  ): UserPrivateInboxRealtimeHandle? = null
}

internal data class ResolvedFirebaseAuthToken(
  val uid: String,
  val idToken: String,
)

internal interface FirebaseAuthTokenProvider {
  fun currentUid(): String?
  suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken?

  /** Firebase project id used by Supabase Third-Party Auth diagnostics (null = unknown). */
  fun firebaseProjectId(): String? = null
}

internal object DefaultFirebaseAuthTokenProvider : FirebaseAuthTokenProvider {
  override fun currentUid(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

  override fun firebaseProjectId(): String? =
    runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }

  override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken? {
    val user = Firebase.auth.currentUser ?: return null
    val token = user.getIdToken(forceRefresh).await()?.token?.trim().orEmpty()
    if (token.isEmpty()) {
      throw IOException("تعذر استلام رمز جلسة Firebase. تحقق من الاتصال وحاول مجدداً.")
    }
    return ResolvedFirebaseAuthToken(uid = user.uid, idToken = token)
  }
}

class SupabasePublicChatRepository internal constructor(
  private val appContext: Context? = null,
  private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
  private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val tokenProvider: FirebaseAuthTokenProvider = DefaultFirebaseAuthTokenProvider,
) : PublicChatRepository {

  constructor(
    appContext: Context? = null,
    supabaseUrl: String = BuildConfig.SUPABASE_URL,
    supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  ) : this(
    appContext = appContext,
    supabaseUrl = supabaseUrl,
    supabaseAnonKey = supabaseAnonKey,
    ioDispatcher = ioDispatcher,
    tokenProvider = DefaultFirebaseAuthTokenProvider,
  )

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build()

  private val normalizedBaseUrl: String
    get() = supabaseUrl.trim().trim('"', '\'').trim().trimEnd('/')

  private val normalizedAnonKey: String
    get() = supabaseAnonKey.trim().trim('"', '\'').trim()

  internal enum class SupabaseErrorCategory {
    JWT_REJECTED,
    SQL_FUNCTION_PERMISSION_DENIED,
    SQL_RLS_VIOLATION,
    MISSING_RPC_OR_TABLE,
    RATE_LIMITED,
    BUSINESS_OR_OTHER,
  }

  private class SupabaseHttpException(
    val httpCode: Int,
    message: String,
    val rawBody: String = "",
    val category: SupabaseErrorCategory = SupabaseErrorCategory.BUSINESS_OR_OTHER,
    val serverCode: String = "",
  ) : IOException(message)

  private fun requireBaseHttpUrl(): HttpUrl {
    if (
      normalizedBaseUrl.isBlank() ||
      normalizedAnonKey.isBlank() ||
      normalizedBaseUrl == "YOUR_SUPABASE_URL" ||
      normalizedAnonKey == "YOUR_SUPABASE_ANON_KEY"
    ) {
      throw IllegalStateException(
        "إعدادات الخادم غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY).",
      )
    }
    val candidateUrl =
      if ("://" in normalizedBaseUrl) normalizedBaseUrl else "https://$normalizedBaseUrl"
    return candidateUrl.toHttpUrlOrNull()
      ?: throw IllegalStateException("رابط الخادم SUPABASE_URL غير صالح.")
  }

  private fun anonFallbackBearerToken(): String? =
    normalizedAnonKey.takeIf { it.count { ch -> ch == '.' } == 2 }

  private suspend fun resolveBearerToken(
    requireAuth: Boolean,
    expectedUid: String? = null,
    forceRefresh: Boolean = false,
  ): String? {
    if (requireAuth) {
      val resolved =
        try {
          tokenProvider.getIdToken(forceRefresh)
        } catch (e: CancellationException) {
          throw e
        } catch (e: Throwable) {
          throw IOException(
            "تعذر تجديد رمز الجلسة من Firebase. تحقق من الاتصال بالإنترنت وحاول مرة أخرى.",
            e,
          )
        }

      if (resolved == null) {
        throw IllegalStateException("يرجى تسجيل الدخول بحسابك لإتمام هذه العملية.")
      }
      if (!expectedUid.isNullOrBlank() && resolved.uid != expectedUid.trim()) {
        throw IllegalStateException("تغيّرت جلسة الحساب الحالية، يرجى إعادة فتح الدردشة والمحاولة مجدداً.")
      }
      if (resolved.idToken.count { it == '.' } != 2) {
        throw IOException("رمز الجلسة المستلم من Firebase غير صالح، يرجى المحاولة مجدداً.")
      }
      return resolved.idToken
    }

    val optionalToken =
      runSuspendCatching { tokenProvider.getIdToken(forceRefresh)?.idToken }.getOrNull()
    if (!optionalToken.isNullOrBlank()) {
      return optionalToken
    }
    return anonFallbackBearerToken()
  }

  private suspend fun <T> executeAuthenticatedRequest(
    expectedUid: String? = null,
    block: suspend (bearerToken: String) -> T,
  ): T {
    val initialToken =
      resolveBearerToken(requireAuth = true, expectedUid = expectedUid, forceRefresh = false)
        ?: throw IllegalStateException("يرجى تسجيل الدخول بحسابك لإتمام هذه العملية.")
    return try {
      block(initialToken)
    } catch (e: SupabaseHttpException) {
      // ONLY refresh Firebase ID Token on genuine JWT rejection — NEVER on SQL GRANT/RLS/missing-RPC errors!
      val shouldRetryWithRefresh = e.category == SupabaseErrorCategory.JWT_REJECTED
      if (!shouldRetryWithRefresh) throw e
      val refreshedToken =
        resolveBearerToken(requireAuth = true, expectedUid = expectedUid, forceRefresh = true)
          ?: throw e
      try {
        block(refreshedToken)
      } catch (retryError: SupabaseHttpException) {
        if (retryError.category == SupabaseErrorCategory.JWT_REJECTED) {
          throw SupabaseHttpException(
            httpCode = retryError.httpCode,
            message = firebaseThirdPartyAuthDiagnostic(retryError.httpCode),
            rawBody = retryError.rawBody,
            category = SupabaseErrorCategory.JWT_REJECTED,
            serverCode = retryError.serverCode,
          )
        }
        throw retryError
      }
    }
  }

  /**
   * Accurate diagnostic when Supabase rejects a *fresh* Firebase ID token: this almost always
   * means Firebase Third-Party Auth is not enabled (or points to a different Firebase project)
   * in Supabase Dashboard -> Authentication -> Third-Party Auth.
   */
  internal fun firebaseThirdPartyAuthDiagnostic(httpCode: Int): String {
    val projectId = tokenProvider.firebaseProjectId() ?: DEFAULT_FIREBASE_PROJECT_ID
    return "رفض خادم Supabase رمز جلسة Firebase (خطأ مصادقة JWT - رمز $httpCode) رغم تسجيل دخولك وتجديد الرمز. " +
      "يرجى التأكد من تفعيل Firebase Third-Party Auth في إعدادات Supabase " +
      "(Authentication ← Third-Party Auth ← Firebase) بمعرّف المشروع \"$projectId\"."
  }

  private suspend fun <T> executePublicRequest(
    block: suspend (bearerToken: String?) -> T,
  ): T {
    val initialToken = resolveBearerToken(requireAuth = false, forceRefresh = false)
    // For sb_publishable_... keys this is null => only the `apikey` header is sent (never a non-JWT Bearer).
    val anonToken = anonFallbackBearerToken()
    return try {
      block(initialToken)
    } catch (e: SupabaseHttpException) {
      val jwtRejected = e.httpCode == 401 || e.category == SupabaseErrorCategory.JWT_REJECTED
      if (jwtRejected && initialToken != anonToken) {
        block(anonToken)
      } else {
        throw e
      }
    }
  }

  private fun Request.Builder.applySupabaseHeaders(
    bearerToken: String?,
    prefer: String? = null,
  ): Request.Builder {
    header("apikey", normalizedAnonKey)
    if (!bearerToken.isNullOrBlank()) {
      header("Authorization", "Bearer $bearerToken")
    }
    header("Accept", "application/json")
    if (!prefer.isNullOrBlank()) {
      header("Prefer", prefer)
    }
    return this
  }

  private fun executeRequest(request: Request): String {
    client.newCall(request).execute().use { response ->
      val body = response.body?.string().orEmpty()
      if (!response.isSuccessful) {
        val serverCode = extractRawServerCode(body)
        val category = classifySupabaseError(body, response.code)
        throw SupabaseHttpException(
          httpCode = response.code,
          message = extractFriendlyError(body, response.code, category),
          rawBody = body,
          category = category,
          serverCode = serverCode,
        )
      }
      return body
    }
  }

  private fun extractJsonStringFieldFallback(rawBody: String, field: String): String {
    val regex = Regex(""""$field"\s*:\s*"((?:\\.|[^"\\])*)"""")
    val rawMatch = regex.find(rawBody)?.groupValues?.getOrNull(1) ?: return ""
    return rawMatch
      .replace("\\\"", "\"")
      .replace("\\\\", "\\")
      .replace("\\n", " ")
      .trim()
  }

  private fun extractRawServerCode(rawBody: String): String {
    val fromJson =
      runCatching {
        JSONObject(rawBody).optCleanString("code")
      }.getOrNull().orEmpty()
    if (fromJson.isNotBlank()) return fromJson
    return extractJsonStringFieldFallback(rawBody, "code")
  }

  private fun extractRawServerMessage(rawBody: String): String {
    val fromJson =
      runCatching {
        val obj = JSONObject(rawBody)
        obj.optCleanString("message")
          .ifBlank { obj.optCleanString("error_description") }
          .ifBlank { obj.optCleanString("details") }
          .ifBlank { obj.optCleanString("error") }
      }.getOrNull().orEmpty()
    if (fromJson.isNotBlank()) return fromJson
    val fromFallback =
      extractJsonStringFieldFallback(rawBody, "message")
        .ifBlank { extractJsonStringFieldFallback(rawBody, "error_description") }
        .ifBlank { extractJsonStringFieldFallback(rawBody, "details") }
        .ifBlank { extractJsonStringFieldFallback(rawBody, "error") }
    return fromFallback.ifBlank { rawBody.trim().take(240) }
  }

  internal fun classifySupabaseError(rawBody: String, httpCode: Int): SupabaseErrorCategory {
    val parsed = extractRawServerMessage(rawBody)
    val serverCode = extractRawServerCode(rawBody)

    // 1. Pure PostgreSQL RPC/function/schema GRANT permission denial — NEVER treat as Firebase JWT rejection!
    if (
      parsed.contains("permission denied for function", ignoreCase = true) ||
      parsed.contains("permission denied for routine", ignoreCase = true) ||
      parsed.contains("permission denied for schema", ignoreCase = true) ||
      (serverCode.equals("42501", ignoreCase = true) &&
        (parsed.contains("function", ignoreCase = true) || parsed.contains("routine", ignoreCase = true)))
    ) {
      return SupabaseErrorCategory.SQL_FUNCTION_PERMISSION_DENIED
    }

    // 2. Missing RPC or table in PostgreSQL / PostgREST schema cache
    if (
      httpCode == 404 ||
      serverCode.equals("PGRST202", ignoreCase = true) ||
      serverCode.equals("PGRST205", ignoreCase = true) ||
      serverCode.equals("42883", ignoreCase = true) ||
      serverCode.equals("42P01", ignoreCase = true) ||
      parsed.contains("Could not find the function", ignoreCase = true) ||
      parsed.contains("Could not find the table", ignoreCase = true) ||
      parsed.contains("does not exist", ignoreCase = true)
    ) {
      return SupabaseErrorCategory.MISSING_RPC_OR_TABLE
    }

    // 3. PostgreSQL Row-Level Security (RLS) or table/relation permission violation — NOT a Firebase JWT error
    if (
      parsed.contains("row-level security", ignoreCase = true) ||
      parsed.contains("permission denied for table", ignoreCase = true) ||
      parsed.contains("permission denied for relation", ignoreCase = true) ||
      serverCode.equals("42501", ignoreCase = true)
    ) {
      return SupabaseErrorCategory.SQL_RLS_VIOLATION
    }

    // 4. Genuine Firebase/PostgREST JWT verification or missing-sub session rejection
    if (
      httpCode == 401 ||
      serverCode.equals("PGRST301", ignoreCase = true) ||
      serverCode.equals("PGRST302", ignoreCase = true) ||
      serverCode.equals("PGRST303", ignoreCase = true) ||
      parsed.contains("No suitable key", ignoreCase = true) ||
      parsed.contains("JWSError", ignoreCase = true) ||
      parsed.contains("JWSInvalidSignature", ignoreCase = true) ||
      parsed.contains("InvalidJWTToken", ignoreCase = true) ||
      parsed.contains("bad_jwt", ignoreCase = true) ||
      parsed.contains("JWT expired", ignoreCase = true) ||
      parsed.contains("invalid claim", ignoreCase = true) ||
      parsed.contains("invalid jwt", ignoreCase = true) ||
      parsed.contains("JWT", ignoreCase = true) ||
      rawBody.contains("InvalidJWT", ignoreCase = true) ||
      parsed.contains("Invalid Compact JWS", ignoreCase = true) ||
      parsed.contains("invalid signature", ignoreCase = true) ||
      parsed.contains("Invalid API key", ignoreCase = true) ||
      parsed.contains("يرجى تسجيل الدخول بحسابك", ignoreCase = true)
    ) {
      return SupabaseErrorCategory.JWT_REJECTED
    }

    // 5. Rate limiting
    if (httpCode == 429) {
      return SupabaseErrorCategory.RATE_LIMITED
    }

    // 6. Other HTTP 403 responses without JWT indicators are treated as RLS/authorization errors (no token refresh)
    if (httpCode == 403) {
      return SupabaseErrorCategory.SQL_RLS_VIOLATION
    }

    return SupabaseErrorCategory.BUSINESS_OR_OTHER
  }

  private fun extractFriendlyError(
    rawBody: String,
    httpCode: Int,
    category: SupabaseErrorCategory = classifySupabaseError(rawBody, httpCode),
  ): String {
    val parsed = extractRawServerMessage(rawBody)

    if (
      category == SupabaseErrorCategory.BUSINESS_OR_OTHER &&
      parsed.isNotBlank() &&
      parsed.any { it in '\u0600'..'\u06FF' }
    ) {
      return parsed
    }

    return when (category) {
      SupabaseErrorCategory.JWT_REJECTED ->
        "رفض خادم Supabase رمز جلسة Firebase (خطأ مصادقة JWT - رمز $httpCode)."

      SupabaseErrorCategory.SQL_FUNCTION_PERMISSION_DENIED ->
        "نقص صلاحية تنفيذ دالة RPC في PostgreSQL (غياب GRANT EXECUTE - permission denied for function). هذا خطأ صلاحيات قاعدة بيانات وليس رفضاً لرمز Firebase JWT؛ يرجى تطبيق ملف الترحيل."

      SupabaseErrorCategory.SQL_RLS_VIOLATION ->
        "منعت سياسة الأمان في قاعدة البيانات (RLS) تنفيذ هذه العملية (رمز $httpCode). هذا خطأ صلاحيات جدول/RLS وليس انتهاءً لرمز Firebase JWT."

      SupabaseErrorCategory.MISSING_RPC_OR_TABLE ->
        "دالة RPC أو جدول الدردشة غير موجود في قاعدة بيانات Supabase (رمز $httpCode). يرجى تطبيق ملفات الترحيل (Migrations) المطلوبة."

      SupabaseErrorCategory.RATE_LIMITED ->
        "أرسلت عدة رسائل بسرعة، يرجى الانتظار قليلاً."

      SupabaseErrorCategory.BUSINESS_OR_OTHER ->
        if (parsed.isNotBlank()) {
          "تعذر إتمام الطلب: $parsed"
        } else {
          "تعذر الاتصال بخادم الدردشة حالياً (رمز $httpCode)."
        }
    }
  }

  /**
   * Precise Arabic message for Supabase Storage failures while uploading a guest avatar to
   * `public-assets/chat-guests/...`. Distinguishes server configuration problems (missing bucket,
   * missing Storage RLS policy, rejected API key) from user-side problems (photo too large).
   */
  internal fun describeGuestAvatarUploadFailure(httpCode: Int, rawBody: String): String {
    val category = classifySupabaseError(rawBody, httpCode)
    val parsed = extractRawServerMessage(rawBody)
    val bucketMissing =
      rawBody.contains("Bucket not found", ignoreCase = true) ||
        rawBody.contains("NoSuchBucket", ignoreCase = true)
    val tooLarge =
      httpCode == 413 ||
        parsed.contains("maximum allowed size", ignoreCase = true) ||
        parsed.contains("Payload too large", ignoreCase = true) ||
        rawBody.contains("EntityTooLarge", ignoreCase = true)
    val badMime =
      parsed.contains("mime type", ignoreCase = true) ||
        rawBody.contains("InvalidMimeType", ignoreCase = true)

    return when {
      bucketMissing ->
        "تعذر رفع الصورة الرمزية: حاوية التخزين \"$STORAGE_BUCKET\" غير موجودة في Supabase Storage. " +
          "هذا إعداد في الخادم وليس مشكلة في صورتك؛ يجب على مدير التطبيق إنشاء الحاوية كحاوية عامة (Public)."
      tooLarge ->
        "حجم الصورة الرمزية أكبر من الحد المسموح به في التخزين، يرجى اختيار صورة أصغر والمحاولة مجدداً."
      badMime ->
        "نوع ملف الصورة غير مسموح به في حاوية التخزين، يرجى اختيار صورة بصيغة JPG أو PNG أو WEBP."
      category == SupabaseErrorCategory.SQL_RLS_VIOLATION ||
        category == SupabaseErrorCategory.SQL_FUNCTION_PERMISSION_DENIED ->
        "تعذر رفع الصورة الرمزية: سياسة الأمان في Supabase Storage (RLS) تمنع رفع صور الزوار إلى المسار " +
          "$STORAGE_BUCKET/chat-guests/ (رمز $httpCode). هذا إعداد في الخادم وليس مشكلة في صورتك؛ " +
          "يجب على مدير التطبيق إضافة سياسة INSERT وSELECT للدورين anon وauthenticated على المسار chat-guests/% " +
          "(ملف الترحيل 20261203_fix_rpc_grants_and_guest_chat.sql أو من لوحة Storage)."
      category == SupabaseErrorCategory.JWT_REJECTED ->
        "تعذر رفع الصورة الرمزية: رفض خادم التخزين مفتاح الوصول العام (رمز $httpCode). " +
          "تحقق من صحة SUPABASE_ANON_KEY في إعدادات التطبيق (مفتاح anon بصيغة JWT أو مفتاح sb_publishable_)."
      category == SupabaseErrorCategory.RATE_LIMITED ->
        "محاولات رفع كثيرة خلال وقت قصير، يرجى الانتظار قليلاً ثم المحاولة مجدداً."
      else ->
        "تعذر رفع الصورة الرمزية إلى التخزين (رمز $httpCode)" +
          (if (parsed.isNotBlank()) ": $parsed" else ".") +
          " يرجى المحاولة مجدداً."
    }
  }

  /**
   * Rewrites guest RPC failures (anon role) into precise Arabic diagnostics. Business errors raised
   * by the SQL functions themselves (already Arabic) are passed through unchanged.
   */
  private fun mapGuestRpcFailure(error: SupabaseHttpException, rpcName: String): Throwable {
    val message =
      when (error.category) {
        SupabaseErrorCategory.SQL_FUNCTION_PERMISSION_DENIED ->
          "لا يملك دور الزائر (anon) صلاحية تنفيذ الدالة $rpcName في Supabase (permission denied for function). " +
            "هذا إعداد في الخادم؛ يجب على مدير التطبيق تطبيق ملف الترحيل 20261203_fix_rpc_grants_and_guest_chat.sql."
        SupabaseErrorCategory.MISSING_RPC_OR_TABLE ->
          "الدالة $rpcName غير موجودة في قاعدة بيانات Supabase أو لم يُحدَّث مخطط PostgREST بعد (رمز ${error.httpCode}). " +
            "يجب تطبيق ملفات الترحيل 20261201 و20261203 ثم إعادة المحاولة."
        SupabaseErrorCategory.JWT_REJECTED ->
          "رفض خادم Supabase مفتاح الوصول العام لجلسة الزائر (رمز ${error.httpCode}). " +
            "تحقق من صحة SUPABASE_ANON_KEY في إعدادات التطبيق (مفتاح anon بصيغة JWT أو مفتاح sb_publishable_)."
        SupabaseErrorCategory.SQL_RLS_VIOLATION ->
          "منعت سياسة الأمان في قاعدة البيانات (RLS) تنفيذ $rpcName لجلسة الزائر (رمز ${error.httpCode}). " +
            "يجب على مدير التطبيق تطبيق ملف الترحيل 20261203_fix_rpc_grants_and_guest_chat.sql."
        else -> return error
      }
    return SupabaseHttpException(
      httpCode = error.httpCode,
      message = message,
      rawBody = error.rawBody,
      category = error.category,
      serverCode = error.serverCode,
    )
  }

  override suspend fun uploadGuestAvatar(
    sessionId: String,
    localPhotoUri: String,
  ): Result<UploadedGuestAvatar> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val ctx = appContext ?: error("سياق التطبيق غير متوفر لرفع الصورة.")
        val compressedBytes =
          PhotoUploadCompressor.compressAndValidate(ctx, localPhotoUri).getOrElse { err ->
            throw IOException(
              err.message?.takeIf { msg -> msg.any { it in '\u0600'..'\u06FF' } }
                ?: "تعذر قراءة الصورة المختارة من الهاتف، يرجى اختيار صورة أخرى.",
              err,
            )
          }
        uploadGuestAvatarBytes(sessionId, compressedBytes)
      }
    }

  /** Network part of the guest avatar upload (separated for wire-level unit tests). */
  internal suspend fun uploadGuestAvatarBytes(
    sessionId: String,
    compressedBytes: ByteArray,
  ): UploadedGuestAvatar {
    val cleanId = sessionId.trim()
    require(SAFE_ID_REGEX.matches(cleanId)) { "معرّف جلسة الزائر غير صالح." }

    val objectPath = "chat-guests/$cleanId/avatar.jpg"
    val baseUrl = requireBaseHttpUrl()
    val uploadUrl =
      baseUrl
        .newBuilder()
        .addPathSegments("storage/v1/object")
        .addPathSegment(STORAGE_BUCKET)
        .addPathSegment("chat-guests")
        .addPathSegment(cleanId)
        .addPathSegment("avatar.jpg")
        .build()

    try {
      executePublicRequest { token ->
        val request =
          Request.Builder()
            .url(uploadUrl)
            .post(compressedBytes.toRequestBody(JPEG_MEDIA_TYPE))
            .applySupabaseHeaders(token)
            // Each draft guest session has a brand-new UUID path, so plain INSERT is enough.
            // x-upsert=true would additionally require an UPDATE policy on storage.objects.
            .header("x-upsert", "false")
            .header("cache-control", "3600")
            .build()
        executeRequest(request)
      }
    } catch (e: SupabaseHttpException) {
      val alreadyUploaded =
        e.httpCode == 409 ||
          e.rawBody.contains("\"Duplicate\"", ignoreCase = true) ||
          e.rawBody.contains("already exists", ignoreCase = true)
      // A retried request whose first attempt already stored OUR unique object is a success.
      if (!alreadyUploaded) {
        throw IOException(describeGuestAvatarUploadFailure(e.httpCode, e.rawBody), e)
      }
    }

    val publicUrl =
      baseUrl
        .newBuilder()
        .addPathSegments("storage/v1/object/public")
        .addPathSegment(STORAGE_BUCKET)
        .addPathSegment("chat-guests")
        .addPathSegment(cleanId)
        .addPathSegment("avatar.jpg")
        .build()
        .toString()

    return UploadedGuestAvatar(
      publicUrl = publicUrl,
      storagePath = objectPath,
    )
  }

  override suspend fun fetchRecentPublicMessages(
    limit: Int,
    beforeCreatedAt: String?,
  ): Result<List<PublicChatMessage>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val baseUrl = requireBaseHttpUrl()
        val builder =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/public_chat_messages")
            .addQueryParameter(
              "select",
              "id,sender_type,sender_uid,guest_session_id,display_name,avatar_url,color_key,body,client_nonce,created_at",
            )
            .addQueryParameter("order", "created_at.desc")
            .addQueryParameter("limit", limit.coerceIn(1, PublicChatValidators.MAX_RETENTION_MESSAGES).toString())

        val cleanBefore = beforeCreatedAt?.trim().orEmpty()
        if (cleanBefore.isNotEmpty()) {
          builder.addQueryParameter("created_at", "lt.$cleanBefore")
        }

        val url = builder.build()
        val responseBody =
          executePublicRequest { token ->
            val request = Request.Builder().url(url).get().applySupabaseHeaders(token).build()
            executeRequest(request)
          }

        val array = JSONArray(responseBody)
        buildList {
          for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parsePublicChatMessageJson(obj)?.let { add(it) }
          }
        }.asReversed()
      }
    }

  override suspend fun registerOrUpdateGuestSession(
    session: GuestChatSession,
  ): Result<GuestChatSession> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/upsert_public_chat_guest_session_v2")
            .build()
        val payloadStr =
          encodeJsonObject(
            linkedMapOf(
              "p_session_id" to session.sessionId,
              "p_session_token" to session.sessionToken,
              "p_nickname" to session.nickname,
              "p_avatar_url" to PublicChatValidators.sanitizeAvatarUrl(session.avatarUrl),
              "p_avatar_storage_path" to session.avatarStoragePath,
              "p_color_key" to ChatColorOption.fromKey(session.colorKey).key,
            ),
          )

        val responseBody =
          try {
            executePublicRequest { token ->
              val request =
                Request.Builder()
                  .url(url)
                  .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(token)
                  .build()
              executeRequest(request)
            }
          } catch (e: SupabaseHttpException) {
            throw mapGuestRpcFailure(e, "upsert_public_chat_guest_session_v2")
          }

        val arr = JSONArray(responseBody)
        val first = arr.optJSONObject(0)
        session.copy(
          nickname = first?.optCleanString("nickname")?.ifBlank { session.nickname } ?: session.nickname,
          avatarUrl = PublicChatValidators.sanitizeAvatarUrl(first?.optCleanString("avatar_url")) ?: session.avatarUrl,
          colorKey = ChatColorOption.fromKey(first?.optCleanString("color_key")?.ifBlank { session.colorKey }).key,
          createdAtIso = first?.optCleanString("created_at") ?: session.createdAtIso,
        )
      }
    }

  override suspend fun fetchOrUpdateMemberChatSettings(
    displayName: String?,
    colorKey: String?,
    avatarUrl: String?,
    expectedUid: String?,
  ): Result<MemberChatSettings> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val baseUrl = requireBaseHttpUrl()
        val cleanDisplayName = displayName?.trim()?.takeIf { it.isNotEmpty() }
        val v2Url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/upsert_member_chat_settings_v2")
            .build()

        val v2PayloadStr =
          encodeJsonObject(
            linkedMapOf(
              "p_display_name" to cleanDisplayName,
              "p_color_key" to colorKey?.takeIf { it.isNotBlank() }?.let { ChatColorOption.fromKey(it).key },
              "p_avatar_url" to PublicChatValidators.sanitizeAvatarUrl(avatarUrl),
            ),
          )

        val responseBody =
          try {
            executeAuthenticatedRequest(expectedUid = expectedUid) { token ->
              val request =
                Request.Builder()
                  .url(v2Url)
                  .post(v2PayloadStr.toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(token)
                  .build()
              executeRequest(request)
            }
          } catch (e: SupabaseHttpException) {
            val isMissingV2Rpc =
              e.httpCode == 404 ||
                e.rawBody.contains("upsert_member_chat_settings_v2", ignoreCase = true)
            if (!isMissingV2Rpc) throw e
            if (cleanDisplayName != null) {
              throw IOException(
                "يرجى تطبيق ملف ترحيل Supabase الأحدث (v3) لحفظ الاسم المعروض واللون معاً.",
                e,
              )
            }
            // Fallback for read-only load before v3 migration is applied
            val legacyUrl =
              baseUrl
                .newBuilder()
                .addPathSegments("rest/v1/rpc/get_or_upsert_member_chat_settings")
                .build()
            val legacyPayloadStr =
              encodeJsonObject(
                linkedMapOf(
                  "p_color_key" to colorKey?.takeIf { it.isNotBlank() }?.let { ChatColorOption.fromKey(it).key },
                  "p_avatar_url" to PublicChatValidators.sanitizeAvatarUrl(avatarUrl),
                ),
              )
            executeAuthenticatedRequest(expectedUid = expectedUid) { token ->
              val request =
                Request.Builder()
                  .url(legacyUrl)
                  .post(legacyPayloadStr.toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(token)
                  .build()
              executeRequest(request)
            }
          }

        val obj =
          if (responseBody.trim().startsWith("[")) {
            JSONArray(responseBody).optJSONObject(0)
          } else {
            JSONObject(responseBody)
          } ?: throw IOException("تعذر قراءة إعدادات الدردشة.")

        MemberChatSettings(
          userUid = obj.optCleanString("user_uid"),
          displayName = obj.optCleanString("display_name").takeIf { it.isNotBlank() },
          colorKey = ChatColorOption.fromKey(obj.optCleanString("color_key")).key,
          avatarUrl = PublicChatValidators.sanitizeAvatarUrl(obj.optCleanString("avatar_url")),
        )
      }
    }

  override suspend fun sendPublicMessageAsGuest(
    session: GuestChatSession,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val cleanBody = PublicChatValidators.sanitizeMessageBody(body).getOrThrow()
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/send_public_chat_message_guest_v2")
            .build()

        val payloadStr =
          encodeJsonObject(
            linkedMapOf(
              "p_session_id" to session.sessionId,
              "p_session_token" to session.sessionToken,
              "p_body" to cleanBody,
              "p_client_nonce" to clientNonce,
            ),
          )

        val responseBody =
          try {
            executePublicRequest { token ->
              val request =
                Request.Builder()
                  .url(url)
                  .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(token)
                  .build()
              executeRequest(request)
            }
          } catch (e: SupabaseHttpException) {
            throw mapGuestRpcFailure(e, "send_public_chat_message_guest_v2")
          }

        parseSinglePublicMessageResponse(responseBody)
          ?: throw IOException("تعذر تأكيد إرسال الرسالة من الخادم.")
      }
    }

  override suspend fun sendPublicMessageAsMember(
    identity: RegisteredChatIdentity,
    displayName: String,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val cleanBody = PublicChatValidators.sanitizeMessageBody(body).getOrThrow()
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/send_public_chat_message_member_v2")
            .build()

        val payloadStr =
          encodeJsonObject(
            linkedMapOf(
              "p_display_name" to displayName.trim(),
              "p_avatar_url" to PublicChatValidators.sanitizeAvatarUrl(identity.avatarUrl),
              "p_body" to cleanBody,
              "p_client_nonce" to clientNonce,
            ),
          )

        val responseBody =
          executeAuthenticatedRequest(expectedUid = identity.uid) { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        parseSinglePublicMessageResponse(responseBody)
          ?: throw IOException("تعذر تأكيد إرسال الرسالة من الخادم.")
      }
    }

  override suspend fun openOrCreatePrivateConversation(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateMemberConversation> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val partnerUid = partner.senderUid?.trim().orEmpty()
        require(partnerUid.isNotEmpty()) { "هذا العضو يشارك كزائر حالياً ولا يملك حساباً مسجلاً." }
        require(partnerUid != currentIdentity.uid) { "لا يمكنك فتح محادثة خاصة مع نفسك." }

        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/get_or_create_private_member_conversation")
            .build()

        val payloadStr =
          JSONObject().apply {
            put("p_partner_uid", partnerUid)
            put("p_my_name", currentIdentity.displayName.ifBlank { "عضو" })
            put("p_my_avatar", PublicChatValidators.sanitizeAvatarUrl(currentIdentity.avatarUrl) ?: JSONObject.NULL)
            put("p_partner_name", partner.displayName.ifBlank { "عضو" })
            put("p_partner_avatar", PublicChatValidators.sanitizeAvatarUrl(partner.avatarUrl) ?: JSONObject.NULL)
          }.toString()

        val responseBody =
          executeAuthenticatedRequest(expectedUid = currentIdentity.uid) { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        val obj =
          if (responseBody.trim().startsWith("[")) {
            JSONArray(responseBody).optJSONObject(0)
          } else {
            JSONObject(responseBody)
          } ?: throw IOException("تعذر فتح المحادثة الخاصة.")

        parseConversationJson(obj, currentIdentity.uid, fallbackPartner = partner)
      }
    }

  override suspend fun createPrivateChatRequest(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateChatRequest> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val partnerUid = partner.senderUid?.trim().orEmpty()
        require(partnerUid.isNotEmpty()) { "هذا العضو يشارك كزائر حالياً ولا يمكن إرسال طلب مراسلة خاصة له." }
        require(partnerUid != currentIdentity.uid) { "لا يمكنك إرسال طلب مراسلة خاصة إلى نفسك." }

        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/create_private_chat_request")
            .build()

        val payloadStr =
          JSONObject().apply {
            put("p_recipient_uid", partnerUid)
            put("p_sender_name", currentIdentity.displayName.ifBlank { "عضو" })
            put("p_sender_avatar", PublicChatValidators.sanitizeAvatarUrl(currentIdentity.avatarUrl) ?: JSONObject.NULL)
            put("p_recipient_name", partner.displayName.ifBlank { "عضو" })
            put("p_recipient_avatar", PublicChatValidators.sanitizeAvatarUrl(partner.avatarUrl) ?: JSONObject.NULL)
          }.toString()

        val responseBody =
          executeAuthenticatedRequest(expectedUid = currentIdentity.uid) { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        val obj =
          if (responseBody.trim().startsWith("[")) {
            JSONArray(responseBody).optJSONObject(0)
          } else {
            JSONObject(responseBody)
          } ?: throw IOException("تعذر إرسال طلب المراسلة الخاصة.")

        parsePrivateChatRequestJson(obj) ?: throw IOException("تعذر قراءة بيانات طلب المراسلة.")
      }
    }

  override suspend fun respondPrivateChatRequest(
    requestId: String,
    accept: Boolean,
  ): Result<PrivateChatRequest> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        require(SAFE_ID_REGEX.matches(requestId.trim())) { "معرّف الطلب غير صالح." }
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/respond_private_chat_request")
            .build()

        val payloadStr =
          JSONObject().apply {
            put("p_request_id", requestId.trim())
            put("p_accept", accept)
          }.toString()

        val responseBody =
          executeAuthenticatedRequest { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        val obj =
          if (responseBody.trim().startsWith("[")) {
            JSONArray(responseBody).optJSONObject(0)
          } else {
            JSONObject(responseBody)
          } ?: throw IOException("تعذر تحديث حالة طلب المراسلة.")

        parsePrivateChatRequestJson(obj) ?: throw IOException("تعذر قراءة نتيجة الطلب.")
      }
    }

  override suspend fun fetchPrivateChatRequests(
    currentUid: String,
  ): Result<List<PrivateChatRequest>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val cleanUid = currentUid.trim()
        require(SAFE_ID_REGEX.matches(cleanUid)) { "معرّف المستخدم غير صالح." }
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/private_chat_requests")
            .addQueryParameter(
              "select",
              "id,sender_uid,recipient_uid,sender_name,sender_avatar,sender_color_key,recipient_name,recipient_avatar,recipient_color_key,status,conversation_id,created_at,responded_at",
            )
            .addQueryParameter("or", "(sender_uid.eq.$cleanUid,recipient_uid.eq.$cleanUid)")
            .addQueryParameter("order", "created_at.desc")
            .addQueryParameter("limit", "60")
            .build()

        val responseBody =
          executeAuthenticatedRequest(expectedUid = cleanUid) { token ->
            val request = Request.Builder().url(url).get().applySupabaseHeaders(token).build()
            executeRequest(request)
          }

        val array = JSONArray(responseBody)
        buildList {
          for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parsePrivateChatRequestJson(obj)?.let { add(it) }
          }
        }
      }
    }

  override suspend fun fetchPrivateInbox(
    currentUid: String,
  ): Result<List<PrivateMemberConversation>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val cleanUid = currentUid.trim()
        require(SAFE_ID_REGEX.matches(cleanUid)) { "معرّف المستخدم غير صالح." }
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/get_private_chat_inbox")
            .build()

        val responseBody =
          executeAuthenticatedRequest(expectedUid = cleanUid) { token ->
            val request =
              Request.Builder()
                .url(url)
                .post("{}".toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        val array = JSONArray(responseBody)
        buildList {
          for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            add(parseConversationJson(obj, cleanUid))
          }
        }
      }
    }

  override suspend fun markPrivateConversationRead(
    conversationId: String,
  ): Result<Int> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        require(SAFE_ID_REGEX.matches(conversationId.trim())) { "معرّف المحادثة غير صالح." }
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/mark_private_conversation_read")
            .build()

        val payloadStr =
          JSONObject().apply {
            put("p_conversation_id", conversationId.trim())
          }.toString()

        val responseBody =
          executeAuthenticatedRequest { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        responseBody.trim().toIntOrNull() ?: 0
      }
    }

  override suspend fun fetchPrivateMemberMessages(
    conversationId: String,
    currentUid: String,
    limit: Int,
    beforeCreatedAt: String?,
  ): Result<List<PrivateMemberMessage>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        require(SAFE_ID_REGEX.matches(conversationId.trim())) { "معرّف المحادثة غير صالح." }
        val baseUrl = requireBaseHttpUrl()
        val builder =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/private_member_messages")
            .addQueryParameter(
              "select",
              "id,conversation_id,sender_uid,recipient_uid,sender_color_key,body,is_read,read_at,client_nonce,created_at",
            )
            .addQueryParameter("conversation_id", "eq.${conversationId.trim()}")
            .addQueryParameter("order", "created_at.desc")
            .addQueryParameter("limit", limit.coerceIn(1, PublicChatValidators.MAX_RETENTION_MESSAGES).toString())

        val cleanBefore = beforeCreatedAt?.trim().orEmpty()
        if (cleanBefore.isNotEmpty()) {
          builder.addQueryParameter("created_at", "lt.$cleanBefore")
        }

        val url = builder.build()
        val responseBody =
          executeAuthenticatedRequest(expectedUid = currentUid) { token ->
            val request = Request.Builder().url(url).get().applySupabaseHeaders(token).build()
            executeRequest(request)
          }

        val array = JSONArray(responseBody)
        buildList {
          for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            parsePrivateMemberMessageJson(obj, currentUid)?.let { add(it) }
          }
        }.asReversed()
      }
    }

  override suspend fun sendPrivateMemberMessage(
    conversationId: String,
    currentUid: String,
    body: String,
    clientNonce: String,
  ): Result<PrivateMemberMessage> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        require(SAFE_ID_REGEX.matches(conversationId.trim())) { "معرّف المحادثة غير صالح." }
        val cleanBody =
          PublicChatValidators.sanitizeMessageBody(
            body,
            maxLength = PublicChatValidators.MAX_PRIVATE_MESSAGE_LENGTH,
          ).getOrThrow()

        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/send_private_member_message_v2")
            .build()

        val payloadStr =
          JSONObject().apply {
            put("p_conversation_id", conversationId.trim())
            put("p_body", cleanBody)
            put("p_client_nonce", clientNonce)
          }.toString()

        val responseBody =
          executeAuthenticatedRequest(expectedUid = currentUid) { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
          }

        val obj =
          if (responseBody.trim().startsWith("[")) {
            JSONArray(responseBody).optJSONObject(0)
          } else {
            JSONObject(responseBody)
          } ?: throw IOException("تعذر تأكيد إرسال الرسالة الخاصة.")

        parsePrivateMemberMessageJson(obj, currentUid)
          ?: throw IOException("تعذر قراءة الرسالة المرسلة.")
      }
    }

  internal suspend fun resolvePublicRealtimeBearerToken(
    senderType: PublicChatSenderType,
    presenceKey: String,
    initialActiveMember: OnlineChatMember?,
    forceRefresh: Boolean = false,
  ): String? {
    if (senderType == PublicChatSenderType.REGISTERED) {
      val trimmedKey = presenceKey.trim()
      val expectedUid =
        initialActiveMember?.senderUid?.trim()?.takeIf { it.isNotEmpty() }
          ?: trimmedKey.removePrefix("reg:").takeIf { trimmedKey.startsWith("reg:") && it.isNotBlank() }
      if (expectedUid.isNullOrBlank()) {
        throw IllegalStateException("تعذر التحقق من معرّف العضو المسجل لاتصال الدردشة الحية.")
      }
      // Registered member Realtime MUST use a verified Firebase ID Token matching expectedUid —
      // NEVER silently fall back to Supabase Anon!
      return resolveBearerToken(
        requireAuth = true,
        expectedUid = expectedUid,
        forceRefresh = forceRefresh,
      )
    }
    // Guest / unauthenticated preview viewer: preserve existing guest anon Realtime flow unchanged.
    return anonFallbackBearerToken()
  }

  override fun openPublicRealtime(
    presenceKey: String,
    senderType: PublicChatSenderType,
    initialActiveMember: OnlineChatMember?,
  ): PublicChatRealtimeHandle? {
    if (buildRealtimeWebSocketUrl(normalizedBaseUrl, normalizedAnonKey) == null) return null
    val requireAuthenticatedToken = senderType == PublicChatSenderType.REGISTERED
    return SupabasePublicChatRealtimeSession(
      baseHttpUrl = normalizedBaseUrl,
      anonKey = normalizedAnonKey,
      tokenProvider = { forceRefresh ->
        resolvePublicRealtimeBearerToken(
          senderType = senderType,
          presenceKey = presenceKey,
          initialActiveMember = initialActiveMember,
          forceRefresh = forceRefresh,
        )
      },
      initialPresenceKey = presenceKey,
      initialSenderType = senderType,
      initialActiveMember = initialActiveMember,
      requireAuthenticatedToken = requireAuthenticatedToken,
    )
  }

  override fun openPrivateRealtime(
    conversationId: String,
    currentUid: String,
  ): PrivateChatRealtimeHandle? {
    if (buildRealtimeWebSocketUrl(normalizedBaseUrl, normalizedAnonKey) == null) return null
    return SupabasePrivateChatRealtimeSession(
      baseHttpUrl = normalizedBaseUrl,
      anonKey = normalizedAnonKey,
      conversationId = conversationId,
      currentUid = currentUid,
      tokenProvider = {
        resolveBearerToken(requireAuth = true, expectedUid = currentUid, forceRefresh = false)
      },
    )
  }

  override fun openUserInboxRealtime(
    currentUid: String,
  ): UserPrivateInboxRealtimeHandle? {
    if (buildRealtimeWebSocketUrl(normalizedBaseUrl, normalizedAnonKey) == null) return null
    return SupabaseUserInboxRealtimeSession(
      baseHttpUrl = normalizedBaseUrl,
      anonKey = normalizedAnonKey,
      currentUid = currentUid,
      tokenProvider = {
        resolveBearerToken(requireAuth = true, expectedUid = currentUid, forceRefresh = false)
      },
    )
  }

  private fun parseConversationJson(
    obj: JSONObject,
    currentUid: String,
    fallbackPartner: PublicChatParticipant? = null,
  ): PrivateMemberConversation {
    val id = obj.optCleanString("id")
    val aUid = obj.optCleanString("participant_a_uid")
    val bUid = obj.optCleanString("participant_b_uid")
    val partnerIsA = aUid != currentUid
    val resolvedPartnerUid = if (partnerIsA) aUid else bUid
    val resolvedPartnerName =
      if (partnerIsA) {
        obj.optCleanString("participant_a_name").ifBlank { fallbackPartner?.displayName.orEmpty() }
      } else {
        obj.optCleanString("participant_b_name").ifBlank { fallbackPartner?.displayName.orEmpty() }
      }
    val resolvedPartnerAvatar =
      PublicChatValidators.sanitizeAvatarUrl(
        if (partnerIsA) obj.optCleanString("participant_a_avatar") else obj.optCleanString("participant_b_avatar"),
      ) ?: fallbackPartner?.avatarUrl
    val resolvedPartnerColor =
      ChatColorOption.fromKey(
        if (partnerIsA) {
          obj.optCleanString("participant_a_color").ifBlank { fallbackPartner?.colorKey }
        } else {
          obj.optCleanString("participant_b_color").ifBlank { fallbackPartner?.colorKey }
        },
      ).key

    return PrivateMemberConversation(
      id = id,
      participantAUid = aUid,
      participantBUid = bUid,
      partnerUid = resolvedPartnerUid,
      partnerName = resolvedPartnerName.ifBlank { "عضو" },
      partnerAvatarUrl = resolvedPartnerAvatar,
      partnerColorKey = resolvedPartnerColor,
      lastMessagePreview = obj.optCleanString("last_message_preview"),
      lastMessageAt = obj.optCleanString("last_message_at"),
      unreadCount = obj.optInt("unread_count", 0).coerceAtLeast(0),
    )
  }

  private fun parseSinglePublicMessageResponse(raw: String): PublicChatMessage? {
    val trimmed = raw.trim()
    val obj =
      if (trimmed.startsWith("[")) {
        JSONArray(trimmed).optJSONObject(0)
      } else {
        JSONObject(trimmed)
      } ?: return null
    return parsePublicChatMessageJson(obj)
  }

  private inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
    try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      Result.failure(e)
    }

  private fun encodeJsonObject(fields: Map<String, String?>): String =
    buildString {
      append('{')
      var first = true
      for ((key, value) in fields) {
        if (!first) append(',')
        first = false
        append('"')
        append(escapeJsonString(key))
        append("\":")
        if (value == null) {
          append("null")
        } else {
          append('"')
          append(escapeJsonString(value))
          append('"')
        }
      }
      append('}')
    }

  private fun escapeJsonString(raw: String): String =
    buildString(raw.length + 8) {
      for (ch in raw) {
        when (ch) {
          '\\' -> append("\\\\")
          '"' -> append("\\\"")
          '\b' -> append("\\b")
          '\u000C' -> append("\\f")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else ->
            if (ch.code < 0x20) {
              append("\\u%04x".format(ch.code))
            } else {
              append(ch)
            }
        }
      }
    }

  companion object {
    private const val STORAGE_BUCKET = "public-assets"
    internal const val DEFAULT_FIREBASE_PROJECT_ID = "nudity-and-beauty"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_.-]{1,128}$")
  }
}
