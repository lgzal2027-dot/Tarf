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
  val onlineMembers: List<OnlineChatMember> = emptyList(),
  val publicErrorMessage: String? = null,
  val publicInfoBanner: String? = null,
  val isPublicChatOpen: Boolean = false,
  val isOnlineMembersSheetOpen: Boolean = false,
  val isPrivateInboxOpen: Boolean = false,
  val isMemberSettingsDialogOpen: Boolean = false,
  val isGuestReminderVisible: Boolean = true,
  // Guest entry dialog state (strictly per-session, never persisted to disk)
  val isNicknameDialogOpen: Boolean = false,
  val nicknameInput: String = "",
  val guestAvatarLocalUri: String? = null,
  val selectedColorKey: String = ChatColorOption.Default.key,
  val nicknameError: String? = null,
  val isConfirmingNickname: Boolean = false,
  val guestSession: GuestChatSession? = null,
  // Registered member identity & persistent chat name + color preferences
  val registeredIdentity: RegisteredChatIdentity? = null,
  val memberColorKey: String = ChatColorOption.Default.key,
  val isSavingMemberSettings: Boolean = false,
  val memberSettingsError: String? = null,
  val activeDisplayName: String = "",
  // Member profile action popup (request private chat)
  val selectedMemberForAction: PublicChatParticipant? = null,
  val isSendingPrivateRequest: Boolean = false,
  // Private requests, inbox conversations, and live notifications
  val privateRequests: List<PrivateChatRequest> = emptyList(),
  val privateConversations: List<PrivateMemberConversation> = emptyList(),
  val isLoadingInbox: Boolean = false,
  val respondingRequestIds: Set<String> = emptySet(),
  val incomingLiveNotification: ChatNotificationItem? = null,
  // Independent 1-on-1 member private chat screen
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

  val activeColorKey: String
    get() =
      if (isRegisteredUser) {
        memberColorKey
      } else {
        guestSession?.colorKey ?: selectedColorKey
      }

  val activeColorOption: ChatColorOption
    get() = ChatColorOption.fromKey(activeColorKey)

  val previewMessages: List<PublicChatMessage>
    get() = if (messages.size <= 12) messages else messages.takeLast(12)

  val isPrivateChatOpen: Boolean
    get() = activePrivatePartner != null && registeredIdentity != null

  val pendingIncomingRequests: List<PrivateChatRequest>
    get() {
      val uid = registeredIdentity?.uid ?: return emptyList()
      return privateRequests.filter {
        it.status == PrivateChatRequestStatus.PENDING && it.recipientUid == uid
      }
    }

  val pendingOutgoingRequests: List<PrivateChatRequest>
    get() {
      val uid = registeredIdentity?.uid ?: return emptyList()
      return privateRequests.filter {
        it.status == PrivateChatRequestStatus.PENDING && it.senderUid == uid
      }
    }

  val totalUnreadPrivateMessages: Int
    get() = privateConversations.sumOf { it.unreadCount.coerceAtLeast(0) }

  val totalPrivateBadgeCount: Int
    get() = pendingIncomingRequests.size + totalUnreadPrivateMessages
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

  private var inboxRealtimeHandle: UserPrivateInboxRealtimeHandle? = null
  private var inboxRealtimeCollectorJobs: List<Job> = emptyList()

  private var isForegroundActive: Boolean = false
  private var publicRealtimeConnectedUid: String? = null
  private var lastPublicSentAtMs: Long = 0L
  private var lastPublicSentText: String = ""
  private var chosenMemberDisplayName: String? = null

  init {
    // Guest sessions are strictly in-memory per session (never restored from disk).
    val currentGuest = runCatching { guestSessionStore.loadGuestSession() }.getOrNull()
    if (currentGuest != null) {
      _uiState.update {
        it.copy(
          guestSession = currentGuest,
          activeDisplayName = currentGuest.nickname,
          selectedColorKey = currentGuest.colorKey,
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
      val uid = _uiState.value.registeredIdentity?.uid
      if (!uid.isNullOrBlank()) {
        ensureUserInboxRealtimeConnected(uid)
        refreshPrivateInboxAndRequests(uid)
      }
      val conv = _uiState.value.activePrivateConversation
      if (conv != null && !uid.isNullOrBlank()) {
        ensurePrivateRealtimeConnected(conv.id, uid)
      }
    } else {
      disconnectPrivateRealtime()
      disconnectUserInboxRealtime()
      disconnectPublicRealtime()
    }
  }

  fun onAuthSessionChanged(identity: RegisteredChatIdentity?) {
    val previousUid = _uiState.value.registeredIdentity?.uid
    if (identity == null) {
      chosenMemberDisplayName = null
      disconnectPrivateRealtime()
      disconnectUserInboxRealtime()
      val currentGuest = _uiState.value.guestSession
      _uiState.update { state ->
        state.copy(
          registeredIdentity = null,
          memberColorKey = ChatColorOption.Default.key,
          activeDisplayName = currentGuest?.nickname.orEmpty(),
          isPrivateInboxOpen = false,
          isMemberSettingsDialogOpen = false,
          isSavingMemberSettings = false,
          memberSettingsError = null,
          selectedMemberForAction = null,
          privateRequests = emptyList(),
          privateConversations = emptyList(),
          incomingLiveNotification = null,
          activePrivatePartner = null,
          activePrivateConversation = null,
          privateMessages = emptyList(),
          isLoadingPrivate = false,
          privateErrorMessage = null,
          privateConnectionState = RealtimeConnectionState.DISCONNECTED,
        )
      }
      if (previousUid != null && publicRealtimeHandle != null && (isForegroundActive || _uiState.value.isPublicChatOpen)) {
        disconnectPublicRealtime()
        ensurePublicRealtimeConnected()
      } else {
        syncActivePresenceIfInRoom()
      }
      return
    }

    val uidChanged = previousUid != identity.uid
    if (uidChanged) {
      chosenMemberDisplayName = null
    }

    val preservedColorKey =
      if (!uidChanged) _uiState.value.memberColorKey else ChatColorOption.fromKey(identity.colorKey).key

    val resolvedDisplayName =
      chosenMemberDisplayName?.takeIf { it.isNotBlank() }
        ?: identity.displayName.trim().ifBlank { "عضو" }

    val pendingPartner = _uiState.value.pendingPrivatePartnerAfterAuth
    _uiState.update { state ->
      state.copy(
        registeredIdentity =
          identity.copy(
            displayName = resolvedDisplayName,
            colorKey = preservedColorKey,
            avatarUrl = identity.avatarUrl ?: if (!uidChanged) state.registeredIdentity?.avatarUrl else null,
          ),
        memberColorKey = preservedColorKey,
        activeDisplayName = resolvedDisplayName,
        pendingPrivatePartnerAfterAuth = if (pendingPartner != null) null else state.pendingPrivatePartnerAfterAuth,
      )
    }

    if (uidChanged) {
      if (previousUid != null) {
        disconnectPrivateRealtime()
        disconnectUserInboxRealtime()
      }
      loadMemberChatSettings(identity)
      refreshPrivateInboxAndRequests(identity.uid)
      if (isForegroundActive || _uiState.value.isPublicChatOpen) {
        if (publicRealtimeHandle != null && publicRealtimeConnectedUid != identity.uid) {
          disconnectPublicRealtime()
          ensurePublicRealtimeConnected()
        } else if (publicRealtimeHandle == null) {
          ensurePublicRealtimeConnected()
        } else {
          syncActivePresenceIfInRoom()
        }
        ensureUserInboxRealtimeConnected(identity.uid)
      } else {
        syncActivePresenceIfInRoom()
      }
    }

    // Returning visitor after signing in: open member action sheet to send private chat request cleanly
    if (pendingPartner != null && pendingPartner.canReceivePrivateChat && pendingPartner.senderUid != identity.uid) {
      _uiState.update {
        it.copy(
          isPublicChatOpen = true,
          selectedMemberForAction = pendingPartner,
        )
      }
      ensurePublicRealtimeConnected()
      syncActivePresenceIfInRoom()
    }
  }

  private fun loadMemberChatSettings(identity: RegisteredChatIdentity) {
    viewModelScope.launch {
      val result =
        withContext(ioDispatcher) {
          repository.fetchOrUpdateMemberChatSettings(
            displayName = null,
            colorKey = null,
            avatarUrl = identity.avatarUrl,
            expectedUid = identity.uid,
          )
        }
      result.onSuccess { settings ->
        if (_uiState.value.registeredIdentity?.uid != identity.uid) return@onSuccess
        val resolvedColor = ChatColorOption.fromKey(settings.colorKey).key
        val savedDisplayName = settings.displayName?.trim()?.takeIf { it.isNotBlank() }
        if (savedDisplayName != null) {
          chosenMemberDisplayName = savedDisplayName
        }
        _uiState.update { state ->
          val effectiveName =
            savedDisplayName
              ?: chosenMemberDisplayName?.takeIf { it.isNotBlank() }
              ?: state.activeDisplayName.ifBlank { identity.displayName.trim().ifBlank { "عضو" } }
          state.copy(
            memberColorKey = resolvedColor,
            selectedColorKey = resolvedColor,
            activeDisplayName = effectiveName,
            registeredIdentity =
              state.registeredIdentity?.copy(
                displayName = effectiveName,
                colorKey = resolvedColor,
                avatarUrl = state.registeredIdentity.avatarUrl ?: settings.avatarUrl,
              ),
          )
        }
        syncActivePresenceIfInRoom()
      }
    }
  }

  fun openMemberSettingsDialog() {
    if (!_uiState.value.isRegisteredUser) return
    _uiState.update {
      it.copy(
        isMemberSettingsDialogOpen = true,
        memberSettingsError = null,
        selectedColorKey = it.memberColorKey,
      )
    }
  }

  fun dismissMemberSettingsDialog() {
    if (_uiState.value.isSavingMemberSettings) return
    _uiState.update {
      it.copy(
        isMemberSettingsDialogOpen = false,
        memberSettingsError = null,
      )
    }
  }

  fun clearMemberSettingsError() {
    _uiState.update { it.copy(memberSettingsError = null) }
  }

  fun saveMemberIdentitySettings(
    rawDisplayName: String,
    colorOption: ChatColorOption,
  ) {
    val state = _uiState.value
    val identity = state.registeredIdentity ?: return
    if (state.isSavingMemberSettings) return

    val currentUid = identity.uid
    val otherRecentNames =
      (state.messages.filterNot { it.isOwnedBy(currentUid, null) }.map { it.displayName } +
        state.onlineMembers.filterNot { it.senderUid == currentUid }.map { it.displayName })

    val validation =
      PublicChatValidators.validateNickname(
        raw = rawDisplayName,
        existingOtherNames = otherRecentNames,
        allowReservedForAdmin = identity.isAdmin,
      )

    if (validation is NicknameValidationResult.Invalid) {
      _uiState.update { it.copy(memberSettingsError = validation.reasonAr) }
      return
    }

    val cleanName = (validation as NicknameValidationResult.Valid).normalized

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isSavingMemberSettings = true,
          memberSettingsError = null,
          publicErrorMessage = null,
        )
      }
      val result =
        withContext(ioDispatcher) {
          repository.fetchOrUpdateMemberChatSettings(
            displayName = cleanName,
            colorKey = colorOption.key,
            avatarUrl = identity.avatarUrl,
            expectedUid = identity.uid,
          )
        }
      result
        .onSuccess { saved ->
          if (_uiState.value.registeredIdentity?.uid != identity.uid) {
            _uiState.update { it.copy(isSavingMemberSettings = false) }
            return@onSuccess
          }
          val persistedName = saved.displayName?.trim()?.takeIf { it.isNotBlank() } ?: cleanName
          val persistedColor = ChatColorOption.fromKey(saved.colorKey).key
          val persistedColorOption = ChatColorOption.fromKey(persistedColor)
          chosenMemberDisplayName = persistedName
          _uiState.update { current ->
            current.copy(
              activeDisplayName = persistedName,
              memberColorKey = persistedColor,
              selectedColorKey = persistedColor,
              registeredIdentity =
                current.registeredIdentity?.copy(
                  displayName = persistedName,
                  colorKey = persistedColor,
                  avatarUrl = current.registeredIdentity.avatarUrl ?: saved.avatarUrl,
                ),
              isSavingMemberSettings = false,
              isMemberSettingsDialogOpen = false,
              memberSettingsError = null,
              publicInfoBanner =
                "تم حفظ التعديلات بنجاح ($persistedName • ${persistedColorOption.labelAr}).",
            )
          }
          syncActivePresenceIfInRoom()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isSavingMemberSettings = false,
              memberSettingsError = error.message ?: "تعذر حفظ تعديلات الاسم واللون حالياً.",
            )
          }
        }
    }
  }

  fun loadRecentPublicMessages(isRefresh: Boolean = false) {
    viewModelScope.launch {
      if (!isRefresh && _uiState.value.messages.isEmpty()) {
        _uiState.update { it.copy(isInitialLoading = true, publicErrorMessage = null) }
      }
      val result =
        withContext(ioDispatcher) {
          repository.fetchRecentPublicMessages(limit = PublicChatValidators.MAX_RETENTION_MESSAGES)
        }
      result
        .onSuccess { fetched ->
          _uiState.update { state ->
            val merged = mergePublicMessages(state.messages, fetched)
            state.copy(
              messages = merged,
              isInitialLoading = false,
              hasMoreOlderMessages = false,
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
              hasMoreOlderMessages = older.size >= OLDER_PAGE_SIZE && merged.size < PublicChatValidators.MAX_RETENTION_MESSAGES,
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

  /**
   * Entry point when user taps "دخول الدردشة":
   * - Registered members enter immediately using their saved profile name, avatar, and saved chat color.
   * - Guests with an active in-memory session enter immediately; new guest sessions must provide
   *   nickname + phone avatar + color.
   */
  fun onEnterPublicChatClicked() {
    val state = _uiState.value
    val registered = state.registeredIdentity
    if (registered != null) {
      val cleanName =
        chosenMemberDisplayName?.takeIf { it.isNotBlank() }
          ?: registered.displayName.trim().ifBlank { "عضو" }
      _uiState.update {
        it.copy(
          activeDisplayName = cleanName,
          isNicknameDialogOpen = false,
          isPublicChatOpen = true,
          publicErrorMessage = null,
          publicInfoBanner = null,
        )
      }
      ensurePublicRealtimeConnected()
      syncActivePresenceIfInRoom()
      refreshPrivateInboxAndRequests(registered.uid)
      ensureUserInboxRealtimeConnected(registered.uid)
      return
    }

    // Active in-memory guest session in the SAME app session
    val existingGuest = state.guestSession
    if (existingGuest != null) {
      _uiState.update {
        it.copy(
          activeDisplayName = existingGuest.nickname,
          isNicknameDialogOpen = false,
          isPublicChatOpen = true,
          publicErrorMessage = null,
        )
      }
      ensurePublicRealtimeConnected()
      syncActivePresenceIfInRoom()
      return
    }

    // New guest session: require fresh nickname + avatar photo + color selection
    _uiState.update {
      it.copy(
        isNicknameDialogOpen = true,
        nicknameInput = "",
        guestAvatarLocalUri = null,
        selectedColorKey = ChatColorOption.Default.key,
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

  fun updateGuestAvatarLocalUri(uriString: String?) {
    _uiState.update {
      it.copy(
        guestAvatarLocalUri = uriString,
        nicknameError = null,
      )
    }
  }

  fun updateSelectedColor(colorOption: ChatColorOption) {
    _uiState.update {
      it.copy(
        selectedColorKey = colorOption.key,
        nicknameError = null,
      )
    }
  }

  fun dismissGuestReminder() {
    _uiState.update { it.copy(isGuestReminderVisible = false) }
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
      (state.messages.filterNot { it.isOwnedBy(currentUid, currentGuestId) }.map { it.displayName } +
        state.onlineMembers.filterNot {
          (currentUid != null && it.senderUid == currentUid) ||
            (currentGuestId != null && it.guestSessionId == currentGuestId)
        }.map { it.displayName })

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
    val chosenColor = ChatColorOption.fromKey(state.selectedColorKey)

    if (state.registeredIdentity != null) {
      chosenMemberDisplayName = cleanName
      _uiState.update {
        it.copy(
          activeDisplayName = cleanName,
          memberColorKey = chosenColor.key,
          isNicknameDialogOpen = false,
          nicknameError = null,
          isPublicChatOpen = true,
          publicErrorMessage = null,
        )
      }
      saveMemberIdentitySettings(cleanName, chosenColor)
      ensurePublicRealtimeConnected()
      syncActivePresenceIfInRoom()
      return
    }

    // Guest validation: avatar photo from phone is REQUIRED for every new guest session
    val localAvatarUri = state.guestAvatarLocalUri?.trim().orEmpty()
    if (localAvatarUri.isEmpty()) {
      _uiState.update {
        it.copy(nicknameError = "يرجى اختيار صورة رمزية من الهاتف قبل الدخول إلى الدردشة.")
      }
      return
    }

    // Guest visitor: upload compressed avatar to guest storage -> register server-verified session
    viewModelScope.launch {
      _uiState.update { it.copy(isConfirmingNickname = true, nicknameError = null) }
      val draftBase = guestSessionStore.createDraftSession(nickname = cleanName, colorKey = chosenColor.key)
      val uploadedAvatarResult =
        withContext(ioDispatcher) {
          if (localAvatarUri.startsWith("https://") || localAvatarUri.startsWith("http://")) {
            Result.success(UploadedGuestAvatar(publicUrl = localAvatarUri, storagePath = "chat-guests/${draftBase.sessionId}/avatar.jpg"))
          } else {
            repository.uploadGuestAvatar(sessionId = draftBase.sessionId, localPhotoUri = localAvatarUri)
          }
        }

      val uploadedAvatar =
        uploadedAvatarResult.getOrElse { err ->
          _uiState.update {
            it.copy(
              isConfirmingNickname = false,
              nicknameError = err.message ?: "تعذر رفع الصورة الرمزية، يرجى اختيار صورة صالحة والمحاولة مجدداً.",
            )
          }
          return@launch
        }

      val draft =
        draftBase.copy(
          avatarUrl = uploadedAvatar.publicUrl,
          avatarStoragePath = uploadedAvatar.storagePath,
          colorKey = chosenColor.key,
        )
      val result = withContext(ioDispatcher) { repository.registerOrUpdateGuestSession(draft) }
      result
        .onSuccess { confirmed ->
          guestSessionStore.saveGuestSession(confirmed)
          _uiState.update {
            it.copy(
              guestSession = confirmed,
              activeDisplayName = confirmed.nickname,
              selectedColorKey = confirmed.colorKey,
              isGuestReminderVisible = true,
              isConfirmingNickname = false,
              isNicknameDialogOpen = false,
              nicknameError = null,
              isPublicChatOpen = true,
              publicErrorMessage = null,
            )
          }
          ensurePublicRealtimeConnected()
          syncActivePresenceIfInRoom()
        }
        .onFailure { error ->
          _uiState.update {
            it.copy(
              isConfirmingNickname = false,
              nicknameError = error.message ?: "تعذر تأكيد جلسة الزائر، يرجى المحاولة مرة أخرى.",
            )
          }
        }
    }
  }

  fun closePublicChat() {
    disconnectPrivateRealtime()
    publicRealtimeHandle?.untrackActiveMember()
    _uiState.update {
      it.copy(
        isPublicChatOpen = false,
        isOnlineMembersSheetOpen = false,
        isPrivateInboxOpen = false,
        isMemberSettingsDialogOpen = false,
        memberSettingsError = null,
        selectedMemberForAction = null,
        activePrivatePartner = null,
        activePrivateConversation = null,
        privateMessages = emptyList(),
        privateErrorMessage = null,
        publicInfoBanner = null,
        publicErrorMessage = null,
      )
    }
  }

  // Online Members sheet controls (X closes ONLY the members list, never ends session!)
  fun openOnlineMembersSheet() {
    _uiState.update { it.copy(isOnlineMembersSheetOpen = true) }
  }

  fun closeOnlineMembersSheet() {
    _uiState.update { it.copy(isOnlineMembersSheetOpen = false) }
  }

  // Private Inbox controls
  fun openPrivateInbox() {
    val uid = _uiState.value.registeredIdentity?.uid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(authPromptForPrivateChat = PRIVATE_CHAT_AUTH_PROMPT)
      }
      return
    }
    _uiState.update { it.copy(isPrivateInboxOpen = true, isOnlineMembersSheetOpen = false) }
    refreshPrivateInboxAndRequests(uid)
  }

  fun closePrivateInbox() {
    _uiState.update { it.copy(isPrivateInboxOpen = false) }
  }

  fun dismissIncomingNotification() {
    _uiState.update { it.copy(incomingLiveNotification = null) }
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
      _uiState.update {
        it.copy(
          isNicknameDialogOpen = true,
          nicknameError = "يرجى إدخال الاسم والصورة واللون قبل إرسال الرسائل.",
        )
      }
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
                identity = registered.copy(colorKey = state.memberColorKey),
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

  /**
   * Clicking any member (from Online Members list or Public Messages) opens the Member Action popup
   * rather than jumping straight into a private chat without permission.
   */
  fun onParticipantClicked(participant: PublicChatParticipant) {
    val state = _uiState.value
    val currentIdentity = state.registeredIdentity

    if (currentIdentity != null && participant.senderUid == currentIdentity.uid) return
    if (currentIdentity == null && participant.guestSessionId != null && participant.guestSessionId == state.guestSession?.sessionId) {
      return
    }

    _uiState.update {
      it.copy(
        isOnlineMembersSheetOpen = false,
        selectedMemberForAction = participant,
      )
    }
  }

  fun dismissMemberActionDialog() {
    if (_uiState.value.isSendingPrivateRequest) return
    _uiState.update { it.copy(selectedMemberForAction = null) }
  }

  fun requestPrivateChatWithSelectedMember() {
    val partner = _uiState.value.selectedMemberForAction ?: return
    requestPrivateChatWith(partner)
  }

  fun requestPrivateChatWith(partner: PublicChatParticipant) {
    val state = _uiState.value
    val currentIdentity = state.registeredIdentity

    if (!partner.canReceivePrivateChat) {
      _uiState.update {
        it.copy(
          selectedMemberForAction = null,
          publicInfoBanner = "هذا العضو يشارك كزائر حالياً، المراسلة الخاصة متاحة بين الأعضاء المسجلين فقط.",
        )
      }
      return
    }

    if (currentIdentity == null) {
      _uiState.update {
        it.copy(
          selectedMemberForAction = null,
          pendingPrivatePartnerAfterAuth = partner,
          authPromptForPrivateChat = PRIVATE_CHAT_AUTH_PROMPT,
        )
      }
      return
    }

    if (partner.senderUid == currentIdentity.uid) return

    // If an already-authorized private conversation exists between these two members, open it directly!
    val existingConv = state.privateConversations.firstOrNull { it.partnerUid == partner.senderUid }
    if (existingConv != null) {
      _uiState.update { it.copy(selectedMemberForAction = null) }
      openAuthorizedPrivateConversation(existingConv)
      return
    }

    // Check if an incoming pending request from this member already exists
    val existingIncoming =
      state.pendingIncomingRequests.firstOrNull { it.senderUid == partner.senderUid }
    if (existingIncoming != null) {
      _uiState.update {
        it.copy(
          selectedMemberForAction = null,
          isPrivateInboxOpen = true,
          publicInfoBanner = "هذا العضو أرسل لك طلب مراسلة بالفعل — يمكنك قبوله من صندوق الرسائل.",
        )
      }
      return
    }

    if (state.isSendingPrivateRequest) return

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingPrivateRequest = true, publicErrorMessage = null) }
      val result =
        withContext(ioDispatcher) {
          repository.createPrivateChatRequest(
            currentIdentity = currentIdentity.copy(
              displayName = state.activeDisplayName.ifBlank { currentIdentity.displayName },
              colorKey = state.memberColorKey,
            ),
            partner = partner,
          )
        }
      result
        .onSuccess { req ->
          _uiState.update { current ->
            val mergedReqs = upsertPrivateRequest(current.privateRequests, req)
            current.copy(
              privateRequests = mergedReqs,
              isSendingPrivateRequest = false,
              selectedMemberForAction = null,
              publicInfoBanner =
                if (req.status == PrivateChatRequestStatus.ACCEPTED) {
                  "المحادثة الخاصة مع ${partner.displayName} مفعّلة بالفعل."
                } else {
                  "تم إرسال طلب المراسلة الخاصة إلى ${partner.displayName} — بانتظار موافقته."
                },
            )
          }
          if (req.status == PrivateChatRequestStatus.ACCEPTED && !req.conversationId.isNullOrBlank()) {
            refreshPrivateInboxAndRequests(currentIdentity.uid) { convs ->
              convs.firstOrNull { it.id == req.conversationId }?.let { openAuthorizedPrivateConversation(it) }
            }
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isSendingPrivateRequest = false,
              selectedMemberForAction = null,
              publicErrorMessage = err.message ?: "تعذر إرسال طلب المراسلة الخاصة.",
            )
          }
        }
    }
  }

  fun respondToPrivateChatRequest(request: PrivateChatRequest, accept: Boolean) {
    val identity = _uiState.value.registeredIdentity ?: return
    if (request.recipientUid != identity.uid) {
      _uiState.update { it.copy(publicErrorMessage = "غير مصرح: لا يمكن الرد على الطلب إلا من المستقبل الأصلي.") }
      return
    }
    if (request.status != PrivateChatRequestStatus.PENDING) return
    if (request.id in _uiState.value.respondingRequestIds) return

    viewModelScope.launch {
      _uiState.update {
        it.copy(respondingRequestIds = it.respondingRequestIds + request.id)
      }
      val result =
        withContext(ioDispatcher) {
          repository.respondPrivateChatRequest(requestId = request.id, accept = accept)
        }
      result
        .onSuccess { updated ->
          _uiState.update { state ->
            val clearBanner = state.incomingLiveNotification?.requestId == updated.id
            state.copy(
              privateRequests = upsertPrivateRequest(state.privateRequests, updated),
              respondingRequestIds = state.respondingRequestIds - request.id,
              incomingLiveNotification = if (clearBanner) null else state.incomingLiveNotification,
              publicInfoBanner =
                if (accept) {
                  "تمت الموافقة على طلب المراسلة مع ${request.senderName}."
                } else {
                  "تم رفض طلب المراسلة من ${request.senderName}."
                },
            )
          }
          if (accept) {
            refreshPrivateInboxAndRequests(identity.uid) { convs ->
              val targetConv =
                convs.firstOrNull { it.id == updated.conversationId }
                  ?: convs.firstOrNull { it.partnerUid == request.senderUid }
              if (targetConv != null) {
                openAuthorizedPrivateConversation(targetConv)
              } else if (!updated.conversationId.isNullOrBlank()) {
                val synthesized =
                  PrivateMemberConversation(
                    id = updated.conversationId,
                    participantAUid = minOf(identity.uid, request.senderUid),
                    participantBUid = maxOf(identity.uid, request.senderUid),
                    partnerUid = request.senderUid,
                    partnerName = request.senderName,
                    partnerAvatarUrl = request.senderAvatarUrl,
                    partnerColorKey = request.senderColorKey,
                  )
                openAuthorizedPrivateConversation(synthesized)
              }
            }
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              respondingRequestIds = it.respondingRequestIds - request.id,
              publicErrorMessage = err.message ?: "تعذر معالجة طلب المراسلة.",
            )
          }
        }
    }
  }

  fun refreshPrivateInboxAndRequests(
    uid: String? = _uiState.value.registeredIdentity?.uid,
    onConversationsLoaded: ((List<PrivateMemberConversation>) -> Unit)? = null,
  ) {
    val cleanUid = uid?.trim().orEmpty()
    if (cleanUid.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingInbox = true) }
      val requestsRes = withContext(ioDispatcher) { repository.fetchPrivateChatRequests(cleanUid) }
      val inboxRes = withContext(ioDispatcher) { repository.fetchPrivateInbox(cleanUid) }
      if (_uiState.value.registeredIdentity?.uid != cleanUid) return@launch
      val loadedConversations = inboxRes.getOrNull()
      _uiState.update { state ->
        state.copy(
          privateRequests = requestsRes.getOrElse { state.privateRequests },
          privateConversations = loadedConversations ?: state.privateConversations,
          isLoadingInbox = false,
        )
      }
      if (loadedConversations != null) {
        onConversationsLoaded?.invoke(loadedConversations)
      }
    }
  }

  fun openAuthorizedPrivateConversation(conversation: PrivateMemberConversation) {
    val identity = _uiState.value.registeredIdentity ?: return
    val partner =
      PublicChatParticipant(
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = conversation.partnerUid,
        displayName = conversation.partnerName,
        avatarUrl = conversation.partnerAvatarUrl,
        colorKey = conversation.partnerColorKey,
      )

    disconnectPrivateRealtime()
    _uiState.update {
      it.copy(
        isPrivateInboxOpen = false,
        isOnlineMembersSheetOpen = false,
        selectedMemberForAction = null,
        activePrivatePartner = partner,
        activePrivateConversation = conversation,
        privateMessages = emptyList(),
        isLoadingPrivate = true,
        hasMoreOlderPrivate = false,
        privateErrorMessage = null,
        publicInfoBanner = null,
      )
    }

    viewModelScope.launch {
      val historyResult =
        withContext(ioDispatcher) {
          repository.fetchPrivateMemberMessages(
            conversationId = conversation.id,
            currentUid = identity.uid,
            limit = PublicChatValidators.MAX_RETENTION_MESSAGES,
          )
        }
      if (_uiState.value.activePrivateConversation?.id != conversation.id) return@launch

      historyResult
        .onSuccess { fetched ->
          _uiState.update { current ->
            current.copy(
              privateMessages = mergePrivateMessages(current.privateMessages, fetched),
              isLoadingPrivate = false,
              hasMoreOlderPrivate = false,
              privateErrorMessage = null,
            )
          }
          // Server-confirmed read status update ONLY when conversation is actively opened
          markActiveConversationReadOnServer(conversation.id)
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
  }

  private fun markActiveConversationReadOnServer(conversationId: String) {
    viewModelScope.launch {
      val result = withContext(ioDispatcher) { repository.markPrivateConversationRead(conversationId) }
      result.onSuccess {
        _uiState.update { state ->
          state.copy(
            privateConversations =
              state.privateConversations.map { conv ->
                if (conv.id == conversationId) conv.copy(unreadCount = 0) else conv
              },
            privateMessages =
              state.privateMessages.map { msg ->
                if (msg.conversationId == conversationId && !msg.isFromCurrentUser && !msg.isRead) {
                  msg.copy(isRead = true)
                } else {
                  msg
                }
              },
          )
        }
      }
    }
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
            val merged = mergePrivateMessages(older, current.privateMessages)
            current.copy(
              privateMessages = merged,
              isLoadingOlderPrivate = false,
              hasMoreOlderPrivate = older.size >= OLDER_PAGE_SIZE && merged.size < PublicChatValidators.MAX_RETENTION_MESSAGES,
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
                privateConversations =
                  current.privateConversations.map { item ->
                    if (item.id == conv.id) {
                      item.copy(
                        lastMessagePreview = persisted.body.take(140),
                        lastMessageAt = persisted.createdAt,
                      )
                    } else {
                      item
                    }
                  },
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

  private fun buildActivePresenceMemberOrNull(): OnlineChatMember? {
    val state = _uiState.value
    if (!state.isPublicChatOpen) return null
    val reg = state.registeredIdentity
    if (reg != null) {
      return OnlineChatMember(
        presenceKey = "reg:${reg.uid}",
        senderType = PublicChatSenderType.REGISTERED,
        senderUid = reg.uid,
        displayName = state.activeDisplayName.ifBlank { reg.displayName.ifBlank { "عضو" } },
        avatarUrl = reg.avatarUrl,
        colorKey = state.memberColorKey,
        onlineAtMs = clockMs(),
      )
    }
    val guest = state.guestSession
    if (guest != null) {
      return OnlineChatMember(
        presenceKey = "guest:${guest.sessionId}",
        senderType = PublicChatSenderType.GUEST,
        guestSessionId = guest.sessionId,
        displayName = guest.nickname,
        avatarUrl = guest.avatarUrl,
        colorKey = guest.colorKey,
        onlineAtMs = clockMs(),
      )
    }
    return null
  }

  private fun currentPresenceKeyAndType(): Pair<String, PublicChatSenderType> {
    val reg = _uiState.value.registeredIdentity
    if (reg != null) return "reg:${reg.uid}" to PublicChatSenderType.REGISTERED
    val guest = _uiState.value.guestSession
    if (guest != null) return "guest:${guest.sessionId}" to PublicChatSenderType.GUEST
    return ephemeralViewerKey to PublicChatSenderType.GUEST
  }

  private fun syncActivePresenceIfInRoom() {
    val handle = publicRealtimeHandle ?: return
    val member = buildActivePresenceMemberOrNull()
    if (member != null) {
      handle.trackActiveMember(member)
    } else {
      handle.untrackActiveMember()
    }
  }

  private fun ensurePublicRealtimeConnected() {
    if (publicRealtimeHandle != null) {
      syncActivePresenceIfInRoom()
      return
    }
    val (key, type) = currentPresenceKeyAndType()
    val activeMember = buildActivePresenceMemberOrNull()
    val handle =
      repository.openPublicRealtime(
        presenceKey = key,
        senderType = type,
        initialActiveMember = activeMember,
      ) ?: return
    publicRealtimeHandle = handle
    publicRealtimeConnectedUid = _uiState.value.registeredIdentity?.uid

    val stateJob =
      viewModelScope.launch {
        handle.connectionState.collect { connState ->
          _uiState.update { it.copy(connectionState = connState) }
        }
      }
    val presenceCountJob =
      viewModelScope.launch {
        handle.onlineCount.collect { count ->
          _uiState.update { it.copy(onlineCount = count) }
        }
      }
    val presenceMembersJob =
      viewModelScope.launch {
        handle.onlineMembers.collect { members ->
          _uiState.update { current ->
            val syncedCount =
              if (handle.onlineCount.value == null && members.isEmpty()) {
                current.onlineCount
              } else {
                members.size
              }
            current.copy(onlineMembers = members, onlineCount = syncedCount)
          }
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
          syncActivePresenceIfInRoom()
        }
      }
    publicRealtimeCollectorJobs = listOf(stateJob, presenceCountJob, presenceMembersJob, messagesJob, reconnectJob)
  }

  private fun disconnectPublicRealtime() {
    publicRealtimeCollectorJobs.forEach { it.cancel() }
    publicRealtimeCollectorJobs = emptyList()
    publicRealtimeHandle?.close()
    publicRealtimeHandle = null
    publicRealtimeConnectedUid = null
    _uiState.update {
      it.copy(
        connectionState = RealtimeConnectionState.DISCONNECTED,
        onlineCount = null,
        onlineMembers = emptyList(),
      )
    }
  }

  private fun ensureUserInboxRealtimeConnected(currentUid: String) {
    if (inboxRealtimeHandle != null) return
    val handle = repository.openUserInboxRealtime(currentUid) ?: return
    inboxRealtimeHandle = handle

    val reqJob =
      viewModelScope.launch {
        handle.requestEvents.collect { req ->
          val uid = _uiState.value.registeredIdentity?.uid ?: return@collect
          _uiState.update { state ->
            val nextReqs = upsertPrivateRequest(state.privateRequests, req)
            val liveNotif =
              when {
                req.recipientUid == uid && req.status == PrivateChatRequestStatus.PENDING ->
                  ChatNotificationItem(
                    id = "req_${req.id}",
                    recipientUid = uid,
                    actorUid = req.senderUid,
                    actorName = req.senderName,
                    kind = "PRIVATE_REQUEST",
                    title = "طلب مراسلة خاصة",
                    body = "لديك طلب مراسلة خاصة من ${req.senderName}.",
                    requestId = req.id,
                    createdAt = req.createdAt,
                  )
                req.senderUid == uid && req.status == PrivateChatRequestStatus.ACCEPTED ->
                  ChatNotificationItem(
                    id = "req_acc_${req.id}",
                    recipientUid = uid,
                    actorUid = req.recipientUid,
                    actorName = req.recipientName,
                    kind = "REQUEST_ACCEPTED",
                    title = "تم قبول طلب المراسلة",
                    body = "وافق ${req.recipientName} على طلب المراسلة الخاصة.",
                    requestId = req.id,
                    conversationId = req.conversationId,
                    createdAt = req.respondedAt ?: req.createdAt,
                  )
                req.senderUid == uid && req.status == PrivateChatRequestStatus.REJECTED ->
                  ChatNotificationItem(
                    id = "req_rej_${req.id}",
                    recipientUid = uid,
                    actorUid = req.recipientUid,
                    actorName = req.recipientName,
                    kind = "REQUEST_REJECTED",
                    title = "تم رفض طلب المراسلة",
                    body = "اعتذر ${req.recipientName} عن قبول طلب المراسلة الخاصة.",
                    requestId = req.id,
                    createdAt = req.respondedAt ?: req.createdAt,
                  )
                else -> state.incomingLiveNotification
              }
            state.copy(
              privateRequests = nextReqs,
              incomingLiveNotification = liveNotif,
            )
          }
          if (req.status == PrivateChatRequestStatus.ACCEPTED) {
            refreshPrivateInboxAndRequests(uid)
          }
        }
      }

    val notifJob =
      viewModelScope.launch {
        handle.notificationEvents.collect { notif ->
          _uiState.update { state ->
            state.copy(incomingLiveNotification = notif)
          }
        }
      }

    val msgJob =
      viewModelScope.launch {
        handle.privateMessageEvents.collect { msg ->
          val state = _uiState.value
          val isOpenConv = state.activePrivateConversation?.id == msg.conversationId
          if (isOpenConv) {
            _uiState.update { current ->
              current.copy(
                privateMessages = mergePrivateMessages(current.privateMessages, listOf(msg)),
              )
            }
            if (!msg.isFromCurrentUser && !msg.isRead) {
              markActiveConversationReadOnServer(msg.conversationId)
            }
          } else {
            // Arrived while conversation is NOT open -> NEVER mark read automatically; update unread badge!
            val exists = state.privateConversations.any { it.id == msg.conversationId }
            if (exists) {
              _uiState.update { current ->
                current.copy(
                  privateConversations =
                    current.privateConversations.map { conv ->
                      if (conv.id == msg.conversationId) {
                        val nextUnread =
                          if (!msg.isFromCurrentUser && !msg.isRead) conv.unreadCount + 1 else conv.unreadCount
                        conv.copy(
                          lastMessagePreview = msg.body.take(140),
                          lastMessageAt = msg.createdAt,
                          unreadCount = nextUnread,
                        )
                      } else {
                        conv
                      }
                    }.sortedByDescending { it.lastMessageAt },
                )
              }
            } else {
              refreshPrivateInboxAndRequests(state.registeredIdentity?.uid)
            }
          }
        }
      }

    val reconnectJob =
      viewModelScope.launch {
        handle.reconnectedEvents.collect {
          refreshPrivateInboxAndRequests(_uiState.value.registeredIdentity?.uid)
        }
      }

    inboxRealtimeCollectorJobs = listOf(reqJob, notifJob, msgJob, reconnectJob)
  }

  private fun disconnectUserInboxRealtime() {
    inboxRealtimeCollectorJobs.forEach { it.cancel() }
    inboxRealtimeCollectorJobs = emptyList()
    inboxRealtimeHandle?.close()
    inboxRealtimeHandle = null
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
            if (!incoming.isFromCurrentUser && !incoming.isRead) {
              markActiveConversationReadOnServer(conversationId)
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
              repository.fetchPrivateMemberMessages(conv.id, uid, limit = PublicChatValidators.MAX_RETENTION_MESSAGES)
            }
          refreshed.onSuccess { list ->
            if (_uiState.value.activePrivateConversation?.id == conv.id) {
              _uiState.update { current ->
                current.copy(privateMessages = mergePrivateMessages(current.privateMessages, list))
              }
              markActiveConversationReadOnServer(conv.id)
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
    disconnectUserInboxRealtime()
    disconnectPublicRealtime()
    super.onCleared()
  }

  private fun upsertPrivateRequest(
    existing: List<PrivateChatRequest>,
    item: PrivateChatRequest,
  ): List<PrivateChatRequest> {
    val map = LinkedHashMap<String, PrivateChatRequest>(existing.size + 1)
    existing.forEach { map[it.id] = it }
    map[item.id] = item
    return map.values.sortedByDescending { it.createdAt }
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
    val sorted = byId.values.sortedWith(compareBy<PublicChatMessage> { it.createdAt }.thenBy { it.id })
    return if (sorted.size > PublicChatValidators.MAX_RETENTION_MESSAGES) {
      sorted.takeLast(PublicChatValidators.MAX_RETENTION_MESSAGES)
    } else {
      sorted
    }
  }

  private fun mergePrivateMessages(
    first: List<PrivateMemberMessage>,
    second: List<PrivateMemberMessage>,
  ): List<PrivateMemberMessage> {
    if (first.isEmpty() && second.isEmpty()) return emptyList()
    val byId = LinkedHashMap<String, PrivateMemberMessage>(first.size + second.size)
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
    val sorted = byId.values.sortedWith(compareBy<PrivateMemberMessage> { it.createdAt }.thenBy { it.id })
    return if (sorted.size > PublicChatValidators.MAX_RETENTION_MESSAGES) {
      sorted.takeLast(PublicChatValidators.MAX_RETENTION_MESSAGES)
    } else {
      sorted
    }
  }

  companion object {
    private const val OLDER_PAGE_SIZE = 20
    private const val MIN_SEND_INTERVAL_MS = 1_200L
    private const val DUPLICATE_GUARD_MS = 15_000L
    const val GUEST_REGISTER_REMINDER =
      "قم بالتسجيل في تطبيق تعارف للتمكن من حفظ اسمك وصورتك الرمزية في الدردشة وعدم إدخالهما في كل مرة."
    const val PRIVATE_CHAT_AUTH_PROMPT =
      "للدردشة الخاصة مع الأعضاء، يرجى تسجيل الدخول أو إنشاء حساب أولاً."

    fun factory(appContext: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return PublicChatViewModel(
            repository = SupabasePublicChatRepository(appContext = appContext.applicationContext),
            guestSessionStore = ChatGuestSessionManager(appContext.applicationContext),
          ) as T
        }
      }
  }
}
