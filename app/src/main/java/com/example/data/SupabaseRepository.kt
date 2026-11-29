package com.example.data

import android.content.Context
import com.example.BuildConfig
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.SocialPlatform
import com.example.model.normalizeExternalUrl
import com.example.ui.ChatMessageItem
import java.util.Locale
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

interface AdsCloudRepository {
  suspend fun fetchAds(): Result<List<AdvertiserAd>>

  suspend fun createAd(
    ownerUid: String,
    name: String,
    country: String,
    countryFlag: String,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    localPhotoUri: String?,
    socialLinks: List<SocialLink>,
  ): Result<AdvertiserAd>

  suspend fun updateAd(
    adId: String,
    ownerUid: String,
    name: String,
    country: String,
    countryFlag: String,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    existingPhotoPath: String?,
    newLocalPhotoUri: String?,
    socialLinks: List<SocialLink>,
  ): Result<AdvertiserAd>

  suspend fun deleteAd(
    adId: String,
    ownerUid: String,
    photoPath: String?,
  ): Result<Unit>

  suspend fun fetchFavoriteIds(uid: String): Result<Set<String>>

  suspend fun addFavorite(uid: String, adId: String): Result<Unit>

  suspend fun removeFavorite(uid: String, adId: String): Result<Unit>

  suspend fun fetchChatMessages(
    adId: String,
    currentUid: String,
    otherUid: String,
  ): Result<List<ChatMessageItem>>

  suspend fun sendChatMessage(
    adId: String,
    senderUid: String,
    recipientUid: String,
    body: String,
  ): Result<ChatMessageItem>
}

private data class CachedSignedUrl(
  val signedUrl: String,
  val expiresAtMs: Long,
)

class SupabaseAdsRepository(
  private val context: Context,
  private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
  private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AdsCloudRepository {

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build()

  private val signedUrlCache = ConcurrentHashMap<String, CachedSignedUrl>()

  private val normalizedBaseUrl: String
    get() =
      supabaseUrl
        .trim()
        .trim('"', '\'')
        .trim()
        .trimEnd('/')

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
        "إعدادات الخادم غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY). يرجى ضبطهما من لوحة Secrets.",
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
      throw IllegalStateException("يرجى تسجيل الدخول أولاً لإتمام هذه العملية.")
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
    try {
      client.newCall(request).execute().use { response ->
        val bodyStr = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
          throw SupabaseHttpException(response.code, mapHttpError(response.code, bodyStr))
        }
        return bodyStr
      }
    } catch (e: SupabaseHttpException) {
      throw e
    } catch (e: java.net.UnknownHostException) {
      throw IOException(
        "تعذر العثور على عنوان الخادم (DNS). تحقق من الإنترنت ومن صحة SUPABASE_URL.",
        e,
      )
    } catch (e: java.net.SocketTimeoutException) {
      throw IOException(
        "انتهت مهلة الاتصال بالخادم. تحقق من الشبكة أو من أن مشروع Supabase نشط (غير متوقف).",
        e,
      )
    } catch (e: javax.net.ssl.SSLException) {
      throw IOException(
        "فشل الاتصال الآمن (SSL/TLS) بالخادم. تحقق من التاريخ والوقت في الجهاز ومن صحة الرابط.",
        e,
      )
    } catch (e: Exception) {
      throw IOException("تعذر الاتصال بالخادم، يرجى التحقق من الإنترنت والمحاولة مجدداً.", e)
    }
  }

  private fun extractServerErrorDetail(rawBody: String): String? {
    val trimmed = rawBody.trim()
    if (trimmed.isEmpty()) return null
    val fromJson =
      runCatching {
        val obj = JSONObject(trimmed)
        listOf("message", "error_description", "error", "hint")
          .firstNotNullOfOrNull { key ->
            obj.optCleanString(key).takeIf { it.isNotEmpty() }
          }
      }.getOrNull()
    val rawDetail = fromJson ?: trimmed.replace(Regex("\\s+"), " ").take(120)
    return rawDetail.take(240).takeIf { it.isNotBlank() }
  }

  private fun mapHttpError(code: Int, rawBody: String): String {
    val pgCode = runCatching { JSONObject(rawBody).optCleanString("code") }.getOrDefault("")
    val isRlsViolation = pgCode == "42501"
    val serverDetail = extractServerErrorDetail(rawBody)
    val detailSuffix = serverDetail?.let { " — $it" }.orEmpty()
    return when {
      code == 401 ->
        "فشل التحقق من المصادقة (401)$detailSuffix"
      code == 403 || isRlsViolation ->
        "رفض الخادم تنفيذ العملية بسبب صلاحيات الأمان RLS ($code)$detailSuffix"
      code == 400 ->
        "بيانات الطلب غير صالحة أو غير مطابقة لقاعدة البيانات (400)$detailSuffix"
      code == 404 ->
        "العنصر أو المسار المطلوب غير موجود على الخادم (404)$detailSuffix"
      code == 409 ->
        "البيانات موجودة مسبقاً (409)$detailSuffix"
      code == 413 ->
        "حجم الصورة كبير جداً (413). الحد الأقصى المسموح به 5 ميجابايت$detailSuffix"
      code in 500..599 ->
        "الخادم غير متاح مؤقتاً ($code)$detailSuffix"
      else ->
        "تعذر إتمام الطلب ($code)$detailSuffix"
    }
  }

  override suspend fun fetchAds(): Result<List<AdvertiserAd>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val baseUrl = requireBaseHttpUrl()
        val anonToken = anonFallbackBearerToken()
        val initialToken = resolveBearerToken(requireAuth = false)
        val hasSignedInUser = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/ads")
            .addQueryParameter("select", "*")
            .addQueryParameter("order", "created_at.desc")
            .build()

        var effectiveToken = initialToken
        val responseBody =
          try {
            val request = Request.Builder().url(url).get().applySupabaseHeaders(initialToken).build()
            executeRequest(request)
          } catch (e: SupabaseHttpException) {
            if (e.httpCode == 401 && hasSignedInUser && initialToken != anonToken) {
              val refreshedToken = resolveBearerToken(requireAuth = false, forceRefresh = true)
              if (!refreshedToken.isNullOrBlank() && refreshedToken != initialToken) {
                try {
                  effectiveToken = refreshedToken
                  val refreshedRequest =
                    Request.Builder().url(url).get().applySupabaseHeaders(refreshedToken).build()
                  executeRequest(refreshedRequest)
                } catch (retryErr: SupabaseHttpException) {
                  if (retryErr.httpCode == 401 && refreshedToken != anonToken) {
                    effectiveToken = anonToken
                    val fallbackRequest =
                      Request.Builder().url(url).get().applySupabaseHeaders(anonToken).build()
                    executeRequest(fallbackRequest)
                  } else {
                    throw retryErr
                  }
                }
              } else {
                effectiveToken = anonToken
                val fallbackRequest =
                  Request.Builder().url(url).get().applySupabaseHeaders(anonToken).build()
                executeRequest(fallbackRequest)
              }
            } else {
              throw e
            }
          }

        val parsed = parseAdsArray(responseBody)
        attachSignedPhotoUrls(parsed, effectiveToken)
      }
    }

  override suspend fun createAd(
    ownerUid: String,
    name: String,
    country: String,
    countryFlag: String,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    localPhotoUri: String?,
    socialLinks: List<SocialLink>,
  ): Result<AdvertiserAd> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(ownerUid)
        val baseUrl = requireBaseHttpUrl()
        var activeToken = resolveBearerToken(requireAuth = true, forceRefresh = false)
        var hasRefreshed = false

        var uploadedPath: String? = null
        if (isLocalPhotoUri(localPhotoUri)) {
          uploadedPath =
            try {
              try {
                uploadPhotoToStorage(ownerUid, localPhotoUri!!, activeToken)
              } catch (e: SupabaseHttpException) {
                if (e.httpCode == 401 && !hasRefreshed) {
                  hasRefreshed = true
                  activeToken = resolveBearerToken(requireAuth = true, forceRefresh = true)
                  uploadPhotoToStorage(ownerUid, localPhotoUri!!, activeToken)
                } else {
                  throw e
                }
              }
            } catch (e: Throwable) {
              val reason = e.message?.takeIf { it.isNotBlank() } ?: "خطأ غير معروف"
              throw IOException("تعذر رفع الصورة: $reason", e)
            }
        }

        val payload =
          JSONObject().apply {
            put("owner_uid", ownerUid)
            put("name", name.trim())
            put("country", country.trim())
            put("country_flag", countryFlag.trim())
            put("is_verified", false)
            put("glow_theme", glowTheme.name)
            put("frame_style", frameStyle.name)
            if (uploadedPath != null) {
              put("photo_path", uploadedPath)
            } else {
              put("photo_path", JSONObject.NULL)
            }
            put("social_links", serializeSocialLinks(socialLinks))
          }

        val url = baseUrl.newBuilder().addPathSegments("rest/v1/ads").build()
        val payloadStr = payload.toString()

        val responseBody =
          try {
            try {
              val request =
                Request.Builder()
                  .url(url)
                  .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(activeToken, prefer = "return=representation")
                  .build()
              executeRequest(request)
            } catch (e: SupabaseHttpException) {
              if (e.httpCode == 401 && !hasRefreshed) {
                hasRefreshed = true
                activeToken = resolveBearerToken(requireAuth = true, forceRefresh = true)
                val retryRequest =
                  Request.Builder()
                    .url(url)
                    .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                    .applySupabaseHeaders(activeToken, prefer = "return=representation")
                    .build()
                executeRequest(retryRequest)
              } else {
                throw e
              }
            }
          } catch (e: Throwable) {
            if (uploadedPath != null) {
              runCatching { deleteStoragePhoto(uploadedPath, activeToken) }
            }
            throw e
          }

        val created =
          parseAdsArray(responseBody).firstOrNull()
            ?: throw IOException("لم يُرجع الخادم بيانات البطاقة المنشأة.")
        attachSignedPhotoUrls(listOf(created), activeToken).first()
      }
    }

  override suspend fun updateAd(
    adId: String,
    ownerUid: String,
    name: String,
    country: String,
    countryFlag: String,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    existingPhotoPath: String?,
    newLocalPhotoUri: String?,
    socialLinks: List<SocialLink>,
  ): Result<AdvertiserAd> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(ownerUid)
        val cleanAdId = validateRecordId(adId)

        val baseUrl = requireBaseHttpUrl()
        var activeToken = resolveBearerToken(requireAuth = true, forceRefresh = false)
        var hasRefreshed = false

        var newlyUploadedPath: String? = null
        if (isLocalPhotoUri(newLocalPhotoUri)) {
          newlyUploadedPath =
            try {
              try {
                uploadPhotoToStorage(ownerUid, newLocalPhotoUri!!, activeToken)
              } catch (e: SupabaseHttpException) {
                if (e.httpCode == 401 && !hasRefreshed) {
                  hasRefreshed = true
                  activeToken = resolveBearerToken(requireAuth = true, forceRefresh = true)
                  uploadPhotoToStorage(ownerUid, newLocalPhotoUri!!, activeToken)
                } else {
                  throw e
                }
              }
            } catch (e: Throwable) {
              val reason = e.message?.takeIf { it.isNotBlank() } ?: "خطأ غير معروف"
              throw IOException("تعذر رفع الصورة: $reason", e)
            }
        }

        val finalPhotoPath = newlyUploadedPath ?: existingPhotoPath
        val payload =
          JSONObject().apply {
            put("name", name.trim())
            put("country", country.trim())
            put("country_flag", countryFlag.trim())
            put("glow_theme", glowTheme.name)
            put("frame_style", frameStyle.name)
            if (finalPhotoPath != null) {
              put("photo_path", finalPhotoPath)
            } else {
              put("photo_path", JSONObject.NULL)
            }
            put("social_links", serializeSocialLinks(socialLinks))
          }

        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/ads")
            .addQueryParameter("id", "eq.$cleanAdId")
            .addQueryParameter("owner_uid", "eq.$ownerUid")
            .build()
        val payloadStr = payload.toString()

        val responseBody =
          try {
            try {
              val request =
                Request.Builder()
                  .url(url)
                  .patch(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(activeToken, prefer = "return=representation")
                  .build()
              executeRequest(request)
            } catch (e: SupabaseHttpException) {
              if (e.httpCode == 401 && !hasRefreshed) {
                hasRefreshed = true
                activeToken = resolveBearerToken(requireAuth = true, forceRefresh = true)
                val retryRequest =
                  Request.Builder()
                    .url(url)
                    .patch(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                    .applySupabaseHeaders(activeToken, prefer = "return=representation")
                    .build()
                executeRequest(retryRequest)
              } else {
                throw e
              }
            }
          } catch (e: Throwable) {
            if (newlyUploadedPath != null) {
              runCatching { deleteStoragePhoto(newlyUploadedPath, activeToken) }
            }
            throw e
          }

        val updated =
          parseAdsArray(responseBody).firstOrNull()
            ?: throw IOException("تعذر تحديث البطاقة. تأكد من ملكيتك للبطاقة.")

        if (
          newlyUploadedPath != null &&
          !existingPhotoPath.isNullOrBlank() &&
          existingPhotoPath != newlyUploadedPath
        ) {
          signedUrlCache.remove(existingPhotoPath)
          runCatching { deleteStoragePhoto(existingPhotoPath, activeToken) }
        }

        attachSignedPhotoUrls(listOf(updated), activeToken).first()
      }
    }

  override suspend fun deleteAd(
    adId: String,
    ownerUid: String,
    photoPath: String?,
  ): Result<Unit> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(ownerUid)
        val cleanAdId = validateRecordId(adId)

        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/ads")
            .addQueryParameter("id", "eq.$cleanAdId")
            .addQueryParameter("owner_uid", "eq.$ownerUid")
            .build()

        val (activeToken, responseBody) =
          executeAuthenticatedRequest { token ->
            val request =
              Request.Builder()
                .url(url)
                .delete()
                .applySupabaseHeaders(token, prefer = "return=representation")
                .build()
            token to executeRequest(request)
          }

        val deletedCount = runCatching { JSONArray(responseBody).length() }.getOrDefault(0)
        if (deletedCount == 0) {
          throw IOException("تعذر حذف البطاقة. تأكد من ملكيتك للبطاقة.")
        }

        if (!photoPath.isNullOrBlank()) {
          signedUrlCache.remove(photoPath)
          runCatching { deleteStoragePhoto(photoPath, activeToken) }
        }
      }
    }

  override suspend fun fetchFavoriteIds(uid: String): Result<Set<String>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(uid)
        val baseUrl = requireBaseHttpUrl()

        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/favorites")
            .addQueryParameter("user_uid", "eq.$uid")
            .addQueryParameter("select", "ad_id")
            .build()

        val body =
          executeAuthenticatedRequest { token ->
            val request = Request.Builder().url(url).get().applySupabaseHeaders(token).build()
            executeRequest(request)
          }
        val arr = JSONArray(body)
        buildSet {
          for (i in 0 until arr.length()) {
            val id = arr.optJSONObject(i)?.optCleanString("ad_id").orEmpty()
            if (id.isNotEmpty()) add(id)
          }
        }
      }
    }

  override suspend fun addFavorite(uid: String, adId: String): Result<Unit> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(uid)
        val cleanAdId = validateRecordId(adId)

        val baseUrl = requireBaseHttpUrl()
        val payloadStr =
          JSONObject().apply {
            put("user_uid", uid)
            put("ad_id", cleanAdId)
          }.toString()

        val url = baseUrl.newBuilder().addPathSegments("rest/v1/favorites").build()
        executeAuthenticatedRequest { token ->
          val request =
            Request.Builder()
              .url(url)
              .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
              .applySupabaseHeaders(token, prefer = "resolution=ignore-duplicates,return=minimal")
              .build()
          executeRequest(request)
        }
        Unit
      }
    }

  override suspend fun removeFavorite(uid: String, adId: String): Result<Unit> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(uid)
        val cleanAdId = validateRecordId(adId)

        val baseUrl = requireBaseHttpUrl()
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/favorites")
            .addQueryParameter("user_uid", "eq.$uid")
            .addQueryParameter("ad_id", "eq.$cleanAdId")
            .build()

        executeAuthenticatedRequest { token ->
          val request =
            Request.Builder()
              .url(url)
              .delete()
              .applySupabaseHeaders(token, prefer = "return=minimal")
              .build()
          executeRequest(request)
        }
        Unit
      }
    }

  override suspend fun fetchChatMessages(
    adId: String,
    currentUid: String,
    otherUid: String,
  ): Result<List<ChatMessageItem>> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(currentUid)
        validateUid(otherUid)
        if (currentUid == otherUid) {
          throw IllegalArgumentException("لا يمكنك مراسلة نفسك.")
        }
        val cleanAdId = validateRecordId(adId)

        val baseUrl = requireBaseHttpUrl()
        val orFilter =
          "(and(sender_uid.eq.$currentUid,recipient_uid.eq.$otherUid),and(sender_uid.eq.$otherUid,recipient_uid.eq.$currentUid))"

        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("rest/v1/chat_messages")
            .addQueryParameter("ad_id", "eq.$cleanAdId")
            .addQueryParameter("or", orFilter)
            .addQueryParameter("order", "created_at.asc")
            .build()

        val body =
          executeAuthenticatedRequest { token ->
            val request = Request.Builder().url(url).get().applySupabaseHeaders(token).build()
            executeRequest(request)
          }
        parseChatMessagesArray(body, currentUid)
      }
    }

  override suspend fun sendChatMessage(
    adId: String,
    senderUid: String,
    recipientUid: String,
    body: String,
  ): Result<ChatMessageItem> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        validateUid(senderUid)
        validateUid(recipientUid)
        if (senderUid == recipientUid) {
          throw IllegalArgumentException("لا يمكنك مراسلة نفسك.")
        }
        val cleanAdId = validateRecordId(adId)
        val cleanBody = body.trim()
        require(cleanBody.isNotEmpty()) { "لا يمكن إرسال رسالة فارغة." }

        val baseUrl = requireBaseHttpUrl()
        val payloadStr =
          JSONObject().apply {
            put("ad_id", cleanAdId)
            put("sender_uid", senderUid)
            put("recipient_uid", recipientUid)
            put("body", cleanBody)
          }.toString()

        val url = baseUrl.newBuilder().addPathSegments("rest/v1/chat_messages").build()
        val responseBody =
          executeAuthenticatedRequest { token ->
            val request =
              Request.Builder()
                .url(url)
                .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                .applySupabaseHeaders(token, prefer = "return=representation")
                .build()
            executeRequest(request)
          }
        parseChatMessagesArray(responseBody, senderUid).firstOrNull()
          ?: throw IOException("تعذر تأكيد إرسال الرسالة من الخادم.")
      }
    }

  private fun uploadPhotoToStorage(
    ownerUid: String,
    localPhotoUri: String,
    bearerToken: String?,
  ): String {
    validateUid(ownerUid)
    val compressedBytes = PhotoUploadCompressor.compressAndValidate(context, localPhotoUri).getOrThrow()
    val fileName = "ad_${UUID.randomUUID()}.jpg"
    val objectPath = "$ownerUid/$fileName"

    val baseUrl = requireBaseHttpUrl()
    val url =
      baseUrl
        .newBuilder()
        .addPathSegments("storage/v1/object")
        .addPathSegment(STORAGE_BUCKET)
        .addPathSegment(ownerUid)
        .addPathSegment(fileName)
        .build()

    val request =
      Request.Builder()
        .url(url)
        .post(compressedBytes.toRequestBody(JPEG_MEDIA_TYPE))
        .applySupabaseHeaders(bearerToken)
        .header("x-upsert", "false")
        .build()

    executeRequest(request)
    return objectPath
  }

  private fun deleteStoragePhoto(photoPath: String, bearerToken: String?) {
    val cleanPath = photoPath.trim().trimStart('/')
    if (cleanPath.isEmpty() || cleanPath.contains("..")) return

    val baseUrl = requireBaseHttpUrl()
    val url =
      baseUrl
        .newBuilder()
        .addPathSegments("storage/v1/object")
        .addPathSegment(STORAGE_BUCKET)
        .build()

    val payload =
      JSONObject().apply {
        put("prefixes", JSONArray().apply { put(cleanPath) })
      }

    val request =
      Request.Builder()
        .url(url)
        .delete(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
        .applySupabaseHeaders(bearerToken)
        .build()

    executeRequest(request)
  }

  private fun attachSignedPhotoUrls(
    ads: List<AdvertiserAd>,
    bearerToken: String?,
  ): List<AdvertiserAd> {
    val now = System.currentTimeMillis()
    val pathsToSign =
      ads
        .mapNotNull { it.photoPath?.trim()?.takeIf(String::isNotEmpty) }
        .distinct()
        .filter { path ->
          val cached = signedUrlCache[path]
          cached == null || cached.expiresAtMs <= now
        }

    if (pathsToSign.isNotEmpty()) {
      val baseUrl = runCatching { requireBaseHttpUrl() }.getOrNull()
      if (baseUrl != null) {
        val url =
          baseUrl
            .newBuilder()
            .addPathSegments("storage/v1/object/sign")
            .addPathSegment(STORAGE_BUCKET)
            .build()
        val anonToken = anonFallbackBearerToken()
        val expiresAt = now + SIGNED_URL_CACHE_TTL_MS

        pathsToSign.chunked(50).forEach { batch ->
          runCatching {
            val payload =
              JSONObject().apply {
                put("expiresIn", SIGNED_URL_EXPIRES_SECONDS)
                put(
                  "paths",
                  JSONArray().apply {
                    batch.forEach { put(it) }
                  },
                )
              }

            val payloadStr = payload.toString()
            val body =
              try {
                val request =
                  Request.Builder()
                    .url(url)
                    .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                    .applySupabaseHeaders(bearerToken)
                    .build()
                executeRequest(request)
              } catch (e: SupabaseHttpException) {
                if (e.httpCode == 401 && bearerToken != anonToken) {
                  val fallbackRequest =
                    Request.Builder()
                      .url(url)
                      .post(payloadStr.toRequestBody(JSON_MEDIA_TYPE))
                      .applySupabaseHeaders(anonToken)
                      .build()
                  executeRequest(fallbackRequest)
                } else {
                  throw e
                }
              }
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
              val obj = arr.optJSONObject(i) ?: continue
              val path = obj.optCleanString("path")
              val rawSigned =
                obj.optCleanString("signedURL").ifBlank { obj.optCleanString("signedUrl") }
              if (path.isNotEmpty() && rawSigned.isNotEmpty()) {
                val fullSignedUrl = resolveFullSignedUrl(rawSigned)
                signedUrlCache[path] = CachedSignedUrl(fullSignedUrl, expiresAt)
              }
            }
          }
        }
      }
    }

    val lookupTime = System.currentTimeMillis()
    return ads.map { ad ->
      val path = ad.photoPath?.trim()
      val cached = if (!path.isNullOrEmpty()) signedUrlCache[path] else null
      val signed = if (cached != null && cached.expiresAtMs > lookupTime) cached.signedUrl else null
      ad.copy(customPhotoUri = signed)
    }
  }

  private fun resolveFullSignedUrl(rawSigned: String): String {
    val base = if ("://" in normalizedBaseUrl) normalizedBaseUrl else "https://$normalizedBaseUrl"
    return when {
      rawSigned.startsWith("http://") || rawSigned.startsWith("https://") -> rawSigned
      rawSigned.startsWith("/storage/v1/") -> "$base$rawSigned"
      rawSigned.startsWith("/") -> "$base/storage/v1$rawSigned"
      else -> "$base/storage/v1/$rawSigned"
    }
  }

  private fun parseAdsArray(json: String): List<AdvertiserAd> {
    val array = JSONArray(json)
    return buildList {
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optCleanString("id")
        val name = obj.optCleanString("name")
        if (id.isEmpty() || name.isEmpty()) continue

        val ownerUid = obj.optCleanString("owner_uid")
        val country = obj.optCleanString("country")
        val countryFlag = obj.optCleanString("country_flag")
        val isVerified = obj.optBoolean("is_verified", false)
        val glowTheme =
          runCatching {
            CardGlowTheme.valueOf(obj.optCleanString("glow_theme").ifEmpty { "PURPLE" })
          }.getOrDefault(CardGlowTheme.PURPLE)
        val frameStyle =
          runCatching {
            CardFrameStyle.valueOf(obj.optCleanString("frame_style").ifEmpty { "GLOW" })
          }.getOrDefault(CardFrameStyle.GLOW)
        val photoPath = obj.optCleanString("photo_path").ifEmpty { null }

        val linksArray = obj.optJSONArray("social_links") ?: JSONArray()
        val links =
          buildList {
            for (j in 0 until linksArray.length()) {
              val linkObj = linksArray.optJSONObject(j) ?: continue
              val platformName = linkObj.optCleanString("platform")
              val rawLinkUrl = linkObj.optCleanString("url")
              val safeUrl = normalizeExternalUrl(rawLinkUrl) ?: continue
              val platform =
                runCatching { SocialPlatform.valueOf(platformName) }
                  .getOrDefault(SocialPlatform.OTHER)
              add(SocialLink(platform = platform, url = safeUrl))
            }
          }

        add(
          AdvertiserAd(
            id = id,
            ownerUid = ownerUid,
            name = name,
            country = country,
            countryFlag = countryFlag,
            isVerified = isVerified,
            glowTheme = glowTheme,
            frameStyle = frameStyle,
            photoPath = photoPath,
            customPhotoUri = null,
            socialLinks = links,
          ),
        )
      }
    }
  }

  private fun parseChatMessagesArray(json: String, currentUid: String): List<ChatMessageItem> {
    val array = JSONArray(json)
    return buildList {
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optCleanString("id")
        val body = obj.optCleanString("body")
        val senderUid = obj.optCleanString("sender_uid")
        if (id.isEmpty() || body.isEmpty()) continue
        add(
          ChatMessageItem(
            id = id,
            text = body,
            isFromUser = senderUid == currentUid,
          ),
        )
      }
    }
  }

  private fun serializeSocialLinks(links: List<SocialLink>): JSONArray =
    JSONArray().apply {
      links.forEach { link ->
        put(
          JSONObject().apply {
            put("platform", link.platform.name)
            put("url", link.url)
          },
        )
      }
    }

  private fun isLocalPhotoUri(uriString: String?): Boolean {
    if (uriString.isNullOrBlank()) return false
    val lower = uriString.trim().lowercase(Locale.US)
    return !lower.startsWith("http://") && !lower.startsWith("https://")
  }

  private fun validateUid(uid: String) {
    val clean = uid.trim()
    require(clean.isNotEmpty() && SAFE_UID_REGEX.matches(clean)) {
      "معرّف المستخدم غير صالح."
    }
  }

  private fun validateRecordId(id: String): String {
    val clean = id.trim()
    require(clean.isNotEmpty() && SAFE_UID_REGEX.matches(clean)) {
      "معرّف البطاقة غير صالح."
    }
    return clean
  }

  private inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
    try {
      Result.success(block())
    } catch (e: CancellationException) {
      throw e
    } catch (e: Throwable) {
      Result.failure(e)
    }

  private fun JSONObject.optCleanString(key: String): String =
    if (isNull(key)) "" else optString(key, "").trim()

  companion object {
    private const val STORAGE_BUCKET = "public-assets"
    private const val SIGNED_URL_EXPIRES_SECONDS = 3600
    private const val SIGNED_URL_CACHE_TTL_MS = 55 * 60 * 1000L
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()
    private val SAFE_UID_REGEX = Regex("^[A-Za-z0-9_.-]{1,128}$")
  }
}
