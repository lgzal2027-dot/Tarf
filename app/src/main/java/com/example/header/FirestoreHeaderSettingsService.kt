package com.example.header

import android.content.Context
import android.util.Log
import com.example.R
import com.example.auth.OperationType
import com.example.auth.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max
import com.example.BuildConfig
import com.example.auth.FirebaseAuthService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
import java.util.concurrent.TimeUnit

interface HeaderSettingsDataService {
  fun observePublishedHeader(): Flow<HeaderConfig?>
  suspend fun fetchDraftHeader(): Result<HeaderConfig?>
  suspend fun saveDraftHeader(config: HeaderConfig): Result<HeaderConfig>
  suspend fun publishHeader(config: HeaderConfig, currentPublishedVersion: Int): Result<HeaderConfig>
  suspend fun discardDraftHeader(): Result<Unit>
}

class FirestoreHeaderSettingsService(
  private val db: FirebaseFirestore?,
  private val authProvider: () -> FirebaseAuth? = { runCatching { Firebase.auth }.getOrNull() },
) : HeaderSettingsDataService {

  constructor(context: Context) : this(
    db =
      runCatching {
        val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(databaseId)
      }.onFailure { error ->
        Log.w(TAG, "Firestore unavailable for header settings; default header will be used", error)
      }.getOrNull(),
  )

  private suspend fun requireVerifiedAdminUid(): String {
    val user =
      authProvider()?.currentUser
        ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب أدمن موثّق أولاً.")
    val tokenResult = user.getIdToken(false).await()
    val claims = tokenResult.claims
    val isAdmin =
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = (claims["email"] as? String) ?: user.email,
        emailVerified = (claims["email_verified"] as? Boolean) ?: user.isEmailVerified,
        hasAdminCustomClaim = claims["admin"] == true,
      )
    if (!isAdmin) {
      throw SecurityException("هذه العملية مخصصة لحساب الأدمن الموثّق فقط.")
    }
    return user.uid
  }

  override fun observePublishedHeader(): Flow<HeaderConfig?> {
    val firestore = db ?: return flowOf(null)
    return flow {
      val currentUser = authProvider()?.currentUser
      if (currentUser == null || currentUser.uid.isBlank()) {
        emit(null)
        return@flow
      }
      emitAll(
        firestore
          .collection(COLLECTION_APP_SETTINGS)
          .document(DOC_PUBLISHED_HEADER)
          .snapshots()
          .map { snapshot -> HeaderConfig.fromDocument(snapshot) }
          .catch { error ->
            val firestoreError =
              generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && authProvider()?.currentUser != null) {
              handleFirestoreError(exceptionToLog, OperationType.GET, PATH_PUBLISHED_HEADER)
            }
            throw error
          },
      )
    }
  }

  override suspend fun fetchDraftHeader(): Result<HeaderConfig?> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      requireVerifiedAdminUid()
      val snapshot =
        firestore
          .collection(COLLECTION_APP_SETTINGS)
          .document(DOC_DRAFT_HEADER)
          .get()
          .await()
      Result.success(HeaderConfig.fromDocument(snapshot))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, PATH_DRAFT_HEADER)
      Result.failure(e)
    }
  }

  override suspend fun saveDraftHeader(config: HeaderConfig): Result<HeaderConfig> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      val adminUid = requireVerifiedAdminUid()
      val safeConfig = config.sanitized()
      val targetVersion = safeConfig.version.coerceAtLeast(1)
      val payload = safeConfig.toFirestoreMap(adminUid = adminUid, targetVersion = targetVersion)
      val docRef = firestore.collection(COLLECTION_APP_SETTINGS).document(DOC_DRAFT_HEADER)
      docRef.set(payload).await()
      val refreshed = runCatching { HeaderConfig.fromDocument(docRef.get().await()) }.getOrNull()
      Result.success(
        refreshed
          ?: safeConfig.copy(version = targetVersion, updatedByUid = adminUid),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, PATH_DRAFT_HEADER)
      Result.failure(e)
    }
  }

  override suspend fun publishHeader(
    config: HeaderConfig,
    currentPublishedVersion: Int,
  ): Result<HeaderConfig> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      val adminUid = requireVerifiedAdminUid()
      val safeConfig = config.sanitized()
      val publishedRef = firestore.collection(COLLECTION_APP_SETTINGS).document(DOC_PUBLISHED_HEADER)
      val draftRef = firestore.collection(COLLECTION_APP_SETTINGS).document(DOC_DRAFT_HEADER)

      val existingRemoteVersion =
        runCatching {
          HeaderConfig.fromDocument(publishedRef.get().await())?.version ?: 0
        }.getOrDefault(0)
      val nextVersion = max(max(currentPublishedVersion, existingRemoteVersion), 0) + 1
      val payload = safeConfig.toFirestoreMap(adminUid = adminUid, targetVersion = nextVersion)

      publishedRef.set(payload).await()
      // Keep draft aligned with the newly published version
      runCatching { draftRef.set(payload).await() }

      val refreshed = runCatching { HeaderConfig.fromDocument(publishedRef.get().await()) }.getOrNull()
      Result.success(
        refreshed
          ?: safeConfig.copy(version = nextVersion, updatedByUid = adminUid),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, PATH_PUBLISHED_HEADER)
      Result.failure(e)
    }
  }

  override suspend fun discardDraftHeader(): Result<Unit> {
    val firestore =
      db ?: return Result.failure(IllegalStateException("قاعدة البيانات غير متوفرة حالياً."))
    return try {
      requireVerifiedAdminUid()
      firestore
        .collection(COLLECTION_APP_SETTINGS)
        .document(DOC_DRAFT_HEADER)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, PATH_DRAFT_HEADER)
      Result.failure(e)
    }
  }

  companion object {
    private const val TAG = "HeaderSettingsData"
    const val COLLECTION_APP_SETTINGS = "app_settings"
    const val DOC_PUBLISHED_HEADER = "header"
    const val DOC_DRAFT_HEADER = "header_draft"
    const val PATH_PUBLISHED_HEADER = "$COLLECTION_APP_SETTINGS/$DOC_PUBLISHED_HEADER"
    const val PATH_DRAFT_HEADER = "$COLLECTION_APP_SETTINGS/$DOC_DRAFT_HEADER"
  }
}

data class PublishedAppDesign(
  val header: HeaderDesignConfig = HeaderDesignConfig.Default,
  val ticker: TickerConfig = TickerConfig.Default,
  val cardPolicy: CardPolicyConfig = CardPolicyConfig.Default,
)

data class AdminDesignWorkspace(
  val publishedHeader: HeaderDesignConfig = HeaderDesignConfig.Default,
  val draftHeader: HeaderDesignConfig? = null,
  val previousHeader: HeaderDesignConfig? = null,
  val publishedTicker: TickerConfig = TickerConfig.Default,
  val draftTicker: TickerConfig? = null,
  val previousTicker: TickerConfig? = null,
  val publishedCardPolicy: CardPolicyConfig = CardPolicyConfig.Default,
)

data class UploadedAssetResult(
  val storagePath: String,
  val publicHttpsUrl: String,
)

interface AdminControlRepository {
  suspend fun fetchPublishedDesign(): Result<PublishedAppDesign>
  suspend fun fetchAdminWorkspace(): Result<AdminDesignWorkspace>
  suspend fun saveHeaderDraft(config: HeaderDesignConfig): Result<HeaderDesignConfig>
  suspend fun publishHeader(
    config: HeaderDesignConfig,
    previousPublished: HeaderDesignConfig,
  ): Result<HeaderDesignConfig>
  suspend fun restorePreviousHeader(): Result<HeaderDesignConfig>
  suspend fun saveTickerDraft(config: TickerConfig): Result<TickerConfig>
  suspend fun publishTicker(
    config: TickerConfig,
    previousPublished: TickerConfig,
  ): Result<TickerConfig>
  suspend fun restorePreviousTicker(): Result<TickerConfig>
  suspend fun publishCardPolicy(policy: CardPolicyConfig): Result<CardPolicyConfig> =
    Result.success(policy.sanitized())
  suspend fun uploadAdminImageBytes(
    folder: String,
    extension: String,
    bytes: ByteArray,
    contentType: String,
  ): Result<UploadedAssetResult>
  suspend fun saveApprovedSmartFrame(
    analysis: FrameAnalysisResult,
    frameConfig: SmartFrameConfig,
  ): Result<SmartFrameConfig>
}

class SupabaseAdminControlRepository(
  private val context: Context,
  private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
  private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AdminControlRepository {

  private val firestoreDb: FirebaseFirestore? by lazy {
    runCatching {
      val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
      FirebaseFirestore.getInstance(databaseId)
    }.onFailure { error ->
      Log.w(TAG, "Firestore unavailable for admin design settings", error)
    }.getOrNull()
  }

  private val client: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(25, TimeUnit.SECONDS)
      .build()

  private val normalizedBaseUrl: String
    get() = supabaseUrl.trim().trim('"', '\'').trim().trimEnd('/')

  private val normalizedAnonKey: String
    get() = supabaseAnonKey.trim().trim('"', '\'').trim()

  private class SupabaseHttpException(
    val httpCode: Int,
    message: String,
  ) : IOException(message)

  private fun requireFirestore(): FirebaseFirestore =
    firestoreDb ?: throw IllegalStateException("قاعدة البيانات السحابية غير متوفرة حالياً.")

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
    val candidate =
      if ("://" in normalizedBaseUrl) normalizedBaseUrl else "https://$normalizedBaseUrl"
    return candidate.toHttpUrlOrNull()
      ?: throw IllegalStateException("رابط الخادم SUPABASE_URL غير صالح.")
  }

  private suspend fun requireVerifiedAdminAuth(forceRefresh: Boolean = false): Pair<String, String> {
    val user =
      runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: throw SecurityException("يرجى تسجيل الدخول بحساب الأدمن الموثّق أولاً.")
    val tokenResult =
      runSuspendCatching { user.getIdToken(forceRefresh).await() }
        .getOrElse { throw SecurityException("تعذر التحقق من جلسة الأدمن.") }
    val token =
      tokenResult?.token?.takeIf { it.isNotBlank() }
        ?: throw SecurityException("رمز المصادقة غير متوفر للتحقق من صلاحية الأدمن.")
    val claims = tokenResult.claims
    val isAdmin =
      FirebaseAuthService.isVerifiedAdminIdentity(
        email = (claims["email"] as? String) ?: user.email,
        emailVerified = (claims["email_verified"] as? Boolean) ?: user.isEmailVerified,
        hasAdminCustomClaim = claims["admin"] == true,
      )
    if (!isAdmin) {
      throw SecurityException("هذه العملية مخصصة لحساب الأدمن الرئيسي فقط.")
    }
    return user.uid to token
  }

  private suspend fun requireVerifiedAdminUid(): String = requireVerifiedAdminAuth(forceRefresh = false).first

  private suspend fun <T> executeAdminRequest(
    block: suspend (adminUid: String, token: String) -> T,
  ): T {
    val (uid, initialToken) = requireVerifiedAdminAuth(forceRefresh = false)
    return try {
      block(uid, initialToken)
    } catch (e: SupabaseHttpException) {
      if (e.httpCode != 401) throw e
      val (refreshedUid, refreshedToken) = requireVerifiedAdminAuth(forceRefresh = true)
      block(refreshedUid, refreshedToken)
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
      throw IOException("تعذر الوصول إلى خادم Supabase (DNS).", e)
    } catch (e: java.net.SocketTimeoutException) {
      throw IOException("انتهت مهلة الاتصال بخادم Supabase.", e)
    } catch (e: Exception) {
      throw IOException("تعذر الاتصال بقاعدة البيانات، يرجى التحقق من الشبكة.", e)
    }
  }

  private fun mapHttpError(code: Int, rawBody: String): String {
    val detail =
      runCatching {
        val obj = JSONObject(rawBody)
        listOf("message", "error_description", "error", "hint")
          .firstNotNullOfOrNull { key ->
            if (!obj.isNull(key)) obj.optString(key).trim().takeIf { it.isNotEmpty() } else null
          }
      }.getOrNull()
    val suffix = detail?.let { " — $it" }.orEmpty()
    return when (code) {
      401 -> "فشل التحقق من صلاحية الأدمن في Supabase (401)$suffix"
      403 -> "رفض الخادم تنفيذ العملية بسبب سياسات الأمان RLS (403)$suffix"
      404 -> "جدول أو مسار الإعدادات غير موجود في Supabase (404)$suffix"
      else -> "فشل طلب الإدارة ($code)$suffix"
    }
  }

  private fun mapFirestoreAdminError(e: Exception): Exception {
    if (e is FirebaseFirestoreException) {
      return when (e.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
          SecurityException("تم رفض الوصول لإعدادات التصميم. تأكد من تسجيل الدخول بحساب الأدمن الموثّق.")
        FirebaseFirestoreException.Code.UNAVAILABLE ->
          IOException("تعذر الاتصال بقاعدة البيانات حالياً. تحقق من الإنترنت وحاول مجدداً.", e)
        else -> IOException("تعذر مزامنة إعدادات التصميم (${e.code.name}).", e)
      }
    }
    return e
  }

  private data class SettingRow(
    val key: String,
    val config: JSONObject,
    val version: Int,
    val updatedByUid: String,
  )

  private suspend fun fetchFirestoreSettingRows(keys: List<String>): Map<String, SettingRow> {
    val db = requireFirestore()
    val result = LinkedHashMap<String, SettingRow>(keys.size)
    for (key in keys) {
      val path = "$COLLECTION_APP_DESIGN_SETTINGS/$key"
      val snapshot =
        try {
          db.collection(COLLECTION_APP_DESIGN_SETTINGS).document(key).get().await()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          handleFirestoreError(e, OperationType.GET, path)
          throw mapFirestoreAdminError(e)
        }
      if (!snapshot.exists()) continue
      val configJson = snapshot.getString("configJson")?.trim().orEmpty()
      if (configJson.isEmpty()) continue
      val parsedConfig = runCatching { JSONObject(configJson) }.getOrNull() ?: continue
      val version = (snapshot.get("version") as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
      val updatedByUid = snapshot.getString("updatedByUid")?.trim().orEmpty()
      result[key] =
        SettingRow(
          key = key,
          config = parsedConfig,
          version = version,
          updatedByUid = updatedByUid,
        )
    }
    return result
  }

  private suspend fun upsertFirestoreSettingRow(
    key: String,
    isPublished: Boolean,
    config: JSONObject,
    version: Int,
    adminUid: String,
  ) {
    val db = requireFirestore()
    val path = "$COLLECTION_APP_DESIGN_SETTINGS/$key"
    val payload =
      hashMapOf<String, Any>(
        "settingKey" to key,
        "isPublished" to isPublished,
        "configJson" to config.toString(),
        "version" to version.coerceIn(1, 1_000_000),
        "updatedByUid" to adminUid,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
    try {
      db.collection(COLLECTION_APP_DESIGN_SETTINGS).document(key).set(payload).await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      throw mapFirestoreAdminError(e)
    }
  }

  override suspend fun fetchPublishedDesign(): Result<PublishedAppDesign> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentUser == null || currentUser.uid.isBlank()) {
          return@runSuspendCatching PublishedAppDesign()
        }
        val rows =
          fetchFirestoreSettingRows(
            listOf(KEY_HEADER_PUBLISHED, KEY_TICKER_PUBLISHED, KEY_CARD_POLICY),
          )
        val header =
          rows[KEY_HEADER_PUBLISHED]?.let {
            HeaderDesignConfig.fromJson(it.config, version = it.version, updatedByUid = it.updatedByUid)
          } ?: HeaderDesignConfig.Default
        val ticker =
          rows[KEY_TICKER_PUBLISHED]?.let {
            TickerConfig.fromJson(it.config, version = it.version, updatedByUid = it.updatedByUid)
          } ?: TickerConfig.Default
        val cardPolicy =
          rows[KEY_CARD_POLICY]?.let {
            CardPolicyConfig.fromJson(it.config, version = it.version, updatedByUid = it.updatedByUid)
          } ?: CardPolicyConfig.Default
        PublishedAppDesign(header = header, ticker = ticker, cardPolicy = cardPolicy)
      }
    }

  override suspend fun fetchAdminWorkspace(): Result<AdminDesignWorkspace> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        requireVerifiedAdminUid()
        val rows =
          fetchFirestoreSettingRows(
            listOf(
              KEY_HEADER_PUBLISHED,
              KEY_HEADER_DRAFT,
              KEY_HEADER_PREVIOUS,
              KEY_TICKER_PUBLISHED,
              KEY_TICKER_DRAFT,
              KEY_TICKER_PREVIOUS,
              KEY_CARD_POLICY,
            ),
          )
        AdminDesignWorkspace(
          publishedHeader =
            rows[KEY_HEADER_PUBLISHED]?.let {
              HeaderDesignConfig.fromJson(it.config, it.version, it.updatedByUid)
            } ?: HeaderDesignConfig.Default,
          draftHeader =
            rows[KEY_HEADER_DRAFT]?.let {
              HeaderDesignConfig.fromJson(it.config, it.version, it.updatedByUid)
            },
          previousHeader =
            rows[KEY_HEADER_PREVIOUS]?.let {
              HeaderDesignConfig.fromJson(it.config, it.version, it.updatedByUid)
            },
          publishedTicker =
            rows[KEY_TICKER_PUBLISHED]?.let {
              TickerConfig.fromJson(it.config, it.version, it.updatedByUid)
            } ?: TickerConfig.Default,
          draftTicker =
            rows[KEY_TICKER_DRAFT]?.let {
              TickerConfig.fromJson(it.config, it.version, it.updatedByUid)
            },
          previousTicker =
            rows[KEY_TICKER_PREVIOUS]?.let {
              TickerConfig.fromJson(it.config, it.version, it.updatedByUid)
            },
          publishedCardPolicy =
            rows[KEY_CARD_POLICY]?.let {
              CardPolicyConfig.fromJson(it.config, it.version, it.updatedByUid)
            } ?: CardPolicyConfig.Default,
        )
      }
    }

  override suspend fun publishCardPolicy(policy: CardPolicyConfig): Result<CardPolicyConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val safe = policy.sanitized()
        val adminUid = requireVerifiedAdminUid()
        val currentRows = runCatching { fetchFirestoreSettingRows(listOf(KEY_CARD_POLICY)) }.getOrDefault(emptyMap())
        val currentVer = currentRows[KEY_CARD_POLICY]?.version ?: 0
        val nextVer = max(currentVer, safe.version) + 1
        val published = safe.copy(version = nextVer, updatedByUid = adminUid)
        upsertFirestoreSettingRow(
          key = KEY_CARD_POLICY,
          isPublished = true,
          config = published.toJson(),
          version = nextVer,
          adminUid = adminUid,
        )
        published
      }
    }

  override suspend fun saveHeaderDraft(config: HeaderDesignConfig): Result<HeaderDesignConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val safe = config.sanitized()
        val adminUid = requireVerifiedAdminUid()
        upsertFirestoreSettingRow(
          key = KEY_HEADER_DRAFT,
          isPublished = false,
          config = safe.toJson(),
          version = safe.version,
          adminUid = adminUid,
        )
        safe.copy(updatedByUid = adminUid)
      }
    }

  override suspend fun publishHeader(
    config: HeaderDesignConfig,
    previousPublished: HeaderDesignConfig,
  ): Result<HeaderDesignConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val safe = config.sanitized()
        val adminUid = requireVerifiedAdminUid()
        val currentRows = runCatching { fetchFirestoreSettingRows(listOf(KEY_HEADER_PUBLISHED)) }.getOrDefault(emptyMap())
        val remotePrev =
          currentRows[KEY_HEADER_PUBLISHED]?.let {
            HeaderDesignConfig.fromJson(it.config, it.version, it.updatedByUid)
          } ?: previousPublished.sanitized()

        // Backup previous published design before overwriting
        upsertFirestoreSettingRow(
          key = KEY_HEADER_PREVIOUS,
          isPublished = false,
          config = remotePrev.toJson(),
          version = remotePrev.version,
          adminUid = adminUid,
        )

        val nextVersion = max(remotePrev.version, safe.version) + 1
        val published = safe.copy(version = nextVersion, updatedByUid = adminUid)
        upsertFirestoreSettingRow(
          key = KEY_HEADER_PUBLISHED,
          isPublished = true,
          config = published.toJson(),
          version = nextVersion,
          adminUid = adminUid,
        )
        runCatching {
          upsertFirestoreSettingRow(
            key = KEY_HEADER_DRAFT,
            isPublished = false,
            config = published.toJson(),
            version = nextVersion,
            adminUid = adminUid,
          )
        }
        published
      }
    }

  override suspend fun restorePreviousHeader(): Result<HeaderDesignConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val adminUid = requireVerifiedAdminUid()
        val rows = fetchFirestoreSettingRows(listOf(KEY_HEADER_PREVIOUS, KEY_HEADER_PUBLISHED))
        val prevRow =
          rows[KEY_HEADER_PREVIOUS]
            ?: throw IllegalStateException("لا توجد نسخة سابقة محفوظة للترويسة حتى الآن.")
        val currentVersion = rows[KEY_HEADER_PUBLISHED]?.version ?: 1
        val restoredVersion = currentVersion + 1
        val restored =
          HeaderDesignConfig.fromJson(prevRow.config, restoredVersion, adminUid)
        upsertFirestoreSettingRow(
          key = KEY_HEADER_PUBLISHED,
          isPublished = true,
          config = restored.toJson(),
          version = restoredVersion,
          adminUid = adminUid,
        )
        runCatching {
          upsertFirestoreSettingRow(
            key = KEY_HEADER_DRAFT,
            isPublished = false,
            config = restored.toJson(),
            version = restoredVersion,
            adminUid = adminUid,
          )
        }
        restored
      }
    }

  override suspend fun saveTickerDraft(config: TickerConfig): Result<TickerConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val safe = config.sanitized()
        val adminUid = requireVerifiedAdminUid()
        upsertFirestoreSettingRow(
          key = KEY_TICKER_DRAFT,
          isPublished = false,
          config = safe.toJson(),
          version = safe.version,
          adminUid = adminUid,
        )
        safe.copy(updatedByUid = adminUid)
      }
    }

  override suspend fun publishTicker(
    config: TickerConfig,
    previousPublished: TickerConfig,
  ): Result<TickerConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val safe = config.sanitized()
        val adminUid = requireVerifiedAdminUid()
        val currentRows = runCatching { fetchFirestoreSettingRows(listOf(KEY_TICKER_PUBLISHED)) }.getOrDefault(emptyMap())
        val remotePrev =
          currentRows[KEY_TICKER_PUBLISHED]?.let {
            TickerConfig.fromJson(it.config, it.version, it.updatedByUid)
          } ?: previousPublished.sanitized()

        upsertFirestoreSettingRow(
          key = KEY_TICKER_PREVIOUS,
          isPublished = false,
          config = remotePrev.toJson(),
          version = remotePrev.version,
          adminUid = adminUid,
        )

        val nextVersion = max(remotePrev.version, safe.version) + 1
        val published = safe.copy(version = nextVersion, updatedByUid = adminUid)
        upsertFirestoreSettingRow(
          key = KEY_TICKER_PUBLISHED,
          isPublished = true,
          config = published.toJson(),
          version = nextVersion,
          adminUid = adminUid,
        )
        runCatching {
          upsertFirestoreSettingRow(
            key = KEY_TICKER_DRAFT,
            isPublished = false,
            config = published.toJson(),
            version = nextVersion,
            adminUid = adminUid,
          )
        }
        published
      }
    }

  override suspend fun restorePreviousTicker(): Result<TickerConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val adminUid = requireVerifiedAdminUid()
        val rows = fetchFirestoreSettingRows(listOf(KEY_TICKER_PREVIOUS, KEY_TICKER_PUBLISHED))
        val prevRow =
          rows[KEY_TICKER_PREVIOUS]
            ?: throw IllegalStateException("لا توجد نسخة سابقة محفوظة للشريط النصي حتى الآن.")
        val currentVersion = rows[KEY_TICKER_PUBLISHED]?.version ?: 1
        val restoredVersion = currentVersion + 1
        val restored = TickerConfig.fromJson(prevRow.config, restoredVersion, adminUid)
        upsertFirestoreSettingRow(
          key = KEY_TICKER_PUBLISHED,
          isPublished = true,
          config = restored.toJson(),
          version = restoredVersion,
          adminUid = adminUid,
        )
        runCatching {
          upsertFirestoreSettingRow(
            key = KEY_TICKER_DRAFT,
            isPublished = false,
            config = restored.toJson(),
            version = restoredVersion,
            adminUid = adminUid,
          )
        }
        restored
      }
    }

  override suspend fun uploadAdminImageBytes(
    folder: String,
    extension: String,
    bytes: ByteArray,
    contentType: String,
  ): Result<UploadedAssetResult> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        require(bytes.isNotEmpty()) { "بيانات الصورة فارغة." }
        val cleanFolder = folder.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.ifEmpty { "assets" }
        val cleanExt = extension.trim().trimStart('.').filter { it.isLetterOrDigit() }.ifEmpty { "png" }
        val fileName = "${cleanFolder}_${UUID.randomUUID()}.$cleanExt"
        val objectPath = "admin/$cleanFolder/$fileName"

        executeAdminRequest { _, token ->
          val baseUrl = requireBaseHttpUrl()
          val uploadUrl =
            baseUrl
              .newBuilder()
              .addPathSegments("storage/v1/object")
              .addPathSegment(STORAGE_BUCKET)
              .addPathSegment("admin")
              .addPathSegment(cleanFolder)
              .addPathSegment(fileName)
              .build()

          val request =
            Request.Builder()
              .url(uploadUrl)
              .post(bytes.toRequestBody(contentType.toMediaType()))
              .applySupabaseHeaders(token)
              .header("x-upsert", "true")
              .build()
          executeRequest(request)

          val base = if ("://" in normalizedBaseUrl) normalizedBaseUrl else "https://$normalizedBaseUrl"
          val publicUrl = "$base/storage/v1/object/public/$STORAGE_BUCKET/$objectPath"
          UploadedAssetResult(storagePath = objectPath, publicHttpsUrl = publicUrl)
        }
      }
    }

  override suspend fun saveApprovedSmartFrame(
    analysis: FrameAnalysisResult,
    frameConfig: SmartFrameConfig,
  ): Result<SmartFrameConfig> =
    withContext(ioDispatcher) {
      runSuspendCatching {
        val processedBytes =
          analysis.processedPngBytes
            ?: throw IllegalStateException("لم تكتمل معالجة البرواز بعد؛ لا يمكن اعتماده قبل المعالجة.")
        require(analysis.canApprove) {
          "البرواز غير جاهز للاعتماد. يرجى إضافة وصف البرواز وإعادة المعالجة."
        }

        val originalUpload =
          uploadAdminImageBytes(
            folder = "frames",
            extension = "png",
            bytes = analysis.originalPngBytes,
            contentType = "image/png",
          ).getOrThrow()
        val processedUpload =
          uploadAdminImageBytes(
            folder = "frames",
            extension = "png",
            bytes = processedBytes,
            contentType = "image/png",
          ).getOrThrow()

        val safeConfig =
          frameConfig.copy(
            enabled = true,
            originalFramePath = originalUpload.storagePath,
            originalFrameUrl = originalUpload.publicHttpsUrl,
            processedFramePath = processedUpload.storagePath,
            processedFrameUrl = processedUpload.publicHttpsUrl,
            detectedPart = analysis.detectedPart,
            nineSliceInsets = analysis.nineSliceInsets,
          ).sanitized()

        // Optional metadata mirror to Supabase header_frame_assets (non-blocking if table permissions are absent)
        val assetId =
          runCatching {
            executeAdminRequest { adminUid, token ->
              val baseUrl = requireBaseHttpUrl()
              val url = baseUrl.newBuilder().addPathSegments("rest/v1/header_frame_assets").build()
              val payload =
                JSONObject().apply {
                  put("original_path", originalUpload.storagePath)
                  put("original_url", originalUpload.publicHttpsUrl)
                  put("processed_path", processedUpload.storagePath)
                  put("processed_url", processedUpload.publicHttpsUrl)
                  put("detected_part", analysis.detectedPart.key)
                  put("description_hint", safeConfig.descriptionHint)
                  put("nine_slice_insets", safeConfig.nineSliceInsets.toJson())
                  put("tint_color_hex", if (safeConfig.tintEnabled) safeConfig.tintColorHex else JSONObject.NULL)
                  put("opacity", safeConfig.opacity.toDouble())
                  put("thickness_scale", safeConfig.thicknessScale.toDouble())
                  put("is_active", true)
                  put("created_by_uid", adminUid)
                }
              val request =
                Request.Builder()
                  .url(url)
                  .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                  .applySupabaseHeaders(token, prefer = "return=representation")
                  .build()
              val body = executeRequest(request)
              runCatching { JSONArray(body).optJSONObject(0)?.optString("id")?.takeIf { it.isNotBlank() } }
                .getOrNull()
            }
          }.getOrNull() ?: "frame_${UUID.randomUUID()}"

        safeConfig.copy(assetId = assetId)
      }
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
    private const val TAG = "AdminControlRepo"
    const val COLLECTION_APP_DESIGN_SETTINGS = "app_design_settings"
    private const val STORAGE_BUCKET = "public-assets"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    const val KEY_HEADER_PUBLISHED = "header"
    const val KEY_HEADER_DRAFT = "header_draft"
    const val KEY_HEADER_PREVIOUS = "header_previous"
    const val KEY_TICKER_PUBLISHED = "ticker"
    const val KEY_TICKER_DRAFT = "ticker_draft"
    const val KEY_TICKER_PREVIOUS = "ticker_previous"
    const val KEY_CARD_POLICY = "card_policy"
  }
}
