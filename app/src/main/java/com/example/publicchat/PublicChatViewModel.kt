package com.example.publicchat

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class PublicChatUiState(
  val messages: List<PublicChatMessage> = emptyList(),
  val isInitialLoading: Boolean = true,
  val isLoadingOlder: Boolean = false,
  val hasMoreOlderMessages: Boolean = true,
  val isSendingPublic: Boolean = false,
  val connectionState: RealtimeConnectionState = RealtimeConnectionState.DISCONNECTED,
  val onlineCount: Int? = null,
  val publicErrorMessage: String? = null,
  val publicInfoBanner: String? = null,
  val isPublicChatOpen: Boolean = false,
  val isNicknameDialogOpen: Boolean = false,
  val nicknameInput: String = "",
  val nicknameError: String? = null,
  val isConfirmingNickname: Boolean = false,
  val guestSession: GuestChatSession? = null,
  val registeredIdentity: RegisteredChatIdentity? = null,
  val activeDisplayName: String = "",
  // Independent 1-on-1 member private chat
  val pendingPrivatePartnerAfterAuth: PublicChatParticipant? = null,
  val authPromptForPrivateChat: String? = null,
  val activePrivatePartner: PublicChatParticipant? = null,
  val activePrivateConversation: PrivateMemberConversation? = null,
  val privateMessages: List<PrivateMemberMessage> = emptyList(),
  val isLoadingPrivate: Boolean = false,
  val isLoadingOlderPrivate: Boolean = false,
  val hasMoreOlderPrivate: Boolean = true,
  val isSendingPrivate: Boolean = false,
  val privateConnectionState: RealtimeConnectionState = RealtimeConnectionState.DISCONNECTED,
  val privateErrorMessage: String? = null,
) {
  val isRegisteredUser: Boolean
    get() = registeredIdentity != null

  val previewMessages: List<PublicChatMessage>
    get() = if (messages.size <= 12) messages else messages.takeLast(12)

  val isPrivateChatOpen: Boolean
    get() = activePrivatePartner != null && registeredIdentity != null
}

class PublicChatViewModel(
  private val repository: PublicChatRepository,
  private val guestSessionStore: GuestSessionStore,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val clockMs: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

  private val _uiState = MutableStateFlow(PublicChatUiState())
  val uiState: StateFlow<PublicChatUiState> = _uiState.asStateFlow()

  private val ephemeralViewerKey = "viewer:${UUID.randomUUID()}"

  private var publicRealtimeHandle: PublicChatRealtimeHandle? = null
  private var publicRealtimeCollectorJobs: List<Job> = emptyList()

  private var privateRealtimeHandle: PrivateChatRealtimeHandle? = null
  private var privateRealtimeCollectorJobs: List<Job> = emptyList()

  private var isForegroundActive: Boolean = false
  private var lastPublicSentAtMs: Long = 0L
  private var lastPublicSentText: String = ""
  private var chosenMemberDisplayName: String? = null

  init {
    val savedGuest = runCatching { guestSessionStore.loadGuestSession() }.getOrNull()
    if (savedGuest != null) {
      _uiState.update {
        it.copy(
          guestSession = savedGuest,
          activeDisplayName = savedGuest.nickname,
        )
      }
    }
    loadRecentPublicMessages(isRefresh = false)
  }

  fun setForegroundActive(active: Boolean) {
    if (isForegroundActive == active) return
    isForegroundActive = active
    if (active) {
      ensurePublicRealtimeConnected()
      val conv = _uiState.value.activePrivateConversation
      val uid = _uiState.value.registeredIdentity?.uid
      if (conv != null && !uid.isNullOrBlank()) {
        ensurePrivateRealtimeConnected(conv.id, uid)
      }
    } else {
      disconnectPrivateRealtime()
      disconnectPublicRealtime()
    }
  }

  fun onAuthSessionChanged(identity: RegisteredChatIdentity?) {
    val previousUid = _uiState.value.registeredIdentity?.uid
    if (identity == null) {
      chosenMemberDisplayName = null
      disconnectPrivateRealtime()
      val savedGuest = _uiState.value.guestSession
      _uiState.update { state ->
        state.copy(
          registeredIdentity = null,
          activeDisplayName = savedGuest?.nickname.orEmpty(),
          activePrivatePartner = null,
          activePrivateConversation = null,
          privateMessages = emptyList(),
          isLoadingPrivate = false,
          privateErrorMessage = null,
          privateConnectionState = RealtimeConnectionState.DISCONNECTED,
        )
      }
      updateRealtimePresence()
      return
    }

    val resolvedDisplayName =
      chosenMemberDisplayName?.takeIf { it.isNotBlank() }
        ?: identity.displayName.trim().ifBlank { "عضو" }

    val pendingPartner = _uiState.value.pendingPrivatePartnerAfterAuth
    _uiState.update { state ->
      state.copy(
        registeredIdentity = identity,
        activeDisplayName = resolvedDisplayName,
        pendingPrivatePartnerAfterAuth = if (pendingPartner != null) null else state.pendingPrivatePartnerAfterAuth,
      )
    }

    if (previousUid != identity.uid) {
      updateRealtimePresence()
    }

    // Automatically redirect returning visitor straight into private chat with the tapped member!
    if (pendingPartner != null && pendingPartner.canReceivePrivateChat && pendingPartner.senderUid != identity.uid) {
      _uiState.update { it.copy(isPublicChatOpen = true) }
      openPrivateChatWith(pendingPartner)
    }
  }

  fun loadRecentPublicMessages(isRefresh: Boolean = false) {
    viewModelScope.launch {
      if (!isRefresh && _uiState.value.messages.isEmpty()) {
        _uiState.update { it.copy(isInitialLoading = true, publicErrorMessage = null) }
      }
      val result = withContext(ioDispatcher) { repository.fetchRecentPublicMessages(limit = PAGE_SIZE) }
      result
        .onSuccess { fetched ->
          _uiState.update { state ->
            val merged = mergePublicMessages(state.messages, fetched)
            state.copy(
              messages = merged,
              isInitialLoading = false,
              hasMoreOlderMessages = fetched.size >= PAGE_SIZE,
              publicErrorMessage = null,
            )
          }
        }
        .onFailure { error ->
          _uiState.update { state ->
            state.copy(
              isInitialLoading = false,
              publicErrorMessage = error.message ?: "تعذر تحميل رسائل الدردشة العامة حالياً.",
            )
          }
        }
    }
  }

  fun loadOlderPublicMessages() {
    val state = _uiState.value
    if (state.isLoadingOlder || !state.hasMoreOlderMessages) return
    val oldestTimestamp = state.messages.firstOrNull()?.createdAt?.takeIf { it.isNotBlank() } ?: return

    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingOlder = true) }
      val result =
        withContext(ioDispatcher) {
          repository.fetchRecentPublicMessages(limit = OLDER_PAGE_SIZE, beforeCreatedAt = oldestTimestamp)
        }
      result
        .onSuccess { older ->
          _uiState.update { current ->
            val merged = mergePublicMessages(older, current.messages)
            current.copy(
              messages = merged,
              isLoadingOlder = false,
              hasMoreOlderMessages = older.size >= OLDER_PAGE_SIZE,
            )
          }
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingOlder = false,
              publicErrorMessage = error.message ?: "تعذر تحميل الرسائل السابقة.",
            )
          }
        }
    }
  }

  fun onEnterPublicChatClicked() {
    val state = _uiState.value
    val prefill =
      if (state.registeredIdentity != null) {
        chosenMemberDisplayName
          ?.takeIf { it.isNotBlank() }
          ?: state.registeredIdentity.displayName.trim()
      } else {
        state.guestSession?.nickname.orEmpty()
      }
    _uiState.update {
      it.copy(
        isNicknameDialogOpen = true,
        nicknameInput = prefill,
        nicknameError = null,
        publicInfoBanner = null,
      )
    }
  }

  fun updateNicknameInput(value: String) {
    _uiState.update {
      it.copy(
        nicknameInput = value,
        nicknameError = null,
      )
    }
  }

  fun dismissNicknameDialog() {
    if (_uiState.value.isConfirmingNickname) return
    _uiState.update {
      it.copy(
        isNicknameDialogOpen = false,
        nicknameError = null,
      )
    }
  }

  fun confirmNicknameAndEnterChat() {
    val state = _uiState.value
    if (state.isConfirmingNickname) return

    val currentUid = state.registeredIdentity?.uid
    val currentGuestId = state.guestSession?.sessionId
    val otherRecentNames =
      state.messages
        .filterNot { it.isOwnedBy(currentUid, currentGuestId) }
        .map { it.displayName }

    val validation =
      PublicChatValidators.validateNickname(
        raw = state.nicknameInput,
        existingOtherNames = otherRecentNames,
        allowReservedForAdmin = state.registeredIdentity?.isAdmin == true,
      )

    if (validation is NicknameValidationResult.Invalid) {
      _uiState.update { it.copy(nicknameError = validation.reasonAr) }
      return
    }

    val cleanName = (validation as NicknameValidationResult.Valid).normalized

    if (state.registeredIdentity != null) {
      chosenMemberDisplayName = cleanName
      _uiState.update {
        it.copy(
          activeDisplayName = cleanName,
          isNicknameDialogOpen = false,
          nicknameError = null,
          isPublicChatOpen = true,
          publicErrorMessage = null,
        )
      }
      ensurePublicRealtimeConnected()
      updateRealtimePresence()
      return
    }

    // Guest visitor: create or update server-verified guest session
    viewModelScope.launch {
      _uiState.update { it.copy(isConfirmingNickname = true, nicknameError = null) }
      val draft = guestSessionStore.createDraftSession(cleanName)
      val result = withContext(ioDispatcher) { repository.registerOrUpdateGuestSession(draft) }
      result
        .onSuccess { confirmed ->
          guestSessionStore.saveGuestSession(confirmed)
          _uiState.update {
            it.copy(
              guestSession = confirmed,
              activeDisplayName = confirmed.nickname,
              isConfirmingNickname = false,
              isNicknameDialogOpen = false,
              nicknameError = null,
              isPublicChatOpen = true,
              publicErrorMessage = null,
            )
          }
          ensurePublicRealtimeConnected()
          updateRealtimePresence()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isConfirmingNickname = false,
              nicknameError = error.message ?: "تعذر تأكيد الاسم المستعار، يرجى المحاولة مرة أخرى.",
            )
          }
        }
    }
  }

  fun closePublicChat() {
    disconnectPrivateRealtime()
    _uiState.update {
      it.copy(
        isPublicChatOpen = false,
        activePrivatePartner = null,
        activePrivateConversation = null,
        privateMessages = emptyList(),
        privateErrorMessage = null,
        publicInfoBanner = null,
        publicErrorMessage = null,
      )
    }
  }

  fun sendPublicMessage(
    rawText: String,
    onSent: (() -> Unit)? = null,
  ) {
    val state = _uiState.value
    if (state.isSendingPublic) return

    val sanitized = PublicChatValidators.sanitizeMessageBody(rawText)
    if (sanitized.isFailure) {
      _uiState.update { it.copy(publicErrorMessage = sanitized.exceptionOrNull()?.message) }
      return
    }
    val cleanBody = sanitized.getOrThrow()

    val now = clockMs()
    if (now - lastPublicSentAtMs < MIN_SEND_INTERVAL_MS) {
      _uiState.update { it.copy(publicErrorMessage = "يرجى الانتظار لحظة قبل إرسال رسالة أخرى.") }
      return
    }
    if (cleanBody.equals(lastPublicSentText, ignoreCase = true) && now - lastPublicSentAtMs < DUPLICATE_GUARD_MS) {
      _uiState.update { it.copy(publicErrorMessage = "يُمنع تكرار نفس الرسالة بشكل متتابع.") }
      return
    }

    val registered = state.registeredIdentity
    val guest = state.guestSession
    if (registered == null && guest == null) {
      _uiState.update { it.copy(isNicknameDialogOpen = true, nicknameError = "يرجى اختيار اسم مستعار أولاً.") }
      return
    }

    val clientNonce = UUID.randomUUID().toString()
    viewModelScope.launch {
      _uiState.update { it.copy(isSendingPublic = true, publicErrorMessage = null) }
      try {
        val result =
          withContext(ioDispatcher) {
            if (registered != null) {
              val displayName =
                state.activeDisplayName.ifBlank { registered.displayName.trim().ifBlank { "عضو" } }
              repository.sendPublicMessageAsMember(
                identity = registered,
                displayName = displayName,
                body = cleanBody,
                clientNonce = clientNonce,
              )
            } else {
              repository.sendPublicMessageAsGuest(
                session = guest!!,
                body = cleanBody,
                clientNonce = clientNonce,
              )
            }
          }

        result
          .onSuccess { persisted ->
            lastPublicSentAtMs = clockMs()
            lastPublicSentText = cleanBody
            _uiState.update { current ->
              current.copy(
                messages = mergePublicMessages(current.messages, listOf(persisted)),
                publicErrorMessage = null,
              )
            }
            onSent?.invoke()
          }
          .onFailure { error ->
            _uiState.update {
              it.copy(publicErrorMessage = error.message ?: "تعذر إرسال الرسالة، تحقق من الاتصال وحاول مجدداً.")
            }
          }
      } finally {
        _uiState.update { it.copy(isSendingPublic = false) }
      }
    }
  }

  fun onParticipantClicked(participant: PublicChatParticipant) {
    val state = _uiState.value
    val currentIdentity = state.registeredIdentity

    // Tapping own name does nothing
    if (currentIdentity != null && participant.senderUid == currentIdentity.uid) return
    if (currentIdentity == null && participant.guestSessionId != null && participant.guestSessionId == state.guestSession?.sessionId) {
      return
    }

    // Cannot open 1-on-1 account chat with an unregistered guest
    if (!participant.canReceivePrivateChat) {
      _uiState.update {
        it.copy(
          publicInfoBanner = "هذا العضو يشارك كزائر حالياً، المحادثات الخاصة متاحة مع الأعضاء المسجلين فقط.",
        )
      }
      return
    }

    // Case 2: Visitor is NOT signed in -> block private chat, save target partner, prompt AccountAuthModal
    if (currentIdentity == null) {
      _uiState.update {
        it.copy(
          pendingPrivatePartnerAfterAuth = participant,
          authPromptForPrivateChat = PRIVATE_CHAT_AUTH_PROMPT,
        )
      }
      return
    }

    // Case 1: Signed-in user -> open direct 1-on-1 private chat
    openPrivateChatWith(participant)
  }

  fun consumeAuthPromptForPrivateChat() {
    _uiState.update { it.copy(authPromptForPrivateChat = null) }
  }

  fun clearPendingPrivatePartner() {
    _uiState.update { it.copy(pendingPrivatePartnerAfterAuth = null) }
  }

  fun clearPublicMessagesBanner() {
    _uiState.update { it.copy(publicErrorMessage = null, publicInfoBanner = null) }
  }

  fun clearPrivateError() {
    _uiState.update { it.copy(privateErrorMessage = null) }
  }

  private fun openPrivateChatWith(partner: PublicChatParticipant) {
    val identity = _uiState.value.registeredIdentity ?: return
    if (!partner.canReceivePrivateChat || partner.senderUid == identity.uid) return

    disconnectPrivateRealtime()
    _uiState.update {
      it.copy(
        activePrivatePartner = partner,
        activePrivateConversation = null,
        privateMessages = emptyList(),
        isLoadingPrivate = true,
        hasMoreOlderPrivate = true,
        privateErrorMessage = null,
        publicInfoBanner = null,
      )
    }

    viewModelScope.launch {
      val convResult =
        withContext(ioDispatcher) {
          repository.openOrCreatePrivateConversation(
            currentIdentity = identity.copy(
              displayName = _uiState.value.activeDisplayName.ifBlank { identity.displayName },
            ),
            partner = partner,
          )
        }
      if (_uiState.value.registeredIdentity?.uid != identity.uid ||
        _uiState.value.activePrivatePartner?.senderUid != partner.senderUid
      ) {
        return@launch
      }

      convResult
        .onSuccess { conversation ->
          _uiState.update { it.copy(activePrivateConversation = conversation) }
          val historyResult =
            withContext(ioDispatcher) {
              repository.fetchPrivateMemberMessages(
                conversationId = conversation.id,
                currentUid = identity.uid,
                limit = PRIVATE_PAGE_SIZE,
              )
            }
          if (_uiState.value.activePrivateConversation?.id != conversation.id) return@onSuccess
          historyResult
            .onSuccess { fetched ->
              _uiState.update { current ->
                current.copy(
                  privateMessages = mergePrivateMessages(current.privateMessages, fetched),
                  isLoadingPrivate = false,
                  hasMoreOlderPrivate = fetched.size >= PRIVATE_PAGE_SIZE,
                  privateErrorMessage = null,
                )
              }
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  isLoadingPrivate = false,
                  privateErrorMessage = err.message ?: "تعذر تحميل رسائل المحادثة الخاصة.",
                )
              }
            }
          ensurePrivateRealtimeConnected(conversation.id, identity.uid)
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isLoadingPrivate = false,
              privateErrorMessage = error.message ?: "تعذر فتح المحادثة الخاصة حالياً.",
            )
          }
        }
    }
  }

  fun loadOlderPrivateMessages() {
    val state = _uiState.value
    val uid = state.registeredIdentity?.uid ?: return
    val conv = state.activePrivateConversation ?: return
    if (state.isLoadingOlderPrivate || !state.hasMoreOlderPrivate) return
    val oldest = state.privateMessages.firstOrNull()?.createdAt?.takeIf { it.isNotBlank() } ?: return

    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingOlderPrivate = true) }
      val result =
        withContext(ioDispatcher) {
          repository.fetchPrivateMemberMessages(
            conversationId = conv.id,
            currentUid = uid,
            limit = OLDER_PAGE_SIZE,
            beforeCreatedAt = oldest,
          )
        }
      if (_uiState.value.activePrivateConversation?.id != conv.id) return@launch
      result
        .onSuccess { older ->
          _uiState.update { current ->
            current.copy(
              privateMessages = mergePrivateMessages(older, current.privateMessages),
              isLoadingOlderPrivate = false,
              hasMoreOlderPrivate = older.size >= OLDER_PAGE_SIZE,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingOlderPrivate = false,
              privateErrorMessage = err.message ?: "تعذر تحميل الرسائل السابقة.",
            )
          }
        }
    }
  }

  fun sendPrivateMessage(
    rawText: String,
    onSent: (() -> Unit)? = null,
  ) {
    val state = _uiState.value
    if (state.isSendingPrivate) return
    val uid = state.registeredIdentity?.uid ?: run {
      _uiState.update { it.copy(privateErrorMessage = PRIVATE_CHAT_AUTH_PROMPT) }
      return
    }
    val conv = state.activePrivateConversation ?: return

    val sanitized =
      PublicChatValidators.sanitizeMessageBody(
        rawText,
        maxLength = PublicChatValidators.MAX_PRIVATE_MESSAGE_LENGTH,
      )
    if (sanitized.isFailure) {
      _uiState.update { it.copy(privateErrorMessage = sanitized.exceptionOrNull()?.message) }
      return
    }
    val cleanBody = sanitized.getOrThrow()
    val clientNonce = UUID.randomUUID().toString()

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingPrivate = true, privateErrorMessage = null) }
      try {
        val result =
          withContext(ioDispatcher) {
            repository.sendPrivateMemberMessage(
              conversationId = conv.id,
              currentUid = uid,
              body = cleanBody,
              clientNonce = clientNonce,
            )
          }
        result
          .onSuccess { persisted ->
            if (_uiState.value.activePrivateConversation?.id != conv.id) return@onSuccess
            _uiState.update { current ->
              current.copy(
                privateMessages = mergePrivateMessages(current.privateMessages, listOf(persisted)),
                privateErrorMessage = null,
              )
            }
            onSent?.invoke()
          }
          .onFailure { error ->
            _uiState.update {
              it.copy(privateErrorMessage = error.message ?: "تعذر إرسال الرسالة الخاصة.")
            }
          }
      } finally {
        _uiState.update { it.copy(isSendingPrivate = false) }
      }
    }
  }

  fun closePrivateChat() {
    disconnectPrivateRealtime()
    _uiState.update {
      it.copy(
        activePrivatePartner = null,
        activePrivateConversation = null,
        privateMessages = emptyList(),
        isLoadingPrivate = false,
        isLoadingOlderPrivate = false,
        privateErrorMessage = null,
        privateConnectionState = RealtimeConnectionState.DISCONNECTED,
      )
    }
  }

  private fun currentPresenceKeyAndType(): Pair<String, PublicChatSenderType> {
    val reg = _uiState.value.registeredIdentity
    if (reg != null) return "reg:${reg.uid}" to PublicChatSenderType.REGISTERED
    val guest = _uiState.value.guestSession
    if (guest != null) return "guest:${guest.sessionId}" to PublicChatSenderType.GUEST
    return ephemeralViewerKey to PublicChatSenderType.GUEST
  }

  private fun updateRealtimePresence() {
    val (key, type) = currentPresenceKeyAndType()
    publicRealtimeHandle?.updatePresenceIdentity(key, type)
  }

  private fun ensurePublicRealtimeConnected() {
    if (publicRealtimeHandle != null) return
    val (key, type) = currentPresenceKeyAndType()
    val handle = repository.openPublicRealtime(presenceKey = key, senderType = type) ?: return
    publicRealtimeHandle = handle

    val stateJob =
      viewModelScope.launch {
        handle.connectionState.collect { connState ->
          _uiState.update { it.copy(connectionState = connState) }
        }
      }
    val presenceJob =
      viewModelScope.launch {
        handle.onlineCount.collect { count ->
          _uiState.update { it.copy(onlineCount = count) }
        }
      }
    val messagesJob =
      viewModelScope.launch {
        handle.incomingPublicMessages.collect { incoming ->
          _uiState.update { current ->
            current.copy(messages = mergePublicMessages(current.messages, listOf(incoming)))
          }
        }
      }
    val reconnectJob =
      viewModelScope.launch {
        handle.reconnectedEvents.collect {
          loadRecentPublicMessages(isRefresh = true)
        }
      }
    publicRealtimeCollectorJobs = listOf(stateJob, presenceJob, messagesJob, reconnectJob)
  }

  private fun disconnectPublicRealtime() {
    publicRealtimeCollectorJobs.forEach { it.cancel() }
    publicRealtimeCollectorJobs = emptyList()
    publicRealtimeHandle?.close()
    publicRealtimeHandle = null
    _uiState.update {
      it.copy(
        connectionState = RealtimeConnectionState.DISCONNECTED,
        onlineCount = null,
      )
    }
  }

  private fun ensurePrivateRealtimeConnected(conversationId: String, currentUid: String) {
    disconnectPrivateRealtime()
    val handle = repository.openPrivateRealtime(conversationId = conversationId, currentUid = currentUid) ?: return
    privateRealtimeHandle = handle

    val stateJob =
      viewModelScope.launch {
        handle.connectionState.collect { connState ->
          _uiState.update { it.copy(privateConnectionState = connState) }
        }
      }
    val msgJob =
      viewModelScope.launch {
        handle.incomingPrivateMessages.collect { incoming ->
          if (_uiState.value.activePrivateConversation?.id == conversationId) {
            _uiState.update { current ->
              current.copy(
                privateMessages = mergePrivateMessages(current.privateMessages, listOf(incoming)),
              )
            }
          }
        }
      }
    val reconnectJob =
      viewModelScope.launch {
        handle.reconnectedEvents.collect {
          val conv = _uiState.value.activePrivateConversation ?: return@collect
          val uid = _uiState.value.registeredIdentity?.uid ?: return@collect
          if (conv.id != conversationId) return@collect
          val refreshed =
            withContext(ioDispatcher) {
              repository.fetchPrivateMemberMessages(conv.id, uid, limit = PRIVATE_PAGE_SIZE)
            }
          refreshed.onSuccess { list ->
            if (_uiState.value.activePrivateConversation?.id == conv.id) {
              _uiState.update { current ->
                current.copy(privateMessages = mergePrivateMessages(current.privateMessages, list))
              }
            }
          }
        }
      }
    privateRealtimeCollectorJobs = listOf(stateJob, msgJob, reconnectJob)
  }

  private fun disconnectPrivateRealtime() {
    privateRealtimeCollectorJobs.forEach { it.cancel() }
    privateRealtimeCollectorJobs = emptyList()
    privateRealtimeHandle?.close()
    privateRealtimeHandle = null
  }

  override fun onCleared() {
    disconnectPrivateRealtime()
    disconnectPublicRealtime()
    super.onCleared()
  }

  private fun mergePublicMessages(
    first: List<PublicChatMessage>,
    second: List<PublicChatMessage>,
  ): List<PublicChatMessage> {
    if (first.isEmpty() && second.isEmpty()) return emptyList()
    val byId = LinkedHashMap<String, PublicChatMessage>(first.size + second.size)
    val seenNonces = HashSet<String>()
    (first + second).forEach { msg ->
      val existingById = byId[msg.id]
      if (existingById != null) {
        byId[msg.id] = msg
      } else {
        val nonce = msg.clientNonce?.takeIf { it.isNotBlank() }
        if (nonce != null && nonce in seenNonces) {
          return@forEach
        }
        byId[msg.id] = msg
        if (nonce != null) seenNonces.add(nonce)
      }
    }
    return byId.values.sortedWith(compareBy<PublicChatMessage> { it.createdAt }.thenBy { it.id })
  }

  private fun mergePrivateMessages(
    first: List<PrivateMemberMessage>,
    second: List<PrivateMemberMessage>,
  ): List<PrivateMemberMessage> {
    if (first.isEmpty() && second.isEmpty()) return emptyList()
    val byId = LinkedHashMap<String, PrivateMemberMessage>(first.size + second.size)
    val seenNonces = HashSet<String>()
    (first + second).forEach { msg ->
      if (byId.containsKey(msg.id)) {
        byId[msg.id] = msg
      } else {
        val nonce = msg.clientNonce?.takeIf { it.isNotBlank() }
        if (nonce != null && nonce in seenNonces) return@forEach
        byId[msg.id] = msg
        if (nonce != null) seenNonces.add(nonce)
      }
    }
    return byId.values.sortedWith(compareBy<PrivateMemberMessage> { it.createdAt }.thenBy { it.id })
  }

  companion object {
    const val PRIVATE_CHAT_AUTH_PROMPT = "للدردشة الخاصة مع الأعضاء، يرجى تسجيل الدخول أو إنشاء حساب أولاً."
    private const val PAGE_SIZE = 40
    private const val PRIVATE_PAGE_SIZE = 50
    private const val OLDER_PAGE_SIZE = 30
    private const val MIN_SEND_INTERVAL_MS = 1_000L
    private const val DUPLICATE_GUARD_MS = 10_000L

    fun factory(context: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          val appContext = context.applicationContext
          return PublicChatViewModel(
            repository = SupabasePublicChatRepository(),
            guestSessionStore = ChatGuestSessionManager(appContext),
          ) as T
        }
      }
  }
}
