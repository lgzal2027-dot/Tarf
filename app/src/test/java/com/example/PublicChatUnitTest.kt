package com.example

import com.example.publicchat.GuestChatSession
import com.example.publicchat.GuestSessionStore
import com.example.publicchat.NicknameValidationResult
import com.example.publicchat.PrivateChatRealtimeHandle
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

  override fun createDraftSession(nickname: String): GuestChatSession {
    val existing = stored
    if (existing != null) {
      return existing.copy(nickname = nickname)
    }
    draftCounter += 1
    return GuestChatSession(
      sessionId = "guest-session-$draftCounter",
      sessionToken = "tok_${draftCounter}_${"a".repeat(32)}",
      nickname = nickname,
    )
  }
}

private class FakePublicRealtimeHandle(
  var presenceKey: String,
  var senderType: PublicChatSenderType,
) : PublicChatRealtimeHandle {
  val connectionFlow = MutableStateFlow(RealtimeConnectionState.CONNECTED)
  val onlineCountFlow = MutableStateFlow<Int?>(null)
  val incomingFlow = MutableSharedFlow<PublicChatMessage>(extraBufferCapacity = 32)
  val reconnectFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
  var closed: Boolean = false
  val presenceUpdates = mutableListOf<Pair<String, PublicChatSenderType>>()

  override val connectionState: StateFlow<RealtimeConnectionState> = connectionFlow.asStateFlow()
  override val onlineCount: StateFlow<Int?> = onlineCountFlow.asStateFlow()
  override val incomingPublicMessages: SharedFlow<PublicChatMessage> = incomingFlow.asSharedFlow()
  override val reconnectedEvents: SharedFlow<Unit> = reconnectFlow.asSharedFlow()

  override fun updatePresenceIdentity(presenceKey: String, senderType: PublicChatSenderType) {
    this.presenceKey = presenceKey
    this.senderType = senderType
    presenceUpdates += presenceKey to senderType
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
  val incomingFlow = MutableSharedFlow<PrivateMemberMessage>(extraBufferCapacity = 32)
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

private class FakePublicChatRepository(
  initialPublicMessages: List<PublicChatMessage> = emptyList(),
) : PublicChatRepository {
  val publicMessages = initialPublicMessages.toMutableList()
  val guestSessions = linkedMapOf<String, GuestChatSession>()
  val privateConversations = linkedMapOf<String, PrivateMemberConversation>()
  val privateMessagesByConv = linkedMapOf<String, MutableList<PrivateMemberMessage>>()

  val openedPublicHandles = mutableListOf<FakePublicRealtimeHandle>()
  val openedPrivateHandles = mutableListOf<FakePrivateRealtimeHandle>()

  var idCounter = 100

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

  override suspend fun registerOrUpdateGuestSession(session: GuestChatSession): Result<GuestChatSession> {
    guestSessions[session.sessionId] = session
    return Result.success(session)
  }

  override suspend fun sendPublicMessageAsGuest(
    session: GuestChatSession,
    body: String,
    clientNonce: String,
  ): Result<PublicChatMessage> {
    val existing = publicMessages.firstOrNull { it.clientNonce == clientNonce }
    if (existing != null) return Result.success(existing)
    idCounter += 1
    val msg =
      PublicChatMessage(
        id = "pub_$idCounter",
        senderType = PublicChatSenderType.GUEST,
        senderUid = null,
        guestSessionId = session.sessionId,
        displayName = session.nickname,
        avatarUrl = null,
        body = body,
        createdAt = "2026-11-30T12:00:${idCounter % 60}.000Z",
        clientNonce = clientNonce,
      )
    publicMessages += msg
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
    val msg =
      PublicChatMessage(
        id = "pub_$idCounter",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = identity.uid,
        guestSessionId = null,
        displayName = displayName,
        avatarUrl = identity.avatarUrl,
        body = body,
        createdAt = "2026-11-30T12:01:${idCounter % 60}.000Z",
        clientNonce = clientNonce,
      )
    publicMessages += msg
    return Result.success(msg)
  }

  override suspend fun openOrCreatePrivateConversation(
    currentIdentity: RegisteredChatIdentity,
    partner: PublicChatParticipant,
  ): Result<PrivateMemberConversation> {
    val partnerUid = partner.senderUid ?: return Result.failure(IllegalArgumentException("Partner has no uid"))
    val (low, high) =
      if (currentIdentity.uid < partnerUid) {
        currentIdentity.uid to partnerUid
      } else {
        partnerUid to currentIdentity.uid
      }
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
          lastMessagePreview = "",
          lastMessageAt = "2026-11-30T12:05:00Z",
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
    val list = privateMessagesByConv[conversationId].orEmpty()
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
    val msg =
      PrivateMemberMessage(
        id = "priv_$idCounter",
        conversationId = conversationId,
        senderUid = currentUid,
        recipientUid = recipientUid,
        body = body,
        createdAt = "2026-11-30T12:10:${idCounter % 60}.000Z",
        isFromCurrentUser = true,
        clientNonce = clientNonce,
      )
    list += msg
    return Result.success(msg)
  }

  override fun openPublicRealtime(
    presenceKey: String,
    senderType: PublicChatSenderType,
  ): PublicChatRealtimeHandle {
    val handle = FakePublicRealtimeHandle(presenceKey, senderType)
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
        body = "السلام عليكم، أهلاً بالجميع",
        createdAt = "2026-11-30T10:00:00Z",
      ),
      PublicChatMessage(
        id = "m2",
        senderType = PublicChatSenderType.GUEST,
        senderUid = null,
        guestSessionId = "guest_other",
        displayName = "زائر_لطيف",
        avatarUrl = null,
        body = "وعليكم السلام",
        createdAt = "2026-11-30T10:01:00Z",
      ),
    )

  @Test
  fun `signed out visitor sees live public messages read-only without needing login`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val store = InMemoryGuestSessionStore()
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    advanceUntilIdle()

    val state = vm.uiState.value
    assertFalse(state.isInitialLoading)
    assertFalse(state.isRegisteredUser)
    assertEquals(2, state.messages.size)
    assertEquals(2, state.previewMessages.size)
    assertNull(state.onlineCount) // Never shows a fake count before presence sync
  }

  @Test
  fun `nickname validator blocks empty, short, reserved admin, urls, abusive, and duplicate active names`() {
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
    // Valid clean nickname passes
    val valid = PublicChatValidators.validateNickname("  فارس الرياض  ", existingOtherNames = listOf("نورة"))
    assertTrue(valid is NicknameValidationResult.Valid)
    assertEquals("فارس الرياض", (valid as NicknameValidationResult.Valid).normalized)
  }

  @Test
  fun `guest enters with nickname, persists local session, sends message, and receives realtime without duplication`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      val store = InMemoryGuestSessionStore()
      val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm.setForegroundActive(true)
      advanceUntilIdle()

      vm.onEnterPublicChatClicked()
      assertTrue(vm.uiState.value.isNicknameDialogOpen)

      // Attempt empty nickname first -> blocked with error
      vm.updateNicknameInput("   ")
      vm.confirmNicknameAndEnterChat()
      assertNotNull(vm.uiState.value.nicknameError)
      assertFalse(vm.uiState.value.isPublicChatOpen)

      // Valid nickname -> saved locally & opens full-screen public chat
      vm.updateNicknameInput("فارس")
      vm.confirmNicknameAndEnterChat()
      advanceUntilIdle()

      assertFalse(vm.uiState.value.isNicknameDialogOpen)
      assertTrue(vm.uiState.value.isPublicChatOpen)
      assertNotNull(store.stored)
      assertEquals("فارس", store.stored?.nickname)

      // Send message as guest
      var onSentCalled = false
      vm.sendPublicMessage("مرحباً بالجميع") { onSentCalled = true }
      advanceUntilIdle()

      assertTrue(onSentCalled)
      val sent = vm.uiState.value.messages.last()
      assertEquals(PublicChatSenderType.GUEST, sent.senderType)
      assertEquals("فارس", sent.displayName)
      assertEquals("مرحباً بالجميع", sent.body)

      // Echo the same message back via Realtime (same id & clientNonce) -> no duplication!
      val handle = repo.openedPublicHandles.last()
      handle.incomingFlow.emit(sent)
      advanceUntilIdle()
      assertEquals(3, vm.uiState.value.messages.size)

      // Incoming message from another member arrives live
      handle.incomingFlow.emit(
        PublicChatMessage(
          id = "m_live_1",
          senderType = PublicChatSenderType.REGISTERED,
          senderUid = "uid_khaled",
          guestSessionId = null,
          displayName = "خالد",
          avatarUrl = null,
          body = "أهلاً بك يا فارس",
          createdAt = "2026-11-30T12:02:00Z",
        ),
      )
      advanceUntilIdle()
      assertEquals(4, vm.uiState.value.messages.size)
      assertEquals("أهلاً بك يا فارس", vm.uiState.value.messages.last().body)
    }

  @Test
  fun `registered user sends with real uid, name, and avatar and opens isolated 1-on-1 private chat on member tap`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      val store = InMemoryGuestSessionStore()
      val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm.setForegroundActive(true)
      vm.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_faisal",
          displayName = "فيصل",
          avatarUrl = "https://example.com/faisal.png",
          isAdmin = false,
        ),
      )
      advanceUntilIdle()

      // Open nickname dialog -> prefilled with registered display name
      vm.onEnterPublicChatClicked()
      assertEquals("فيصل", vm.uiState.value.nicknameInput)
      vm.confirmNicknameAndEnterChat()
      advanceUntilIdle()
      assertTrue(vm.uiState.value.isPublicChatOpen)

      // Send public message as registered user
      vm.sendPublicMessage("مساء الخير")
      advanceUntilIdle()
      val sent = vm.uiState.value.messages.last()
      assertEquals(PublicChatSenderType.REGISTERED, sent.senderType)
      assertEquals("uid_faisal", sent.senderUid)
      assertEquals("https://example.com/faisal.png", sent.avatarUrl)

      // Tap registered member "نورة" -> opens direct private chat immediately
      val noura = repo.publicMessages.first().toParticipant()
      vm.onParticipantClicked(noura)
      advanceUntilIdle()

      assertTrue(vm.uiState.value.isPrivateChatOpen)
      assertEquals("uid_noura", vm.uiState.value.activePrivatePartner?.senderUid)
      assertNotNull(vm.uiState.value.activePrivateConversation)
      assertEquals(1, repo.openedPrivateHandles.size)

      // Send private message & receive live reply
      vm.sendPrivateMessage("مرحباً نورة، تشرفت بك")
      advanceUntilIdle()
      assertEquals(1, vm.uiState.value.privateMessages.size)

      val privHandle = repo.openedPrivateHandles.last()
      privHandle.incomingFlow.emit(
        PrivateMemberMessage(
          id = "priv_reply_1",
          conversationId = vm.uiState.value.activePrivateConversation!!.id,
          senderUid = "uid_noura",
          recipientUid = "uid_faisal",
          body = "أهلاً فيصل!",
          createdAt = "2026-11-30T12:11:00Z",
          isFromCurrentUser = false,
        ),
      )
      advanceUntilIdle()
      assertEquals(2, vm.uiState.value.privateMessages.size)
      assertEquals("أهلاً فيصل!", vm.uiState.value.privateMessages.last().body)

      // Back from private chat closes private realtime handle and restores Public Chat
      vm.closePrivateChat()
      assertFalse(vm.uiState.value.isPrivateChatOpen)
      assertTrue(vm.uiState.value.isPublicChatOpen)
      assertTrue(privHandle.closed)
    }

  @Test
  fun `guest tapping registered member is prompted to sign in and auto-redirected to private chat after auth`() =
    runTest {
      val repo = FakePublicChatRepository(seedMessages())
      val store = InMemoryGuestSessionStore(
        GuestChatSession("guest-1", "tok_1", "أبو سارة"),
      )
      val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
      vm.setForegroundActive(true)
      advanceUntilIdle()

      vm.onEnterPublicChatClicked()
      vm.confirmNicknameAndEnterChat()
      advanceUntilIdle()

      // Guest taps registered member "نورة"
      val noura = repo.publicMessages.first().toParticipant()
      vm.onParticipantClicked(noura)

      // Private chat must NOT open; exact Arabic prompt must be emitted; partner saved
      assertFalse(vm.uiState.value.isPrivateChatOpen)
      assertEquals(PublicChatViewModel.PRIVATE_CHAT_AUTH_PROMPT, vm.uiState.value.authPromptForPrivateChat)
      assertEquals("uid_noura", vm.uiState.value.pendingPrivatePartnerAfterAuth?.senderUid)
      assertTrue(repo.openedPrivateHandles.isEmpty())

      // Direct sendPrivateMessage attempt while guest is rejected
      vm.sendPrivateMessage("محاولة غير مصرح بها")
      assertEquals(PublicChatViewModel.PRIVATE_CHAT_AUTH_PROMPT, vm.uiState.value.privateErrorMessage)

      // Guest completes sign-in -> automatically redirected into private chat with "نورة"!
      vm.consumeAuthPromptForPrivateChat()
      vm.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = "uid_new_member",
          displayName = "أبو سارة",
          avatarUrl = null,
          isAdmin = false,
        ),
      )
      advanceUntilIdle()

      assertTrue(vm.uiState.value.isPublicChatOpen)
      assertTrue(vm.uiState.value.isPrivateChatOpen)
      assertEquals("uid_noura", vm.uiState.value.activePrivatePartner?.senderUid)
      assertNotNull(vm.uiState.value.activePrivateConversation)
      assertNull(vm.uiState.value.pendingPrivatePartnerAfterAuth)
    }

  @Test
  fun `tapping a guest participant shows clear info notice instead of dead-end private chat`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val store = InMemoryGuestSessionStore()
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vm.onAuthSessionChanged(RegisteredChatIdentity("uid_me", "أنا"))
    advanceUntilIdle()

    val guestParticipant = repo.publicMessages[1].toParticipant()
    assertFalse(guestParticipant.canReceivePrivateChat)
    vm.onParticipantClicked(guestParticipant)

    assertFalse(vm.uiState.value.isPrivateChatOpen)
    assertNotNull(vm.uiState.value.publicInfoBanner)
  }

  @Test
  fun `non-participant cannot fetch or send messages in another private conversation`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val conv =
      repo.openOrCreatePrivateConversation(
        currentIdentity = RegisteredChatIdentity("uid_a", "أحمد"),
        partner = PublicChatParticipant(PublicChatSenderType.REGISTERED, senderUid = "uid_b", displayName = "نورة"),
      ).getOrThrow()

    // Participant uid_a can send & read
    val sent = repo.sendPrivateMemberMessage(conv.id, "uid_a", "رسالة خاصة", "nonce-1")
    assertTrue(sent.isSuccess)
    assertEquals(1, repo.fetchPrivateMemberMessages(conv.id, "uid_b").getOrThrow().size)

    // Unrelated third user uid_c is strictly denied both read and write
    assertTrue(repo.fetchPrivateMemberMessages(conv.id, "uid_c").isFailure)
    assertTrue(repo.sendPrivateMemberMessage(conv.id, "uid_c", "تطفل", "nonce-2").isFailure)
  }

  @Test
  fun `disconnect, reconnect, presence sync, rate limiting, and lifecycle cleanup work reliably`() = runTest {
    val repo = FakePublicChatRepository(seedMessages())
    val store = InMemoryGuestSessionStore(GuestChatSession("guest-1", "tok_1", "سالم"))
    val vm = PublicChatViewModel(repo, store, ioDispatcher = testDispatcher, clockMs = { currentTimeMs })
    vm.setForegroundActive(true)
    advanceUntilIdle()

    val handle = repo.openedPublicHandles.last()
    // Presence updates accurately
    handle.onlineCountFlow.value = 14
    advanceUntilIdle()
    assertEquals(14, vm.uiState.value.onlineCount)

    // Simulate network drop and reconnect with missed message on server
    handle.connectionFlow.value = RealtimeConnectionState.RECONNECTING
    advanceUntilIdle()
    assertEquals(RealtimeConnectionState.RECONNECTING, vm.uiState.value.connectionState)

    repo.publicMessages +=
      PublicChatMessage(
        id = "m_missed_during_drop",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = "uid_noura",
        guestSessionId = null,
        displayName = "نورة",
        avatarUrl = null,
        body = "رسالة أثناء الانقطاع",
        createdAt = "2026-11-30T11:59:00Z",
      )
    handle.connectionFlow.value = RealtimeConnectionState.CONNECTED
    handle.reconnectFlow.emit(Unit)
    advanceUntilIdle()
    assertEquals(3, vm.uiState.value.messages.size)
    assertEquals("رسالة أثناء الانقطاع", vm.uiState.value.messages.last().body)

    // Rate-limit rapid send (< 1s)
    vm.sendPublicMessage("أول رسالة")
    advanceUntilIdle()
    currentTimeMs += 200L // within 1000ms cooldown
    vm.sendPublicMessage("ثاني رسالة سريعة")
    advanceUntilIdle()
    assertNotNull(vm.uiState.value.publicErrorMessage)
    assertEquals(4, vm.uiState.value.messages.size)

    // Duplicate message guard (< 10s)
    currentTimeMs += 2_000L
    vm.sendPublicMessage("أول رسالة")
    advanceUntilIdle()
    assertNotNull(vm.uiState.value.publicErrorMessage)
    assertEquals(4, vm.uiState.value.messages.size)

    // Backgrounding disconnects Realtime cleanly and clears stale onlineCount
    vm.setForegroundActive(false)
    assertTrue(handle.closed)
    assertEquals(RealtimeConnectionState.DISCONNECTED, vm.uiState.value.connectionState)
    assertNull(vm.uiState.value.onlineCount)

    // Returning to foreground opens a fresh Realtime handle
    vm.setForegroundActive(true)
    advanceUntilIdle()
    assertEquals(2, repo.openedPublicHandles.size)
  }
}
