package com.example.publicchat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

interface PublicChatRealtimeHandle {
  val connectionState: StateFlow<RealtimeConnectionState>
  val onlineCount: StateFlow<Int?>
  val onlineMembers: StateFlow<List<OnlineChatMember>>
  val incomingPublicMessages: SharedFlow<PublicChatMessage>
  val reconnectedEvents: SharedFlow<Unit>
  fun updatePresenceIdentity(presenceKey: String, senderType: PublicChatSenderType)
  fun trackActiveMember(member: OnlineChatMember) {}
  fun untrackActiveMember() {}
  fun close()
}

interface PrivateChatRealtimeHandle {
  val connectionState: StateFlow<RealtimeConnectionState>
  val incomingPrivateMessages: SharedFlow<PrivateMemberMessage>
  val reconnectedEvents: SharedFlow<Unit>
  fun close()
}

interface UserPrivateInboxRealtimeHandle {
  val connectionState: StateFlow<RealtimeConnectionState>
  val requestEvents: SharedFlow<PrivateChatRequest>
  val notificationEvents: SharedFlow<ChatNotificationItem>
  val privateMessageEvents: SharedFlow<PrivateMemberMessage>
  val reconnectedEvents: SharedFlow<Unit>
  fun close()
}

class SupabasePublicChatRealtimeSession(
  private val baseHttpUrl: String,
  private val anonKey: String,
  private val tokenProvider: suspend (forceRefresh: Boolean) -> String?,
  initialPresenceKey: String,
  initialSenderType: PublicChatSenderType,
  initialActiveMember: OnlineChatMember? = null,
  private val requireAuthenticatedToken: Boolean =
    initialSenderType == PublicChatSenderType.REGISTERED,
) : PublicChatRealtimeHandle {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(0, TimeUnit.MILLISECONDS)
      .pingInterval(25, TimeUnit.SECONDS)
      .build()

  private val _connectionState = MutableStateFlow(RealtimeConnectionState.CONNECTING)
  override val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()

  private val _onlineCount = MutableStateFlow<Int?>(null)
  override val onlineCount: StateFlow<Int?> = _onlineCount.asStateFlow()

  private val _onlineMembers = MutableStateFlow<List<OnlineChatMember>>(emptyList())
  override val onlineMembers: StateFlow<List<OnlineChatMember>> = _onlineMembers.asStateFlow()

  private val _incomingPublicMessages = MutableSharedFlow<PublicChatMessage>(extraBufferCapacity = 64)
  override val incomingPublicMessages: SharedFlow<PublicChatMessage> = _incomingPublicMessages.asSharedFlow()

  private val _reconnectedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  override val reconnectedEvents: SharedFlow<Unit> = _reconnectedEvents.asSharedFlow()

  private val refCounter = AtomicLong(1L)
  private val closed = AtomicBoolean(false)
  private val hasConnectedOnce = AtomicBoolean(false)
  private val reconnectAttempts = AtomicInteger(0)

  @Volatile private var activeSocket: WebSocket? = null
  @Volatile private var joinRef: String? = null
  @Volatile private var isJoined: Boolean = false
  @Volatile private var currentPresenceKey: String = initialPresenceKey
  @Volatile private var currentSenderType: PublicChatSenderType = initialSenderType
  @Volatile private var activeTrackedMember: OnlineChatMember? = initialActiveMember

  private val presenceLock = Any()
  private val activeMembersByKey = LinkedHashMap<String, OnlineChatMember>()
  private var hasReceivedPresenceSync = false

  private var heartbeatJob: Job? = null
  private var reconnectJob: Job? = null

  init {
    connectInternal(isReconnect = false)
  }

  override fun updatePresenceIdentity(presenceKey: String, senderType: PublicChatSenderType) {
    val cleanKey = presenceKey.trim()
    if (cleanKey.isEmpty()) return
    currentPresenceKey = cleanKey
    currentSenderType = senderType
    val member = activeTrackedMember
    if (member != null && isJoined && !closed.get()) {
      sendPresenceTrack(activeSocket, member)
    }
  }

  /**
   * Tracks an actively entered chat participant in Supabase Realtime Presence.
   * Preview viewers never call this, so preview viewers are never counted as connected members.
   */
  override fun trackActiveMember(member: OnlineChatMember) {
    val cleanKey = member.presenceKey.trim()
    if (cleanKey.isEmpty()) return
    currentPresenceKey = cleanKey
    currentSenderType = member.senderType
    activeTrackedMember = member
    if (isJoined && !closed.get()) {
      sendPresenceTrack(activeSocket, member)
    }
  }

  override fun untrackActiveMember() {
    val hadMember = activeTrackedMember != null
    activeTrackedMember = null
    if (hadMember && isJoined && !closed.get()) {
      sendPresenceUntrack(activeSocket)
    }
  }

  private fun connectInternal(isReconnect: Boolean) {
    if (closed.get()) return
    val wsUrl = buildRealtimeWebSocketUrl(baseHttpUrl, anonKey)
    if (wsUrl == null) {
      _connectionState.value = RealtimeConnectionState.ERROR
      return
    }
    _connectionState.value =
      if (isReconnect) RealtimeConnectionState.RECONNECTING else RealtimeConnectionState.CONNECTING

    scope.launch {
      val bearer =
        runCatching { tokenProvider(isReconnect) }
          .getOrNull()
          ?.trim()
          ?.takeIf { it.isNotEmpty() }
      if (closed.get()) return@launch

      if (requireAuthenticatedToken && bearer.isNullOrBlank()) {
        // Registered members MUST authenticate with a verified Firebase ID Token —
        // NEVER open an anonymous WebSocket or silently fall back to Supabase Anon!
        isJoined = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        activeSocket = null
        _connectionState.value = RealtimeConnectionState.ERROR
        scheduleReconnect(preserveErrorState = true)
        return@launch
      }

      val request = Request.Builder().url(wsUrl).build()
      val socket =
        client.newWebSocket(
          request,
          object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
              if (closed.get()) {
                webSocket.close(1000, "closed")
                return
              }
              isJoined = false
              val ref = nextRef()
              joinRef = ref
              val config =
                JSONObject().apply {
                  put("broadcast", JSONObject().put("self", false).put("ack", false))
                  put("presence", JSONObject().put("key", activeTrackedMember?.presenceKey ?: currentPresenceKey))
                  put(
                    "postgres_changes",
                    JSONArray().put(
                      JSONObject()
                        .put("event", "INSERT")
                        .put("schema", "public")
                        .put("table", "public_chat_messages"),
                    ),
                  )
                }
              val payload =
                JSONObject().apply {
                  put("config", config)
                  if (!bearer.isNullOrBlank()) {
                    put("access_token", bearer)
                  }
                }
              val joinFrame =
                JSONObject()
                  .put("topic", PUBLIC_CHAT_TOPIC)
                  .put("event", "phx_join")
                  .put("payload", payload)
                  .put("ref", ref)
              webSocket.send(joinFrame.toString())
              startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
              if (closed.get()) return
              handleIncomingFrame(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
              webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
              handleSocketDrop(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              handleSocketDrop(webSocket)
            }
          },
        )
      activeSocket = socket
    }
  }

  private fun handleIncomingFrame(webSocket: WebSocket, raw: String) {
    val frame = runCatching { JSONObject(raw) }.getOrNull() ?: return
    val event = frame.optString("event")
    val topic = frame.optString("topic")
    val ref = frame.optString("ref")
    val payload = frame.optJSONObject("payload") ?: return

    when (event) {
      "phx_reply" -> {
        if (topic == PUBLIC_CHAT_TOPIC && ref == joinRef) {
          val status = payload.optString("status")
          if (status == "ok") {
            isJoined = true
            reconnectAttempts.set(0)
            val wasConnectedBefore = hasConnectedOnce.getAndSet(true)
            _connectionState.value = RealtimeConnectionState.CONNECTED
            // Track presence ONLY if the user has actively entered the chat room (not preview-only viewers!)
            activeTrackedMember?.let { member ->
              sendPresenceTrack(webSocket, member)
            }
            if (wasConnectedBefore) {
              _reconnectedEvents.tryEmit(Unit)
            }
          } else {
            _connectionState.value = RealtimeConnectionState.ERROR
            if (requireAuthenticatedToken) {
              webSocket.close(1000, "auth_rejected")
              handleSocketDrop(webSocket, preserveErrorState = true)
            }
          }
        }
      }

      "postgres_changes" -> {
        val data = payload.optJSONObject("data")
        val record = data?.optJSONObject("record") ?: payload.optJSONObject("record") ?: return
        parsePublicChatMessageJson(record)?.let { msg ->
          _incomingPublicMessages.tryEmit(msg)
        }
      }

      "presence_state" -> {
        synchronized(presenceLock) {
          activeMembersByKey.clear()
          val keys = payload.keys()
          while (keys.hasNext()) {
            val k = keys.next().trim()
            if (k.isEmpty()) continue
            val entryObj = payload.optJSONObject(k)
            parsePresenceMember(k, entryObj)?.let { member ->
              activeMembersByKey[member.presenceKey] = member
            }
          }
          hasReceivedPresenceSync = true
          publishPresenceSnapshotLocked()
        }
      }

      "presence_diff" -> {
        synchronized(presenceLock) {
          val leaves = payload.optJSONObject("leaves")
          if (leaves != null) {
            val keys = leaves.keys()
            while (keys.hasNext()) {
              val k = keys.next().trim()
              activeMembersByKey.remove(k)
              val leaveObj = leaves.optJSONObject(k)
              val metas = leaveObj?.optJSONArray("metas")
              if (metas != null) {
                for (i in 0 until metas.length()) {
                  val metaKey = metas.optJSONObject(i)?.optCleanString("presence_key").orEmpty()
                  if (metaKey.isNotEmpty()) activeMembersByKey.remove(metaKey)
                }
              }
            }
          }
          val joins = payload.optJSONObject("joins")
          if (joins != null) {
            val keys = joins.keys()
            while (keys.hasNext()) {
              val k = keys.next().trim()
              if (k.isEmpty()) continue
              val entryObj = joins.optJSONObject(k)
              parsePresenceMember(k, entryObj)?.let { member ->
                activeMembersByKey[member.presenceKey] = member
              }
            }
          }
          hasReceivedPresenceSync = true
          publishPresenceSnapshotLocked()
        }
      }

      "phx_error", "phx_close" -> {
        if (topic == PUBLIC_CHAT_TOPIC) {
          handleSocketDrop(webSocket)
        }
      }
    }
  }

  private fun publishPresenceSnapshotLocked() {
    val deduped =
      activeMembersByKey.values
        .distinctBy { member ->
          when {
            !member.senderUid.isNullOrBlank() -> "uid:${member.senderUid}"
            !member.guestSessionId.isNullOrBlank() -> "guest:${member.guestSessionId}"
            else -> member.presenceKey
          }
        }
        .sortedWith(
          compareByDescending<OnlineChatMember> { it.senderType == PublicChatSenderType.REGISTERED }
            .thenBy { it.displayName.lowercase() },
        )
    _onlineMembers.value = deduped
    _onlineCount.value = deduped.size
  }

  private fun parsePresenceMember(outerKey: String, entryObj: JSONObject?): OnlineChatMember? {
    val metas = entryObj?.optJSONArray("metas")
    val meta =
      if (metas != null && metas.length() > 0) {
        metas.optJSONObject(metas.length() - 1)
      } else {
        entryObj
      } ?: return null

    // Ignore passive preview viewers (they must not be counted as online chat members)
    if (meta.optBoolean("is_preview_only", false)) return null
    val key = meta.optCleanString("presence_key").ifEmpty { outerKey }
    if (key.startsWith("viewer:")) return null

    val displayName = meta.optCleanString("display_name")
    if (displayName.isEmpty()) return null

    val senderType = PublicChatSenderType.fromRaw(meta.optCleanString("sender_type"))
    val senderUid = meta.optCleanString("sender_uid").ifEmpty { null }
    val guestSessionId = meta.optCleanString("guest_session_id").ifEmpty { null }
    val avatarUrl = PublicChatValidators.sanitizeAvatarUrl(meta.optCleanString("avatar_url"))
    val colorKey = ChatColorOption.fromKey(meta.optCleanString("color_key")).key
    val onlineAt = meta.optLong("online_at", System.currentTimeMillis())

    return OnlineChatMember(
      presenceKey = key,
      senderType = senderType,
      senderUid = senderUid,
      guestSessionId = guestSessionId,
      displayName = displayName,
      avatarUrl = avatarUrl,
      colorKey = colorKey,
      onlineAtMs = onlineAt,
    )
  }

  private fun sendPresenceTrack(socket: WebSocket?, member: OnlineChatMember) {
    if (socket == null || closed.get()) return
    val memberJson =
      JSONObject().apply {
        put("presence_key", member.presenceKey)
        put("sender_type", member.senderType.raw)
        if (!member.senderUid.isNullOrBlank()) put("sender_uid", member.senderUid)
        if (!member.guestSessionId.isNullOrBlank()) put("guest_session_id", member.guestSessionId)
        put("display_name", member.displayName)
        if (!member.avatarUrl.isNullOrBlank()) put("avatar_url", member.avatarUrl)
        put("color_key", ChatColorOption.fromKey(member.colorKey).key)
        put("online_at", System.currentTimeMillis())
      }
    val trackPayload =
      JSONObject()
        .put("type", "presence")
        .put("event", "track")
        .put("payload", memberJson)
    val frame =
      JSONObject()
        .put("topic", PUBLIC_CHAT_TOPIC)
        .put("event", "presence")
        .put("payload", trackPayload)
        .put("ref", nextRef())
    socket.send(frame.toString())
  }

  private fun sendPresenceUntrack(socket: WebSocket?) {
    if (socket == null || closed.get()) return
    val untrackPayload =
      JSONObject()
        .put("type", "presence")
        .put("event", "untrack")
    val frame =
      JSONObject()
        .put("topic", PUBLIC_CHAT_TOPIC)
        .put("event", "presence")
        .put("payload", untrackPayload)
        .put("ref", nextRef())
    socket.send(frame.toString())
  }

  private fun startHeartbeat(socket: WebSocket) {
    heartbeatJob?.cancel()
    heartbeatJob =
      scope.launch {
        while (isActive && !closed.get() && activeSocket === socket) {
          delay(HEARTBEAT_INTERVAL_MS)
          val hb =
            JSONObject()
              .put("topic", "phoenix")
              .put("event", "heartbeat")
              .put("payload", JSONObject())
              .put("ref", nextRef())
          if (!socket.send(hb.toString())) {
            break
          }
        }
      }
  }

  private fun handleSocketDrop(socket: WebSocket, preserveErrorState: Boolean = false) {
    if (closed.get() || activeSocket !== socket) return
    isJoined = false
    heartbeatJob?.cancel()
    activeSocket = null
    synchronized(presenceLock) {
      if (hasReceivedPresenceSync) {
        activeMembersByKey.clear()
        _onlineMembers.value = emptyList()
        _onlineCount.value = null
      }
    }
    scheduleReconnect(preserveErrorState = preserveErrorState)
  }

  private fun scheduleReconnect(preserveErrorState: Boolean = false) {
    if (closed.get()) return
    reconnectJob?.cancel()
    val attempt = reconnectAttempts.incrementAndGet()
    val backoffMs = (1_500L * (1L shl (attempt - 1).coerceAtMost(4))).coerceAtMost(20_000L)
    if (!preserveErrorState) {
      _connectionState.value = RealtimeConnectionState.RECONNECTING
    }
    reconnectJob =
      scope.launch {
        delay(backoffMs)
        if (!closed.get()) {
          connectInternal(isReconnect = true)
        }
      }
  }

  override fun close() {
    if (!closed.compareAndSet(false, true)) return
    heartbeatJob?.cancel()
    reconnectJob?.cancel()
    val socket = activeSocket
    activeSocket = null
    if (socket != null) {
      runCatching {
        if (activeTrackedMember != null) {
          sendPresenceUntrack(socket)
        }
        val leave =
          JSONObject()
            .put("topic", PUBLIC_CHAT_TOPIC)
            .put("event", "phx_leave")
            .put("payload", JSONObject())
            .put("ref", nextRef())
        socket.send(leave.toString())
        socket.close(1000, "client_leave")
      }
    }
    _connectionState.value = RealtimeConnectionState.DISCONNECTED
    scope.cancel()
    client.dispatcher.executorService.shutdown()
  }

  private fun nextRef(): String = refCounter.getAndIncrement().toString()

  companion object {
    private const val PUBLIC_CHAT_TOPIC = "realtime:public_chat_room"
    private const val HEARTBEAT_INTERVAL_MS = 25_000L
  }
}

class SupabasePrivateChatRealtimeSession(
  private val baseHttpUrl: String,
  private val anonKey: String,
  private val conversationId: String,
  private val currentUid: String,
  private val tokenProvider: suspend () -> String?,
) : PrivateChatRealtimeHandle {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(0, TimeUnit.MILLISECONDS)
      .pingInterval(25, TimeUnit.SECONDS)
      .build()

  private val _connectionState = MutableStateFlow(RealtimeConnectionState.CONNECTING)
  override val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()

  private val _incomingPrivateMessages = MutableSharedFlow<PrivateMemberMessage>(extraBufferCapacity = 64)
  override val incomingPrivateMessages: SharedFlow<PrivateMemberMessage> = _incomingPrivateMessages.asSharedFlow()

  private val _reconnectedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  override val reconnectedEvents: SharedFlow<Unit> = _reconnectedEvents.asSharedFlow()

  private val refCounter = AtomicLong(1L)
  private val closed = AtomicBoolean(false)
  private val hasConnectedOnce = AtomicBoolean(false)
  private val reconnectAttempts = AtomicInteger(0)

  private val topic = "realtime:private_member_chat_$conversationId"

  @Volatile private var activeSocket: WebSocket? = null
  @Volatile private var joinRef: String? = null
  private var heartbeatJob: Job? = null
  private var reconnectJob: Job? = null

  init {
    connectInternal(isReconnect = false)
  }

  private fun connectInternal(isReconnect: Boolean) {
    if (closed.get()) return
    val wsUrl = buildRealtimeWebSocketUrl(baseHttpUrl, anonKey)
    if (wsUrl == null) {
      _connectionState.value = RealtimeConnectionState.ERROR
      return
    }
    _connectionState.value =
      if (isReconnect) RealtimeConnectionState.RECONNECTING else RealtimeConnectionState.CONNECTING

    scope.launch {
      val bearer = runCatching { tokenProvider() }.getOrNull()
      if (closed.get()) return@launch
      if (bearer.isNullOrBlank()) {
        _connectionState.value = RealtimeConnectionState.ERROR
        return@launch
      }

      val request = Request.Builder().url(wsUrl).build()
      val socket =
        client.newWebSocket(
          request,
          object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
              if (closed.get()) {
                webSocket.close(1000, "closed")
                return
              }
              val ref = nextRef()
              joinRef = ref
              val config =
                JSONObject().apply {
                  put("broadcast", JSONObject().put("self", false).put("ack", false))
                  put("presence", JSONObject().put("key", ""))
                  put(
                    "postgres_changes",
                    JSONArray()
                      .put(
                        JSONObject()
                          .put("event", "INSERT")
                          .put("schema", "public")
                          .put("table", "private_member_messages")
                          .put("filter", "conversation_id=eq.$conversationId"),
                      )
                      .put(
                        JSONObject()
                          .put("event", "UPDATE")
                          .put("schema", "public")
                          .put("table", "private_member_messages")
                          .put("filter", "conversation_id=eq.$conversationId"),
                      ),
                  )
                }
              val payload =
                JSONObject()
                  .put("config", config)
                  .put("access_token", bearer)
              val joinFrame =
                JSONObject()
                  .put("topic", topic)
                  .put("event", "phx_join")
                  .put("payload", payload)
                  .put("ref", ref)
              webSocket.send(joinFrame.toString())
              startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
              if (closed.get()) return
              handleIncomingFrame(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
              webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
              handleSocketDrop(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              handleSocketDrop(webSocket)
            }
          },
        )
      activeSocket = socket
    }
  }

  private fun handleIncomingFrame(webSocket: WebSocket, raw: String) {
    val frame = runCatching { JSONObject(raw) }.getOrNull() ?: return
    val event = frame.optString("event")
    val frameTopic = frame.optString("topic")
    val ref = frame.optString("ref")
    val payload = frame.optJSONObject("payload") ?: return

    when (event) {
      "phx_reply" -> {
        if (frameTopic == topic && ref == joinRef) {
          if (payload.optString("status") == "ok") {
            reconnectAttempts.set(0)
            val wasConnectedBefore = hasConnectedOnce.getAndSet(true)
            _connectionState.value = RealtimeConnectionState.CONNECTED
            if (wasConnectedBefore) {
              _reconnectedEvents.tryEmit(Unit)
            }
          } else {
            _connectionState.value = RealtimeConnectionState.ERROR
          }
        }
      }

      "postgres_changes" -> {
        val data = payload.optJSONObject("data")
        val record = data?.optJSONObject("record") ?: payload.optJSONObject("record") ?: return
        parsePrivateMemberMessageJson(record, currentUid)?.let { msg ->
          if (msg.conversationId == conversationId) {
            _incomingPrivateMessages.tryEmit(msg)
          }
        }
      }

      "phx_error", "phx_close" -> {
        if (frameTopic == topic) {
          handleSocketDrop(webSocket)
        }
      }
    }
  }

  private fun startHeartbeat(socket: WebSocket) {
    heartbeatJob?.cancel()
    heartbeatJob =
      scope.launch {
        while (isActive && !closed.get() && activeSocket === socket) {
          delay(25_000L)
          val hb =
            JSONObject()
              .put("topic", "phoenix")
              .put("event", "heartbeat")
              .put("payload", JSONObject())
              .put("ref", nextRef())
          if (!socket.send(hb.toString())) break
        }
      }
  }

  private fun handleSocketDrop(socket: WebSocket) {
    if (closed.get() || activeSocket !== socket) return
    heartbeatJob?.cancel()
    activeSocket = null
    scheduleReconnect()
  }

  private fun scheduleReconnect() {
    if (closed.get()) return
    reconnectJob?.cancel()
    val attempt = reconnectAttempts.incrementAndGet()
    val backoffMs = (1_500L * (1L shl (attempt - 1).coerceAtMost(4))).coerceAtMost(20_000L)
    _connectionState.value = RealtimeConnectionState.RECONNECTING
    reconnectJob =
      scope.launch {
        delay(backoffMs)
        if (!closed.get()) {
          connectInternal(isReconnect = true)
        }
      }
  }

  override fun close() {
    if (!closed.compareAndSet(false, true)) return
    heartbeatJob?.cancel()
    reconnectJob?.cancel()
    val socket = activeSocket
    activeSocket = null
    if (socket != null) {
      runCatching {
        val leave =
          JSONObject()
            .put("topic", topic)
            .put("event", "phx_leave")
            .put("payload", JSONObject())
            .put("ref", nextRef())
        socket.send(leave.toString())
        socket.close(1000, "client_leave")
      }
    }
    _connectionState.value = RealtimeConnectionState.DISCONNECTED
    scope.cancel()
    client.dispatcher.executorService.shutdown()
  }

  private fun nextRef(): String = refCounter.getAndIncrement().toString()
}

/**
 * Authenticated real-time channel for a registered member's private inbox:
 * receives live request creations, accept/reject updates, private notifications,
 * and incoming private messages across all conversations without polling.
 */
class SupabaseUserInboxRealtimeSession(
  private val baseHttpUrl: String,
  private val anonKey: String,
  private val currentUid: String,
  private val tokenProvider: suspend () -> String?,
) : UserPrivateInboxRealtimeHandle {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val client =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(0, TimeUnit.MILLISECONDS)
      .pingInterval(25, TimeUnit.SECONDS)
      .build()

  private val _connectionState = MutableStateFlow(RealtimeConnectionState.CONNECTING)
  override val connectionState: StateFlow<RealtimeConnectionState> = _connectionState.asStateFlow()

  private val _requestEvents = MutableSharedFlow<PrivateChatRequest>(extraBufferCapacity = 32)
  override val requestEvents: SharedFlow<PrivateChatRequest> = _requestEvents.asSharedFlow()

  private val _notificationEvents = MutableSharedFlow<ChatNotificationItem>(extraBufferCapacity = 32)
  override val notificationEvents: SharedFlow<ChatNotificationItem> = _notificationEvents.asSharedFlow()

  private val _privateMessageEvents = MutableSharedFlow<PrivateMemberMessage>(extraBufferCapacity = 64)
  override val privateMessageEvents: SharedFlow<PrivateMemberMessage> = _privateMessageEvents.asSharedFlow()

  private val _reconnectedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  override val reconnectedEvents: SharedFlow<Unit> = _reconnectedEvents.asSharedFlow()

  private val refCounter = AtomicLong(1L)
  private val closed = AtomicBoolean(false)
  private val hasConnectedOnce = AtomicBoolean(false)
  private val reconnectAttempts = AtomicInteger(0)

  private val topic = "realtime:member_inbox_$currentUid"

  @Volatile private var activeSocket: WebSocket? = null
  @Volatile private var joinRef: String? = null
  private var heartbeatJob: Job? = null
  private var reconnectJob: Job? = null

  init {
    connectInternal(isReconnect = false)
  }

  private fun connectInternal(isReconnect: Boolean) {
    if (closed.get()) return
    val wsUrl = buildRealtimeWebSocketUrl(baseHttpUrl, anonKey)
    if (wsUrl == null) {
      _connectionState.value = RealtimeConnectionState.ERROR
      return
    }
    _connectionState.value =
      if (isReconnect) RealtimeConnectionState.RECONNECTING else RealtimeConnectionState.CONNECTING

    scope.launch {
      val bearer = runCatching { tokenProvider() }.getOrNull()
      if (closed.get()) return@launch
      if (bearer.isNullOrBlank()) {
        _connectionState.value = RealtimeConnectionState.ERROR
        return@launch
      }

      val request = Request.Builder().url(wsUrl).build()
      val socket =
        client.newWebSocket(
          request,
          object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
              if (closed.get()) {
                webSocket.close(1000, "closed")
                return
              }
              val ref = nextRef()
              joinRef = ref
              val changes =
                JSONArray()
                  .put(
                    JSONObject()
                      .put("event", "INSERT")
                      .put("schema", "public")
                      .put("table", "private_chat_requests"),
                  )
                  .put(
                    JSONObject()
                      .put("event", "UPDATE")
                      .put("schema", "public")
                      .put("table", "private_chat_requests"),
                  )
                  .put(
                    JSONObject()
                      .put("event", "INSERT")
                      .put("schema", "public")
                      .put("table", "chat_notifications")
                      .put("filter", "recipient_uid=eq.$currentUid"),
                  )
                  .put(
                    JSONObject()
                      .put("event", "INSERT")
                      .put("schema", "public")
                      .put("table", "private_member_messages"),
                  )
                  .put(
                    JSONObject()
                      .put("event", "UPDATE")
                      .put("schema", "public")
                      .put("table", "private_member_messages"),
                  )
              val config =
                JSONObject().apply {
                  put("broadcast", JSONObject().put("self", false).put("ack", false))
                  put("presence", JSONObject().put("key", ""))
                  put("postgres_changes", changes)
                }
              val payload =
                JSONObject()
                  .put("config", config)
                  .put("access_token", bearer)
              val joinFrame =
                JSONObject()
                  .put("topic", topic)
                  .put("event", "phx_join")
                  .put("payload", payload)
                  .put("ref", ref)
              webSocket.send(joinFrame.toString())
              startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
              if (closed.get()) return
              handleIncomingFrame(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
              webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
              handleSocketDrop(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              handleSocketDrop(webSocket)
            }
          },
        )
      activeSocket = socket
    }
  }

  private fun handleIncomingFrame(webSocket: WebSocket, raw: String) {
    val frame = runCatching { JSONObject(raw) }.getOrNull() ?: return
    val event = frame.optString("event")
    val frameTopic = frame.optString("topic")
    val ref = frame.optString("ref")
    val payload = frame.optJSONObject("payload") ?: return

    when (event) {
      "phx_reply" -> {
        if (frameTopic == topic && ref == joinRef) {
          if (payload.optString("status") == "ok") {
            reconnectAttempts.set(0)
            val wasConnectedBefore = hasConnectedOnce.getAndSet(true)
            _connectionState.value = RealtimeConnectionState.CONNECTED
            if (wasConnectedBefore) {
              _reconnectedEvents.tryEmit(Unit)
            }
          } else {
            _connectionState.value = RealtimeConnectionState.ERROR
          }
        }
      }

      "postgres_changes" -> {
        val data = payload.optJSONObject("data")
        val table = data?.optString("table").orEmpty().ifBlank { payload.optString("table") }
        val record = data?.optJSONObject("record") ?: payload.optJSONObject("record") ?: return
        when (table) {
          "private_chat_requests" -> {
            parsePrivateChatRequestJson(record)?.let { req ->
              if (req.senderUid == currentUid || req.recipientUid == currentUid) {
                _requestEvents.tryEmit(req)
              }
            }
          }
          "chat_notifications" -> {
            parseChatNotificationJson(record)?.let { notif ->
              if (notif.recipientUid == currentUid) {
                _notificationEvents.tryEmit(notif)
              }
            }
          }
          "private_member_messages" -> {
            parsePrivateMemberMessageJson(record, currentUid)?.let { msg ->
              _privateMessageEvents.tryEmit(msg)
            }
          }
        }
      }

      "phx_error", "phx_close" -> {
        if (frameTopic == topic) {
          handleSocketDrop(webSocket)
        }
      }
    }
  }

  private fun startHeartbeat(socket: WebSocket) {
    heartbeatJob?.cancel()
    heartbeatJob =
      scope.launch {
        while (isActive && !closed.get() && activeSocket === socket) {
          delay(25_000L)
          val hb =
            JSONObject()
              .put("topic", "phoenix")
              .put("event", "heartbeat")
              .put("payload", JSONObject())
              .put("ref", nextRef())
          if (!socket.send(hb.toString())) break
        }
      }
  }

  private fun handleSocketDrop(socket: WebSocket) {
    if (closed.get() || activeSocket !== socket) return
    heartbeatJob?.cancel()
    activeSocket = null
    scheduleReconnect()
  }

  private fun scheduleReconnect() {
    if (closed.get()) return
    reconnectJob?.cancel()
    val attempt = reconnectAttempts.incrementAndGet()
    val backoffMs = (1_500L * (1L shl (attempt - 1).coerceAtMost(4))).coerceAtMost(20_000L)
    _connectionState.value = RealtimeConnectionState.RECONNECTING
    reconnectJob =
      scope.launch {
        delay(backoffMs)
        if (!closed.get()) {
          connectInternal(isReconnect = true)
        }
      }
  }

  override fun close() {
    if (!closed.compareAndSet(false, true)) return
    heartbeatJob?.cancel()
    reconnectJob?.cancel()
    val socket = activeSocket
    activeSocket = null
    if (socket != null) {
      runCatching {
        val leave =
          JSONObject()
            .put("topic", topic)
            .put("event", "phx_leave")
            .put("payload", JSONObject())
            .put("ref", nextRef())
        socket.send(leave.toString())
        socket.close(1000, "client_leave")
      }
    }
    _connectionState.value = RealtimeConnectionState.DISCONNECTED
    scope.cancel()
    client.dispatcher.executorService.shutdown()
  }

  private fun nextRef(): String = refCounter.getAndIncrement().toString()
}

internal fun buildRealtimeWebSocketUrl(rawBaseUrl: String, rawAnonKey: String): String? {
  val cleanBase = rawBaseUrl.trim().trim('"', '\'').trim().trimEnd('/')
  val cleanKey = rawAnonKey.trim().trim('"', '\'').trim()
  if (
    cleanBase.isBlank() ||
    cleanKey.isBlank() ||
    cleanBase == "YOUR_SUPABASE_URL" ||
    cleanKey == "YOUR_SUPABASE_ANON_KEY"
  ) {
    return null
  }
  val withScheme = if ("://" in cleanBase) cleanBase else "https://$cleanBase"
  val httpUrl = withScheme.toHttpUrlOrNull() ?: return null
  val realtimeHttp =
    httpUrl
      .newBuilder()
      .addPathSegments("realtime/v1/websocket")
      .addQueryParameter("apikey", cleanKey)
      .addQueryParameter("vsn", "1.0.0")
      .build()
      .toString()
  return when {
    realtimeHttp.startsWith("https://") -> "wss://" + realtimeHttp.removePrefix("https://")
    realtimeHttp.startsWith("http://") -> "ws://" + realtimeHttp.removePrefix("http://")
    else -> null
  }
}

internal fun parsePublicChatMessageJson(obj: JSONObject): PublicChatMessage? {
  val id = obj.optCleanString("id")
  val body = obj.optCleanString("body")
  val displayName = obj.optCleanString("display_name")
  if (id.isEmpty() || body.isEmpty() || displayName.isEmpty()) return null
  val senderType = PublicChatSenderType.fromRaw(obj.optCleanString("sender_type"))
  val senderUid = obj.optCleanString("sender_uid").ifEmpty { null }
  val guestSessionId = obj.optCleanString("guest_session_id").ifEmpty { null }
  val avatarUrl = PublicChatValidators.sanitizeAvatarUrl(obj.optCleanString("avatar_url"))
  val colorKey = ChatColorOption.fromKey(obj.optCleanString("color_key")).key
  val createdAt = obj.optCleanString("created_at")
  val clientNonce = obj.optCleanString("client_nonce").ifEmpty { null }
  return PublicChatMessage(
    id = id,
    senderType = senderType,
    senderUid = senderUid,
    guestSessionId = guestSessionId,
    displayName = displayName,
    avatarUrl = avatarUrl,
    colorKey = colorKey,
    body = body,
    createdAt = createdAt,
    clientNonce = clientNonce,
  )
}

internal fun parsePrivateMemberMessageJson(
  obj: JSONObject,
  currentUid: String,
): PrivateMemberMessage? {
  val id = obj.optCleanString("id")
  val conversationId = obj.optCleanString("conversation_id")
  val senderUid = obj.optCleanString("sender_uid")
  val recipientUid = obj.optCleanString("recipient_uid")
  val body = obj.optCleanString("body")
  if (id.isEmpty() || conversationId.isEmpty() || senderUid.isEmpty() || body.isEmpty()) return null
  if (senderUid != currentUid && recipientUid != currentUid) return null
  return PrivateMemberMessage(
    id = id,
    conversationId = conversationId,
    senderUid = senderUid,
    recipientUid = recipientUid,
    senderColorKey = ChatColorOption.fromKey(obj.optCleanString("sender_color_key")).key,
    body = body,
    createdAt = obj.optCleanString("created_at"),
    isFromCurrentUser = senderUid == currentUid,
    isRead = obj.optBoolean("is_read", false),
    readAt = obj.optCleanString("read_at").ifEmpty { null },
    clientNonce = obj.optCleanString("client_nonce").ifEmpty { null },
  )
}

internal fun parsePrivateChatRequestJson(obj: JSONObject): PrivateChatRequest? {
  val id = obj.optCleanString("id")
  val senderUid = obj.optCleanString("sender_uid")
  val recipientUid = obj.optCleanString("recipient_uid")
  if (id.isEmpty() || senderUid.isEmpty() || recipientUid.isEmpty()) return null
  return PrivateChatRequest(
    id = id,
    senderUid = senderUid,
    recipientUid = recipientUid,
    senderName = obj.optCleanString("sender_name").ifBlank { "عضو" },
    senderAvatarUrl = PublicChatValidators.sanitizeAvatarUrl(obj.optCleanString("sender_avatar")),
    senderColorKey = ChatColorOption.fromKey(obj.optCleanString("sender_color_key")).key,
    recipientName = obj.optCleanString("recipient_name").ifBlank { "عضو" },
    recipientAvatarUrl = PublicChatValidators.sanitizeAvatarUrl(obj.optCleanString("recipient_avatar")),
    recipientColorKey = ChatColorOption.fromKey(obj.optCleanString("recipient_color_key")).key,
    status = PrivateChatRequestStatus.fromRaw(obj.optCleanString("status")),
    conversationId = obj.optCleanString("conversation_id").ifEmpty { null },
    createdAt = obj.optCleanString("created_at"),
    respondedAt = obj.optCleanString("responded_at").ifEmpty { null },
  )
}

internal fun parseChatNotificationJson(obj: JSONObject): ChatNotificationItem? {
  val id = obj.optCleanString("id")
  val recipientUid = obj.optCleanString("recipient_uid")
  if (id.isEmpty() || recipientUid.isEmpty()) return null
  return ChatNotificationItem(
    id = id,
    recipientUid = recipientUid,
    actorUid = obj.optCleanString("actor_uid"),
    actorName = obj.optCleanString("actor_name").ifBlank { "عضو" },
    kind = obj.optCleanString("kind"),
    title = obj.optCleanString("title"),
    body = obj.optCleanString("body"),
    requestId = obj.optCleanString("request_id").ifEmpty { null },
    conversationId = obj.optCleanString("conversation_id").ifEmpty { null },
    isRead = obj.optBoolean("is_read", false),
    createdAt = obj.optCleanString("created_at"),
  )
}

internal fun JSONObject.optCleanString(key: String): String =
  if (isNull(key)) "" else optString(key, "").trim()
