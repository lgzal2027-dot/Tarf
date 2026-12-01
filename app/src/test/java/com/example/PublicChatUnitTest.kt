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
import com.example.publicchat.RealtimeConnectionState
import com.example.publicchat.RegisteredChatIdentity
import com.example.publicchat.UploadedGuestAvatar
import com.example.publicchat.UserPrivateInboxRealtimeHandle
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
    colorKey: String?,
    avatarUrl: String?,
  ): Result<MemberChatSettings> {
    val uid = activeCallerUid ?: "uid_default"
    val existing = memberSettingsByUid[uid]
    val next =
      if (colorKey != null) {
        if (!ChatColorOption.isAllowedKey(colorKey)) {
          return Result.failure(IllegalArgumentException("لون غير معتمد."))
        }
        MemberChatSettings(
          userUid = uid,
          colorKey = colorKey,
          avatarUrl = avatarUrl ?: existing?.avatarUrl,
        )
      } else {
        existing ?: MemberChatSettings(
          userUid = uid,
          colorKey = ChatColorOption.Default.key,
          avatarUrl = avatarUrl,
        )
      }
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
    val existing = publicMessages.firstOrNull { it.clientNonce == clientNonce }
    if (existing != null) return Result.success(existing)
    idCounter += 1
    val sec = idCounter.toString().padStart(4, '0')
    val colorKey = memberSettingsByUid[identity.uid]?.colorKey ?: identity.colorKey
    val msg =
      PublicChatMessage(
        id = "pub_$idCounter",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = identity.uid,
        guestSessionId = null,
        displayName = displayName,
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

    // Registered user updates color to GOLD -> persisted & synced to presence
    vm.openColorPickerDialog()
    assertTrue(vm.uiState.value.isColorPickerDialogOpen)
    vm.updateMemberChatColor(ChatColorOption.GOLD)
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isColorPickerDialogOpen)
    assertEquals(ChatColorOption.GOLD.key, vm.uiState.value.memberColorKey)
    assertEquals(ChatColorOption.GOLD.key, repo.memberSettingsByUid["uid_faisal"]?.colorKey)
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
}
