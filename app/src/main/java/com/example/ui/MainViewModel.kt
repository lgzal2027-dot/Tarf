package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.header.CardPolicyConfig
import com.example.data.AdsCloudRepository
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLink
import com.example.model.SocialLinkValidator
import com.example.model.SocialPlatform
import com.example.model.buildWhatsAppLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatMessageItem(
  val id: String,
  val text: String,
  val isFromUser: Boolean,
  val senderUid: String = "",
  val recipientUid: String = "",
  val senderName: String = "",
  val isRead: Boolean = false,
  val createdAt: String = "",
)

data class ChatThreadSummary(
  val adId: String,
  val partnerUid: String,
  val partnerName: String,
  val partnerPhotoUrl: String? = null,
  val totalMessagesCount: Int = 0,
  val unreadCount: Int = 0,
  val lastMessageText: String = "",
  val lastMessageTimestamp: String = "",
  val isBlockedByMe: Boolean = false,
  val isBlockedByPartner: Boolean = false,
) {
  val isBlocked: Boolean
    get() = isBlockedByMe || isBlockedByPartner
}

data class ChatUserSummaries(
  val threadsByAdId: Map<String, List<ChatThreadSummary>> = emptyMap(),
  val blockedByMeUids: Set<String> = emptySet(),
  val blockedByOtherUids: Set<String> = emptySet(),
)

data class MainUiState(
  val ads: List<AdvertiserAd> = emptyList(),
  val favoriteAdIds: Set<String> = emptySet(),
  val currentUserUid: String? = null,
  val selectedFilter: String? = null,
  val searchQuery: String = "",
  val isLoadingAds: Boolean = true,
  val isRefreshing: Boolean = false,
  val isSubmittingAd: Boolean = false,
  val isDeletingAd: Boolean = false,
  val registerSubmitError: String? = null,
  val isLoadingChat: Boolean = false,
  val isSendingMessage: Boolean = false,
  val isChatActionBusy: Boolean = false,
  val chatErrorMessage: String? = null,
  val feedErrorMessage: String? = null,
  val errorMessage: String? = null,
  val authPromptMessage: String? = null,
  val lastUpdatedLabel: String = "الآن",
  val isRegisterModalOpen: Boolean = false,
  val editingAd: AdvertiserAd? = null,
  val isPromoModalOpen: Boolean = false,
  val selectedAdForConnect: AdvertiserAd? = null,
  val selectedChatAd: AdvertiserAd? = null,
  val selectedChatPartnerUid: String? = null,
  val chatMessagesByAdId: Map<String, List<ChatMessageItem>> = emptyMap(),
  val chatMessagesByThreadKey: Map<String, List<ChatMessageItem>> = emptyMap(),
  val chatThreadsByAdId: Map<String, List<ChatThreadSummary>> = emptyMap(),
  val unreadSendersCountByAdId: Map<String, Int> = emptyMap(),
  val blockedUserUids: Set<String> = emptySet(),
  val blockedByOtherUids: Set<String> = emptySet(),
) {
  val filteredAds: List<AdvertiserAd>
    get() {
      val baseList =
        when (selectedFilter) {
          null -> ads
          FILTER_FAVORITES -> ads.filter { it.id in favoriteAdIds }
          else -> ads.filter { it.country == selectedFilter }
        }
      val query = searchQuery.trim()
      if (query.isEmpty()) return baseList
      return baseList.filter { ad ->
        ad.name.contains(query, ignoreCase = true) ||
          ad.country.contains(query, ignoreCase = true)
      }
    }

  val availableCountries: List<Pair<String, String>>
    get() = ads.map { it.country to it.countryFlag }.distinctBy { it.first }

  companion object {
    const val FILTER_FAVORITES = "__FAVORITES__"
  }
}

class MainViewModel(
  private val repository: AdsCloudRepository,
  private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
  private val chatPollIntervalMs: Long = 3_000L,
  private val chatSummaryPollIntervalMs: Long = 15_000L,
) : ViewModel() {

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private var loadAdsJob: Job? = null
  private var chatPollingJob: Job? = null
  private var chatSummariesPollingJob: Job? = null
  private val submitMutex = Mutex()

  private var approvedDefaultGlowTheme: CardGlowTheme = CardGlowTheme.PURPLE
  private var approvedDefaultFrameStyle: CardFrameStyle = CardFrameStyle.GLOW
  private var extraAllowedPlatforms: List<CustomSocialPlatformRule> = emptyList()
  private var isCurrentUserAdmin: Boolean = false
  private var currentUserDisplayName: String = ""

  init {
    loadAds(isPullRefresh = false)
  }

  fun updateCardPolicy(policy: CardPolicyConfig) {
    val clean = policy.sanitized()
    approvedDefaultGlowTheme = clean.defaultGlowTheme
    approvedDefaultFrameStyle = clean.defaultFrameStyle
    extraAllowedPlatforms = clean.extraPlatforms
  }

  fun onUserSessionChanged(
    uid: String?,
    isAdmin: Boolean = false,
    displayName: String? = null,
  ) {
    isCurrentUserAdmin = isAdmin && !uid.isNullOrBlank()
    if (!displayName.isNullOrBlank()) {
      currentUserDisplayName = displayName.trim()
    } else if (uid.isNullOrBlank()) {
      currentUserDisplayName = ""
    }
    val previousUid = _uiState.value.currentUserUid
    if (previousUid == uid) return

    if (uid.isNullOrBlank()) {
      stopChatPolling()
      stopChatSummariesPolling()
      _uiState.update {
        it.copy(
          currentUserUid = null,
          favoriteAdIds = emptySet(),
          chatMessagesByAdId = emptyMap(),
          chatMessagesByThreadKey = emptyMap(),
          chatThreadsByAdId = emptyMap(),
          unreadSendersCountByAdId = emptyMap(),
          blockedUserUids = emptySet(),
          blockedByOtherUids = emptySet(),
          selectedChatAd = null,
          selectedChatPartnerUid = null,
          isLoadingChat = false,
          isChatActionBusy = false,
          chatErrorMessage = null,
          isDeletingAd = false,
          isRegisterModalOpen = false,
          editingAd = null,
          registerSubmitError = null,
        )
      }
      return
    }

    _uiState.update { it.copy(currentUserUid = uid) }
    loadFavorites(uid)
    refreshChatSummaries(uid)
    startChatSummariesPolling(uid)
    val state = _uiState.value
    if (state.ads.isEmpty() && state.feedErrorMessage != null && !state.isLoadingAds) {
      loadAds(isPullRefresh = false)
    }
  }

  fun loadAds(
    isPullRefresh: Boolean = false,
    onComplete: (() -> Unit)? = null,
  ) {
    if (isPullRefresh && _uiState.value.isRefreshing) return
    loadAdsJob?.cancel()
    loadAdsJob =
      viewModelScope.launch {
        _uiState.update {
          it.copy(
            isLoadingAds = if (isPullRefresh) it.isLoadingAds else true,
            isRefreshing = isPullRefresh,
            feedErrorMessage = if (!isPullRefresh) null else it.feedErrorMessage,
          )
        }

        val result = withContext(ioDispatcher) { repository.fetchAds() }
        result
          .onSuccess { fetchedAds ->
            val formattedTime =
              runCatching {
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
              }.getOrDefault("الآن")
            _uiState.update { state ->
              val updatedConnect =
                state.selectedAdForConnect?.let { openAd ->
                  fetchedAds.firstOrNull { it.id == openAd.id }
                }
              val updatedChat =
                state.selectedChatAd?.let { openChat ->
                  fetchedAds.firstOrNull { it.id == openChat.id } ?: openChat
                }
              state.copy(
                ads = fetchedAds,
                isLoadingAds = false,
                isRefreshing = false,
                feedErrorMessage = null,
                lastUpdatedLabel = formattedTime,
                selectedAdForConnect = updatedConnect,
                selectedChatAd = updatedChat,
              )
            }
            _uiState.value.currentUserUid?.let { uid ->
              loadFavorites(uid)
              refreshChatSummaries(uid)
            }
            onComplete?.invoke()
          }
          .onFailure { error ->
            val msg = error.message?.takeIf { it.isNotBlank() } ?: "تعذر تحميل البطاقات حالياً."
            _uiState.update { state ->
              state.copy(
                isLoadingAds = false,
                isRefreshing = false,
                feedErrorMessage = msg,
                errorMessage = if (isPullRefresh || state.ads.isNotEmpty()) msg else state.errorMessage,
              )
            }
          }
      }
  }

  fun refreshFeed(onComplete: (() -> Unit)? = null) {
    loadAds(isPullRefresh = true, onComplete = onComplete)
  }

  private fun loadFavorites(uid: String) {
    viewModelScope.launch {
      repository.fetchFavoriteIds(uid).onSuccess { ids ->
        if (_uiState.value.currentUserUid == uid) {
          _uiState.update { it.copy(favoriteAdIds = ids) }
        }
      }
    }
  }

  fun consumeErrorMessage() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  fun consumeAuthPrompt() {
    _uiState.update { it.copy(authPromptMessage = null) }
  }

  fun clearRegisterSubmitError() {
    _uiState.update { it.copy(registerSubmitError = null) }
  }

  fun clearChatError() {
    _uiState.update { it.copy(chatErrorMessage = null) }
  }

  fun selectFilter(filter: String?) {
    _uiState.update { state ->
      val nextFilter = if (state.selectedFilter == filter) null else filter
      state.copy(selectedFilter = nextFilter)
    }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun clearFilter() {
    _uiState.update { it.copy(selectedFilter = null, searchQuery = "") }
  }

  fun toggleFavorite(adId: String) {
    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(authPromptMessage = "يرجى تسجيل الدخول لإضافة البطاقات إلى المفضلة.")
      }
      return
    }

    val wasFavorite = adId in _uiState.value.favoriteAdIds
    _uiState.update { state ->
      val updated = if (wasFavorite) state.favoriteAdIds - adId else state.favoriteAdIds + adId
      state.copy(favoriteAdIds = updated)
    }

    viewModelScope.launch {
      val result =
        if (wasFavorite) {
          repository.removeFavorite(uid, adId)
        } else {
          repository.addFavorite(uid, adId)
        }
      result.onFailure { error ->
        if (_uiState.value.currentUserUid != uid) return@onFailure
        _uiState.update { state ->
          val reverted = if (wasFavorite) state.favoriteAdIds + adId else state.favoriteAdIds - adId
          state.copy(
            favoriteAdIds = reverted,
            errorMessage = error.message ?: "تعذر تحديث المفضلة.",
          )
        }
      }
    }
  }

  fun openRegisterModal() {
    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(
          isPromoModalOpen = false,
          authPromptMessage = "يرجى تسجيل الدخول أولاً لإضافة بطاقتك.",
        )
      }
      return
    }
    _uiState.update {
      it.copy(
        isRegisterModalOpen = true,
        editingAd = null,
        registerSubmitError = null,
        isPromoModalOpen = false,
      )
    }
  }

  fun openEditModal(ad: AdvertiserAd) {
    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(
          selectedAdForConnect = null,
          authPromptMessage = "يرجى تسجيل الدخول لتعديل بطاقتك.",
        )
      }
      return
    }
    if (!ad.isOwnedBy(uid)) {
      _uiState.update {
        it.copy(errorMessage = "لا يمكنك تعديل بطاقة لا تملكها.")
      }
      return
    }
    _uiState.update {
      it.copy(
        isRegisterModalOpen = true,
        editingAd = ad,
        registerSubmitError = null,
        selectedAdForConnect = null,
      )
    }
  }

  fun closeRegisterModal() {
    if (_uiState.value.isSubmittingAd) return
    _uiState.update {
      it.copy(
        isRegisterModalOpen = false,
        editingAd = null,
        registerSubmitError = null,
      )
    }
  }

  fun openPromoModal() {
    _uiState.update { it.copy(isPromoModalOpen = true) }
  }

  fun closePromoModal() {
    _uiState.update { it.copy(isPromoModalOpen = false) }
  }

  fun openConnectSheet(ad: AdvertiserAd) {
    _uiState.update { it.copy(selectedAdForConnect = ad) }
  }

  fun closeConnectSheet() {
    _uiState.update { it.copy(selectedAdForConnect = null) }
  }

  fun syncOwnedCardDisplayName(newName: String) {
    val uid = _uiState.value.currentUserUid?.trim().orEmpty()
    val cleanName = newName.trim().take(60)
    if (uid.isEmpty() || cleanName.length < 2) return

    currentUserDisplayName = cleanName
    _uiState.update { state ->
      val updatedAds =
        state.ads.map { ad ->
          if (ad.ownerUid == uid) ad.copy(name = cleanName) else ad
        }
      val updatedSelectedChat =
        state.selectedChatAd?.let { openAd ->
          if (openAd.ownerUid == uid) openAd.copy(name = cleanName) else openAd
        }
      val updatedSelectedConnect =
        state.selectedAdForConnect?.let { openAd ->
          if (openAd.ownerUid == uid) openAd.copy(name = cleanName) else openAd
        }
      state.copy(
        ads = updatedAds,
        selectedChatAd = updatedSelectedChat,
        selectedAdForConnect = updatedSelectedConnect,
      )
    }

    viewModelScope.launch {
      withContext(ioDispatcher) {
        repository.updateOwnedAdsName(ownerUid = uid, newName = cleanName)
      }
    }
  }

  fun openChatModal(ad: AdvertiserAd) {
    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(
          selectedAdForConnect = null,
          authPromptMessage = "يرجى تسجيل الدخول لبدء الدردشة المباشرة.",
        )
      }
      return
    }
    if (ad.ownerUid.isBlank()) {
      _uiState.update {
        it.copy(
          selectedAdForConnect = null,
          errorMessage = "لا يمكن بدء الدردشة مع هذه البطاقة حالياً.",
        )
      }
      return
    }

    val isOwner = ad.ownerUid == uid
    if (isOwner) {
      val existingThreads = _uiState.value.chatThreadsByAdId[ad.id].orEmpty()
      val initialPartner = pickDefaultPartnerUid(existingThreads)
      val initialCached =
        if (initialPartner != null) {
          _uiState.value.chatMessagesByThreadKey[threadKey(ad.id, initialPartner)].orEmpty()
        } else {
          emptyList()
        }
      _uiState.update { state ->
        state.copy(
          selectedChatAd = ad,
          selectedChatPartnerUid = initialPartner,
          selectedAdForConnect = null,
          chatMessagesByAdId = state.chatMessagesByAdId + (ad.id to initialCached),
          isLoadingChat = true,
          chatErrorMessage = null,
        )
      }

      if (initialPartner != null) {
        startChatPolling(ad = ad, currentUid = uid, partnerUid = initialPartner)
        markThreadAsRead(adId = ad.id, currentUid = uid, partnerUid = initialPartner)
      }

      viewModelScope.launch {
        val result = withContext(ioDispatcher) { repository.fetchChatSummariesForUser(uid) }
        if (_uiState.value.currentUserUid != uid) return@launch
        result
          .onSuccess { summaries ->
            applyChatSummaries(summaries)
            if (_uiState.value.selectedChatAd?.id != ad.id) return@onSuccess
            val latestThreads = _uiState.value.chatThreadsByAdId[ad.id].orEmpty()
            val currentPartner = _uiState.value.selectedChatPartnerUid
            val resolvedPartner =
              if (currentPartner != null && latestThreads.any { it.partnerUid == currentPartner }) {
                currentPartner
              } else {
                pickDefaultPartnerUid(latestThreads)
              }

            if (resolvedPartner != null) {
              val cached = _uiState.value.chatMessagesByThreadKey[threadKey(ad.id, resolvedPartner)].orEmpty()
              val changedPartner = resolvedPartner != currentPartner
              _uiState.update { state ->
                state.copy(
                  selectedChatPartnerUid = resolvedPartner,
                  chatMessagesByAdId = state.chatMessagesByAdId + (ad.id to cached),
                  isLoadingChat = if (changedPartner) cached.isEmpty() else state.isLoadingChat,
                )
              }
              if (changedPartner || chatPollingJob == null) {
                startChatPolling(ad = ad, currentUid = uid, partnerUid = resolvedPartner)
              }
              markThreadAsRead(adId = ad.id, currentUid = uid, partnerUid = resolvedPartner)
            } else {
              stopChatPolling()
              _uiState.update { state ->
                state.copy(
                  selectedChatPartnerUid = null,
                  chatMessagesByAdId = state.chatMessagesByAdId + (ad.id to emptyList()),
                  isLoadingChat = false,
                )
              }
            }
          }
          .onFailure {
            if (_uiState.value.selectedChatAd?.id == ad.id && _uiState.value.selectedChatPartnerUid == null) {
              _uiState.update { it.copy(isLoadingChat = false) }
            }
          }
      }
      return
    }

    // If the signed-in user owns their own card, redirect to their own card's chat workspace
    // with the clicked member immediately appearing in the top bubble (name + photo).
    val myOwnAd = _uiState.value.ads.firstOrNull { it.ownerUid == uid }
    val targetWorkspaceAd = myOwnAd ?: ad
    val partnerUid = ad.ownerUid
    val cachedMessages =
      _uiState.value.chatMessagesByThreadKey[threadKey(targetWorkspaceAd.id, partnerUid)].orEmpty()

    _uiState.update { state ->
      val updatedThreadsMap =
        if (myOwnAd != null) {
          val currentThreads = state.chatThreadsByAdId[myOwnAd.id].orEmpty()
          val existingForPartner = currentThreads.firstOrNull { it.partnerUid == partnerUid }
          val partnerBubble =
            existingForPartner?.copy(
              partnerName = ad.name.ifBlank { existingForPartner.partnerName },
              partnerPhotoUrl = ad.customPhotoUri ?: existingForPartner.partnerPhotoUrl,
              unreadCount = 0,
            )
              ?: ChatThreadSummary(
                adId = myOwnAd.id,
                partnerUid = partnerUid,
                partnerName = ad.name.ifBlank { "عضو" },
                partnerPhotoUrl = ad.customPhotoUri,
                isBlockedByMe = partnerUid in state.blockedUserUids,
                isBlockedByPartner = partnerUid in state.blockedByOtherUids,
              )
          val mergedForOwnAd =
            listOf(partnerBubble) + currentThreads.filterNot { it.partnerUid == partnerUid }
          state.chatThreadsByAdId + (myOwnAd.id to mergedForOwnAd)
        } else {
          state.chatThreadsByAdId
        }

      state.copy(
        selectedChatAd = targetWorkspaceAd,
        selectedChatPartnerUid = partnerUid,
        selectedAdForConnect = null,
        chatThreadsByAdId = updatedThreadsMap,
        unreadSendersCountByAdId = computeUnreadSendersCount(updatedThreadsMap),
        chatMessagesByAdId = state.chatMessagesByAdId + (targetWorkspaceAd.id to cachedMessages),
        isLoadingChat = cachedMessages.isEmpty(),
        chatErrorMessage = null,
      )
    }
    startChatPolling(ad = targetWorkspaceAd, currentUid = uid, partnerUid = partnerUid)
    markThreadAsRead(adId = targetWorkspaceAd.id, currentUid = uid, partnerUid = partnerUid)
    refreshChatSummaries(uid)
  }

  fun selectChatPartner(partnerUid: String) {
    val state = _uiState.value
    val uid = state.currentUserUid ?: return
    val ad = state.selectedChatAd ?: return
    val cleanPartner = partnerUid.trim()
    if (cleanPartner.isEmpty() || cleanPartner == uid) return

    val cached = state.chatMessagesByThreadKey[threadKey(ad.id, cleanPartner)].orEmpty()
    _uiState.update { current ->
      current.copy(
        selectedChatPartnerUid = cleanPartner,
        chatMessagesByAdId = current.chatMessagesByAdId + (ad.id to cached),
        isLoadingChat = cached.isEmpty(),
        chatErrorMessage = null,
      )
    }
    startChatPolling(ad = ad, currentUid = uid, partnerUid = cleanPartner)
    markThreadAsRead(adId = ad.id, currentUid = uid, partnerUid = cleanPartner)
  }

  fun deleteActiveChatThread() {
    val state = _uiState.value
    val uid = state.currentUserUid ?: return
    val ad = state.selectedChatAd ?: return
    val partnerUid = state.selectedChatPartnerUid ?: return
    if (state.isChatActionBusy) return

    viewModelScope.launch {
      _uiState.update { it.copy(isChatActionBusy = true, chatErrorMessage = null) }
      try {
        val result = withContext(ioDispatcher) { repository.deleteChatThread(ad.id, uid, partnerUid) }
        result
          .onSuccess {
            if (_uiState.value.currentUserUid != uid) return@onSuccess
            val keyToRemove = threadKey(ad.id, partnerUid)
            val isOwner = ad.ownerUid == uid
            var nextPartnerToPoll: String? = null
            _uiState.update { current ->
              val updatedThreadsForAd =
                current.chatThreadsByAdId[ad.id].orEmpty().filterNot { it.partnerUid == partnerUid }
              val updatedThreadsMap =
                if (updatedThreadsForAd.isEmpty()) {
                  current.chatThreadsByAdId - ad.id
                } else {
                  current.chatThreadsByAdId + (ad.id to updatedThreadsForAd)
                }
              val updatedThreadMessages = current.chatMessagesByThreadKey - keyToRemove
              val nextPartner =
                if (isOwner) {
                  pickDefaultPartnerUid(updatedThreadsForAd)
                } else {
                  ad.ownerUid
                }
              nextPartnerToPoll = nextPartner
              val nextMessages =
                if (nextPartner != null) {
                  updatedThreadMessages[threadKey(ad.id, nextPartner)].orEmpty()
                } else {
                  emptyList()
                }
              current.copy(
                chatThreadsByAdId = updatedThreadsMap,
                unreadSendersCountByAdId = computeUnreadSendersCount(updatedThreadsMap),
                chatMessagesByThreadKey = updatedThreadMessages,
                selectedChatPartnerUid = nextPartner,
                chatMessagesByAdId = current.chatMessagesByAdId + (ad.id to nextMessages),
                isLoadingChat = false,
                chatErrorMessage = null,
              )
            }
            val nextPartner = nextPartnerToPoll
            if (isOwner) {
              if (nextPartner != null) {
                startChatPolling(ad = ad, currentUid = uid, partnerUid = nextPartner)
                markThreadAsRead(adId = ad.id, currentUid = uid, partnerUid = nextPartner)
              } else {
                stopChatPolling()
              }
            }
            refreshChatSummaries(uid)
          }
          .onFailure { error ->
            if (_uiState.value.currentUserUid != uid) return@onFailure
            _uiState.update {
              it.copy(chatErrorMessage = error.message ?: "تعذر حذف المحادثة حالياً.")
            }
          }
      } finally {
        _uiState.update { it.copy(isChatActionBusy = false) }
      }
    }
  }

  fun toggleBlockActiveChatPartner() {
    val state = _uiState.value
    val uid = state.currentUserUid ?: return
    val partnerUid = state.selectedChatPartnerUid ?: return
    if (partnerUid == uid || state.isChatActionBusy) return

    val currentlyBlocked = partnerUid in state.blockedUserUids
    viewModelScope.launch {
      _uiState.update { it.copy(isChatActionBusy = true, chatErrorMessage = null) }
      try {
        val result =
          withContext(ioDispatcher) {
            if (currentlyBlocked) {
              repository.unblockChatUser(blockerUid = uid, blockedUid = partnerUid)
            } else {
              repository.blockChatUser(blockerUid = uid, blockedUid = partnerUid)
            }
          }
        result
          .onSuccess {
            if (_uiState.value.currentUserUid != uid) return@onSuccess
            _uiState.update { current ->
              val nextBlocked =
                if (currentlyBlocked) {
                  current.blockedUserUids - partnerUid
                } else {
                  current.blockedUserUids + partnerUid
                }
              val updatedThreadsMap =
                current.chatThreadsByAdId.mapValues { (_, list) ->
                  list.map { thread ->
                    if (thread.partnerUid == partnerUid) {
                      thread.copy(isBlockedByMe = !currentlyBlocked)
                    } else {
                      thread
                    }
                  }
                }
              current.copy(
                blockedUserUids = nextBlocked,
                chatThreadsByAdId = updatedThreadsMap,
                unreadSendersCountByAdId = computeUnreadSendersCount(updatedThreadsMap),
                chatErrorMessage = null,
              )
            }
            refreshChatSummaries(uid)
          }
          .onFailure { error ->
            if (_uiState.value.currentUserUid != uid) return@onFailure
            _uiState.update {
              it.copy(
                chatErrorMessage =
                  error.message
                    ?: if (currentlyBlocked) "تعذر إلغاء حظر المستخدم." else "تعذر حظر المستخدم.",
              )
            }
          }
      } finally {
        _uiState.update { it.copy(isChatActionBusy = false) }
      }
    }
  }

  fun closeChatModal() {
    stopChatPolling()
    val uid = _uiState.value.currentUserUid
    _uiState.update {
      it.copy(
        selectedChatAd = null,
        selectedChatPartnerUid = null,
        isLoadingChat = false,
        isChatActionBusy = false,
        chatErrorMessage = null,
      )
    }
    if (!uid.isNullOrBlank()) {
      refreshChatSummaries(uid)
    }
  }

  fun refreshChatSummaries(uidOverride: String? = null) {
    val uid = uidOverride ?: _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) return
    viewModelScope.launch {
      val result = withContext(ioDispatcher) { repository.fetchChatSummariesForUser(uid) }
      result.onSuccess { summaries ->
        if (_uiState.value.currentUserUid == uid) {
          applyChatSummaries(summaries)
        }
      }
    }
  }

  private fun applyChatSummaries(summaries: ChatUserSummaries) {
    _uiState.update { state ->
      val activeAdId = state.selectedChatAd?.id
      val activePartnerUid = state.selectedChatPartnerUid
      val currentUid = state.currentUserUid
      val adsByOwnerUid = state.ads.associateBy { it.ownerUid }
      val myOwnAd = if (!currentUid.isNullOrBlank()) adsByOwnerUid[currentUid] else null

      fun enrichThread(thread: ChatThreadSummary, targetAdId: String): ChatThreadSummary {
        val partnerAd = adsByOwnerUid[thread.partnerUid]
        val resolvedName =
          partnerAd?.name?.takeIf { it.isNotBlank() }
            ?: thread.partnerName.ifBlank { "عضو" }
        val resolvedPhoto = partnerAd?.customPhotoUri ?: thread.partnerPhotoUrl
        return thread.copy(
          adId = targetAdId,
          partnerName = resolvedName,
          partnerPhotoUrl = resolvedPhoto,
          unreadCount =
            if (targetAdId == activeAdId && thread.partnerUid == activePartnerUid) {
              0
            } else {
              thread.unreadCount
            },
        )
      }

      val baseThreads =
        summaries.threadsByAdId.mapValues { (adId, list) ->
          list.map { thread -> enrichThread(thread, adId) }
        }.toMutableMap()

      if (myOwnAd != null) {
        val mergedByPartner = LinkedHashMap<String, ChatThreadSummary>()
        summaries.threadsByAdId.values.flatten().forEach { raw ->
          if (raw.partnerUid == currentUid) return@forEach
          val enriched = enrichThread(raw, myOwnAd.id)
          val prev = mergedByPartner[enriched.partnerUid]
          if (prev == null) {
            mergedByPartner[enriched.partnerUid] = enriched
          } else {
            val useNewAsLatest = enriched.lastMessageTimestamp >= prev.lastMessageTimestamp
            mergedByPartner[enriched.partnerUid] =
              prev.copy(
                partnerName = enriched.partnerName,
                partnerPhotoUrl = enriched.partnerPhotoUrl ?: prev.partnerPhotoUrl,
                totalMessagesCount = prev.totalMessagesCount + enriched.totalMessagesCount,
                unreadCount =
                  if (myOwnAd.id == activeAdId && enriched.partnerUid == activePartnerUid) {
                    0
                  } else {
                    prev.unreadCount + enriched.unreadCount
                  },
                lastMessageText = if (useNewAsLatest) enriched.lastMessageText else prev.lastMessageText,
                lastMessageTimestamp =
                  if (useNewAsLatest) enriched.lastMessageTimestamp else prev.lastMessageTimestamp,
                isBlockedByMe = prev.isBlockedByMe || enriched.isBlockedByMe,
                isBlockedByPartner = prev.isBlockedByPartner || enriched.isBlockedByPartner,
              )
          }
        }

        // Preserve active selected partner bubble even before the first message is sent
        if (activeAdId == myOwnAd.id && !activePartnerUid.isNullOrBlank() && activePartnerUid !in mergedByPartner) {
          val existingLocal =
            state.chatThreadsByAdId[myOwnAd.id]?.firstOrNull { it.partnerUid == activePartnerUid }
          val partnerAd = adsByOwnerUid[activePartnerUid]
          val preserved =
            ChatThreadSummary(
              adId = myOwnAd.id,
              partnerUid = activePartnerUid,
              partnerName = partnerAd?.name ?: existingLocal?.partnerName ?: "عضو",
              partnerPhotoUrl = partnerAd?.customPhotoUri ?: existingLocal?.partnerPhotoUrl,
              isBlockedByMe = activePartnerUid in summaries.blockedByMeUids,
              isBlockedByPartner = activePartnerUid in summaries.blockedByOtherUids,
            )
          val ordered = listOf(preserved) + mergedByPartner.values.sortedByDescending { it.lastMessageTimestamp }
          baseThreads[myOwnAd.id] = ordered
        } else {
          baseThreads[myOwnAd.id] =
            mergedByPartner.values.sortedWith(
              compareByDescending<ChatThreadSummary> { it.unreadCount > 0 && !it.isBlockedByMe }
                .thenByDescending { it.lastMessageTimestamp },
            )
        }
      }

      state.copy(
        chatThreadsByAdId = baseThreads,
        unreadSendersCountByAdId = computeUnreadSendersCount(baseThreads),
        blockedUserUids = summaries.blockedByMeUids,
        blockedByOtherUids = summaries.blockedByOtherUids,
      )
    }
  }

  private fun markThreadAsRead(adId: String, currentUid: String, partnerUid: String) {
    _uiState.update { state ->
      val updatedForAd =
        state.chatThreadsByAdId[adId]?.map { thread ->
          if (thread.partnerUid == partnerUid) thread.copy(unreadCount = 0) else thread
        }
      val updatedMap =
        if (updatedForAd != null) {
          state.chatThreadsByAdId + (adId to updatedForAd)
        } else {
          state.chatThreadsByAdId
        }
      state.copy(
        chatThreadsByAdId = updatedMap,
        unreadSendersCountByAdId = computeUnreadSendersCount(updatedMap),
      )
    }
    viewModelScope.launch {
      withContext(ioDispatcher) {
        repository.markChatThreadAsRead(adId = adId, currentUid = currentUid, partnerUid = partnerUid)
      }
    }
  }

  private fun startChatSummariesPolling(uid: String) {
    stopChatSummariesPolling()
    if (chatSummaryPollIntervalMs <= 0L) return
    chatSummariesPollingJob =
      viewModelScope.launch {
        while (isActive) {
          try {
            delay(chatSummaryPollIntervalMs)
          } catch (_: CancellationException) {
            break
          }
          if (_uiState.value.currentUserUid != uid) break
          val result = withContext(ioDispatcher) { repository.fetchChatSummariesForUser(uid) }
          result.onSuccess { summaries ->
            if (_uiState.value.currentUserUid == uid) {
              applyChatSummaries(summaries)
            }
          }
        }
      }
  }

  private fun stopChatSummariesPolling() {
    chatSummariesPollingJob?.cancel()
    chatSummariesPollingJob = null
  }

  private fun startChatPolling(ad: AdvertiserAd, currentUid: String, partnerUid: String) {
    stopChatPolling()
    val key = threadKey(ad.id, partnerUid)
    chatPollingJob =
      viewModelScope.launch {
        while (isActive) {
          val result = withContext(ioDispatcher) { repository.fetchChatMessages(ad.id, currentUid, partnerUid) }
          result
            .onSuccess { fetched ->
              val current = _uiState.value
              if (current.currentUserUid == currentUid &&
                current.selectedChatAd?.id == ad.id &&
                current.selectedChatPartnerUid == partnerUid
              ) {
                val hasUnreadIncoming = fetched.any { !it.isFromUser && !it.isRead }
                _uiState.update { state ->
                  val existing = state.chatMessagesByThreadKey[key].orEmpty()
                  val merged =
                    if (state.isSendingMessage) {
                      val fetchedIds = fetched.mapTo(HashSet()) { it.id }
                      fetched + existing.filter { it.id !in fetchedIds }
                    } else {
                      fetched
                    }
                  state.copy(
                    chatMessagesByThreadKey = state.chatMessagesByThreadKey + (key to merged),
                    chatMessagesByAdId = state.chatMessagesByAdId + (ad.id to merged),
                    isLoadingChat = false,
                  )
                }
                if (hasUnreadIncoming) {
                  markThreadAsRead(adId = ad.id, currentUid = currentUid, partnerUid = partnerUid)
                }
              }
            }
            .onFailure { error ->
              val current = _uiState.value
              if (current.currentUserUid == currentUid &&
                current.selectedChatAd?.id == ad.id &&
                current.selectedChatPartnerUid == partnerUid
              ) {
                _uiState.update { state ->
                  state.copy(
                    isLoadingChat = false,
                    chatErrorMessage =
                      state.chatErrorMessage ?: error.message ?: "تعذر تحميل رسائل المحادثة.",
                  )
                }
              }
            }
          try {
            delay(chatPollIntervalMs)
          } catch (_: CancellationException) {
            break
          }
        }
      }
  }

  private fun stopChatPolling() {
    chatPollingJob?.cancel()
    chatPollingJob = null
  }

  fun sendChatMessage(
    adId: String,
    text: String,
    onSent: (() -> Unit)? = null,
  ) {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || _uiState.value.isSendingMessage) return

    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(authPromptMessage = "يرجى تسجيل الدخول لإرسال الرسائل.")
      }
      return
    }

    val targetAd =
      _uiState.value.selectedChatAd?.takeIf { it.id == adId }
        ?: _uiState.value.ads.firstOrNull { it.id == adId }
        ?: return

    val recipientUid =
      if (targetAd.ownerUid == uid) {
        _uiState.value.selectedChatPartnerUid?.trim().orEmpty()
      } else {
        _uiState.value.selectedChatPartnerUid
          ?.trim()
          ?.takeIf { it.isNotEmpty() && it != uid && _uiState.value.selectedChatAd?.id == adId }
          ?: targetAd.ownerUid
      }

    if (recipientUid.isBlank() || recipientUid == uid) {
      _uiState.update { it.copy(chatErrorMessage = "لا يمكنك مراسلة نفسك.") }
      return
    }

    if (recipientUid in _uiState.value.blockedUserUids) {
      _uiState.update {
        it.copy(chatErrorMessage = "قمت بحظر هذا المستخدم. قم بإلغاء الحظر أولاً لإرسال رسالة.")
      }
      return
    }
    if (recipientUid in _uiState.value.blockedByOtherUids) {
      _uiState.update {
        it.copy(chatErrorMessage = "لا يمكن إرسال الرسالة لوجود حظر بين الطرفين.")
      }
      return
    }

    val effectiveSenderName =
      currentUserDisplayName.ifBlank {
        if (targetAd.ownerUid == uid) targetAd.name else ""
      }
    val key = threadKey(adId, recipientUid)

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingMessage = true, chatErrorMessage = null) }
      try {
        val result =
          withContext(ioDispatcher) {
            repository.sendChatMessage(
              adId = adId,
              senderUid = uid,
              recipientUid = recipientUid,
              body = trimmed,
              senderName = effectiveSenderName,
            )
          }
        result
          .onSuccess { sentItem ->
            if (_uiState.value.currentUserUid != uid) return@onSuccess
            _uiState.update { state ->
              val existing = state.chatMessagesByThreadKey[key].orEmpty()
              val merged =
                if (existing.any { it.id == sentItem.id }) existing else existing + sentItem
              val updatedAdMap =
                if (state.selectedChatAd?.id == adId && state.selectedChatPartnerUid == recipientUid ||
                  state.selectedChatAd == null
                ) {
                  state.chatMessagesByAdId + (adId to merged)
                } else {
                  state.chatMessagesByAdId
                }
              state.copy(
                chatMessagesByThreadKey = state.chatMessagesByThreadKey + (key to merged),
                chatMessagesByAdId = updatedAdMap,
                chatErrorMessage = null,
              )
            }
            refreshChatSummaries(uid)
            onSent?.invoke()
          }
          .onFailure { error ->
            if (_uiState.value.currentUserUid != uid) return@onFailure
            _uiState.update {
              it.copy(chatErrorMessage = error.message ?: "تعذر إرسال الرسالة، حاول مجدداً.")
            }
          }
      } finally {
        _uiState.update { it.copy(isSendingMessage = false) }
      }
    }
  }

  private fun threadKey(adId: String, partnerUid: String): String = "$adId::$partnerUid"

  private fun pickDefaultPartnerUid(threads: List<ChatThreadSummary>): String? =
    threads.firstOrNull { !it.isBlockedByMe && it.unreadCount > 0 }?.partnerUid
      ?: threads.firstOrNull { !it.isBlockedByMe }?.partnerUid
      ?: threads.firstOrNull()?.partnerUid

  private fun computeUnreadSendersCount(
    threadsByAdId: Map<String, List<ChatThreadSummary>>,
  ): Map<String, Int> =
    buildMap {
      threadsByAdId.forEach { (adId, threads) ->
        val count =
          threads
            .filter { !it.isBlockedByMe && it.unreadCount > 0 }
            .mapTo(HashSet()) { it.partnerUid }
            .size
        if (count > 0) {
          put(adId, count)
        }
      }
    }

  fun addOrUpdateAdvertiser(
    editingAdId: String?,
    name: String,
    country: String,
    countryFlag: String,
    countryDialCode: String,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle = CardFrameStyle.GLOW,
    pickedLocalPhotoUri: String?,
    whatsappNumberInput: String,
    additionalLinks: List<String>,
    onSuccess: ((AdvertiserAd) -> Unit)? = null,
  ) {
    if (_uiState.value.isSubmittingAd) return

    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update {
        it.copy(
          isRegisterModalOpen = false,
          editingAd = null,
          registerSubmitError = null,
          authPromptMessage = "يرجى تسجيل الدخول أولاً لنشر بطاقتك.",
        )
      }
      return
    }

    val existingAd = editingAdId?.let { id -> _uiState.value.ads.firstOrNull { it.id == id } }
    if (editingAdId != null && (existingAd == null || !existingAd.isOwnedBy(uid))) {
      _uiState.update { it.copy(registerSubmitError = "لا يمكنك تعديل بطاقة لا تملكها.") }
      return
    }

    val cleanName = name.trim()
    if (cleanName.isEmpty()) {
      _uiState.update { it.copy(registerSubmitError = "يرجى إدخال الاسم المعروض أولاً.") }
      return
    }

    // Strict two-stage social link validation (whitelist + real URI + duplicate platform/account blocking)
    val linkBatch =
      SocialLinkValidator.validateSocialLinksList(
        rawLinks = additionalLinks,
        extraPlatforms = extraAllowedPlatforms,
      )
    if (linkBatch.hasErrors) {
      _uiState.update {
        it.copy(registerSubmitError = linkBatch.firstErrorMessage ?: SocialLinkValidator.REJECTED_MESSAGE)
      }
      return
    }

    val links =
      buildList {
        buildWhatsAppLink(whatsappNumberInput, countryDialCode)?.let { add(it) }
        linkBatch.validLinks.forEach { add(it.toSocialLink()) }
      }

    if (links.isEmpty()) {
      _uiState.update {
        it.copy(registerSubmitError = "يرجى إدخال رقم واتساب أو رابط حساب تواصل اجتماعي معتمد واحد على الأقل.")
      }
      return
    }

    // Admin-exclusive card frame policy: regular users always receive the admin-approved default
    // frame on create and cannot override their card's frame on edit.
    val effectiveGlowTheme =
      when {
        isCurrentUserAdmin -> glowTheme
        existingAd != null -> existingAd.glowTheme
        else -> approvedDefaultGlowTheme
      }
    val effectiveFrameStyle =
      when {
        isCurrentUserAdmin -> frameStyle
        existingAd != null -> existingAd.frameStyle
        else -> approvedDefaultFrameStyle
      }

    if (!submitMutex.tryLock()) return
    try {
      viewModelScope.launch {
        try {
          _uiState.update {
            it.copy(
              isSubmittingAd = true,
              registerSubmitError = null,
              errorMessage = null,
            )
          }
          val result =
            if (editingAdId != null && existingAd != null) {
              repository.updateAd(
                adId = editingAdId,
                ownerUid = uid,
                name = cleanName,
                country = country,
                countryFlag = countryFlag,
                glowTheme = effectiveGlowTheme,
                frameStyle = effectiveFrameStyle,
                existingPhotoPath = existingAd.photoPath,
                newLocalPhotoUri = pickedLocalPhotoUri,
                socialLinks = links,
              )
            } else {
              repository.createAd(
                ownerUid = uid,
                name = cleanName,
                country = country,
                countryFlag = countryFlag,
                glowTheme = effectiveGlowTheme,
                frameStyle = effectiveFrameStyle,
                localPhotoUri = pickedLocalPhotoUri,
                socialLinks = links,
              )
            }

          result
            .onSuccess { savedAd ->
              _uiState.update { state ->
                val updatedList =
                  if (editingAdId != null) {
                    state.ads.map { if (it.id == savedAd.id) savedAd else it }
                  } else {
                    listOf(savedAd) + state.ads.filterNot { it.id == savedAd.id }
                  }
                state.copy(
                  ads = updatedList,
                  feedErrorMessage = null,
                  registerSubmitError = null,
                  isRegisterModalOpen = false,
                  editingAd = null,
                )
              }
              onSuccess?.invoke(savedAd)
            }
            .onFailure { error ->
              val msg = error.message?.takeIf { it.isNotBlank() } ?: "تعذر حفظ البطاقة، يرجى المحاولة مرة أخرى."
              _uiState.update {
                it.copy(
                  registerSubmitError = msg,
                )
              }
            }
        } finally {
          _uiState.update { it.copy(isSubmittingAd = false) }
          submitMutex.unlock()
        }
      }
    } catch (t: Throwable) {
      submitMutex.unlock()
      throw t
    }
  }

  fun deleteAdvertiser(
    adId: String,
    onSuccess: (() -> Unit)? = null,
  ) {
    if (_uiState.value.isDeletingAd) return

    val uid = _uiState.value.currentUserUid
    if (uid.isNullOrBlank()) {
      _uiState.update { it.copy(authPromptMessage = "يرجى تسجيل الدخول لحذف بطاقتك.") }
      return
    }

    val existing = _uiState.value.ads.firstOrNull { it.id == adId } ?: return
    if (!existing.isOwnedBy(uid)) {
      _uiState.update { it.copy(errorMessage = "لا يمكنك حذف بطاقة لا تملكها.") }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isDeletingAd = true) }
      try {
        val result = repository.deleteAd(adId = adId, ownerUid = uid, photoPath = existing.photoPath)
        result
          .onSuccess {
            _uiState.update { state ->
              state.copy(
                ads = state.ads.filterNot { it.id == adId },
                favoriteAdIds = state.favoriteAdIds - adId,
                selectedAdForConnect =
                  if (state.selectedAdForConnect?.id == adId) null else state.selectedAdForConnect,
              )
            }
            onSuccess?.invoke()
          }
          .onFailure { error ->
            _uiState.update {
              it.copy(errorMessage = error.message ?: "تعذر حذف البطاقة حالياً.")
            }
          }
      } finally {
        _uiState.update { it.copy(isDeletingAd = false) }
      }
    }
  }

  override fun onCleared() {
    loadAdsJob?.cancel()
    stopChatPolling()
    stopChatSummariesPolling()
    super.onCleared()
  }

  companion object {
    fun factory(repository: AdsCloudRepository): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
          return MainViewModel(repository = repository) as T
        }
      }
  }
}
