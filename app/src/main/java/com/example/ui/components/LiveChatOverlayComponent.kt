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
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

enum class LiveChatTextColor(
    val key: String,
    val labelAr: String,
    val swatchColor: Color,
    val messageColor: Color?
) {
    DEFAULT("default", "تلقائي", Color(0xFFE2E8F0), null),
    SKY("sky", "سماوي", Color(0xFF38BDF8), Color(0xFF7DD3FC)),
    GOLD("gold", "ذهبي", Color(0xFFFACC15), Color(0xFFFDE047)),
    PINK("pink", "وردي", Color(0xFFF472B6), Color(0xFFF9A8D4)),
    EMERALD("emerald", "زمردي", Color(0xFF34D399), Color(0xFF6EE7B7)),
    PURPLE("purple", "بنفسجي", Color(0xFFC084FC), Color(0xFFE9D5FF)),
    ORANGE("orange", "برتقالي", Color(0xFFFB923C), Color(0xFFFDBA74)),
    CORAL("coral", "أحمر", Color(0xFFFB7185), Color(0xFFFDA4AF));

    companion object {
        fun fromKey(raw: String?): LiveChatTextColor {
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
    val timestamp: Long = System.currentTimeMillis()
) {
    val textColorOption: LiveChatTextColor
        get() = LiveChatTextColor.fromKey(textColorKey)

    fun formattedTime(): String {
        val sdf = SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar"))
        return sdf.format(Date(timestamp))
    }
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

    private val _isSettingsDialogOpen = MutableStateFlow(false)
    val isSettingsDialogOpen: StateFlow<Boolean> = _isSettingsDialogOpen.asStateFlow()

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
        }
    }

    internal suspend fun fetchMessagesNow(baseUrl: HttpUrl? = requireBaseHttpUrl()): Boolean {
        val urlBase = baseUrl ?: return false
        val url =
            urlBase.newBuilder()
                .addPathSegments("rest/v1/live_chat_messages")
                .addQueryParameter("select", "id,sender_id,sender_name,sender_flag,text,text_color,created_at")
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
                            """{"topic":"realtime:public:live_chat_messages","event":"phx_join","payload":{"config":{"broadcast":{"self":false},"presence":{"key":""},"postgres_changes":[{"event":"INSERT","schema":"public","table":"live_chat_messages"}]}""" +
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

    fun saveChatPreferences(displayName: String, colorKey: String) {
        val cleanName = displayName.trim().take(60)
        val cleanColor = LiveChatTextColor.fromKey(colorKey).key
        _customDisplayName.value = cleanName
        _selectedTextColorKey.value = cleanColor
        prefs?.edit()
            ?.putString(KEY_DISPLAY_NAME, cleanName)
            ?.putString(KEY_TEXT_COLOR, cleanColor)
            ?.apply()
        _isSettingsDialogOpen.value = false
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

        _errorMessage.value = null
        _draftText.value = ""

        viewModelScope.launch {
            sendMessageNow(
                baseUrl = baseUrl,
                cleanText = cleanText,
                cleanSenderId = cleanSenderId,
                cleanSenderName = cleanSenderName,
                cleanFlag = cleanFlag,
                textColorKey = colorKey
            )
        }
    }

    internal suspend fun sendMessageNow(
        baseUrl: HttpUrl? = requireBaseHttpUrl(),
        cleanText: String,
        cleanSenderId: String,
        cleanSenderName: String,
        cleanFlag: String = "",
        textColorKey: String = _selectedTextColorKey.value
    ): Boolean {
        val urlBase = baseUrl ?: run {
            _errorMessage.value = "إعدادات Supabase غير مكتملة (SUPABASE_URL / SUPABASE_ANON_KEY)."
            return false
        }
        val url = urlBase.newBuilder().addPathSegments("rest/v1/live_chat_messages").build()
        val safeColor = LiveChatTextColor.fromKey(textColorKey).key
        val payload =
            "{" +
                """"sender_id":${jsonString(cleanSenderId)},""" +
                """"sender_name":${jsonString(cleanSenderName)},""" +
                """"sender_flag":${jsonString(cleanFlag)},""" +
                """"text":${jsonString(cleanText.take(500))},""" +
                """"text_color":${jsonString(safeColor)}""" +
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
        private const val PREFS_NAME = "taaruf_live_chat_prefs"
        private const val KEY_DISPLAY_NAME = "custom_display_name"
        private const val KEY_TEXT_COLOR = "selected_text_color"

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
            val createdAtIso = obj.optString("created_at", "").trim()
            val ts = parseIsoTimestampMs(createdAtIso) ?: System.currentTimeMillis()
            return LiveChatMessage(
                id = id,
                senderId = senderId,
                senderName = senderName,
                senderFlag = senderFlag,
                text = text,
                textColorKey = textColorKey,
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
fun MinimizedLiveChatCard(
    messages: List<LiveChatMessage>,
    unreadCount: Int,
    currentUserId: String,
    onExpandClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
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
                .background(MaterialTheme.colorScheme.surface)
                .clickable { onExpandClick() }
                .padding(12.dp)
                .testTag("live_chat_minimized_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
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
                                    text = "${msg.senderName}: ${msg.text}",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = msg.textColorOption.messageColor ?: MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )

                                Text(
                                    text = msg.formattedTime(),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .imePadding()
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
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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

@Composable
private fun ChatBubbleItem(message: LiveChatMessage, isMe: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.Start else Arrangement.End
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isMe) 4.dp else 16.dp,
                        bottomEnd = if (isMe) 16.dp else 4.dp
                    )
                )
                .background(
                    if (isMe) Color(0xFF4F46E5) else MaterialTheme.colorScheme.surfaceVariant
                )
                .border(
                    width = if (isMe) 0.dp else 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (!isMe) {
                Text(
                    text = "${message.senderName} ${message.senderFlag}".trim(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4F46E5),
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }

            Text(
                text = message.text,
                fontSize = 14.sp,
                color = message.textColorOption.messageColor
                    ?: if (isMe) Color.White else MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = message.formattedTime(),
                fontSize = 10.sp,
                color = if (isMe) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun LiveChatSettingsDialog(
    initialName: String,
    initialColorKey: String,
    isSignedInUser: Boolean,
    onSave: (displayName: String, colorKey: String) -> Unit,
    onDismiss: () -> Unit
) {
    var nameInput by remember(initialName) { mutableStateOf(initialName) }
    var selectedColor by remember(initialColorKey) {
        mutableStateOf(LiveChatTextColor.fromKey(initialColorKey))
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
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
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

                    Text(
                        text = "اختر لون الخط في رسائلك:",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.clickable { selectedColor = option }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(option.swatchColor)
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                                    shape = CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = option.labelAr,
                                                    tint = Color(0xFF0F172A),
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

                    // Live preview bubble
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF4F46E5))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = nameInput.trim().ifBlank { if (isSignedInUser) "اسم حسابك" else "زائر" },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "معاينة لون خط رسالتك في الدردشة ✨",
                                fontSize = 13.sp,
                                color = selectedColor.messageColor ?: Color.White
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(nameInput, selectedColor.key) },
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
