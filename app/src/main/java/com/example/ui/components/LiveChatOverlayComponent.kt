package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.PhotoUploadCompressor
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class LiveChatTextColor(
    val key: String,
    val labelAr: String,
    val swatchColor: Color,
    val messageColor: Color?,
    val isDarkSwatch: Boolean = false
) {
    DEFAULT("default", "تلقائي", Color(0xFFE2E8F0), null, false),
    WHITE("white", "أبيض", Color(0xFFFFFFFF), Color(0xFFFFFFFF), false),
    BLACK("black", "أسود", Color(0xFF0F172A), Color(0xFF0F172A), true),
    SKY("sky", "سماوي", Color(0xFF38BDF8), Color(0xFF7DD3FC), false),
    BLUE("blue", "أزرق", Color(0xFF2563EB), Color(0xFF60A5FA), true),
    GOLD("gold", "ذهبي", Color(0xFFFACC15), Color(0xFFFDE047), false),
    YELLOW("yellow", "أصفر", Color(0xFFFEF08A), Color(0xFFFEF08A), false),
    PINK("pink", "وردي", Color(0xFFF472B6), Color(0xFFF9A8D4), false),
    EMERALD("emerald", "زمردي", Color(0xFF34D399), Color(0xFF6EE7B7), false),
    GREEN("green", "أخضر", Color(0xFF22C55E), Color(0xFF86EFAC), false),
    PURPLE("purple", "بنفسجي", Color(0xFFC084FC), Color(0xFFE9D5FF), false),
    ORANGE("orange", "برتقالي", Color(0xFFFB923C), Color(0xFFFDBA74), false),
    CORAL("coral", "أحمر", Color(0xFFEF4444), Color(0xFFFCA5A5), true),
    CYAN("cyan", "فيروزي", Color(0xFF06B6D4), Color(0xFF67E8F9), false),
    BROWN("brown", "بني", Color(0xFFA16207), Color(0xFFD97706), true),
    GRAY("gray", "رمادي", Color(0xFF94A3B8), Color(0xFFCBD5E1), false);

    companion object {
        fun fromKey(raw: String?): LiveChatTextColor {
            val normalized = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: DEFAULT
        }
    }
}

enum class LiveChatBubbleColor(
    val key: String,
    val labelAr: String,
    val swatchColor: Color,
    val bubbleColor: Color?,
    val isLight: Boolean = false
) {
    DEFAULT("default", "افتراضي", Color(0xFF4F46E5), null, false),
    INDIGO("indigo", "نيلي", Color(0xFF4338CA), Color(0xFF4338CA), false),
    BLUE("blue", "أزرق", Color(0xFF1D4ED8), Color(0xFF1D4ED8), false),
    SKY("sky", "سماوي", Color(0xFF0284C7), Color(0xFF0284C7), false),
    TEAL("teal", "فيروزي", Color(0xFF0F766E), Color(0xFF0F766E), false),
    EMERALD("emerald", "زمردي", Color(0xFF047857), Color(0xFF047857), false),
    GREEN("green", "أخضر", Color(0xFF15803D), Color(0xFF15803D), false),
    PURPLE("purple", "بنفسجي", Color(0xFF7E22CE), Color(0xFF7E22CE), false),
    VIOLET("violet", "أرجواني", Color(0xFF6D28D9), Color(0xFF6D28D9), false),
    PINK("pink", "وردي", Color(0xFFBE185D), Color(0xFFBE185D), false),
    CRIMSON("crimson", "عنابي", Color(0xFF9F1239), Color(0xFF9F1239), false),
    RED("red", "أحمر", Color(0xFFB91C1C), Color(0xFFB91C1C), false),
    ORANGE("orange", "برتقالي", Color(0xFFC2410C), Color(0xFFC2410C), false),
    AMBER("amber", "ذهبي", Color(0xFFB45309), Color(0xFFB45309), false),
    SLATE("slate", "رمادي", Color(0xFF334155), Color(0xFF334155), false),
    BLACK("black", "أسود", Color(0xFF0F172A), Color(0xFF0F172A), false),
    WHITE("white", "أبيض", Color(0xFFF8FAFC), Color(0xFFF8FAFC), true),
    CREAM("cream", "كريمي", Color(0xFFFEF3C7), Color(0xFFFEF3C7), true);

    companion object {
        fun fromKey(raw: String?): LiveChatBubbleColor {
            val normalized = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: DEFAULT
        }
    }
}

data class LiveChatMessage(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "مستخدم",
    val senderFlag: String = "",
    val text: String = "",
    val textColorKey: String = LiveChatTextColor.DEFAULT.key,
    val bubbleColorKey: String = LiveChatBubbleColor.DEFAULT.key,
    val timestamp: Long = System.currentTimeMillis()
) {
    val textColorOption: LiveChatTextColor
        get() = LiveChatTextColor.fromKey(textColorKey)

    val bubbleColorOption: LiveChatBubbleColor
        get() = LiveChatBubbleColor.fromKey(bubbleColorKey)

    fun formattedTime(): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar"))
        return sdf.format(Date(timestamp))
    }
}

data class LiveChatBackgroundTheme(
    val bgType: String = "default",
    val bgColorKey: String = LiveChatBubbleColor.DEFAULT.key,
    val bgImageUrl: String? = null
) {
    val backgroundColorOption: LiveChatBubbleColor
        get() = LiveChatBubbleColor.fromKey(bgColorKey)

    val hasCustomImage: Boolean
        get() = bgType == "image" && !bgImageUrl.isNullOrBlank()

    val hasCustomColor: Boolean
        get() = bgType == "color" && backgroundColorOption.bubbleColor != null
}

class LiveChatViewModel(
    private val appContext: Context? = null,
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    autoStartSync: Boolean = true
) : ViewModel() {

    private val prefs =
        appContext?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val httpClient: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

    private val uploadClient: OkHttpClient =
        httpClient.newBuilder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

    private val realtimeClient: OkHttpClient =
        httpClient.newBuilder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .pingInterval(25, TimeUnit.SECONDS)
            .build()

    private val normalizedBaseUrl: String
        get() = supabaseUrl.trim().trim('"', '\'').trim().trimEnd('/')

    private val normalizedAnonKey: String
        get() = supabaseAnonKey.trim().trim('"', '\'').trim()

    private val _messages = MutableStateFlow<List<LiveChatMessage>>(emptyList())
    val messages: StateFlow<List<LiveChatMessage>> = _messages.asStateFlow()

    private val _isExpanded = MutableStateFlow(false)
    val isExpanded: StateFlow<Boolean> = _isExpanded.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _draftText = MutableStateFlow("")
    val draftText: StateFlow<String> = _draftText.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _customDisplayName =
        MutableStateFlow(prefs?.getString(KEY_DISPLAY_NAME, "").orEmpty())
    val customDisplayName: StateFlow<String> = _customDisplayName.asStateFlow()

    private val _selectedTextColorKey =
        MutableStateFlow(
            LiveChatTextColor.fromKey(prefs?.getString(KEY_TEXT_COLOR, LiveChatTextColor.DEFAULT.key)).key
        )
    val selectedTextColorKey: StateFlow<String> = _selectedTextColorKey.asStateFlow()

    private val _selectedBubbleColorKey =
        MutableStateFlow(
            LiveChatBubbleColor.fromKey(prefs?.getString(KEY_BUBBLE_COLOR, LiveChatBubbleColor.DEFAULT.key)).key
        )
    val selectedBubbleColorKey: StateFlow<String> = _selectedBubbleColorKey.asStateFlow()

    private val _isSettingsDialogOpen = MutableStateFlow(false)
    val isSettingsDialogOpen: StateFlow<Boolean> = _isSettingsDialogOpen.asStateFlow()

    private val _backgroundTheme = MutableStateFlow(LiveChatBackgroundTheme())
    val backgroundTheme: StateFlow<LiveChatBackgroundTheme> = _backgroundTheme.asStateFlow()

    private val _isSavingBackground = MutableStateFlow(false)
    val isSavingBackground: StateFlow<Boolean> = _isSavingBackground.asStateFlow()

    private val _backgroundSaveError = MutableStateFlow<String?>(null)
    val backgroundSaveError: StateFlow<String?> = _backgroundSaveError.asStateFlow()

    private var initialLoadDone = false
    private var activeWebSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var pollJob: Job? = null
    private val refCounter = AtomicInteger(1)
    @Volatile
    private var isCleared = false

    init {
        if (autoStartSync && hasValidConfig()) {
            refreshMessages()
            connectRealtime()
            startPollingLoop()
        }
    }

    private fun hasValidConfig(): Boolean =
        normalizedBaseUrl.isNotBlank() &&
            normalizedAnonKey.isNotBlank() &&
            normalizedBaseUrl != "YOUR_SUPABASE_URL" &&
            normalizedAnonKey != "YOUR_SUPABASE_ANON_KEY"

    private fun requireBaseHttpUrl(): HttpUrl? {
        if (!hasValidConfig()) return null
        val candidate = if ("://" in normalizedBaseUrl) normalizedBaseUrl else "https://$normalizedBaseUrl"
        return candidate.toHttpUrlOrNull()
    }

    private fun anonBearerToken(): String? =
        normalizedAnonKey.takeIf { it.count { ch -> ch == '.' } == 2 }

    private fun Request.Builder.applySupabaseHeaders(prefer: String? = null): Request.Builder {
        header("apikey", normalizedAnonKey)
        anonBearerToken()?.let { token ->
            header("Authorization", "Bearer $token")
        }
        header("Accept", "application/json")
        if (!prefer.isNullOrBlank()) {
            header("Prefer", prefer)
        }
        return this
    }

    fun refreshMessages() {
        val baseUrl = requireBaseHttpUrl() ?: return
        viewModelScope.launch {
            fetchMessagesNow(baseUrl)
            fetchBackgroundThemeNow(baseUrl)
        }
    }

    internal suspend fun fetchBackgroundThemeNow(baseUrl: HttpUrl? = requireBaseHttpUrl()): Boolean {
        val urlBase = baseUrl ?: return false
        val url =
            urlBase.newBuilder()
                .addPathSegments("rest/v1/live_chat_theme")
                .addQueryParameter("select", "id,bg_type,bg_color_key,bg_image_url")
                .addQueryParameter("id", "eq.global")
                .addQueryParameter("limit", "1")
                .build()

        val result =
            withContext(ioDispatcher) {
                runCatching {
                    val request = Request.Builder().url(url).get().applySupabaseHeaders().build()
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            return@use null
                        }
                        parseThemeArray(body)
                    }
                }
            }

        val parsed = result.getOrNull() ?: return false
        _backgroundTheme.value = parsed
        return true
    }

    internal suspend fun fetchMessagesNow(baseUrl: HttpUrl? = requireBaseHttpUrl()): Boolean {
        val urlBase = baseUrl ?: return false
        val url =
            urlBase.newBuilder()
                .addPathSegments("rest/v1/live_chat_messages")
                .addQueryParameter("select", "id,sender_id,sender_name,sender_flag,text,text_color,bubble_color,created_at")
                .addQueryParameter("order", "created_at.desc")
                .addQueryParameter("limit", "60")
                .build()

        val result =
            withContext(ioDispatcher) {
                runCatching {
                    val request = Request.Builder().url(url).get().applySupabaseHeaders().build()
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw IOException(mapHttpError(response.code, body, isWrite = false))
                        }
                        parseMessagesArray(body)
                    }
                }
            }

        return result.fold(
            onSuccess = { fetched ->
                _errorMessage.value = null
                onMessagesUpdated(fetched)
                true
            },
            onFailure = { err ->
                if (!initialLoadDone || _isExpanded.value) {
                    _errorMessage.value = err.message ?: "تعذر تحميل رسائل الدردشة المباشرة."
                }
                false
            }
        )
    }

    private fun startPollingLoop() {
        pollJob?.cancel()
        pollJob =
            viewModelScope.launch {
                while (isActive && !isCleared) {
                    val intervalMs = if (_isExpanded.value) 5_000L else 12_000L
                    delay(intervalMs)
                    fetchMessagesNow()
                    fetchBackgroundThemeNow()
                }
            }
    }

    private fun connectRealtime() {
        if (isCleared) return
        val baseUrl = requireBaseHttpUrl() ?: return
        val wsScheme = if (baseUrl.isHttps) "wss" else "ws"
        val portPart =
            if ((baseUrl.isHttps && baseUrl.port == 443) || (!baseUrl.isHttps && baseUrl.port == 80)) {
                ""
            } else {
                ":${baseUrl.port}"
            }
        val wsUrl =
            "$wsScheme://${baseUrl.host}$portPart/realtime/v1/websocket?apikey=${normalizedAnonKey}&vsn=1.0.0"

        activeWebSocket?.close(1000, "reconnect")
        activeWebSocket = null
        heartbeatJob?.cancel()

        val request = Request.Builder().url(wsUrl).build()
        activeWebSocket =
            realtimeClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        val joinRef = refCounter.getAndIncrement().toString()
                        val accessTokenField =
                            anonBearerToken()?.let { ""","access_token":${jsonString(it)}""" }.orEmpty()
                        val joinPayload =
                            """{"topic":"realtime:public:live_chat_messages","event":"phx_join","payload":{"config":{"broadcast":{"self":false},"presence":{"key":""},"postgres_changes":[{"event":"INSERT","schema":"public","table":"live_chat_messages"},{"event":"*","schema":"public","table":"live_chat_theme"}]}""" +
                                accessTokenField +
                                """},"ref":"$joinRef"}"""
                        webSocket.send(joinPayload)

                        heartbeatJob?.cancel()
                        heartbeatJob =
                            viewModelScope.launch {
                                while (isActive && !isCleared) {
                                    delay(25_000L)
                                    val hbRef = refCounter.getAndIncrement().toString()
                                    webSocket.send(
                                        """{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"$hbRef"}"""
                                    )
                                }
                            }
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        val incomingTheme = parseRealtimeThemeUpdate(text)
                        if (incomingTheme != null) {
                            _backgroundTheme.value = incomingTheme
                            return
                        }
                        val incoming = parseRealtimeInsertMessage(text) ?: return
                        viewModelScope.launch {
                            mergeIncomingMessage(incoming)
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        scheduleRealtimeReconnect()
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        if (!isCleared) {
                            scheduleRealtimeReconnect()
                        }
                    }
                }
            )
    }

    private fun scheduleRealtimeReconnect() {
        if (isCleared) return
        heartbeatJob?.cancel()
        if (reconnectJob?.isActive == true) return
        reconnectJob =
            viewModelScope.launch {
                delay(4_000L)
                if (!isCleared) {
                    connectRealtime()
                }
            }
    }

    internal fun mergeIncomingMessage(incoming: LiveChatMessage) {
        val current = _messages.value
        if (current.any { it.id == incoming.id }) return
        val updated = (current + incoming).sortedBy { it.timestamp }.takeLast(60)
        onMessagesUpdated(updated)
    }

    internal fun onMessagesUpdated(list: List<LiveChatMessage>) {
        val previousIds = _messages.value.mapTo(HashSet()) { it.id }
        val newIncomingCount =
            if (initialLoadDone) {
                list.count { it.id !in previousIds }
            } else {
                0
            }
        _messages.value = list

        if (initialLoadDone && !_isExpanded.value && newIncomingCount > 0) {
            _unreadCount.value += newIncomingCount
        }
        initialLoadDone = true
    }

    fun openFullScreen(prefillMention: String? = null) {
        _isExpanded.value = true
        _unreadCount.value = 0
        if (!prefillMention.isNullOrBlank()) {
            _draftText.value = "@$prefillMention أهلاً بك 👋 "
        }
        refreshMessages()
    }

    fun minimizeChat() {
        _isExpanded.value = false
    }

    fun updateDraft(newText: String) {
        _draftText.value = newText
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun openSettingsDialog() {
        _isSettingsDialogOpen.value = true
    }

    fun closeSettingsDialog() {
        _isSettingsDialogOpen.value = false
    }

    fun saveChatPreferences(
        displayName: String,
        colorKey: String,
        bubbleColorKey: String = _selectedBubbleColorKey.value
    ) {
        val cleanName = displayName.trim().take(60)
        val cleanColor = LiveChatTextColor.fromKey(colorKey).key
        val cleanBubble = LiveChatBubbleColor.fromKey(bubbleColorKey).key
        _customDisplayName.value = cleanName
        _selectedTextColorKey.value = cleanColor
        _selectedBubbleColorKey.value = cleanBubble
        prefs?.edit()
            ?.putString(KEY_DISPLAY_NAME, cleanName)
            ?.putString(KEY_TEXT_COLOR, cleanColor)
            ?.putString(KEY_BUBBLE_COLOR, cleanBubble)
            ?.apply()
        _isSettingsDialogOpen.value = false
    }

    fun clearBackgroundError() {
        _backgroundSaveError.value = null
    }

    fun saveAdminBackgroundColor(colorKey: String) {
        val safeColor = LiveChatBubbleColor.fromKey(colorKey)
        val bgType = if (safeColor == LiveChatBubbleColor.DEFAULT) "default" else "color"
        viewModelScope.launch {
            persistAdminBackgroundTheme(
                bgType = bgType,
                bgColorKey = safeColor.key,
                bgImageUrl = null
            )
        }
    }

    fun resetAdminBackground() {
        viewModelScope.launch {
            persistAdminBackgroundTheme(
                bgType = "default",
                bgColorKey = LiveChatBubbleColor.DEFAULT.key,
                bgImageUrl = null
            )
        }
    }

    fun saveAdminBackgroundImage(localPhotoUri: String) {
        val ctx = appContext
        if (ctx == null) {
            _backgroundSaveError.value = "تعذر الوصول لسياق التطبيق لرفع الصورة."
            return
        }
        viewModelScope.launch {
            _isSavingBackground.value = true
            _backgroundSaveError.value = null
            try {
                val baseUrl = requireBaseHttpUrl()
                    ?: throw IOException("إعدادات Supabase غير مكتملة.")
                val (adminUid, firebaseToken) = resolveAdminFirebaseAuth()
                val compressedBytes =
                    withContext(ioDispatcher) {
                        PhotoUploadCompressor.compressAndValidate(ctx, localPhotoUri).getOrThrow()
                    }
                val fileName = "chat_bg_${UUID.randomUUID()}.jpg"
                val uploadUrl =
                    baseUrl.newBuilder()
                        .addPathSegments("storage/v1/object")
                        .addPathSegment(STORAGE_BUCKET)
                        .addPathSegment(adminUid)
                        .addPathSegment(fileName)
                        .build()

                withContext(ioDispatcher) {
                    val uploadReq =
                        Request.Builder()
                            .url(uploadUrl)
                            .post(compressedBytes.toRequestBody(JPEG_MEDIA_TYPE))
                            .header("apikey", normalizedAnonKey)
                            .header("Authorization", "Bearer $firebaseToken")
                            .header("x-upsert", "false")
                            .header("cache-control", "3600")
                            .build()
                    uploadClient.newCall(uploadReq).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            throw IOException("تعذر رفع صورة الخلفية (${resp.code}): ${body.take(160)}")
                        }
                    }
                }

                // Sign a 1-year URL so it renders cleanly whether bucket is public or private
                val resolvedImageUrl =
                    withContext(ioDispatcher) {
                        val signUrl =
                            baseUrl.newBuilder()
                                .addPathSegments("storage/v1/object/sign")
                                .addPathSegment(STORAGE_BUCKET)
                                .addPathSegment(adminUid)
                                .addPathSegment(fileName)
                                .build()
                        val signReq =
                            Request.Builder()
                                .url(signUrl)
                                .post("""{"expiresIn":31536000}""".toRequestBody(JSON_MEDIA_TYPE))
                                .header("apikey", normalizedAnonKey)
                                .header("Authorization", "Bearer $firebaseToken")
                                .header("Accept", "application/json")
                                .build()
                        val signedPath =
                            runCatching {
                                httpClient.newCall(signReq).execute().use { resp ->
                                    if (!resp.isSuccessful) return@use null
                                    val body = resp.body?.string().orEmpty()
                                    JSONObject(body).optString("signedURL", "").trim().takeIf { it.isNotEmpty() }
                                }
                            }.getOrNull()

                        if (signedPath != null) {
                            when {
                                signedPath.startsWith("http://") || signedPath.startsWith("https://") -> signedPath
                                signedPath.startsWith("/storage/v1/") -> "$normalizedBaseUrl$signedPath"
                                signedPath.startsWith("/") -> "$normalizedBaseUrl/storage/v1$signedPath"
                                else -> "$normalizedBaseUrl/storage/v1/$signedPath"
                            }
                        } else {
                            baseUrl.newBuilder()
                                .addPathSegments("storage/v1/object/public")
                                .addPathSegment(STORAGE_BUCKET)
                                .addPathSegment(adminUid)
                                .addPathSegment(fileName)
                                .build()
                                .toString()
                        }
                    }

                persistAdminBackgroundTheme(
                    bgType = "image",
                    bgColorKey = LiveChatBubbleColor.DEFAULT.key,
                    bgImageUrl = resolvedImageUrl,
                    preResolvedAuth = adminUid to firebaseToken
                )
            } catch (e: Throwable) {
                _backgroundSaveError.value = e.message ?: "تعذر حفظ صورة الخلفية، حاول مجدداً."
            } finally {
                _isSavingBackground.value = false
            }
        }
    }

    private suspend fun resolveAdminFirebaseAuth(): Pair<String, String> {
        val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            ?: throw IllegalStateException("يرجى تسجيل الدخول بحساب الإدارة أولاً.")
        val token = user.getIdToken(false).await()?.token?.trim().orEmpty()
        if (token.isEmpty()) {
            throw IOException("تعذر التحقق من جلسة الإدارة في Firebase.")
        }
        return user.uid to token
    }

    internal suspend fun persistAdminBackgroundTheme(
        bgType: String,
        bgColorKey: String,
        bgImageUrl: String?,
        preResolvedAuth: Pair<String, String>? = null
    ): Boolean {
        _isSavingBackground.value = true
        _backgroundSaveError.value = null
        return try {
            val baseUrl = requireBaseHttpUrl()
                ?: throw IOException("إعدادات Supabase غير مكتملة.")
            val (adminUid, firebaseToken) = preResolvedAuth ?: resolveAdminFirebaseAuth()
            val url =
                baseUrl.newBuilder()
                    .addPathSegments("rest/v1/live_chat_theme")
                    .addQueryParameter("on_conflict", "id")
                    .build()
            val imageField =
                if (bgImageUrl.isNullOrBlank()) "null" else jsonString(bgImageUrl)
            val payload =
                "{" +
                    """"id":"global",""" +
                    """"bg_type":${jsonString(bgType)},""" +
                    """"bg_color_key":${jsonString(bgColorKey)},""" +
                    """"bg_image_url":$imageField,""" +
                    """"updated_by_uid":${jsonString(adminUid)}""" +
                    "}"

            val savedTheme =
                withContext(ioDispatcher) {
                    val req =
                        Request.Builder()
                            .url(url)
                            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                            .header("apikey", normalizedAnonKey)
                            .header("Authorization", "Bearer $firebaseToken")
                            .header("Accept", "application/json")
                            .header("Prefer", "resolution=merge-duplicates,return=representation")
                            .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful) {
                            throw IOException("تعذر حفظ خلفية الدردشة (${resp.code}): ${body.take(140)}")
                        }
                        parseThemeArray(body) ?: LiveChatBackgroundTheme(bgType, bgColorKey, bgImageUrl)
                    }
                }
            _backgroundTheme.value = savedTheme
            _backgroundSaveError.value = null
            true
        } catch (e: Throwable) {
            _backgroundSaveError.value = e.message ?: "تعذر حفظ خلفية الدردشة."
            false
        } finally {
            _isSavingBackground.value = false
        }
    }

    fun sendMessage(
        text: String,
        currentUserId: String,
        currentUserName: String,
        currentUserFlag: String = ""
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        val baseUrl = requireBaseHttpUrl()
        if (baseUrl == null) {
            _errorMessage.value = "إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY)."
            return
        }

        val cleanSenderId = currentUserId.trim().ifBlank { "guest_user" }.take(128)
        val effectiveName = _customDisplayName.value.trim().ifBlank { currentUserName.trim() }
        val cleanSenderName = effectiveName.ifBlank { "عضو" }.take(60)
        val cleanFlag = currentUserFlag.trim().take(16)
        val colorKey = LiveChatTextColor.fromKey(_selectedTextColorKey.value).key
        val bubbleKey = LiveChatBubbleColor.fromKey(_selectedBubbleColorKey.value).key

        _errorMessage.value = null
        _draftText.value = ""

        viewModelScope.launch {
            sendMessageNow(
                baseUrl = baseUrl,
                cleanText = cleanText,
                cleanSenderId = cleanSenderId,
                cleanSenderName = cleanSenderName,
                cleanFlag = cleanFlag,
                textColorKey = colorKey,
                bubbleColorKey = bubbleKey
            )
        }
    }

    internal suspend fun sendMessageNow(
        baseUrl: HttpUrl? = requireBaseHttpUrl(),
        cleanText: String,
        cleanSenderId: String,
        cleanSenderName: String,
        cleanFlag: String = "",
        textColorKey: String = _selectedTextColorKey.value,
        bubbleColorKey: String = _selectedBubbleColorKey.value
    ): Boolean {
        val urlBase = baseUrl ?: run {
            _errorMessage.value = "إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY)."
            return false
        }
        val url = urlBase.newBuilder().addPathSegments("rest/v1/live_chat_messages").build()
        val safeColor = LiveChatTextColor.fromKey(textColorKey).key
        val safeBubble = LiveChatBubbleColor.fromKey(bubbleColorKey).key
        val payload =
            "{" +
                """"sender_id":${jsonString(cleanSenderId)},""" +
                """"sender_name":${jsonString(cleanSenderName)},""" +
                """"sender_flag":${jsonString(cleanFlag)},""" +
                """"text":${jsonString(cleanText.take(500))},""" +
                """"text_color":${jsonString(safeColor)},""" +
                """"bubble_color":${jsonString(safeBubble)}""" +
                "}"

        val result =
            withContext(ioDispatcher) {
                runCatching {
                    val request =
                        Request.Builder()
                            .url(url)
                            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                            .applySupabaseHeaders(prefer = "return=representation")
                            .build()
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            throw IOException(mapHttpError(response.code, body, isWrite = true))
                        }
                        parseMessagesArray(body).lastOrNull()
                    }
                }
            }

        return result.fold(
            onSuccess = { persisted ->
                _errorMessage.value = null
                if (persisted != null) {
                    mergeIncomingMessage(persisted)
                } else {
                    fetchMessagesNow(urlBase)
                }
                true
            },
            onFailure = { err ->
                if (_draftText.value.isBlank()) {
                    _draftText.value = cleanText
                }
                _errorMessage.value = err.message ?: "تعذر إرسال الرسالة إلى خادم Supabase."
                false
            }
        )
    }

    private fun mapHttpError(code: Int, rawBody: String, isWrite: Boolean): String {
        return when {
            code == 404 || rawBody.contains("PGRST205", ignoreCase = true) || rawBody.contains("does not exist", ignoreCase = true) ->
                "جدول الدردشة live_chat_messages غير موجود في Supabase بعد. يرجى تطبيق الترحيل 20261205000000_live_chat_messages_realtime.sql."
            code == 401 || code == 403 ->
                if (isWrite) {
                    "رفض خادم Supabase إرسال الرسالة (رمز $code). تأكد من تطبيق ترحيل live_chat_messages ومن صحة SUPABASE_ANON_KEY."
                } else {
                    "تعذر تحميل رسائل الدردشة من Supabase (رمز $code)."
                }
            else ->
                if (isWrite) {
                    "تعذر إرسال الرسالة إلى Supabase (رمز $code)."
                } else {
                    "تعذر مزامنة الدردشة مع Supabase (رمز $code)."
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        isCleared = true
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        pollJob?.cancel()
        activeWebSocket?.close(1000, "cleared")
        activeWebSocket = null
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()
        private const val STORAGE_BUCKET = "public-assets"
        private const val PREFS_NAME = "taaruf_live_chat_prefs"
        private const val KEY_DISPLAY_NAME = "custom_display_name"
        private const val KEY_TEXT_COLOR = "selected_text_color"
        private const val KEY_BUBBLE_COLOR = "selected_bubble_color"

        fun factory(appContext: Context? = null): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    LiveChatViewModel(appContext = appContext) as T
            }

        private fun jsonString(value: String): String {
            val sb = StringBuilder(value.length + 2)
            sb.append('"')
            for (ch in value) {
                when (ch) {
                    '\\' -> sb.append("\\\\")
                    '"' -> sb.append("\\\"")
                    '\n' -> sb.append("\\n")
                    '\r' -> sb.append("\\r")
                    '\t' -> sb.append("\\t")
                    else -> sb.append(ch)
                }
            }
            sb.append('"')
            return sb.toString()
        }

        internal fun parseThemeArray(rawJson: String): LiveChatBackgroundTheme? =
            runCatching {
                val trimmed = rawJson.trim()
                val obj =
                    when {
                        trimmed.startsWith("[") -> JSONArray(trimmed).optJSONObject(0)
                        trimmed.startsWith("{") -> JSONObject(trimmed)
                        else -> null
                    } ?: return@runCatching null
                parseThemeObject(obj)
            }.getOrNull()

        internal fun parseRealtimeThemeUpdate(rawFrame: String): LiveChatBackgroundTheme? =
            runCatching {
                val root = JSONObject(rawFrame)
                if (root.optString("event", "") != "postgres_changes") return@runCatching null
                val payload = root.optJSONObject("payload") ?: return@runCatching null
                val data = payload.optJSONObject("data") ?: payload
                val table = data.optString("table", "")
                if (table != "live_chat_theme") return@runCatching null
                val record = data.optJSONObject("record") ?: return@runCatching null
                parseThemeObject(record)
            }.getOrNull()

        private fun parseThemeObject(obj: JSONObject): LiveChatBackgroundTheme {
            val bgType = obj.optString("bg_type", "default").trim().lowercase(Locale.US)
            val safeType = if (bgType in setOf("default", "color", "image")) bgType else "default"
            val bgColorKey = LiveChatBubbleColor.fromKey(obj.optString("bg_color_key", "default")).key
            val rawUrl = obj.optString("bg_image_url", "").trim()
            val safeUrl =
                rawUrl.takeIf {
                    it.isNotEmpty() && !it.equals("null", ignoreCase = true) &&
                        (it.startsWith("https://") || it.startsWith("http://"))
                }
            return LiveChatBackgroundTheme(
                bgType = if (safeType == "image" && safeUrl == null) "default" else safeType,
                bgColorKey = bgColorKey,
                bgImageUrl = safeUrl
            )
        }

        internal fun parseMessagesArray(rawJson: String): List<LiveChatMessage> =
            runCatching {
                val trimmed = rawJson.trim()
                if (trimmed.isEmpty() || !trimmed.startsWith("[")) return@runCatching emptyList()
                val arr = JSONArray(trimmed)
                val items = ArrayList<LiveChatMessage>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseMessageObject(obj)?.let { items.add(it) }
                }
                items.sortedBy { it.timestamp }
            }.getOrDefault(emptyList())

        internal fun parseRealtimeInsertMessage(rawFrame: String): LiveChatMessage? =
            runCatching {
                val root = JSONObject(rawFrame)
                val event = root.optString("event", "")
                if (event != "postgres_changes") return@runCatching null
                val payload = root.optJSONObject("payload") ?: return@runCatching null
                val data = payload.optJSONObject("data") ?: payload
                val record = data.optJSONObject("record") ?: return@runCatching null
                parseMessageObject(record)
            }.getOrNull()

        private fun parseMessageObject(obj: JSONObject): LiveChatMessage? {
            val id = obj.optString("id", "").trim()
            val text = obj.optString("text", "").trim()
            if (id.isEmpty() || text.isEmpty()) return null
            val senderId = obj.optString("sender_id", "").trim()
            val senderName = obj.optString("sender_name", "عضو").trim().ifBlank { "عضو" }
            val senderFlag = obj.optString("sender_flag", "").trim()
            val textColorKey = LiveChatTextColor.fromKey(obj.optString("text_color", "default")).key
            val bubbleColorKey = LiveChatBubbleColor.fromKey(obj.optString("bubble_color", "default")).key
            val createdAtIso = obj.optString("created_at", "").trim()
            val ts = parseIsoTimestampMs(createdAtIso) ?: System.currentTimeMillis()
            return LiveChatMessage(
                id = id,
                senderId = senderId,
                senderName = senderName,
                senderFlag = senderFlag,
                text = text,
                textColorKey = textColorKey,
                bubbleColorKey = bubbleColorKey,
                timestamp = ts
            )
        }

        private fun parseIsoTimestampMs(iso: String): Long? {
            if (iso.isBlank()) return null
            val normalized =
                iso
                    .replace(Regex("\\.(\\d{3})\\d+"), ".$1")
                    .replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
                    .replace("Z", "+0000")
            val patterns =
                listOf(
                    "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
                    "yyyy-MM-dd'T'HH:mm:ssZ",
                    "yyyy-MM-dd HH:mm:ss.SSSZ",
                    "yyyy-MM-dd HH:mm:ssZ"
                )
            for (pattern in patterns) {
                val parsed =
                    runCatching {
                        SimpleDateFormat(pattern, Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }.parse(normalized)?.time
                    }.getOrNull()
                if (parsed != null) return parsed
            }
            return null
        }
    }
}

@Composable
private fun LiveChatBackgroundLayer(
    theme: LiveChatBackgroundTheme,
    defaultColor: Color,
    scrimAlpha: Float = 0.24f,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(defaultColor)) {
        when {
            theme.hasCustomImage -> {
                AsyncImage(
                    model = theme.bgImageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                )
            }
            theme.hasCustomColor -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(theme.backgroundColorOption.bubbleColor ?: defaultColor)
                )
            }
        }
    }
}

@Composable
fun MinimizedLiveChatCard(
    messages: List<LiveChatMessage>,
    unreadCount: Int,
    currentUserId: String,
    onExpandClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    backgroundTheme: LiveChatBackgroundTheme = LiveChatBackgroundTheme(),
    modifier: Modifier = Modifier
) {
    val gradientBorder = Brush.linearGradient(
        colors = listOf(Color(0xFF4F46E5), Color(0xFF9333EA), Color(0xFFDB2777))
    )

    val infiniteTransition = rememberInfiniteTransition(label = "liveDot")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(gradientBorder)
                .padding(1.5.dp)
                .clip(RoundedCornerShape(16.5.dp))
                .clickable { onExpandClick() }
                .testTag("live_chat_minimized_card")
        ) {
            LiveChatBackgroundLayer(
                theme = backgroundTheme,
                defaultColor = MaterialTheme.colorScheme.surface,
                scrimAlpha = 0.30f,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFE11D48).copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE11D48))
                            )
                            Text(
                                text = "الدردشة المباشرة",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFE11D48)
                            )
                        }

                        if (unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF4F46E5))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "+$unreadCount جديد",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = onSettingsClick,
                            shape = CircleShape,
                            color = Color(0xFF4F46E5).copy(alpha = 0.18f),
                            modifier = Modifier
                                .size(34.dp)
                                .border(1.dp, Color(0xFF818CF8).copy(alpha = 0.6f), CircleShape)
                                .testTag("live_chat_settings_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "إعدادات الاسم ولون الخط",
                                    tint = Color(0xFFC7D2FE),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onExpandClick,
                            shape = CircleShape,
                            color = Color(0xFF4F46E5),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("live_chat_expand_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.OpenInFull,
                                    contentDescription = "تكبير الدردشة",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                val lastTwo = messages.takeLast(2)
                if (lastTwo.isEmpty()) {
                    Text(
                        text = "ابدأ المحادثة الآن مع المتصلين...",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        lastTwo.forEach { msg ->
                            val isMe = msg.senderId == currentUserId
                            val customBubble = msg.bubbleColorOption
                            val rowBg =
                                customBubble.bubbleColor?.copy(alpha = 0.85f)
                                    ?: MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            val nameColor =
                                if (customBubble.isLight) Color(0xFF0F172A) else Color.White
                            val bodyColor =
                                msg.textColorOption.messageColor
                                    ?: if (customBubble.isLight) Color(0xFF1E293B) else MaterialTheme.colorScheme.onSurface
                            val timeColor =
                                if (customBubble.isLight) Color(0xFF475569) else MaterialTheme.colorScheme.onSurfaceVariant
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(rowBg)
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(if (isMe) Color(0xFF4F46E5) else Color(0xFFEC4899)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = msg.senderName.take(1),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }

                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                fontWeight = FontWeight.ExtraBold,
                                                color = nameColor
                                            )
                                        ) {
                                            append("${msg.senderName}: ")
                                        }
                                        withStyle(SpanStyle(color = bodyColor)) {
                                            append(msg.text)
                                        }
                                    },
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                Text(
                                    text = msg.formattedTime(),
                                    fontSize = 10.sp,
                                    color = timeColor
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = Color(0xFF6366F1),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "اضغط هنا للمشاركة في الدردشة...",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${messages.size} رسالة",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun FullScreenLiveChatOverlay(
    visible: Boolean,
    messages: List<LiveChatMessage>,
    draftText: String,
    currentUserId: String,
    onDraftChange: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onMinimize: () -> Unit,
    onSettingsClick: () -> Unit = {},
    backgroundTheme: LiveChatBackgroundTheme = LiveChatBackgroundTheme(),
    errorMessage: String? = null,
    onClearError: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val quickReplies = listOf("السلام عليكم 👋", "منورين جميعاً ✨", "مساء الخير 🌹", "أهلاً بالجميع ☕")

    LaunchedEffect(messages.size, visible) {
        if (visible && messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(320)) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(260)) + fadeOut()
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                LiveChatBackgroundLayer(
                    theme = backgroundTheme,
                    defaultColor = MaterialTheme.colorScheme.background,
                    scrimAlpha = 0.22f,
                    modifier = Modifier.matchParentSize()
                )
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF4F46E5), Color(0xFF9333EA), Color(0xFFDB2777))
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "الدردشة العامة المباشرة",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "تواصل فوري ومباشر مع جميع الأعضاء",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onSettingsClick,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .testTag("live_chat_fullscreen_settings_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "إعدادات الاسم ولون الخط",
                                    tint = Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onMinimize,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                                .testTag("live_chat_minimize_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CloseFullscreen,
                                    contentDescription = "تصغير الدردشة",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF991B1B))
                            .clickable { onClearError() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMessage,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "إغلاق",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isMe = msg.senderId == currentUserId
                        ChatBubbleItem(message = msg, isMe = isMe)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickReplies.forEach { reply ->
                        SuggestionChip(
                            onClick = { onSendMessage(reply) },
                            label = { Text(reply, fontSize = 12.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        placeholder = { Text("اكتب رسالتك في الدردشة المباشرة...", fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(22.dp),
                        maxLines = 3
                    )

                    IconButton(
                        onClick = { onSendMessage(draftText) },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF4F46E5), Color(0xFFDB2777))
                                )
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "إرسال",
                            tint = Color.White
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(message: LiveChatMessage, isMe: Boolean) {
    val bubbleOption = message.bubbleColorOption
    val bubbleBg =
        bubbleOption.bubbleColor
            ?: if (isMe) Color(0xFF4F46E5) else MaterialTheme.colorScheme.surfaceVariant
    val isLightBubble = bubbleOption.isLight
    val senderNameColor =
        when {
            isLightBubble -> Color(0xFF0F172A)
            isMe || bubbleOption.bubbleColor != null -> Color.White
            else -> Color(0xFFA5B4FC)
        }
    val defaultBodyColor =
        when {
            isLightBubble -> Color(0xFF1E293B)
            isMe || bubbleOption.bubbleColor != null -> Color.White
            else -> MaterialTheme.colorScheme.onSurface
        }
    val bodyColor = message.textColorOption.messageColor ?: defaultBodyColor
    val timeColor =
        when {
            isLightBubble -> Color(0xFF475569)
            isMe || bubbleOption.bubbleColor != null -> Color.White.copy(alpha = 0.78f)
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bubbleBg)
            .border(
                width = 0.7.dp,
                color = if (isLightBubble) {
                    Color(0xFF94A3B8).copy(alpha = 0.45f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                },
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${message.senderName} ${message.senderFlag}".trim(),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = senderNameColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Text(
                text = message.formattedTime(),
                fontSize = 10.sp,
                color = timeColor,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        Text(
            text = message.text,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = bodyColor,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun LiveChatSettingsDialog(
    initialName: String,
    initialColorKey: String,
    initialBubbleColorKey: String = LiveChatBubbleColor.DEFAULT.key,
    isSignedInUser: Boolean,
    isAdmin: Boolean = false,
    currentBackgroundTheme: LiveChatBackgroundTheme = LiveChatBackgroundTheme(),
    isSavingBackground: Boolean = false,
    backgroundError: String? = null,
    onSelectAdminBgColor: (String) -> Unit = {},
    onUploadAdminBgImage: (String) -> Unit = {},
    onResetAdminBg: () -> Unit = {},
    onSave: (displayName: String, colorKey: String, bubbleColorKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColorKey) {
        mutableStateOf(LiveChatTextColor.fromKey(initialColorKey))
    }
    var selectedBubbleColor by remember(initialBubbleColorKey) {
        mutableStateOf(LiveChatBubbleColor.fromKey(initialBubbleColorKey))
    }
    val photoPickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                onUploadAdminBgImage(uri.toString())
            }
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = Color(0xFF818CF8),
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "إعدادات الدردشة",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                }
            }
        },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 40) nameInput = it },
                        label = {
                            Text(
                                text = if (isSignedInUser) "اسمك في الدردشة (اختياري)" else "اكتب اسمك كزائر",
                                fontSize = 13.sp
                            )
                        },
                        placeholder = {
                            Text(
                                text = if (isSignedInUser) "اتركه فارغاً لاستخدام اسم حسابك" else "مثال: أبو خالد",
                                fontSize = 12.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_chat_settings_name_input"),
                        shape = RoundedCornerShape(14.dp)
                    )

                    // Live full-width preview bubble
                    val previewBg = selectedBubbleColor.bubbleColor ?: Color(0xFF4F46E5)
                    val previewIsLight = selectedBubbleColor.isLight
                    val previewNameColor = if (previewIsLight) Color(0xFF0F172A) else Color.White
                    val previewTextColor =
                        selectedColor.messageColor
                            ?: if (previewIsLight) Color(0xFF1E293B) else Color.White
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(previewBg)
                            .border(
                                width = 0.8.dp,
                                color = if (previewIsLight) Color(0xFF94A3B8) else Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = nameInput.trim().ifBlank { if (isSignedInUser) "اسم حسابك" else "زائر" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = previewNameColor
                        )
                        Text(
                            text = "معاينة شكل رسالتك ولون الفقاعة والخط ✨",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = previewTextColor
                        )
                    }

                    Text(
                        text = "لون الفقاعة:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveChatBubbleColor.entries.chunked(4).forEach { rowColors ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowColors.forEach { option ->
                                    val isSelected = option == selectedBubbleColor
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.clickable { selectedBubbleColor = option }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(option.swatchColor)
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = option.labelAr,
                                                    tint = if (option.isLight) Color(0xFF0F172A) else Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = option.labelAr,
                                            fontSize = 10.sp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "لون الخط:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveChatTextColor.entries.chunked(4).forEach { rowColors ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                rowColors.forEach { option ->
                                    val isSelected = option == selectedColor
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.clickable { selectedColor = option }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(option.swatchColor)
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.35f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = option.labelAr,
                                                    tint = if (option.isDarkSwatch) Color.White else Color(0xFF0F172A),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = option.labelAr,
                                            fontSize = 10.sp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isAdmin) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "خلفية الدردشة العامة (خاص بالإدارة):",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFACC15)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isSavingBackground,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_chat_admin_upload_bg_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("رفع صورة", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = onResetAdminBg,
                                enabled = !isSavingBackground,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_chat_admin_reset_bg_button"),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Restore,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("افتراضي", fontSize = 12.sp)
                            }
                        }

                        if (isSavingBackground) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "جاري حفظ خلفية الدردشة للجميع...",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!backgroundError.isNullOrBlank()) {
                            Text(
                                text = backgroundError,
                                fontSize = 11.sp,
                                color = Color(0xFFF87171)
                            )
                        }

                        if (currentBackgroundTheme.hasCustomImage) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                            ) {
                                AsyncImage(
                                    model = currentBackgroundTheme.bgImageUrl,
                                    contentDescription = "معاينة خلفية الدردشة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiveChatBubbleColor.entries.chunked(4).forEach { rowColors ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowColors.forEach { option ->
                                        val isSelected =
                                            !currentBackgroundTheme.hasCustomImage &&
                                                ((option == LiveChatBubbleColor.DEFAULT && currentBackgroundTheme.bgType == "default") ||
                                                    (currentBackgroundTheme.bgType == "color" && currentBackgroundTheme.bgColorKey == option.key))
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.clickable(enabled = !isSavingBackground) {
                                                onSelectAdminBgColor(option.key)
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(option.swatchColor)
                                                    .border(
                                                        width = if (isSelected) 2.5.dp else 1.dp,
                                                        color = if (isSelected) Color(0xFFFACC15) else Color.White.copy(alpha = 0.35f),
                                                        shape = CircleShape
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = option.labelAr,
                                                        tint = if (option.isLight) Color(0xFF0F172A) else Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = option.labelAr,
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nameInput, selectedColor.key, selectedBubbleColor.key) },
                modifier = Modifier.testTag("live_chat_settings_save_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
