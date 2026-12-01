package com.example.publicchat

import android.content.Context
import com.example.BuildConfig
import com.example.data.PhotoUploadCompressor
import com.google.firebase.Firebase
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
    colorKey: String? = null,
    avatarUrl: String? = null,
  ): Result<MemberChatSettings> =
    Result.success(
      MemberChatSettings(
        userUid = "",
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

class SupabasePublicChatRepository(
  private val appContext: Context? = null,
  private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
  private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PublicChatRepository {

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

  private class SupabaseHttpException(
    val httpCode: Int,
    message: String,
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
    forceRefresh: Boolean = false,
  ): String? {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val firebaseToken =
      if (user != null) {
        runSuspendCatching { user.getIdToken(forceRefresh).await()?.token }.getOrNull()
      } else {
        null
      }
    if (!firebaseToken.isNullOrBlank()) {
      return firebaseToken
    }
    if (requireAuth) {
      throw IllegalStateException("للدردشة الخاصة مع الأعضاء، يرجى تسجيل الدخول أو إنشاء حساب أولاً.")
    }
    return anonFallbackBearerToken()
  }

  private suspend fun <T> executeAuthenticatedRequest(
    block: suspend (bearerToken: String?) -> T,
  ): T {
    val initialToken = resolveBearerToken(requireAuth = true, forceRefresh = false)
    return try {
      block(initialToken)
    } catch (e: SupabaseHttpException) {
      if (e.httpCode != 401) throw e
      val refreshedToken = resolveBearerToken(requireAuth = true, forceRefresh = true)
      if (refreshedToken.isNullOrBlank()) throw e
      block(refreshedToken)
    }
  }

  private suspend fun <T> executePublicRequest(
    block: suspend (bearerToken: String?) -> T,
  ): T {
    val initialToken = resolveBearerToken(requireAuth = false, forceRefresh = false)
    val anonToken = anonFallbackBearerToken()
    return try {
      block(initialToken)
    } catch (e: SupabaseHttpException) {
      if (e.httpCode == 401 && initialToken != anonToken) {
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
        throw SupabaseHttpException(
          httpCode = response.code,
          message = extractFriendlyError(body, response.code),
        )
      }
      return body
    }
  }

  private fun extractFriendlyError(rawBody: String, httpCode: Int): String {
    val parsed =
      runCatching {
        val obj = JSONObject(rawBody)
        obj.optCleanString("message")
          .ifBlank { obj.optCleanString("error_description") }
          .ifBlank { obj.optCleanString("details") }
          .ifBlank { obj.optCleanString("error") }
      }.getOrNull().orEmpty()

    if (parsed.isNotBlank() && parsed.any { it in '\u0600'..'\u06FF' }) {
      return parsed
    }

    return when {
      httpCode == 401 || httpCode == 403 -> "يرجى تسجيل الدخول لإتمام هذه العملية."
      httpCode == 404 || parsed.contains("does not exist", ignoreCase = true) ||
        parsed.contains("Could not find", ignoreCase = true) ->
        "جداول الدردشة العامة غير مهيأة بعد على قاعدة البيانات."
      httpCode == 429 -> "أرسلت عدة رسائل بسرعة، يرجى الانتظار قليلاً."
      parsed.isNotBlank() -> "تعذر إتمام الطلب: $parsed"
      else -> "تعذر الاتصال بخادم الدردشة حالياً (رمز $httpCode)."
    }
  }

  override suspend fun uploadGuestAvatar(
    sessionId: String,
    localPhotoUri: String,
  ): Result<UploadedGuestAvatar> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val ctx = appContext ?: error("سياق التطبيق غير متوفر لرفع الصورة.")
        val cleanId = sessionId.trim()
        require(SAFE_ID_REGEX.matches(cleanId)) { "معرّف جلسة الزائر غير صالح." }

        val compressedBytes = PhotoUploadCompressor.compressAndValidate(ctx, localPhotoUri).getOrThrow()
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

        executePublicRequest { token ->
          val request =
            Request.Builder()
              .url(uploadUrl)
              .post(compressedBytes.toRequestBody(JPEG_MEDIA_TYPE))
              .applySupabaseHeaders(token)
              .header("x-upsert", "true")
              .build()
          executeRequest(request)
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

        UploadedGuestAvatar(
          publicUrl = publicUrl,
          storagePath = objectPath,
        )
      }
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
          JSONObject().apply {
            put("p_session_id", session.sessionId)
            put("p_session_token", session.sessionToken)
            put("p_nickname", session.nickname)
            put("p_avatar_url", PublicChatValidators.sanitizeAvatarUrl(session.avatarUrl) ?: JSONObject.NULL)
            put("p_avatar_storage_path", session.avatarStoragePath ?: JSONObject.NULL)
            put("p_color_key", ChatColorOption.fromKey(session.colorKey).key)
          }.toString()

        val responseBody =
          executePublicRequest { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token)
                .build()
            executeRequest(request)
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
    colorKey: String?,
    avatarUrl: String?,
  ): Result<MemberChatSettings> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/rpc/get_or_upsert_member_chat_settings")
            .build()

        val payloadStr =
          JSONObject().apply {
            if (!colorKey.isNullOrBlank()) {
              put("p_color_key", ChatColorOption.fromKey(colorKey).key)
            } else {
              put("p_color_key", JSONObject.NULL)
            }
            put("p_avatar_url", PublicChatValidators.sanitizeAvatarUrl(avatarUrl) ?: JSONObject.NULL)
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
          } ?: throw IOException("تعذر قراءة إعدادات الدردشة.")

        MemberChatSettings(
          userUid = obj.optCleanString("user_uid"),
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
          JSONObject().apply {
            put("p_session_id", session.sessionId)
            put("p_session_token", session.sessionToken)
            put("p_body", cleanBody)
            put("p_client_nonce", clientNonce)
          }.toString()

        val responseBody =
          executePublicRequest { token ->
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
          JSONObject().apply {
            put("p_display_name", displayName.trim())
            put("p_avatar_url", PublicChatValidators.sanitizeAvatarUrl(identity.avatarUrl) ?: JSONObject.NULL)
            put("p_body", cleanBody)
            put("p_client_nonce", clientNonce)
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
          executeAuthenticatedRequest { token ->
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
          executeAuthenticatedRequest { token ->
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
          executeAuthenticatedRequest { token ->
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
          } ?: throw IOException("تعذر تأكيد إرسال الرسالة الخاصة.")

        parsePrivateMemberMessageJson(obj, currentUid)
          ?: throw IOException("تعذر قراءة الرسالة المرسلة.")
      }
    }

  override fun openPublicRealtime(
    presenceKey: String,
    senderType: PublicChatSenderType,
    initialActiveMember: OnlineChatMember?,
  ): PublicChatRealtimeHandle? {
    if (buildRealtimeWebSocketUrl(normalizedBaseUrl, normalizedAnonKey) == null) return null
    return SupabasePublicChatRealtimeSession(
      baseHttpUrl = normalizedBaseUrl,
      anonKey = normalizedAnonKey,
      tokenProvider = { resolveBearerToken(requireAuth = false, forceRefresh = false) },
      initialPresenceKey = presenceKey,
      initialSenderType = senderType,
      initialActiveMember = initialActiveMember,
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
      tokenProvider = { resolveBearerToken(requireAuth = true, forceRefresh = false) },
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
      tokenProvider = { resolveBearerToken(requireAuth = true, forceRefresh = false) },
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

  companion object {
    private const val STORAGE_BUCKET = "public-assets"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()
    private val SAFE_ID_REGEX = Regex("^[A-Za-z0-9_.-]{1,128}$")
  }
}
