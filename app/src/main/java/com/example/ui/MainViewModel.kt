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
  val chatMessagesByAdId: Map<String, List<ChatMessageItem>> = emptyMap(),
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
) : ViewModel() {

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private var loadAdsJob: Job? = null
  private var chatPollingJob: Job? = null
  private val submitMutex = Mutex()

  private var approvedDefaultGlowTheme: CardGlowTheme = CardGlowTheme.PURPLE
  private var approvedDefaultFrameStyle: CardFrameStyle = CardFrameStyle.GLOW
  private var extraAllowedPlatforms: List<CustomSocialPlatformRule> = emptyList()
  private var isCurrentUserAdmin: Boolean = false

  init {
    loadAds(isPullRefresh = false)
  }

  fun updateCardPolicy(policy: CardPolicyConfig) {
    val clean = policy.sanitized()
    approvedDefaultGlowTheme = clean.defaultGlowTheme
    approvedDefaultFrameStyle = clean.defaultFrameStyle
    extraAllowedPlatforms = clean.extraPlatforms
  }

  fun onUserSessionChanged(uid: String?, isAdmin: Boolean = false) {
    isCurrentUserAdmin = isAdmin && !uid.isNullOrBlank()
    val previousUid = _uiState.value.currentUserUid
    if (previousUid == uid) return

    if (uid.isNullOrBlank()) {
      stopChatPolling()
      _uiState.update {
        it.copy(
          currentUserUid = null,
          favoriteAdIds = emptySet(),
          chatMessagesByAdId = emptyMap(),
          selectedChatAd = null,
          isLoadingChat = false,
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
            _uiState.value.currentUserUid?.let { loadFavorites(it) }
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
    if (ad.ownerUid == uid) {
      _uiState.update {
        it.copy(
          selectedAdForConnect = null,
          errorMessage = "لا يمكنك مراسلة نفسك.",
        )
      }
      return
    }

    _uiState.update { state ->
      state.copy(
        selectedChatAd = ad,
        selectedAdForConnect = null,
        isLoadingChat = state.chatMessagesByAdId[ad.id].isNullOrEmpty(),
        chatErrorMessage = null,
      )
    }
    startChatPolling(ad = ad, currentUid = uid)
  }

  fun closeChatModal() {
    stopChatPolling()
    _uiState.update {
      it.copy(
        selectedChatAd = null,
        isLoadingChat = false,
        chatErrorMessage = null,
      )
    }
  }

  private fun startChatPolling(ad: AdvertiserAd, currentUid: String) {
    stopChatPolling()
    chatPollingJob =
      viewModelScope.launch {
        while (isActive) {
          val result = withContext(ioDispatcher) { repository.fetchChatMessages(ad.id, currentUid, ad.ownerUid) }
          result
            .onSuccess { fetched ->
              if (_uiState.value.currentUserUid == currentUid &&
                _uiState.value.selectedChatAd?.id == ad.id
              ) {
                _uiState.update { state ->
                  val existing = state.chatMessagesByAdId[ad.id].orEmpty()
                  val merged =
                    if (state.isSendingMessage) {
                      val fetchedIds = fetched.mapTo(HashSet()) { it.id }
                      fetched + existing.filter { it.id !in fetchedIds }
                    } else {
                      fetched
                    }
                  state.copy(
                    chatMessagesByAdId = state.chatMessagesByAdId + (ad.id to merged),
                    isLoadingChat = false,
                  )
                }
              }
            }
            .onFailure { error ->
              if (_uiState.value.currentUserUid == currentUid &&
                _uiState.value.selectedChatAd?.id == ad.id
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

    if (targetAd.ownerUid.isBlank() || targetAd.ownerUid == uid) {
      _uiState.update { it.copy(chatErrorMessage = "لا يمكنك مراسلة نفسك.") }
      return
    }

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingMessage = true, chatErrorMessage = null) }
      try {
        val result =
          repository.sendChatMessage(
            adId = adId,
            senderUid = uid,
            recipientUid = targetAd.ownerUid,
            body = trimmed,
          )
        result
          .onSuccess { sentItem ->
            if (_uiState.value.currentUserUid != uid) return@onSuccess
            _uiState.update { state ->
              val existing = state.chatMessagesByAdId[adId].orEmpty()
              val merged =
                if (existing.any { it.id == sentItem.id }) existing else existing + sentItem
              state.copy(
                chatMessagesByAdId = state.chatMessagesByAdId + (adId to merged),
                chatErrorMessage = null,
              )
            }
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
