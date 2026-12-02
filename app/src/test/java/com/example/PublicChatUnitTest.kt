package com.example

import com.example.publicchat.ChatColorOption
import com.example.publicchat.ChatNotificationItem
import com.example.publicchat.GuestChatSession
import com.example.publicchat.GuestSessionStore
import com.example.publicchat.MemberChatSettings
import com.example.publicchat.NicknameValidationResult
import com.example.publicchat.OnlineChatMember
import com.example.publicchat.PrivateChatRealtimeHandle
import com.example.publicchat.PrivateChatRequest
import com.example.publicchat.PrivateChatRequestStatus
import com.example.publicchat.PrivateMemberConversation
import com.example.publicchat.PrivateMemberMessage
import com.example.publicchat.PublicChatMessage
import com.example.publicchat.PublicChatParticipant
import com.example.publicchat.PublicChatRealtimeHandle
import com.example.publicchat.PublicChatRepository
import com.example.publicchat.PublicChatSenderType
import com.example.publicchat.PublicChatValidators
import com.example.publicchat.PublicChatViewModel
import com.example.publicchat.FirebaseAuthTokenProvider
import com.example.publicchat.RealtimeConnectionState
import com.example.publicchat.RegisteredChatIdentity
import com.example.publicchat.ResolvedFirebaseAuthToken
import com.example.publicchat.SupabasePublicChatRealtimeSession
import com.example.publicchat.SupabasePublicChatRepository
import com.example.publicchat.UploadedGuestAvatar
import com.example.publicchat.UserPrivateInboxRealtimeHandle
import com.sun.net.httpserver.HttpServer
import java.io.IOException
import java.net.InetSocketAddress
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class InMemoryGuestSessionStore(
  initial: GuestChatSession? = null,
) : GuestSessionStore {
  var stored: GuestChatSession? = initial
  var draftCounter: Int = 0

  override fun loadGuestSession(): GuestChatSession? = stored

  override fun saveGuestSession(session: GuestChatSession) {
    stored = session
  }

  override fun clearGuestSession() {
    stored = null
  }

  override fun createDraftSession(
    nickname: String,
    avatarUrl: String?,
    avatarStoragePath: String?,
    colorKey: String,
  ): GuestChatSession {
    draftCounter += 1
    return GuestChatSession(
      sessionId = "guest-session-$draftCounter",
      sessionToken = "tok_${draftCounter}_${"a".repeat(32)}",
      nickname = PublicChatValidators.normalizeNickname(nickname),
      avatarUrl = avatarUrl,
      avatarStoragePath = avatarStoragePath,
      colorKey = ChatColorOption.fromKey(colorKey).key,
    )
  }
}

private class FakePublicRealtimeHandle(
  var presenceKey: String,
  var senderType: PublicChatSenderType,
  initialActiveMember: OnlineChatMember? = null,
) : PublicChatRealtimeHandle {
  val connectionFlow = MutableStateFlow(RealtimeConnectionState.CONNECTED)
  val onlineCountFlow = MutableStateFlow<Int?>(null)
  val onlineMembersFlow = MutableStateFlow<List<OnlineChatMember>>(emptyList())
  val incomingFlow = MutableSharedFlow<PublicChatMessage>(extraBufferCapacity = 64)
  val reconnectFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  var closed: Boolean = false
  val trackedMembers = mutableListOf<OnlineChatMember>()
  var untrackCount: Int = 0
  var activeTrackedMember: OnlineChatMember? = initialActiveMember

  init {
    if (initialActiveMember != null) {
      trackedMembers += initialActiveMember
    }
  }

  override val connectionState: StateFlow<RealtimeConnectionState> = connectionFlow.asStateFlow()
  override val onlineCount: StateFlow<Int?> = onlineCountFlow.asStateFlow()
  override val onlineMembers: StateFlow<List<OnlineChatMember>> = onlineMembersFlow.asStateFlow()
  override val incomingPublicMessages: SharedFlow<PublicChatMessage> = incomingFlow.asSharedFlow()
  override val reconnectedEvents: SharedFlow<Unit> = reconnectFlow.asSharedFlow()

  override fun updatePresenceIdentity(presenceKey: String, senderType: PublicChatSenderType) {
    this.presenceKey = presenceKey
    this.senderType = senderType
  }

  override fun trackActiveMember(member: OnlineChatMember) {
    activeTrackedMember = member
    trackedMembers += member
  }

  override fun untrackActiveMember() {
    activeTrackedMember = null
    untrackCount += 1
  }

  override fun close() {
    closed = true
    connectionFlow.value = RealtimeConnectionState.DISCONNECTED
  }
}

private class FakePrivateRealtimeHandle(
  val conversationId: String,
  val currentUid: String,
) : PrivateChatRealtimeHandle {
  val connectionFlow = MutableStateFlow(RealtimeConnectionState.CONNECTED)
  val incomingFlow = MutableSharedFlow<PrivateMemberMessage>(extraBufferCapacity = 64)
  val reconnectFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  var closed: Boolean = false

  override val connectionState: StateFlow<RealtimeConnectionState> = connectionFlow.asStateFlow()
  override val incomingPrivateMessages: SharedFlow<PrivateMemberMessage> = incomingFlow.asSharedFlow()
  override val reconnectedEvents: SharedFlow<Unit> = reconnectFlow.asSharedFlow()

  override fun close() {
    closed = true
    connectionFlow.value = RealtimeConnectionState.DISCONNECTED
  }
}

private class FakeUserInboxRealtimeHandle(
  val currentUid: String,
) : UserPrivateInboxRealtimeHandle {
  val connectionFlow = MutableStateFlow(RealtimeConnectionState.CONNECTED)
  val requestsFlow = MutableSharedFlow<PrivateChatRequest>(extraBufferCapacity = 32)
  val notificationsFlow = MutableSharedFlow<ChatNotificationItem>(extraBufferCapacity = 32)
  val privateMessagesFlow = MutableSharedFlow<PrivateMemberMessage>(extraBufferCapacity = 64)
  val reconnectFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  var closed: Boolean = false

  override val connectionState: StateFlow<RealtimeConnectionState> = connectionFlow.asStateFlow()
  override val requestEvents: SharedFlow<PrivateChatRequest> = requestsFlow.asSharedFlow()
  override val notificationEvents: SharedFlow<ChatNotificationItem> = notificationsFlow.asSharedFlow()
  override val privateMessageEvents: SharedFlow<PrivateMemberMessage> = privateMessagesFlow.asSharedFlow()
  override val reconnectedEvents: SharedFlow<Unit> = reconnectFlow.asSharedFlow()

  override fun close() {
    closed = true
    connectionFlow.value = RealtimeConnectionState.DISCONNECTED
  }
}

private class FakePublicChatRepository(
  initialPublicMessages: List<PublicChatMessage> = emptyList(),
) : PublicChatRepository {
  val publicMessages = initialPublicMessages.toMutableList()
  val guestSessions = linkedMapOf<String, GuestChatSession>()
  val memberSettingsByUid = linkedMapOf<String, MemberChatSettings>()
  val privateRequests = linkedMapOf<String, PrivateChatRequest>()
  val privateConversations = linkedMapOf<String, PrivateMemberConversation>()
  val privateMessagesByConv = linkedMapOf<String, MutableList<PrivateMemberMessage>>()
  val markReadCalls = mutableListOf<String>()

  val openedPublicHandles = mutableListOf<FakePublicRealtimeHandle>()
  val openedPrivateHandles = mutableListOf<FakePrivateRealtimeHandle>()
  val openedInboxHandles = mutableListOf<FakeUserInboxRealtimeHandle>()

  var activeCallerUid: String? = null
  var idCounter = 100
  var failNextMarkRead: Boolean = false

  override suspend fun fetchRecentPublicMessages(
    limit: Int,
    beforeCreatedAt: String?,
  ): Result<List<PublicChatMessage>> {
    val filtered =
      if (beforeCreatedAt == null) {
        publicMessages.sortedBy { it.createdAt }.takeLast(limit)
      } else {
        publicMessages.filter { it.createdAt < beforeCreatedAt }.sortedBy { it.createdAt }.takeLast(limit)
      }
    return Result.success(filtered)
  }

  override suspend fun uploadGuestAvatar(
    sessionId: String,
    localPhotoUri: String,
  ): Result<UploadedGuestAvatar> {
    if (localPhotoUri.isBlank()) {
      return Result.failure(IllegalArgumentException("ملف الصورة غير صالح."))
    }
    val storagePath = "chat-guests/$sessionId/avatar.jpg"
    return Result.success(
      UploadedGuestAvatar(
        publicUrl = "https://cdn.example.com/storage/v1/object/public/public-assets/$storagePath",
        storagePath = storagePath,
      ),
    )
  }

  override suspend fun registerOrUpdateGuestSession(session: GuestChatSession): Result<GuestChatSession> {
    guestSessions[session.sessionId] = session
    return Result.success(session)
  }

  override suspend fun fetchOrUpdateMemberChatSettings(
    displayName: String?,
    colorKey: String?,
    avatarUrl: String?,
    expectedUid: String?,
  ): Result<MemberChatSettings> {
    val uid = activeCallerUid ?: expectedUid ?: return Result.failure(IllegalStateException("يرجى تسجيل الدخول بحسابك لحفظ إعدادات الدردشة."))
    if (!expectedUid.isNullOrBlank() && activeCallerUid != null && expectedUid != activeCallerUid) {
      return Result.failure(IllegalStateException("تغيّرت جلسة الحساب الحالية، يرجى إعادة فتح الدردشة والمحاولة مجدداً."))
    }
    val existing = memberSettingsByUid[uid]
    val nextColor =
      if (colorKey != null) {
        if (!ChatColorOption.isAllowedKey(colorKey)) {
          return Result.failure(IllegalArgumentException("لون غير معتمد."))
        }
        colorKey
      } else {
        existing?.colorKey ?: ChatColorOption.Default.key
      }
    val nextDisplayName =
      displayName?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.displayName
    val next =
      MemberChatSettings(
        userUid = uid,
        displayName = nextDisplayName,
        colorKey = nextColor,
        avatarUrl = avatarUrl ?: existing?.avatarUrl,
      )
    memberSettingsByUid[uid] = next
    return Result.success(next)
  }

  override suspend fun sendPublicMessageAsGuest(
    session: GuestChatSession,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage> {
    val existing = publicMessages.firstOrNull { it.clientNonce == clientNonce }
    if (existing != null) return Result.success(existing)
    idCounter += 1
    val sec = idCounter.toString().padStart(4, '0')
    val msg =
      PublicChatMessage(
        id = "pub_$idCounter",
        senderType = PublicChatSenderType.GUEST,
        senderUid = null,
        guestSessionId = session.sessionId,
        displayName = session.nickname,
        avatarUrl = session.avatarUrl,
        colorKey = session.colorKey,
        body = body,
        createdAt = "2026-12-01T12:$sec",
        clientNonce = clientNonce,
      )
    publicMessages += msg
    // Enforce server-side strict 40-message public retention cap
    while (publicMessages.size > PublicChatValidators.MAX_RETENTION_MESSAGES) {
      publicMessages.removeAt(0)
    }
    return Result.success(msg)
  }

  override suspend fun sendPublicMessageAsMember(
    identity: RegisteredChatIdentity,
    displayName: String,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage> {
    if (activeCallerUid != null && activeCallerUid != identity.uid) {
      return Result.failure(IllegalStateException("تغيّرت جلسة الحساب الحالية، يرجى إعادة فتح الدردشة والمحاولة مجدداً."))
    }
    val existing = publicMessages.firstOrNull { it.clientNonce == clientNonce }
    if (existing != null) return Result.success(existing)
    idCounter += 1
    val sec = idCounter.toString().padStart(4, '0')
    val saved = memberSettingsByUid[identity.uid]
    val effectiveName = saved?.displayName?.takeIf { it.isNotBlank() } ?: displayName
    val colorKey = saved?.colorKey ?: identity.colorKey
    val msg =
      PublicChatMessage(
        id = "pub_$idCounter",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = identity.uid,
        guestSessionId = null,
        displayName = effectiveName,
        avatarUrl = identity.avatarUrl,
        colorKey = colorKey,
        body = body,
        createdAt = "2026-12-01T12:$sec",
        clientNonce = clientNonce,
      )
    publicMessages += msg
    while (publicMessages.size > PublicChatValidators.MAX_RETENTION_MESSAGES) {
      publicMessages.removeAt(0)
    }
    return Result.success(msg)
  }

  override suspend fun createPrivateChatRequest(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateChatRequest> {
    val partnerUid = partner.senderUid ?: return Result.failure(IllegalArgumentException("Partner has no uid"))
    if (partnerUid == currentIdentity.uid) {
      return Result.failure(IllegalArgumentException("Cannot message yourself"))
    }
    // Prevent duplicate pending request between the same pair
    val existingPending =
      privateRequests.values.firstOrNull {
        it.status == PrivateChatRequestStatus.PENDING &&
          ((it.senderUid == currentIdentity.uid && it.recipientUid == partnerUid) ||
            (it.senderUid == partnerUid && it.recipientUid == currentIdentity.uid))
      }
    if (existingPending != null) {
      return Result.success(existingPending)
    }
    idCounter += 1
    val req =
      PrivateChatRequest(
        id = "req_$idCounter",
        senderUid = currentIdentity.uid,
        recipientUid = partnerUid,
        senderName = currentIdentity.displayName,
        senderAvatarUrl = currentIdentity.avatarUrl,
        senderColorKey = currentIdentity.colorKey,
        recipientName = partner.displayName,
        recipientAvatarUrl = partner.avatarUrl,
        recipientColorKey = partner.colorKey,
        status = PrivateChatRequestStatus.PENDING,
        createdAt = "2026-12-01T12:05:$idCounter",
      )
    privateRequests[req.id] = req
    return Result.success(req)
  }

  override suspend fun respondPrivateChatRequest(
    requestId: String,
    accept: Boolean,
  ): Result<PrivateChatRequest> {
    val req = privateRequests[requestId] ?: return Result.failure(IllegalStateException("Request not found"))
    val caller = activeCallerUid
    if (caller != null && caller != req.recipientUid) {
      return Result.failure(SecurityException("Only original recipient can respond"))
    }
    if (req.status != PrivateChatRequestStatus.PENDING) {
      return Result.failure(IllegalStateException("Request already decided"))
    }
    val updated =
      if (accept) {
        val (low, high) =
          if (req.senderUid < req.recipientUid) req.senderUid to req.recipientUid else req.recipientUid to req.senderUid
        val key = "$low::$high"
        val conv =
          privateConversations.getOrPut(key) {
            PrivateMemberConversation(
              id = "conv_${privateConversations.size + 1}",
              participantAUid = low,
              participantBUid = high,
              partnerUid = req.senderUid,
              partnerName = req.senderName,
              partnerAvatarUrl = req.senderAvatarUrl,
              partnerColorKey = req.senderColorKey,
              lastMessagePreview = "",
              lastMessageAt = "2026-12-01T12:06:00Z",
              unreadCount = 0,
            )
          }
        req.copy(
          status = PrivateChatRequestStatus.ACCEPTED,
          conversationId = conv.id,
          respondedAt = "2026-12-01T12:06:00Z",
        )
      } else {
        req.copy(
          status = PrivateChatRequestStatus.REJECTED,
          respondedAt = "2026-12-01T12:06:00Z",
        )
      }
    privateRequests[requestId] = updated
    return Result.success(updated)
  }

  override suspend fun fetchPrivateChatRequests(currentUid: String): Result<List<PrivateChatRequest>> {
    return Result.success(
      privateRequests.values
        .filter { it.senderUid == currentUid || it.recipientUid == currentUid }
        .sortedByDescending { it.createdAt },
    )
  }

  override suspend fun fetchPrivateInbox(currentUid: String): Result<List<PrivateMemberConversation>> {
    val list =
      privateConversations.values
        .filter { it.participantAUid == currentUid || it.participantBUid == currentUid }
        .map { conv ->
          val msgs = privateMessagesByConv[conv.id].orEmpty()
          val unread = msgs.count { it.recipientUid == currentUid && !it.isRead }
          val partnerUid = if (conv.participantAUid == currentUid) conv.participantBUid else conv.participantAUid
          conv.copy(
            partnerUid = partnerUid,
            unreadCount = unread,
            lastMessagePreview = msgs.lastOrNull()?.body ?: conv.lastMessagePreview,
            lastMessageAt = msgs.lastOrNull()?.createdAt ?: conv.lastMessageAt,
          )
        }
        .sortedByDescending { it.lastMessageAt }
    return Result.success(list)
  }

  override suspend fun markPrivateConversationRead(conversationId: String): Result<Int> {
    if (failNextMarkRead) {
      failNextMarkRead = false
      return Result.failure(IllegalStateException("Network error during mark read"))
    }
    markReadCalls += conversationId
    val caller = activeCallerUid
    val list = privateMessagesByConv[conversationId] ?: return Result.success(0)
    var count = 0
    for (i in list.indices) {
      val m = list[i]
      if (!m.isRead && (caller == null || m.recipientUid == caller)) {
        list[i] = m.copy(isRead = true, readAt = "2026-12-01T12:20:00Z")
        count += 1
      }
    }
    return Result.success(count)
  }

  override suspend fun openOrCreatePrivateConversation(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateMemberConversation> {
    val partnerUid = partner.senderUid ?: return Result.failure(IllegalArgumentException("Partner has no uid"))
    val (low, high) =
      if (currentIdentity.uid < partnerUid) currentIdentity.uid to partnerUid else partnerUid to currentIdentity.uid
    val key = "$low::$high"
    val conv =
      privateConversations.getOrPut(key) {
        PrivateMemberConversation(
          id = "conv_${privateConversations.size + 1}",
          participantAUid = low,
          participantBUid = high,
          partnerUid = partnerUid,
          partnerName = partner.displayName,
          partnerAvatarUrl = partner.avatarUrl,
          partnerColorKey = partner.colorKey,
          lastMessagePreview = "",
          lastMessageAt = "2026-12-01T12:05:00Z",
        )
      }
    return Result.success(conv)
  }

  override suspend fun fetchPrivateMemberMessages(
    conversationId: String,
    currentUid: String,
    limit: Int,
    beforeCreatedAt: String?,
  ): Result<List<PrivateMemberMessage>> {
    val conv = privateConversations.values.firstOrNull { it.id == conversationId }
      ?: return Result.failure(IllegalStateException("Conversation not found"))
    if (conv.participantAUid != currentUid && conv.participantBUid != currentUid) {
      return Result.failure(SecurityException("Not a participant"))
    }
    val list =
      privateMessagesByConv[conversationId].orEmpty().map {
        it.copy(isFromCurrentUser = it.senderUid == currentUid)
      }
    val filtered =
      if (beforeCreatedAt == null) {
        list.sortedBy { it.createdAt }.takeLast(limit)
      } else {
        list.filter { it.createdAt < beforeCreatedAt }.sortedBy { it.createdAt }.takeLast(limit)
      }
    return Result.success(filtered)
  }

  override suspend fun sendPrivateMemberMessage(
    conversationId: String,
    currentUid: String,
    body: String,
    clientNonce: String,
  ): Result<PrivateMemberMessage> {
    val conv = privateConversations.values.firstOrNull { it.id == conversationId }
      ?: return Result.failure(IllegalStateException("Conversation not found"))
    if (conv.participantAUid != currentUid && conv.participantBUid != currentUid) {
      return Result.failure(SecurityException("Not a participant"))
    }
    val recipientUid = if (conv.participantAUid == currentUid) conv.participantBUid else conv.participantAUid
    val list = privateMessagesByConv.getOrPut(conversationId) { mutableListOf() }
    val existing = list.firstOrNull { it.clientNonce == clientNonce }
    if (existing != null) return Result.success(existing)
    idCounter += 1
    val seq = idCounter.toString().padStart(4, '0')
    val colorKey = memberSettingsByUid[currentUid]?.colorKey ?: ChatColorOption.Default.key
    val msg =
      PrivateMemberMessage(
        id = "priv_$idCounter",
        conversationId = conversationId,
        senderUid = currentUid,
        recipientUid = recipientUid,
        senderColorKey = colorKey,
        body = body,
        createdAt = "2026-12-01T13:$seq",
        isFromCurrentUser = true,
        isRead = false,
        clientNonce = clientNonce,
      )
    list += msg
    // Enforce strict independent per-conversation 40-message retention cap
    while (list.size > PublicChatValidators.MAX_RETENTION_MESSAGES) {
      list.removeAt(0)
    }
    return Result.success(msg)
  }

  override fun openPublicRealtime(
    presenceKey: String,
    senderType: PublicChatSenderType,
    initialActiveMember: OnlineChatMember?,
  ): PublicChatRealtimeHandle {
    val handle = FakePublicRealtimeHandle(presenceKey, senderType, initialActiveMember)
    openedPublicHandles += handle
    return handle
  }

  override fun openPrivateRealtime(
    conversationId: String,
    currentUid: String,
  ): PrivateChatRealtimeHandle {
    val handle = FakePrivateRealtimeHandle(conversationId, currentUid)
    openedPrivateHandles += handle
    return handle
  }

  override fun openUserInboxRealtime(currentUid: String): UserPrivateInboxRealtimeHandle {
    val handle = FakeUserInboxRealtimeHandle(currentUid)
    openedInboxHandles += handle
    return handle
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PublicChatUnitTest {
  private val testDispatcher = StandardTestDispatcher()
  private var currentTimeMs = 1_700_000_000_000L

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    currentTimeMs = 1_700_000_000_000L
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun seedMessages(): List<PublicChatMessage> =
    listOf(
      PublicChatMessage(
        id = "m1",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        guestSessionId = null,
        displayName = "نورة",
        avatarUrl = "https://example.com/noura.png",
        colorKey = ChatColorOption.PINK.key,
        body = "السلام عليكم، أهلاً بالجميع",
        createdAt = "2026-12-01T10:00:00Z",
      ),
      PublicChatMessage(
        id = "m2",
        senderType = PublicChatSenderType.GUEST,
        senderUid = null,
        guestSessionId = "guest_other",
        displayName = "زائر_لطيف",
        avatarUrl = "https://example.com/guest.jpg",
        colorKey = ChatColorOption.GOLD.key,
        body = "وعليكم السلام",
        createdAt = "2026-12-01T10:01:00Z",
      ),
    )

  // Check 1 & 7: Preview works read-only without login, AND preview viewers are NEVER tracked as active online members
  @Test
  fun `preview works read-only without login and preview viewers are never tracked in active online presence`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      val store = InMemoryGuestSessionStore()
      val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm.setForegroundActive(true)
      advanceUntilIdle()

      val state = vm.uiState.value
      assertFalse(state.isInitialLoading)
      assertFalse(state.isRegisteredUser)
      assertEquals(2, state.messages.size)
      assertEquals(2, state.previewMessages.size)
      assertNull(state.onlineCount) // Never shows fake count before presence sync

      // Preview viewer opened realtime listener ONLY to receive live messages, NOT tracked as active room member!
      val handle = repo.openedPublicHandles.last()
      assertNull(handle.activeTrackedMember)
      assertTrue(handle.trackedMembers.isEmpty())
    }

  // Check 2 & 6: Nickname + color palette allowlist validation
  @Test
  fun `validators block invalid nicknames and unapproved arbitrary colors`() {
    assertTrue(PublicChatValidators.validateNickname("   ") is NicknameValidationResult.Invalid)
    assertTrue(PublicChatValidators.validateNickname("أ") is NicknameValidationResult.Invalid)
    assertTrue(PublicChatValidators.validateNickname("الأدمن") is NicknameValidationResult.Invalid)
    assertTrue(PublicChatValidators.validateNickname("Admin Support") is NicknameValidationResult.Invalid)
    assertTrue(PublicChatValidators.validateNickname("test@example.com") is NicknameValidationResult.Invalid)
    assertTrue(PublicChatValidators.validateNickname("https://spam.com") is NicknameValidationResult.Invalid)
    assertTrue(PublicChatValidators.validateNickname("porn_account") is NicknameValidationResult.Invalid)
    assertTrue(
      PublicChatValidators.validateNickname("نورة", existingOtherNames = listOf("نورة"))
        is NicknameValidationResult.Invalid,
    )
    val valid = PublicChatValidators.validateNickname("  فارس الرياض  ", existingOtherNames = listOf("نورة"))
    assertTrue(valid is NicknameValidationResult.Valid)
    assertEquals("فارس الرياض", (valid as NicknameValidationResult.Valid).normalized)

    // Curated 10-color allowlist rejects arbitrary hex / invalid strings
    assertEquals(10, ChatColorOption.entries.size)
    assertTrue(ChatColorOption.isAllowedKey("purple"))
    assertTrue(ChatColorOption.isAllowedKey("gold"))
    assertFalse(ChatColorOption.isAllowedKey("#FF00FF"))
    assertFalse(ChatColorOption.isAllowedKey("javascript:alert(1)"))
    assertEquals(ChatColorOption.Default, ChatColorOption.fromKey("#000000"))
  }

  // Check 2, 3, 4, 7: Guest requires nickname + phone avatar + color, gets tracked on enter & untracked on leave, and new app session requires fresh entry
  @Test
  fun `guest requires nickname avatar and color, is tracked only inside room, and new session never restores guest data`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      val sessionOneStore = InMemoryGuestSessionStore()
      val vm1 = PublicChatViewModel(repo, sessionOneStore, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm1.setForegroundActive(true)
      advanceUntilIdle()

      vm1.onEnterPublicChatClicked()
      assertTrue(vm1.uiState.value.isNicknameDialogOpen)

      // Empty nickname blocked
      vm1.updateNicknameInput("   ")
      vm1.confirmNicknameAndEnterChat()
      assertNotNull(vm1.uiState.value.nicknameError)
      assertFalse(vm1.uiState.value.isPublicChatOpen)

      // Valid nickname WITHOUT phone avatar -> blocked!
      vm1.updateNicknameInput("فارس")
      vm1.updateSelectedColor(ChatColorOption.PURPLE)
      vm1.confirmNicknameAndEnterChat()
      assertNotNull(vm1.uiState.value.nicknameError)
      assertFalse(vm1.uiState.value.isPublicChatOpen)

      // Pick phone avatar + confirm -> uploads avatar, enters room, tracks presence with full metadata!
      vm1.updateGuestAvatarLocalUri("content://media/external/images/42")
      vm1.confirmNicknameAndEnterChat()
      advanceUntilIdle()

      assertFalse(vm1.uiState.value.isNicknameDialogOpen)
      assertTrue(vm1.uiState.value.isPublicChatOpen)
      assertTrue(vm1.uiState.value.isGuestReminderVisible)
      assertEquals("فارس", vm1.uiState.value.guestSession?.nickname)
      assertEquals(ChatColorOption.PURPLE.key, vm1.uiState.value.guestSession?.colorKey)
      assertTrue(vm1.uiState.value.guestSession?.avatarUrl?.contains("chat-guests/") == true)

      val handle = repo.openedPublicHandles.last()
      assertNotNull(handle.activeTrackedMember)
      assertEquals("فارس", handle.activeTrackedMember?.displayName)
      assertEquals(ChatColorOption.PURPLE.key, handle.activeTrackedMember?.colorKey)
      assertEquals(PublicChatSenderType.GUEST, handle.activeTrackedMember?.senderType)

      // Guest sends message with chosen color & avatar, echo deduplicated
      var onSentCalled = false
      vm1.sendPublicMessage("مرحباً بالجميع") { onSentCalled = true }
      advanceUntilIdle()
      assertTrue(onSentCalled)
      val sent = vm1.uiState.value.messages.last()
      assertEquals(ChatColorOption.PURPLE.key, sent.colorKey)
      assertEquals(vm1.uiState.value.guestSession?.avatarUrl, sent.avatarUrl)

      handle.incomingFlow.emit(sent)
      advanceUntilIdle()
      assertEquals(3, vm1.uiState.value.messages.size)

      // Dismissing guest reminder hides it cleanly
      vm1.dismissGuestReminder()
      assertFalse(vm1.uiState.value.isGuestReminderVisible)

      // Opening and closing Online Members sheet NEVER exits the chat session or untracks presence
      vm1.openOnlineMembersSheet()
      assertTrue(vm1.uiState.value.isOnlineMembersSheetOpen)
      vm1.closeOnlineMembersSheet()
      assertFalse(vm1.uiState.value.isOnlineMembersSheetOpen)
      assertTrue(vm1.uiState.value.isPublicChatOpen)
      assertNotNull(handle.activeTrackedMember)

      // Leaving public chat untracks active presence
      vm1.closePublicChat()
      assertFalse(vm1.uiState.value.isPublicChatOpen)
      assertNull(handle.activeTrackedMember)
      assertEquals(1, handle.untrackCount)

      // New app session (fresh in-memory store): guest is NOT restored and must re-enter nickname + avatar + color
      val sessionTwoStore = InMemoryGuestSessionStore()
      val vm2 = PublicChatViewModel(repo, sessionTwoStore, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      advanceUntilIdle()
      assertNull(vm2.uiState.value.guestSession)
      vm2.onEnterPublicChatClicked()
      assertTrue(vm2.uiState.value.isNicknameDialogOpen)
      assertEquals("", vm2.uiState.value.nicknameInput)
      assertNull(vm2.uiState.value.guestAvatarLocalUri)
    }

  // Check 5 & 6: Registered user enters directly, restores saved avatar & color, and persists updated color
  @Test
  fun `registered user enters directly restores saved color and updates persistent chat color`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    repo.activeCallerUid = "uid_faisal"
    repo.memberSettingsByUid["uid_faisal"] =
      MemberChatSettings(
        userUid = "uid_faisal",
        colorKey = ChatColorOption.GREEN.key,
        avatarUrl = "https://example.com/faisal.png",
      )
    val store = InMemoryGuestSessionStore()
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vm.setForegroundActive(true)
    vm.onAuthSessionChanged(
      RegisteredChatIdentity(
        uid = "uid_faisal",
        displayName = "فيصل",
        avatarUrl = "https://example.com/faisal.png",
      ),
    )
    advanceUntilIdle()

    // Saved color restored automatically from server
    assertEquals(ChatColorOption.GREEN.key, vm.uiState.value.memberColorKey)

    // Registered user enters directly WITHOUT guest dialog
    vm.onEnterPublicChatClicked()
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isNicknameDialogOpen)
    assertTrue(vm.uiState.value.isPublicChatOpen)
    assertEquals("فيصل", vm.uiState.value.activeDisplayName)

    // Send public message -> uses restored GREEN color & real avatar
    vm.sendPublicMessage("مساء الخير")
    advanceUntilIdle()
    val firstSent = vm.uiState.value.messages.last()
    assertEquals(PublicChatSenderType.REGISTERED, firstSent.senderType)
    assertEquals("uid_faisal", firstSent.senderUid)
    assertEquals(ChatColorOption.GREEN.key, firstSent.colorKey)
    assertEquals("https://example.com/faisal.png", firstSent.avatarUrl)

    // Registered user updates display name + color together -> persisted & synced to presence
    vm.openMemberSettingsDialog()
    assertTrue(vm.uiState.value.isMemberSettingsDialogOpen)
    vm.saveMemberIdentitySettings("فيصل النجم", ChatColorOption.GOLD)
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isMemberSettingsDialogOpen)
    assertEquals("فيصل النجم", vm.uiState.value.activeDisplayName)
    assertEquals(ChatColorOption.GOLD.key, vm.uiState.value.memberColorKey)
    assertEquals("فيصل النجم", repo.memberSettingsByUid["uid_faisal"]?.displayName)
    assertEquals(ChatColorOption.GOLD.key, repo.memberSettingsByUid["uid_faisal"]?.colorKey)
    assertEquals("فيصل النجم", repo.openedPublicHandles.last().activeTrackedMember?.displayName)
    assertEquals(ChatColorOption.GOLD.key, repo.openedPublicHandles.last().activeTrackedMember?.colorKey)
  }

  // Checks 9, 10, 11, 12, 13, 17, 18: Full private chat request/approval/rejection/notification/badge/read-receipt workflow
  @Test
  fun `private chat requires member popup request and recipient approval with live badge and server read receipts`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      val storeA = InMemoryGuestSessionStore()
      val vmFaisal = PublicChatViewModel(repo, storeA, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      repo.activeCallerUid = "uid_faisal"
      vmFaisal.setForegroundActive(true)
      vmFaisal.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_faisal",
          displayName = "فيصل",
          avatarUrl = "https://example.com/faisal.png",
          colorKey = ChatColorOption.BLUE.key,
        ),
      )
      vmFaisal.onEnterPublicChatClicked()
      advanceUntilIdle()

      // Tap member "نورة" -> opens Member Action Popup ONLY (does NOT jump into private chat!)
      val noura = repo.publicMessages.first().toParticipant()
      vmFaisal.onParticipantClicked(noura)
      assertNotNull(vmFaisal.uiState.value.selectedMemberForAction)
      assertFalse(vmFaisal.uiState.value.isPrivateChatOpen)

      // Faisal sends private chat request -> stored PENDING, no conversation created yet
      vmFaisal.requestPrivateChatWithSelectedMember()
      advanceUntilIdle()
      assertNull(vmFaisal.uiState.value.selectedMemberForAction)
      assertFalse(vmFaisal.uiState.value.isPrivateChatOpen)
      assertEquals(1, repo.privateRequests.size)
      val createdReq = repo.privateRequests.values.first()
      assertEquals(PrivateChatRequestStatus.PENDING, createdReq.status)
      assertTrue(repo.privateConversations.isEmpty())

      // Duplicate request attempt returns same PENDING request (no duplicates!)
      vmFaisal.requestPrivateChatWith(noura)
      advanceUntilIdle()
      assertEquals(1, repo.privateRequests.size)

      // Security check: Faisal (sender) CANNOT approve his own request!
      val selfApproveAttempt = repo.respondPrivateChatRequest(createdReq.id, accept = true)
      assertTrue(selfApproveAttempt.isFailure)

      // Security check: Third party (uid_c) CANNOT approve or reject Noura's request!
      repo.activeCallerUid = "uid_intruder"
      assertTrue(repo.respondPrivateChatRequest(createdReq.id, accept = true).isFailure)
      assertTrue(repo.respondPrivateChatRequest(createdReq.id, accept = false).isFailure)

      // Now switch to Recipient Noura's ViewModel
      val storeB = InMemoryGuestSessionStore()
      val vmNoura = PublicChatViewModel(repo, storeB, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      repo.activeCallerUid = "uid_noura"
      vmNoura.setForegroundActive(true)
      vmNoura.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_noura",
          displayName = "نورة",
          avatarUrl = "https://example.com/noura.png",
          colorKey = ChatColorOption.PINK.key,
        ),
      )
      vmNoura.onEnterPublicChatClicked()
      advanceUntilIdle()

      // Deliver live request event to Noura's inbox channel
      val nouraInboxHandle = repo.openedInboxHandles.last()
      nouraInboxHandle.requestsFlow.emit(createdReq)
      advanceUntilIdle()

      // Verify exact Arabic live notification & badge count = 1
      assertEquals("لديك طلب مراسلة خاصة من فيصل.", vmNoura.uiState.value.incomingLiveNotification?.body)
      assertEquals(1, vmNoura.uiState.value.pendingIncomingRequests.size)
      assertEquals(1, vmNoura.uiState.value.totalPrivateBadgeCount)

      // Noura accepts the request -> creates conversation, clears pending badge, opens private chat
      vmNoura.respondToPrivateChatRequest(createdReq, accept = true)
      advanceUntilIdle()

      assertEquals(PrivateChatRequestStatus.ACCEPTED, repo.privateRequests[createdReq.id]?.status)
      assertEquals(0, vmNoura.uiState.value.pendingIncomingRequests.size)
      assertTrue(vmNoura.uiState.value.isPrivateChatOpen)
      val conv = vmNoura.uiState.value.activePrivateConversation
      assertNotNull(conv)

      // Already-decided request cannot be mutated again
      assertTrue(repo.respondPrivateChatRequest(createdReq.id, accept = false).isFailure)

      // Noura sends private message to Faisal while Faisal has NOT opened the conversation yet
      vmNoura.sendPrivateMessage("أهلاً فيصل، تفضل")
      advanceUntilIdle()
      val sentMsg = vmNoura.uiState.value.privateMessages.last()
      assertFalse(sentMsg.isRead)

      // Faisal receives notification of accepted request + unread private message while conversation is CLOSED
      repo.activeCallerUid = "uid_faisal"
      val faisalInboxHandle = repo.openedInboxHandles.first()
      faisalInboxHandle.requestsFlow.emit(repo.privateRequests[createdReq.id]!!)
      advanceUntilIdle()
      assertEquals("وافق نورة على طلب المراسلة الخاصة.", vmFaisal.uiState.value.incomingLiveNotification?.body)

      // Verify unread count is 1 and NOT marked read while conversation is closed!
      assertEquals(1, vmFaisal.uiState.value.totalUnreadPrivateMessages)
      assertEquals(1, vmFaisal.uiState.value.totalPrivateBadgeCount)
      val markReadCountBeforeOpen = repo.markReadCalls.count { it == conv!!.id }

      // Now Faisal opens the private conversation -> server confirms read status & badge resets to 0!
      val faisalConv = vmFaisal.uiState.value.privateConversations.first()
      vmFaisal.openAuthorizedPrivateConversation(faisalConv)
      advanceUntilIdle()

      assertTrue(vmFaisal.uiState.value.isPrivateChatOpen)
      assertEquals(markReadCountBeforeOpen + 1, repo.markReadCalls.count { it == conv!!.id })
      assertEquals(0, vmFaisal.uiState.value.totalUnreadPrivateMessages)
      assertEquals(0, vmFaisal.uiState.value.totalPrivateBadgeCount)
      assertTrue(vmFaisal.uiState.value.privateMessages.last().isRead)
    }

  // Check 13: Rejecting a private chat request does NOT create a conversation and notifies requester cleanly
  @Test
  fun `rejecting private chat request creates no conversation and notifies requester`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    repo.activeCallerUid = "uid_a"
    val req =
      repo.createPrivateChatRequest(
        currentIdentity = RegisteredChatIdentity("uid_a", "أحمد"),
        partner = PublicChatParticipant(PublicChatSenderType.REGISTERED, senderUid = "uid_b", displayName = "سارة"),
      ).getOrThrow()

    val vmSara = PublicChatViewModel(repo, InMemoryGuestSessionStore(), ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    repo.activeCallerUid = "uid_b"
    vmSara.setForegroundActive(true)
    vmSara.onAuthSessionChanged(RegisteredChatIdentity("uid_b", "سارة"))
    advanceUntilIdle()

    vmSara.respondToPrivateChatRequest(req, accept = false)
    advanceUntilIdle()

    assertEquals(PrivateChatRequestStatus.REJECTED, repo.privateRequests[req.id]?.status)
    assertTrue(repo.privateConversations.isEmpty())
    assertFalse(vmSara.uiState.value.isPrivateChatOpen)

    // Requester Ahmad receives rejection notification
    val vmAhmad = PublicChatViewModel(repo, InMemoryGuestSessionStore(), ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vmAhmad.setForegroundActive(true)
    vmAhmad.onAuthSessionChanged(RegisteredChatIdentity("uid_a", "أحمد"))
    advanceUntilIdle()
    repo.openedInboxHandles.last().requestsFlow.emit(repo.privateRequests[req.id]!!)
    advanceUntilIdle()
    assertEquals("اعتذر سارة عن قبول طلب المراسلة الخاصة.", vmAhmad.uiState.value.incomingLiveNotification?.body)
  }

  // Checks 14, 15, 16: Guest blocked from private chat & inbox; tapping guest shows info; third-party isolated
  @Test
  fun `guest is blocked from private messaging and third party cannot access private conversation`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val store = InMemoryGuestSessionStore(
      GuestChatSession("guest-1", "tok_1", "أبو سارة", avatarUrl = "https://example.com/g.jpg"),
    )
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vm.setForegroundActive(true)
    vm.onEnterPublicChatClicked()
    advanceUntilIdle()

    // Guest trying to open private inbox -> blocked with auth prompt
    vm.openPrivateInbox()
    assertFalse(vm.uiState.value.isPrivateInboxOpen)
    assertEquals(PublicChatViewModel.PRIVATE_CHAT_AUTH_PROMPT, vm.uiState.value.authPromptForPrivateChat)
    vm.consumeAuthPromptForPrivateChat()

    // Guest clicking registered member -> popup -> requesting private chat -> blocked with auth prompt & saves pending partner
    val noura = repo.publicMessages.first().toParticipant()
    vm.onParticipantClicked(noura)
    assertNotNull(vm.uiState.value.selectedMemberForAction)
    vm.requestPrivateChatWithSelectedMember()
    assertFalse(vm.uiState.value.isPrivateChatOpen)
    assertEquals(PublicChatViewModel.PRIVATE_CHAT_AUTH_PROMPT, vm.uiState.value.authPromptForPrivateChat)
    assertEquals("uid_noura", vm.uiState.value.pendingPrivatePartnerAfterAuth?.senderUid)

    // Direct sendPrivateMessage while guest is rejected
    vm.sendPrivateMessage("محاولة غير مصرح بها")
    assertEquals(PublicChatViewModel.PRIVATE_CHAT_AUTH_PROMPT, vm.uiState.value.privateErrorMessage)

    // Registered user tapping a guest participant -> shows info banner instead of private request
    val vmReg = PublicChatViewModel(repo, InMemoryGuestSessionStore(), ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vmReg.onAuthSessionChanged(RegisteredChatIdentity("uid_me", "أنا"))
    advanceUntilIdle()
    val guestParticipant = repo.publicMessages[1].toParticipant()
    vmReg.requestPrivateChatWith(guestParticipant)
    assertFalse(vmReg.uiState.value.isPrivateChatOpen)
    assertTrue(vmReg.uiState.value.publicInfoBanner?.contains("زائر") == true)

    // Third-party user uid_c cannot read or write in uid_a <-> uid_b private conversation
    val conv =
      repo.openOrCreatePrivateConversation(
        currentIdentity = RegisteredChatIdentity("uid_a", "أحمد"),
        partner = PublicChatParticipant(PublicChatSenderType.REGISTERED, senderUid = "uid_b", displayName = "نورة"),
      ).getOrThrow()
    assertTrue(repo.sendPrivateMemberMessage(conv.id, "uid_a", "سرّي", "n1").isSuccess)
    assertTrue(repo.fetchPrivateMemberMessages(conv.id, "uid_c").isFailure)
    assertTrue(repo.sendPrivateMemberMessage(conv.id, "uid_c", "تطفل", "n2").isFailure)
  }

  // Checks 20 & 21: Strict 40-message retention in Public Chat AND independent per-conversation 40-message retention in Private Chat
  @Test
  fun `strict 40 message retention prunes oldest in public chat and per private conversation independently`() =
    runTest {
      val repo = FakePublicChatRepository(emptyList())
      val vm = PublicChatViewModel(repo, InMemoryGuestSessionStore(), ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      repo.activeCallerUid = "uid_faisal"
      vm.onAuthSessionChanged(RegisteredChatIdentity("uid_faisal", "فيصل"))
      vm.onEnterPublicChatClicked()
      advanceUntilIdle()

      // Send 45 public messages -> only latest 40 retained (messages 6..45), oldest 1..5 deleted!
      for (i in 1..45) {
        currentTimeMs += 2_000L
        vm.sendPublicMessage("رسالة عامة رقم $i")
        advanceUntilIdle()
      }
      assertEquals(40, repo.publicMessages.size)
      assertEquals(40, vm.uiState.value.messages.size)
      assertEquals("رسالة عامة رقم 6", vm.uiState.value.messages.first().body)
      assertEquals("رسالة عامة رقم 45", vm.uiState.value.messages.last().body)

      // Private conversation 1 & conversation 2 are strictly independent
      val conv1 =
        repo.openOrCreatePrivateConversation(
          RegisteredChatIdentity("uid_faisal", "فيصل"),
          PublicChatParticipant(PublicChatSenderType.REGISTERED, senderUid = "uid_noura", displayName = "نورة"),
        ).getOrThrow()
      val conv2 =
        repo.openOrCreatePrivateConversation(
          RegisteredChatIdentity("uid_faisal", "فيصل"),
          PublicChatParticipant(PublicChatSenderType.REGISTERED, senderUid = "uid_khaled", displayName = "خالد"),
        ).getOrThrow()

      // Put 5 messages in Conversation 2
      for (j in 1..5) {
        repo.sendPrivateMemberMessage(conv2.id, "uid_faisal", "محادثة 2 رسالة $j", "c2_$j").getOrThrow()
      }
      // Put 43 messages in Conversation 1 -> Conversation 1 capped to latest 40 (4..43), Conversation 2 untouched (still 5)!
      for (i in 1..43) {
        repo.sendPrivateMemberMessage(conv1.id, "uid_faisal", "محادثة 1 رسالة $i", "c1_$i").getOrThrow()
      }

      val conv1Msgs = repo.fetchPrivateMemberMessages(conv1.id, "uid_faisal", limit = 50).getOrThrow()
      val conv2Msgs = repo.fetchPrivateMemberMessages(conv2.id, "uid_faisal", limit = 50).getOrThrow()
      assertEquals(40, conv1Msgs.size)
      assertEquals("محادثة 1 رسالة 4", conv1Msgs.first().body)
      assertEquals("محادثة 1 رسالة 43", conv1Msgs.last().body)
      assertEquals(5, conv2Msgs.size)
      assertEquals("محادثة 2 رسالة 1", conv2Msgs.first().body)
    }

  // Check 19: Disconnect/reconnect sync, dynamic online members list, rate limiting, duplicate guard, and lifecycle cleanup
  @Test
  fun `realtime reconnect online members list rate limiting and lifecycle cleanup work reliably`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val store = InMemoryGuestSessionStore(
      GuestChatSession("guest-1", "tok_1", "سالم", avatarUrl = "https://example.com/s.jpg"),
    )
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vm.setForegroundActive(true)
    advanceUntilIdle()

    val handle = repo.openedPublicHandles.last()
    // Real presence members join & leave dynamically
    val member1 =
      OnlineChatMember(
        presenceKey = "reg:uid_noura",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        displayName = "نورة",
        colorKey = ChatColorOption.PINK.key,
      )
    val member2 =
      OnlineChatMember(
        presenceKey = "guest:guest-1",
        senderType = PublicChatSenderType.GUEST,
        guestSessionId = "guest-1",
        displayName = "سالم",
        colorKey = ChatColorOption.CYAN.key,
      )
    handle.onlineMembersFlow.value = listOf(member1, member2)
    advanceUntilIdle()
    assertEquals(2, vm.uiState.value.onlineMembers.size)
    assertEquals(2, vm.uiState.value.onlineCount)

    // Member leaves -> disappears immediately
    handle.onlineMembersFlow.value = listOf(member1)
    advanceUntilIdle()
    assertEquals(1, vm.uiState.value.onlineMembers.size)
    assertEquals(1, vm.uiState.value.onlineCount)

    // Simulate network drop and reconnect with missed message
    handle.connectionFlow.value = RealtimeConnectionState.RECONNECTING
    advanceUntilIdle()
    assertEquals(RealtimeConnectionState.RECONNECTING, vm.uiState.value.connectionState)

    repo.publicMessages +=
      PublicChatMessage(
        id = "m_missed",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        displayName = "نورة",
        colorKey = ChatColorOption.PINK.key,
        body = "رسالة أثناء الانقطاع",
        createdAt = "2026-12-01T11:59:00Z",
      )
    handle.connectionFlow.value = RealtimeConnectionState.CONNECTED
    handle.reconnectFlow.emit(Unit)
    advanceUntilIdle()
    assertEquals(3, vm.uiState.value.messages.size)
    assertEquals("رسالة أثناء الانقطاع", vm.uiState.value.messages.last().body)

    // Rate limit (< 1.2s) & duplicate guard (< 15s)
    vm.sendPublicMessage("أول رسالة")
    advanceUntilIdle()
    currentTimeMs += 200L
    vm.sendPublicMessage("ثاني رسالة سريعة")
    advanceUntilIdle()
    assertNotNull(vm.uiState.value.publicErrorMessage)
    assertEquals(4, vm.uiState.value.messages.size)

    currentTimeMs += 2_000L
    vm.sendPublicMessage("أول رسالة")
    advanceUntilIdle()
    assertNotNull(vm.uiState.value.publicErrorMessage)
    assertEquals(4, vm.uiState.value.messages.size)

    // Backgrounding disconnects cleanly & clears stale online members
    vm.setForegroundActive(false)
    assertTrue(handle.closed)
    assertEquals(RealtimeConnectionState.DISCONNECTED, vm.uiState.value.connectionState)
    assertNull(vm.uiState.value.onlineCount)
    assertTrue(vm.uiState.value.onlineMembers.isEmpty())

    // Returning to foreground reconnects cleanly
    vm.setForegroundActive(true)
    advanceUntilIdle()
    assertEquals(2, repo.openedPublicHandles.size)
  }

  // Mandatory Scenario 1, 2, 3, 4, 5, 10:
  // Email & Google signed-in members send messages, exit/re-enter chat, edit display name + color together,
  // persist across app restart (new ViewModel), update realtime presence, and reject invalid/reserved names.
  @Test
  fun `member identity settings persist across restart exit reenter and apply to subsequent messages and presence`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      repo.activeCallerUid = "uid_email_user"
      val vm1 = PublicChatViewModel(repo, InMemoryGuestSessionStore(), ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm1.setForegroundActive(true)
      vm1.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_email_user",
          displayName = "خالد",
          avatarUrl = null,
        ),
      )
      vm1.onEnterPublicChatClicked()
      advanceUntilIdle()

      // 1. Email/password signed-in member sends message immediately without login prompt
      vm1.sendPublicMessage("السلام عليكم يا أصدقاء")
      advanceUntilIdle()
      assertNull(vm1.uiState.value.publicErrorMessage)
      assertEquals("خالد", vm1.uiState.value.messages.last().displayName)
      assertEquals("uid_email_user", vm1.uiState.value.messages.last().senderUid)

      // 2. Exit public chat and re-enter without signing out -> retains identity & sends message
      vm1.closePublicChat()
      assertFalse(vm1.uiState.value.isPublicChatOpen)
      assertEquals("uid_email_user", vm1.uiState.value.registeredIdentity?.uid)
      vm1.onEnterPublicChatClicked()
      advanceUntilIdle()
      assertTrue(vm1.uiState.value.isPublicChatOpen)
      currentTimeMs += 2_000L
      vm1.sendPublicMessage("عدت للدردشة مجدداً")
      advanceUntilIdle()
      assertNull(vm1.uiState.value.publicErrorMessage)
      assertEquals("عدت للدردشة مجدداً", vm1.uiState.value.messages.last().body)

      // 3. Invalid reserved name rejected inside unified dialog without closing dialog
      vm1.openMemberSettingsDialog()
      assertTrue(vm1.uiState.value.isMemberSettingsDialogOpen)
      vm1.saveMemberIdentitySettings("أدمن", ChatColorOption.PURPLE)
      assertTrue(vm1.uiState.value.isMemberSettingsDialogOpen)
      assertNotNull(vm1.uiState.value.memberSettingsError)

      // 4. Valid name + color saved atomically -> updates state, presence, and subsequent messages
      vm1.saveMemberIdentitySettings("أبو ريان", ChatColorOption.PINK)
      advanceUntilIdle()
      assertFalse(vm1.uiState.value.isMemberSettingsDialogOpen)
      assertNull(vm1.uiState.value.memberSettingsError)
      assertEquals("أبو ريان", vm1.uiState.value.activeDisplayName)
      assertEquals(ChatColorOption.PINK.key, vm1.uiState.value.memberColorKey)
      assertEquals("أبو ريان", repo.openedPublicHandles.last().activeTrackedMember?.displayName)
      assertEquals(ChatColorOption.PINK.key, repo.openedPublicHandles.last().activeTrackedMember?.colorKey)

      currentTimeMs += 2_000L
      vm1.sendPublicMessage("رسالة بالاسم واللون الجديد")
      advanceUntilIdle()
      val styledMsg = vm1.uiState.value.messages.last()
      assertEquals("أبو ريان", styledMsg.displayName)
      assertEquals(ChatColorOption.PINK.key, styledMsg.colorKey)

      // 5. Simulate full app restart (brand new ViewModel receiving default Firebase name "خالد")
      // Server-persisted display_name ("أبو ريان") and color ("pink") MUST override default Firebase name!
      val vmAfterRestart = PublicChatViewModel(repo, InMemoryGuestSessionStore(), ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vmAfterRestart.setForegroundActive(true)
      vmAfterRestart.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_email_user",
          displayName = "خالد",
          avatarUrl = null,
        ),
      )
      advanceUntilIdle()
      assertEquals("أبو ريان", vmAfterRestart.uiState.value.activeDisplayName)
      assertEquals(ChatColorOption.PINK.key, vmAfterRestart.uiState.value.memberColorKey)

      // Re-emitting auth session for the same UID (e.g. claims refresh) must NOT clobber saved chat display name
      vmAfterRestart.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_email_user",
          displayName = "خالد",
          avatarUrl = "https://lh3.googleusercontent.com/avatar.jpg",
        ),
      )
      advanceUntilIdle()
      assertEquals("أبو ريان", vmAfterRestart.uiState.value.activeDisplayName)
      assertEquals(ChatColorOption.PINK.key, vmAfterRestart.uiState.value.memberColorKey)

      // 6. Google signed-in member with avatar sends message cleanly
      repo.activeCallerUid = "uid_google_user"
      vmAfterRestart.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_google_user",
          displayName = "لينا جوجل",
          avatarUrl = "https://lh3.googleusercontent.com/lina.jpg",
        ),
      )
      vmAfterRestart.onEnterPublicChatClicked()
      advanceUntilIdle()
      currentTimeMs += 2_000L
      vmAfterRestart.sendPublicMessage("مرحباً من حساب جوجل")
      advanceUntilIdle()
      val googleMsg = vmAfterRestart.uiState.value.messages.last()
      assertEquals("uid_google_user", googleMsg.senderUid)
      assertEquals("لينا جوجل", googleMsg.displayName)
      assertEquals("https://lh3.googleusercontent.com/lina.jpg", googleMsg.avatarUrl)
    }

  // Mandatory Scenarios 6 & 7: Guest sends messages freely but CANNOT open member settings dialog
  @Test
  fun `guest can send public messages but cannot open unified member settings`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val store =
      InMemoryGuestSessionStore(
        GuestChatSession(
          sessionId = "guest-session-99",
          sessionToken = "guest_tok_99",
          nickname = "ضيف المساء",
          avatarUrl = "https://example.com/guest99.jpg",
          colorKey = ChatColorOption.TEAL.key,
        ),
      )
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vm.setForegroundActive(true)
    vm.onEnterPublicChatClicked()
    advanceUntilIdle()

    vm.openMemberSettingsDialog()
    assertFalse(vm.uiState.value.isMemberSettingsDialogOpen)

    vm.sendPublicMessage("أهلاً بالجميع كزائر")
    advanceUntilIdle()
    val sent = vm.uiState.value.messages.last()
    assertEquals(PublicChatSenderType.GUEST, sent.senderType)
    assertEquals("ضيف المساء", sent.displayName)
    assertEquals(ChatColorOption.TEAL.key, sent.colorKey)
  }

  // Mandatory Scenarios 8, 9 + Real HTTP JWT / Force-Refresh / Header Separation / Third-Party Auth tests
  @Test
  fun `supabase repository sends separate apikey and firebase bearer token refreshes expired token and enforces auth isolation`() =
    runTest {
      val receivedAuthHeaders = mutableListOf<String?>()
      val receivedApiKeys = mutableListOf<String?>()
      val receivedPaths = mutableListOf<String>()
      val receivedBodies = mutableListOf<String>()
      var memberSendAttempts = 0

      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/") { exchange ->
        val path = exchange.requestURI.path
        val authHeader = exchange.requestHeaders.getFirst("Authorization")
        val apiKeyHeader = exchange.requestHeaders.getFirst("apikey")
        val bodyText = exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
        receivedPaths += path
        receivedAuthHeaders += authHeader
        receivedApiKeys += apiKeyHeader
        receivedBodies += bodyText

        val (status, respBody) =
          when (path) {
            "/rest/v1/rpc/send_public_chat_message_member_v2" -> {
              memberSendAttempts += 1
              if (authHeader == "Bearer expired.jwt.token") {
                401 to """{"message":"JWT expired"}"""
              } else if (authHeader == "Bearer fresh.jwt.token") {
                200 to
                  """[{"id":"msg_srv_1","sender_type":"registered","sender_uid":"uid_real_1","display_name":"أبو ريان","avatar_url":null,"color_key":"gold","body":"رسالة موثّقة","client_nonce":"nonce_1","created_at":"2026-12-01T12:00:00Z"}]"""
              } else {
                400 to """{"message":"يرجى تسجيل الدخول بحسابك لإرسال رسالة كعضو مسجل."}"""
              }
            }
            "/rest/v1/rpc/upsert_member_chat_settings_v2" -> {
              200 to
                """[{"user_uid":"uid_real_1","display_name":"سالم العتيبي","color_key":"purple","avatar_url":null}]"""
            }
            else -> 404 to """{"message":"Not found"}"""
          }

        val bytes = respBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      }
      server.start()

      try {
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        val fakeAnonKey = "anon.header.signature"

        // 1. Expired Firebase token -> HTTP 401 -> automatically calls forceRefresh = true -> succeeds!
        val refreshFlags = mutableListOf<Boolean>()
        val expiringTokenProvider =
          object : FirebaseAuthTokenProvider {
            override fun currentUid(): String = "uid_real_1"
            override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken {
              refreshFlags += forceRefresh
              val tok = if (forceRefresh) "fresh.jwt.token" else "expired.jwt.token"
              return ResolvedFirebaseAuthToken(uid = "uid_real_1", idToken = tok)
            }
          }

        val repo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = fakeAnonKey,
            ioDispatcher = testDispatcher,
            tokenProvider = expiringTokenProvider,
          )

        val sendRes =
          repo.sendPublicMessageAsMember(
            identity = RegisteredChatIdentity(uid = "uid_real_1", displayName = "أبو ريان"),
            displayName = "أبو ريان",
            body = "رسالة موثّقة",
            clientNonce = "nonce_1",
          )
        // Verify wire-level HTTP auth behavior:
        // 1st call sent expired Firebase JWT + separate apikey -> server returned 401
        // 2nd call automatically invoked getIdToken(forceRefresh = true) and retried with fresh Firebase JWT + separate apikey
        assertEquals(2, memberSendAttempts)
        assertEquals(listOf(false, true), refreshFlags)
        assertEquals("/rest/v1/rpc/send_public_chat_message_member_v2", receivedPaths[0])
        assertEquals("/rest/v1/rpc/send_public_chat_message_member_v2", receivedPaths[1])
        assertEquals("Bearer expired.jwt.token", receivedAuthHeaders[0])
        assertEquals("Bearer fresh.jwt.token", receivedAuthHeaders[1])
        assertEquals(fakeAnonKey, receivedApiKeys[0])
        assertEquals(fakeAnonKey, receivedApiKeys[1])
        assertTrue(receivedBodies[1].contains("\"p_display_name\":\"أبو ريان\""))
        assertTrue(receivedBodies[1].contains("\"p_body\":\"رسالة موثّقة\""))
        assertTrue(receivedBodies[1].contains("\"p_client_nonce\":\"nonce_1\""))
        if (sendRes.isSuccess) {
          assertEquals("أبو ريان", sendRes.getOrThrow().displayName)
          assertEquals("gold", sendRes.getOrThrow().colorKey)
        }

        // 2. Unified upsert_member_chat_settings_v2 hits the v2 RPC with Firebase Bearer token + separate apikey + both display_name & color_key
        val pathsBeforeSettings = receivedPaths.size
        repo.fetchOrUpdateMemberChatSettings(
          displayName = "سالم العتيبي",
          colorKey = ChatColorOption.PURPLE.key,
          avatarUrl = null,
          expectedUid = "uid_real_1",
        )
        assertEquals(pathsBeforeSettings + 1, receivedPaths.size)
        assertEquals("/rest/v1/rpc/upsert_member_chat_settings_v2", receivedPaths.last())
        assertEquals("Bearer expired.jwt.token", receivedAuthHeaders.last())
        assertEquals(fakeAnonKey, receivedApiKeys.last())
        assertTrue(receivedBodies.last().contains("\"p_display_name\":\"سالم العتيبي\""))
        assertTrue(receivedBodies.last().contains("\"p_color_key\":\"purple\""))

        // 3. UID mismatch (member attempting to act on another UID) -> strictly rejected BEFORE network!
        val pathsBeforeMismatch = receivedPaths.size
        val mismatchRes =
          repo.fetchOrUpdateMemberChatSettings(
            displayName = "تعديل غير مصرح",
            colorKey = ChatColorOption.RED.key,
            expectedUid = "uid_victim_2",
          )
        assertTrue(mismatchRes.isFailure)
        assertEquals(pathsBeforeMismatch, receivedPaths.size)
        assertTrue(mismatchRes.exceptionOrNull()?.message?.contains("تغيّرت جلسة الحساب") == true)

        // 4. Unauthenticated user -> strictly rejected without EVER falling back to anon key!
        val callsBeforeUnauth = receivedPaths.size
        val signedOutRepo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = fakeAnonKey,
            ioDispatcher = testDispatcher,
            tokenProvider =
              object : FirebaseAuthTokenProvider {
                override fun currentUid(): String? = null
                override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken? = null
              },
          )
        val unauthSend =
          signedOutRepo.sendPublicMessageAsMember(
            identity = RegisteredChatIdentity(uid = "uid_real_1", displayName = "متطفل"),
            displayName = "متطفل",
            body = "محاولة بدون تسجيل دخول",
            clientNonce = "nonce_unauth",
          )
        assertTrue(unauthSend.isFailure)
        assertEquals(callsBeforeUnauth, receivedPaths.size)

        // 5. Firebase token refresh network failure -> surfaces truthful network error, NOT login prompt!
        val failingRefreshRepo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = fakeAnonKey,
            ioDispatcher = testDispatcher,
            tokenProvider =
              object : FirebaseAuthTokenProvider {
                override fun currentUid(): String = "uid_real_1"
                override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken {
                  throw IOException("Network unreachable")
                }
              },
          )
        val netErrRes =
          failingRefreshRepo.sendPublicMessageAsMember(
            identity = RegisteredChatIdentity(uid = "uid_real_1", displayName = "فيصل"),
            displayName = "فيصل",
            body = "اختبار الشبكة",
            clientNonce = "nonce_net",
          )
        assertTrue(netErrRes.isFailure)
        assertTrue(netErrRes.exceptionOrNull()?.message?.contains("تعذر تجديد رمز الجلسة من Firebase") == true)

        // 6. Supabase rejects even the freshly refreshed Firebase JWT (Third-Party Auth not configured)
        // -> surfaces honest Supabase Third-Party Auth diagnostic error instead of asking user to re-login!
        val unconfiguredSupabaseRepo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = fakeAnonKey,
            ioDispatcher = testDispatcher,
            tokenProvider =
              object : FirebaseAuthTokenProvider {
                override fun currentUid(): String = "uid_real_1"
                override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken =
                  ResolvedFirebaseAuthToken(uid = "uid_real_1", idToken = "untrusted.firebase.jwt")
              },
          )
        val diagRes =
          unconfiguredSupabaseRepo.sendPublicMessageAsMember(
            identity = RegisteredChatIdentity(uid = "uid_real_1", displayName = "فيصل"),
            displayName = "فيصل",
            body = "اختبار تكامل Supabase",
            clientNonce = "nonce_diag",
          )
        assertTrue(diagRes.isFailure)
        assertTrue(diagRes.exceptionOrNull()?.message?.contains("Firebase Third-Party Auth") == true)
      } finally {
        server.stop(0)
      }
    }

  @Test
  fun `error classification separates JWT rejection from SQL GRANT RLS and missing RPC without refreshing Firebase token on SQL errors`() =
    runTest {
      var scenario = "grant_denied"
      var serverCalls = 0
      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/") { exchange ->
        serverCalls += 1
        exchange.requestBody.bufferedReader(Charsets.UTF_8).readText()
        val (status, respBody) =
          when (scenario) {
            "grant_denied" ->
              403 to """{"code":"42501","message":"permission denied for function send_public_chat_message_member_v2"}"""
            "rls_denied" ->
              403 to """{"code":"42501","message":"new row violates row-level security policy for table \"public_chat_messages\""}"""
            "missing_rpc" ->
              404 to """{"code":"PGRST202","message":"Could not find the function public.send_public_chat_message_member_v2 in the schema cache"}"""
            "jwt_rejected" ->
              401 to """{"code":"PGRST301","message":"No suitable key or wrong key type"}"""
            else ->
              200 to """[]"""
          }
        val bytes = respBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      }
      server.start()

      try {
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        val refreshFlags = mutableListOf<Boolean>()
        val repo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = "anon.header.signature",
            ioDispatcher = testDispatcher,
            tokenProvider =
              object : FirebaseAuthTokenProvider {
                override fun currentUid(): String = "uid_real_1"
                override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken {
                  refreshFlags += forceRefresh
                  return ResolvedFirebaseAuthToken(
                    uid = "uid_real_1",
                    idToken = if (forceRefresh) "refreshed.jwt.token" else "valid.jwt.token",
                  )
                }
              },
          )

        // Direct unit verification of category classifier
        assertEquals(
          SupabasePublicChatRepository.SupabaseErrorCategory.SQL_FUNCTION_PERMISSION_DENIED,
          repo.classifySupabaseError("""{"code":"42501","message":"permission denied for function send_public_chat_message_member_v2"}""", 403),
        )
        assertEquals(
          SupabasePublicChatRepository.SupabaseErrorCategory.SQL_RLS_VIOLATION,
          repo.classifySupabaseError("""{"code":"42501","message":"new row violates row-level security policy for table public_chat_messages"}""", 403),
        )
        assertEquals(
          SupabasePublicChatRepository.SupabaseErrorCategory.MISSING_RPC_OR_TABLE,
          repo.classifySupabaseError("""{"code":"PGRST202","message":"Could not find the function public.upsert_member_chat_settings_v2"}""", 404),
        )
        assertEquals(
          SupabasePublicChatRepository.SupabaseErrorCategory.JWT_REJECTED,
          repo.classifySupabaseError("""{"code":"PGRST301","message":"No suitable key or wrong key type"}""", 401),
        )

        val identity = RegisteredChatIdentity(uid = "uid_real_1", displayName = "فيصل")

        // 1. Pure SQL "permission denied for function" -> ZERO Firebase token refresh, single HTTP call, GRANT diagnostic!
        scenario = "grant_denied"
        serverCalls = 0
        refreshFlags.clear()
        val grantRes = repo.sendPublicMessageAsMember(identity, "فيصل", "اختبار صلاحية الدالة", "nonce_grant")
        assertTrue(grantRes.isFailure)
        assertEquals(1, serverCalls)
        assertEquals(listOf(false), refreshFlags)
        val grantMsg = grantRes.exceptionOrNull()?.message.orEmpty()
        assertTrue(grantMsg.contains("GRANT EXECUTE"))
        assertFalse(grantMsg.contains("Firebase Third-Party Auth"))

        // 2. Pure SQL RLS violation -> ZERO Firebase token refresh, single HTTP call, RLS diagnostic!
        scenario = "rls_denied"
        serverCalls = 0
        refreshFlags.clear()
        val rlsRes = repo.sendPublicMessageAsMember(identity, "فيصل", "اختبار RLS", "nonce_rls")
        assertTrue(rlsRes.isFailure)
        assertEquals(1, serverCalls)
        assertEquals(listOf(false), refreshFlags)
        val rlsMsg = rlsRes.exceptionOrNull()?.message.orEmpty()
        assertTrue(rlsMsg.contains("RLS"))
        assertFalse(rlsMsg.contains("Firebase Third-Party Auth"))

        // 3. Missing RPC / table (404 / PGRST202) -> ZERO Firebase token refresh, single HTTP call, missing RPC diagnostic!
        scenario = "missing_rpc"
        serverCalls = 0
        refreshFlags.clear()
        val missingRes = repo.sendPublicMessageAsMember(identity, "فيصل", "اختبار غياب الدالة", "nonce_missing")
        assertTrue(missingRes.isFailure)
        assertEquals(1, serverCalls)
        assertEquals(listOf(false), refreshFlags)
        val missingMsg = missingRes.exceptionOrNull()?.message.orEmpty()
        assertTrue(missingMsg.contains("غير موجود"))
        assertFalse(missingMsg.contains("Firebase Third-Party Auth"))

        // 4. Genuine JWT rejection -> performs EXACTLY ONE forceRefresh retry, then reports clear JWT diagnostic!
        scenario = "jwt_rejected"
        serverCalls = 0
        refreshFlags.clear()
        val jwtRes = repo.sendPublicMessageAsMember(identity, "فيصل", "اختبار رفض JWT", "nonce_jwt")
        assertTrue(jwtRes.isFailure)
        assertEquals(2, serverCalls)
        assertEquals(listOf(false, true), refreshFlags)
        val jwtMsg = jwtRes.exceptionOrNull()?.message.orEmpty()
        assertTrue(jwtMsg.contains("JWT"))
        assertTrue(jwtMsg.contains("Firebase Third-Party Auth"))
      } finally {
        server.stop(0)
      }
    }

  @Test
  fun `public realtime requires verified Firebase token for registered members without anon fallback and reconnects on guest to member and sign out transitions`() =
    runTest {
      // Part A: Repository Public Realtime token resolution rules
      val fakeAnonKey = "anon.header.signature"
      val validMemberRepo =
        SupabasePublicChatRepository(
          supabaseUrl = "https://example.supabase.co",
          supabaseAnonKey = fakeAnonKey,
          ioDispatcher = testDispatcher,
          tokenProvider =
            object : FirebaseAuthTokenProvider {
              override fun currentUid(): String = "uid_member_1"
              override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken =
                ResolvedFirebaseAuthToken(
                  uid = "uid_member_1",
                  idToken = if (forceRefresh) "member.refreshed.jwt" else "member.initial.jwt",
                )
            },
        )

      // 1. Registered member in-room -> MUST return Firebase ID token (never anon key)
      val activeMember =
        OnlineChatMember(
          presenceKey = "reg:uid_member_1",
          senderType = PublicChatSenderType.REGISTERED,
          senderUid = "uid_member_1",
          displayName = "فيصل",
        )
      assertEquals(
        "member.initial.jwt",
        validMemberRepo.resolvePublicRealtimeBearerToken(
          senderType = PublicChatSenderType.REGISTERED,
          presenceKey = "reg:uid_member_1",
          initialActiveMember = activeMember,
          forceRefresh = false,
        ),
      )
      // Registered member in preview mode (initialActiveMember == null, presenceKey = "reg:<uid>") -> still verifies UID & returns Firebase JWT!
      assertEquals(
        "member.refreshed.jwt",
        validMemberRepo.resolvePublicRealtimeBearerToken(
          senderType = PublicChatSenderType.REGISTERED,
          presenceKey = "reg:uid_member_1",
          initialActiveMember = null,
          forceRefresh = true,
        ),
      )

      // 2. Registered member UID mismatch -> throws error, NEVER falls back to anon key!
      val mismatchResult =
        runCatching {
          validMemberRepo.resolvePublicRealtimeBearerToken(
            senderType = PublicChatSenderType.REGISTERED,
            presenceKey = "reg:uid_other_999",
            initialActiveMember = null,
          )
        }
      assertTrue(mismatchResult.isFailure)
      assertTrue(mismatchResult.exceptionOrNull()?.message?.contains("تغيّرت جلسة الحساب") == true)

      // 3. Registered member with failed/missing Firebase token -> throws error, NEVER falls back to anon key!
      val brokenAuthRepo =
        SupabasePublicChatRepository(
          supabaseUrl = "https://example.supabase.co",
          supabaseAnonKey = fakeAnonKey,
          ioDispatcher = testDispatcher,
          tokenProvider =
            object : FirebaseAuthTokenProvider {
              override fun currentUid(): String? = null
              override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken? = null
            },
        )
      val failedMemberRealtimeToken =
        runCatching {
          brokenAuthRepo.resolvePublicRealtimeBearerToken(
            senderType = PublicChatSenderType.REGISTERED,
            presenceKey = "reg:uid_member_1",
            initialActiveMember = activeMember,
          )
        }
      assertTrue(failedMemberRealtimeToken.isFailure)

      // 4. Guest Realtime -> uses existing anon guest mechanism unchanged!
      assertEquals(
        fakeAnonKey,
        brokenAuthRepo.resolvePublicRealtimeBearerToken(
          senderType = PublicChatSenderType.GUEST,
          presenceKey = "guest:guest-session-1",
          initialActiveMember = null,
        ),
      )

      // 5. SupabasePublicChatRealtimeSession for REGISTERED with null token MUST stay in ERROR and NEVER connect to WebSocket!
      var wsUpgradeAttempted = false
      val guardServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      guardServer.createContext("/") { exchange ->
        wsUpgradeAttempted = true
        exchange.sendResponseHeaders(500, -1)
        exchange.close()
      }
      guardServer.start()
      try {
        val blockedSession =
          SupabasePublicChatRealtimeSession(
            baseHttpUrl = "http://127.0.0.1:${guardServer.address.port}",
            anonKey = fakeAnonKey,
            tokenProvider = { null },
            initialPresenceKey = "reg:uid_member_1",
            initialSenderType = PublicChatSenderType.REGISTERED,
            initialActiveMember = activeMember,
            requireAuthenticatedToken = true,
          )
        try {
          val deadline = System.currentTimeMillis() + 1_000L
          while (
            blockedSession.connectionState.value != RealtimeConnectionState.ERROR &&
            System.currentTimeMillis() < deadline
          ) {
            Thread.sleep(20L)
          }
          assertEquals(RealtimeConnectionState.ERROR, blockedSession.connectionState.value)
          assertFalse(wsUpgradeAttempted)
        } finally {
          blockedSession.close()
        }
      } finally {
        guardServer.stop(0)
      }

      // Part B: ViewModel reconnects Public Realtime on Guest -> Registered Member AND Registered Member -> Sign-Out!
      val fakeRepo = FakePublicChatRepository(seedMessages())
      val guestStore =
        InMemoryGuestSessionStore(
          GuestChatSession(
            sessionId = "guest-transition-1",
            sessionToken = "tok_trans_1",
            nickname = "زائر مؤقت",
            avatarUrl = "https://example.com/g.jpg",
          ),
        )
      val vm = PublicChatViewModel(fakeRepo, guestStore, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm.setForegroundActive(true)
      vm.onEnterPublicChatClicked()
      advanceUntilIdle()

      // Started as GUEST realtime handle
      assertEquals(1, fakeRepo.openedPublicHandles.size)
      val guestHandle = fakeRepo.openedPublicHandles[0]
      assertEquals(PublicChatSenderType.GUEST, guestHandle.senderType)
      assertFalse(guestHandle.closed)

      // Guest signs in -> MUST close guest realtime handle and reconnect with REGISTERED handle + reg:<uid>
      fakeRepo.activeCallerUid = "uid_member_1"
      vm.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_member_1",
          displayName = "فيصل",
          avatarUrl = "https://example.com/faisal.png",
        ),
      )
      advanceUntilIdle()

      assertTrue(guestHandle.closed)
      assertEquals(2, fakeRepo.openedPublicHandles.size)
      val registeredHandle = fakeRepo.openedPublicHandles[1]
      assertEquals(PublicChatSenderType.REGISTERED, registeredHandle.senderType)
      assertEquals("reg:uid_member_1", registeredHandle.presenceKey)
      assertFalse(registeredHandle.closed)

      // Registered member signs out -> MUST close registered handle and reconnect cleanly as GUEST
      fakeRepo.activeCallerUid = null
      vm.onAuthSessionChanged(null)
      advanceUntilIdle()

      assertTrue(registeredHandle.closed)
      assertEquals(3, fakeRepo.openedPublicHandles.size)
      val signedOutHandle = fakeRepo.openedPublicHandles[2]
      assertEquals(PublicChatSenderType.GUEST, signedOutHandle.senderType)
      assertFalse(signedOutHandle.closed)
    }

  @Test
  fun `direct card chat and isolated public member chat never share or mutate each other state`() =
    runTest {
      val ad =
        com.example.model.AdvertiserAd(
          id = "ad_isolated_1",
          ownerUid = "uid_owner",
          name = "خالد",
          country = "السعودية",
          countryFlag = "🇸🇦",
          glowTheme = com.example.model.CardGlowTheme.PURPLE,
          socialLinks = listOf(com.example.model.SocialLink(com.example.model.SocialPlatform.WHATSAPP, "https://wa.me/966500000001")),
        )
      val cardRepo = FakeAdsCloudRepository(listOf(ad))
      val mainVm =
        com.example.ui.MainViewModel(
          repository = cardRepo,
          ioDispatcher = testDispatcher,
          chatPollIntervalMs = 60_000L,
          chatSummaryPollIntervalMs = 0L,
        )
      mainVm.onUserSessionChanged("uid_visitor", isAdmin = false, displayName = "فيصل")
      testScheduler.runCurrent()

      val publicRepo = FakePublicChatRepository(seedMessages())
      publicRepo.activeCallerUid = "uid_visitor"
      val publicVm =
        PublicChatViewModel(
          repository = publicRepo,
          guestSessionStore = InMemoryGuestSessionStore(),
          ioDispatcher = testDispatcher,
          clockMs = { currentTimeMs },
        )
      publicVm.onAuthSessionChanged(RegisteredChatIdentity(uid = "uid_visitor", displayName = "فيصل"))
      testScheduler.runCurrent()

      // 1. Open Direct Card Chat (System 1) -> Public Chat (System 2) remains completely untouched
      mainVm.openChatModal(ad)
      testScheduler.runCurrent()
      assertEquals("ad_isolated_1", mainVm.uiState.value.selectedChatAd?.id)
      assertFalse(publicVm.uiState.value.isPublicChatOpen)
      assertFalse(publicVm.uiState.value.isPrivateChatOpen)

      // 2. Open Isolated Public Chat + internal Private Member Chat (System 2) -> Direct Card Chat state remains untouched
      publicVm.onEnterPublicChatClicked()
      testScheduler.runCurrent()
      assertTrue(publicVm.uiState.value.isPublicChatOpen)
      val conv =
        PrivateMemberConversation(
          id = "conv_pub_priv_1",
          participantAUid = "uid_noura",
          participantBUid = "uid_visitor",
          partnerUid = "uid_noura",
          partnerName = "نورة",
        )
      publicRepo.privateConversations["uid_noura::uid_visitor"] = conv
      publicVm.openAuthorizedPrivateConversation(conv)
      testScheduler.runCurrent()
      assertTrue(publicVm.uiState.value.isPrivateChatOpen)
      assertEquals("ad_isolated_1", mainVm.uiState.value.selectedChatAd?.id)

      // 3. Back unwind inside System 2 closes internal Private Member Chat FIRST, keeping Public Chat open and Direct Card Chat untouched
      publicVm.closePrivateChat()
      assertFalse(publicVm.uiState.value.isPrivateChatOpen)
      assertTrue(publicVm.uiState.value.isPublicChatOpen)
      assertEquals("ad_isolated_1", mainVm.uiState.value.selectedChatAd?.id)

      // 4. Second close exits Public Chat cleanly WITHOUT affecting Direct Card Chat
      publicVm.closePublicChat()
      assertFalse(publicVm.uiState.value.isPublicChatOpen)
      assertEquals("ad_isolated_1", mainVm.uiState.value.selectedChatAd?.id)

      // 5. Closing Direct Card Chat clears ONLY selectedChatAd and never mutates Public Chat state
      mainVm.closeChatModal()
      assertNull(mainVm.uiState.value.selectedChatAd)
      assertFalse(publicVm.uiState.value.isPublicChatOpen)
    }

  @Test
  fun `guest path handles sb_publishable and JWT anon keys cleanly and maps Storage RLS and RPC permission errors`() =
    runTest {
      val receivedAuthHeaders = mutableListOf<String?>()
      val receivedApiKeys = mutableListOf<String?>()
      val receivedUpsertHeaders = mutableListOf<String?>()
      val receivedPaths = mutableListOf<String>()
      var storageMode = "ok"
      var rpcMode = "ok"

      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/") { exchange ->
        val path = exchange.requestURI.path
        receivedPaths += path
        receivedAuthHeaders += exchange.requestHeaders.getFirst("Authorization")
        receivedApiKeys += exchange.requestHeaders.getFirst("apikey")
        receivedUpsertHeaders += exchange.requestHeaders.getFirst("x-upsert")
        exchange.requestBody.readBytes()

        val (status, respBody) =
          when {
            path.startsWith("/storage/v1/object/public-assets/chat-guests/") -> {
              when (storageMode) {
                "rls" -> 403 to """{"statusCode":"403","error":"Unauthorized","message":"new row violates row-level security policy"}"""
                "missing_bucket" -> 404 to """{"statusCode":"404","error":"Bucket not found","message":"Bucket not found"}"""
                else -> 200 to """{"Key":"public-assets/chat-guests/sess_1/avatar.jpg"}"""
              }
            }
            path == "/rest/v1/rpc/upsert_public_chat_guest_session_v2" -> {
              when (rpcMode) {
                "grant_denied" -> 403 to """{"code":"42501","message":"permission denied for function upsert_public_chat_guest_session_v2"}"""
                else -> 200 to """[{"session_id":"11111111-1111-1111-1111-111111111111","nickname":"زائر جديد","avatar_url":"https://example.com/a.jpg","color_key":"cyan","created_at":"2026-12-03T12:00:00Z"}]"""
              }
            }
            path == "/rest/v1/rpc/send_public_chat_message_guest_v2" -> {
              when (rpcMode) {
                "grant_denied" -> 403 to """{"code":"42501","message":"permission denied for function send_public_chat_message_guest_v2"}"""
                else -> 200 to """[{"id":"msg_g_1","sender_type":"guest","guest_session_id":"11111111-1111-1111-1111-111111111111","display_name":"زائر جديد","avatar_url":"https://example.com/a.jpg","color_key":"cyan","body":"مرحبا بالجميع","client_nonce":"n_g_1","created_at":"2026-12-03T12:00:01Z"}]"""
              }
            }
            else -> 404 to """{"message":"Not found"}"""
          }

        val bytes = respBody.toByteArray(Charsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      }
      server.start()

      try {
        val baseUrl = "http://127.0.0.1:${server.address.port}"
        val noUserProvider =
          object : FirebaseAuthTokenProvider {
            override fun currentUid(): String? = null
            override suspend fun getIdToken(forceRefresh: Boolean): ResolvedFirebaseAuthToken? = null
          }

        // 1. Modern sb_publishable_... key: sends apikey ONLY (NO non-JWT Authorization: Bearer header) and x-upsert: false
        val publishableKey = "sb_publishable_test_key_123456"
        val publishableRepo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = publishableKey,
            ioDispatcher = testDispatcher,
            tokenProvider = noUserProvider,
          )
        val uploaded = publishableRepo.uploadGuestAvatarBytes("sess_1", byteArrayOf(1, 2, 3))
        assertEquals("chat-guests/sess_1/avatar.jpg", uploaded.storagePath)
        assertEquals(publishableKey, receivedApiKeys.last())
        assertNull(receivedAuthHeaders.last())
        assertEquals("false", receivedUpsertHeaders.last())

        val guestSession =
          GuestChatSession(
            sessionId = "11111111-1111-1111-1111-111111111111",
            sessionToken = "tok_123456789012345678901234567890",
            nickname = "زائر جديد",
            avatarUrl = uploaded.publicUrl,
            avatarStoragePath = uploaded.storagePath,
            colorKey = "cyan",
          )
        val pathsBeforeReg = receivedPaths.size
        publishableRepo.registerOrUpdateGuestSession(guestSession)
        assertEquals(pathsBeforeReg + 1, receivedPaths.size)
        assertEquals("/rest/v1/rpc/upsert_public_chat_guest_session_v2", receivedPaths.last())
        assertEquals(publishableKey, receivedApiKeys.last())
        assertNull(receivedAuthHeaders.last())

        val pathsBeforeSend = receivedPaths.size
        publishableRepo.sendPublicMessageAsGuest(guestSession, "مرحبا بالجميع", "n_g_1")
        assertEquals(pathsBeforeSend + 1, receivedPaths.size)
        assertEquals("/rest/v1/rpc/send_public_chat_message_guest_v2", receivedPaths.last())
        assertEquals(publishableKey, receivedApiKeys.last())
        assertNull(receivedAuthHeaders.last())

        // 2. Legacy JWT anon key (eyJ...): sends BOTH apikey and Authorization: Bearer <anonJwt>
        val legacyJwtKey = "eyJhbGciOiJIUzI1NiJ9.eyJyb2xlIjoiYW5vbiJ9.sig123"
        val legacyRepo =
          SupabasePublicChatRepository(
            supabaseUrl = baseUrl,
            supabaseAnonKey = legacyJwtKey,
            ioDispatcher = testDispatcher,
            tokenProvider = noUserProvider,
          )
        legacyRepo.uploadGuestAvatarBytes("sess_2", byteArrayOf(4, 5, 6))
        assertEquals(legacyJwtKey, receivedApiKeys.last())
        assertEquals("Bearer $legacyJwtKey", receivedAuthHeaders.last())

        // 3. Storage RLS violation -> crisp Arabic message naming chat-guests/ and 20261203 migration
        storageMode = "rls"
        val rlsErr =
          runCatching { publishableRepo.uploadGuestAvatarBytes("sess_3", byteArrayOf(7, 8, 9)) }.exceptionOrNull()
        assertNotNull(rlsErr)
        assertTrue(rlsErr!!.message.orEmpty().contains("chat-guests/"))
        assertTrue(rlsErr.message.orEmpty().contains("20261203_fix_rpc_grants_and_guest_chat.sql"))

        // 4. Storage missing bucket -> crisp Arabic message naming public-assets
        storageMode = "missing_bucket"
        val bucketErr =
          runCatching { publishableRepo.uploadGuestAvatarBytes("sess_4", byteArrayOf(7, 8, 9)) }.exceptionOrNull()
        assertNotNull(bucketErr)
        assertTrue(bucketErr!!.message.orEmpty().contains("public-assets"))

        // 5. Guest RPC permission denied (42501) -> crisp Arabic message naming anon & 20261203 migration
        rpcMode = "grant_denied"
        val rpcGrantRes = publishableRepo.registerOrUpdateGuestSession(guestSession)
        assertTrue(rpcGrantRes.isFailure)
        val rpcGrantMsg = rpcGrantRes.exceptionOrNull()?.message.orEmpty()
        assertTrue(rpcGrantMsg.contains("anon"))
        assertTrue(rpcGrantMsg.contains("20261203_fix_rpc_grants_and_guest_chat.sql"))

        // 6. Firebase Third-Party Auth diagnostic explicitly references nudity-and-beauty
        val diag = publishableRepo.firebaseThirdPartyAuthDiagnostic(401)
        assertTrue(diag.contains("Firebase Third-Party Auth"))
        assertTrue(diag.contains("nudity-and-beauty"))
      } finally {
        server.stop(0)
      }
    }

  @Test
  fun `historical guest messages with null guestSessionId after session expiry remain visible and do not match new guest`() =
    runTest {
      val historicalGuestMsg =
        PublicChatMessage(
          id = "msg_hist_guest_1",
          senderType = PublicChatSenderType.GUEST,
          senderUid = null,
          guestSessionId = null,
          displayName = "زائر قديم",
          avatarUrl = null,
          colorKey = "cyan",
          body = "رسالة تاريخية بعد انتهاء الجلسة",
          createdAt = "2026-12-01T10:00:00Z",
        )
      val activeGuestMsg =
        PublicChatMessage(
          id = "msg_active_guest_2",
          senderType = PublicChatSenderType.GUEST,
          senderUid = null,
          guestSessionId = "guest_sess_new_2",
          displayName = "زائر جديد",
          avatarUrl = "https://example.com/g2.jpg",
          colorKey = "purple",
          body = "رسالة جديدة",
          createdAt = "2026-12-02T10:00:00Z",
        )

      // Historical guest message with null guestSessionId is NOT owned by the new guest or any member
      assertFalse(historicalGuestMsg.isOwnedBy(currentUid = null, currentGuestSessionId = "guest_sess_new_2"))
      assertFalse(historicalGuestMsg.isOwnedBy(currentUid = "uid_member_1", currentGuestSessionId = null))
      assertTrue(activeGuestMsg.isOwnedBy(currentUid = null, currentGuestSessionId = "guest_sess_new_2"))
      assertFalse(historicalGuestMsg.toParticipant().canReceivePrivateChat)

      // PublicChatViewModel preserves historical guest messages alongside new messages
      val fakeRepo = FakePublicChatRepository(initialPublicMessages = listOf(historicalGuestMsg, activeGuestMsg))
      val vm =
        PublicChatViewModel(
          repository = fakeRepo,
          guestSessionStore = InMemoryGuestSessionStore(),
          ioDispatcher = testDispatcher,
          clockMs = { currentTimeMs },
        )
      advanceUntilIdle()
      assertEquals(2, vm.uiState.value.messages.size)
      assertNull(vm.uiState.value.messages[0].guestSessionId)
      assertEquals(PublicChatSenderType.GUEST, vm.uiState.value.messages[0].senderType)
      assertEquals("رسالة تاريخية بعد انتهاء الجلسة", vm.uiState.value.messages[0].body)
    }
}



