package com.example

import com.example.ui.theme.TarfIcons
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.AuthUiState
import com.example.auth.AuthViewModel
import com.example.data.SupabaseAdsRepository
import com.example.header.HeaderSettingsUiState
import com.example.header.HeaderSettingsViewModel
import com.example.model.SocialLink
import com.example.publicchat.PublicChatFullScreenOverlay
import com.example.publicchat.PublicChatNicknameDialog
import com.example.publicchat.PublicChatPreview
import com.example.publicchat.PublicChatUiState
import com.example.publicchat.PublicChatViewModel
import com.example.publicchat.RegisteredChatIdentity
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import com.example.header.AdminControlUiState
import com.example.header.AdminControlViewModel
import com.example.header.AdminSection
import com.example.header.HeaderDesignConfig
import com.example.ui.components.AccountAuthModal
import com.example.ui.components.AdminControlCenterModal
import com.example.ui.components.AdminHeaderStudioModal
import com.example.ui.components.AdvertiserCard
import com.example.ui.components.AuthTopNotificationBanner
import com.example.ui.components.ConnectSheet
import com.example.ui.components.DirectChatModal
import com.example.ui.components.FilterChipsRow
import com.example.ui.components.HeaderCard
import com.example.ui.components.PromoFeaturesModal
import com.example.ui.components.RegisterModal
import com.example.ui.components.TickerBar
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.MidnightTop
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.TaarufTheme
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WarmOrange
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
    )
    setContent {
      TaarufTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
          val appContext = LocalContext.current.applicationContext
          val supabaseRepository = remember(appContext) { SupabaseAdsRepository(appContext) }
          val mainViewModel: MainViewModel =
            viewModel(factory = MainViewModel.factory(supabaseRepository))
          val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.factory(appContext))
          val headerSettingsViewModel: HeaderSettingsViewModel =
            viewModel(factory = HeaderSettingsViewModel.factory(appContext))
          val adminControlViewModel: AdminControlViewModel =
            viewModel(factory = AdminControlViewModel.factory(appContext, supabaseRepository))
          val publicChatViewModel: PublicChatViewModel =
            viewModel(factory = PublicChatViewModel.factory(appContext))
          LaunchedEffect(supabaseRepository, adminControlViewModel) {
            supabaseRepository.extraAllowedPlatformsProvider = {
              adminControlViewModel.uiState.value.publishedCardPolicy.extraPlatforms
            }
          }
          TaarufMainScreen(
            viewModel = mainViewModel,
            authViewModel = authViewModel,
            headerSettingsViewModel = headerSettingsViewModel,
            adminControlViewModel = adminControlViewModel,
            publicChatViewModel = publicChatViewModel,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaarufMainScreen(
  viewModel: MainViewModel,
  authViewModel: AuthViewModel? = null,
  headerSettingsViewModel: HeaderSettingsViewModel? = null,
  adminControlViewModel: AdminControlViewModel? = null,
  publicChatViewModel: PublicChatViewModel? = null,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val authUiState =
    authViewModel?.uiState?.collectAsStateWithLifecycle()?.value ?: AuthUiState()
  val headerUiState =
    headerSettingsViewModel?.uiState?.collectAsStateWithLifecycle()?.value ?: HeaderSettingsUiState()
  val adminUiState =
    adminControlViewModel?.uiState?.collectAsStateWithLifecycle()?.value ?: AdminControlUiState()
  val publicChatUiState =
    publicChatViewModel?.uiState?.collectAsStateWithLifecycle()?.value
      ?: PublicChatUiState(isInitialLoading = false)
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val uriHandler = LocalUriHandler.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val pullToRefreshState = rememberPullToRefreshState()
  var activeAuthPrompt by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(
    authViewModel,
    authUiState.currentUser?.uid,
    authUiState.currentUser?.isAdmin,
    authUiState.currentUser?.displayName,
  ) {
    if (authViewModel != null) {
      if (authUiState.currentUser != null) {
        activeAuthPrompt = null
      }
      viewModel.onUserSessionChanged(
        uid = authUiState.currentUser?.uid,
        isAdmin = authUiState.currentUser?.isAdmin == true,
        displayName = authUiState.currentUser?.displayName,
      )
    }
  }

  LaunchedEffect(adminUiState.publishedCardPolicy) {
    viewModel.updateCardPolicy(adminUiState.publishedCardPolicy)
  }

  LaunchedEffect(headerSettingsViewModel, authUiState.currentUser) {
    headerSettingsViewModel?.onSessionChanged(authUiState.currentUser)
  }

  LaunchedEffect(adminControlViewModel, authUiState.currentUser) {
    adminControlViewModel?.onSessionChanged(authUiState.currentUser)
  }

  DisposableEffect(lifecycleOwner, publicChatViewModel) {
    if (publicChatViewModel == null) {
      onDispose {}
    } else {
      val observer =
        LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME ->
              publicChatViewModel.setForegroundActive(true)
            Lifecycle.Event.ON_STOP ->
              publicChatViewModel.setForegroundActive(false)
            else -> Unit
          }
        }
      lifecycleOwner.lifecycle.addObserver(observer)
      if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
        publicChatViewModel.setForegroundActive(true)
      }
      onDispose {
        lifecycleOwner.lifecycle.removeObserver(observer)
        publicChatViewModel.setForegroundActive(false)
      }
    }
  }

  LaunchedEffect(
    publicChatViewModel,
    authUiState.currentUser?.uid,
    authUiState.currentUser?.displayName,
    authUiState.currentUser?.email,
    authUiState.currentUser?.isAdmin,
  ) {
    val chatVm = publicChatViewModel ?: return@LaunchedEffect
    val user = authUiState.currentUser
    if (user == null) {
      chatVm.onAuthSessionChanged(null)
    } else {
      val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
      val photoUrl = firebaseUser?.photoUrl?.toString()
      val fallbackName =
        user.displayName.trim()
          .ifBlank { firebaseUser?.displayName?.trim().orEmpty() }
          .ifBlank { user.email.substringBefore('@').trim() }
          .ifBlank { "عضو" }
      chatVm.onAuthSessionChanged(
        RegisteredChatIdentity(
          uid = user.uid,
          displayName = fallbackName,
          avatarUrl = photoUrl,
          isAdmin = user.isAdmin,
        ),
      )
    }
  }

  LaunchedEffect(publicChatUiState.authPromptForPrivateChat) {
    val prompt = publicChatUiState.authPromptForPrivateChat ?: return@LaunchedEffect
    publicChatViewModel?.consumeAuthPromptForPrivateChat()
    activeAuthPrompt = prompt
    authViewModel?.openAccountModal()
  }

  LaunchedEffect(uiState.authPromptMessage) {
    val prompt = uiState.authPromptMessage ?: return@LaunchedEffect
    viewModel.consumeAuthPrompt()
    activeAuthPrompt = prompt
    authViewModel?.openAccountModal()
  }

  LaunchedEffect(uiState.errorMessage) {
    val error = uiState.errorMessage ?: return@LaunchedEffect
    viewModel.consumeErrorMessage()
    snackbarHostState.showSnackbar(error)
  }

  val triggerRefresh: () -> Unit = {
    adminControlViewModel?.loadPublishedDesign()
    publicChatViewModel?.loadRecentPublicMessages(isRefresh = true)
    viewModel.refreshFeed {
      scope.launch {
        snackbarHostState.showSnackbar("تم تحديث القائمة بنجاح")
      }
    }
  }

  val extraAllowedPlatforms = adminUiState.publishedCardPolicy.extraPlatforms
  val openSocialLink: (SocialLink) -> Unit = { link ->
    val safeUrl =
      if (link.platform == com.example.model.SocialPlatform.WHATSAPP) {
        com.example.model.normalizeExternalUrl(link.url)
      } else {
        when (
          val check =
            com.example.model.SocialLinkValidator.validateSingleSocialUrl(
              rawInput = link.url,
              extraPlatforms = extraAllowedPlatforms,
            )
        ) {
          is com.example.model.SocialLinkFieldState.Valid -> check.validated.normalizedUrl
          else -> null
        }
      }
    if (safeUrl == null) {
      scope.launch {
        snackbarHostState.showSnackbar("هذا الرابط غير معتمد ولا يمكن فتحه.")
      }
    } else {
      runCatching {
        uriHandler.openUri(safeUrl)
      }.onFailure {
        scope.launch {
          snackbarHostState.showSnackbar("تعذر فتح رابط ${link.platform.displayNameAr}")
        }
      }
    }
  }

  val currentUserUid = if (authViewModel != null) authUiState.currentUser?.uid else uiState.currentUserUid
  val bgBrush =
    Brush.verticalGradient(
      colors = listOf(MidnightTop, MidnightBottom),
    )

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(bgBrush)
          .padding(innerPadding)
          .windowInsetsPadding(WindowInsets.statusBars),
      contentAlignment = Alignment.TopCenter,
    ) {
      BoxWithConstraints(
        modifier =
          Modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
      ) {
        val filteredAds = uiState.filteredAds
        val hasActiveFilterOrSearch =
          uiState.selectedFilter != null || uiState.searchQuery.trim().isNotEmpty()

        PullToRefreshBox(
          isRefreshing = uiState.isRefreshing,
          onRefresh = triggerRefresh,
          state = pullToRefreshState,
          indicator = {
            PullToRefreshDefaults.Indicator(
              state = pullToRefreshState,
              isRefreshing = uiState.isRefreshing,
              containerColor = MidnightBottom,
              color = CyanFrameStart,
              modifier = Modifier.align(Alignment.TopCenter),
            )
          },
          modifier = Modifier.fillMaxSize(),
        ) {
          LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (authUiState.currentUser?.isAdmin == true && adminControlViewModel != null) {
              item(span = { GridItemSpan(maxLineSpan) }, key = "admin_control_top_bar") {
                Row(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 48.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .background(
                        Brush.horizontalGradient(
                          listOf(WarmAmber.copy(alpha = 0.24f), PromoPurpleGlow.copy(alpha = 0.28f)),
                        ),
                      )
                      .border(1.2.dp, WarmAmber.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                      .clickable(role = Role.Button) {
                        adminControlViewModel.openControlCenter(AdminSection.HEADER)
                      }
                      .padding(horizontal = 14.dp, vertical = 10.dp)
                      .testTag("admin_control_center_button"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                ) {
                  Icon(
                    imageVector = TarfIcons.AdminPanelSettings,
                    contentDescription = null,
                    tint = WarmAmber,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "لوحة تحكم الأدمن",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                  )
                }
              }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "header_card") {
              val effectiveHeaderDesign =
                if (adminControlViewModel != null &&
                  adminUiState.publishedHeader.visualSignature() != HeaderDesignConfig.Default.visualSignature()
                ) {
                  adminUiState.publishedHeader
                } else if (adminControlViewModel != null &&
                  headerUiState.publishedHeader.visualSignature() == com.example.header.HeaderConfig.Default.visualSignature()
                ) {
                  adminUiState.publishedHeader
                } else {
                  HeaderDesignConfig(base = headerUiState.publishedHeader)
                }
              HeaderCard(
                onRefreshClick = triggerRefresh,
                isRefreshing = uiState.isRefreshing,
                isSignedIn = authUiState.currentUser != null,
                onAccountClick = { authViewModel?.openAccountModal() },
                headerConfig = effectiveHeaderDesign.base,
                designConfig = effectiveHeaderDesign,
              )
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "public_chat_preview") {
              PublicChatPreview(
                uiState = publicChatUiState,
                onEnterChatClick = { publicChatViewModel?.onEnterPublicChatClicked() },
                onRetryLoad = { publicChatViewModel?.loadRecentPublicMessages(isRefresh = true) },
              )
            }

            if (adminControlViewModel == null || adminUiState.publishedTicker.enabled) {
              item(span = { GridItemSpan(maxLineSpan) }, key = "ticker_bar") {
                TickerBar(
                  config = if (adminControlViewModel != null) adminUiState.publishedTicker else null,
                )
              }
            }

            val featuredAds =
              uiState.ads.filter {
                it.placement == com.example.model.AdPlacement.TOP_FEATURED ||
                  it.placement == com.example.model.AdPlacement.BOTH
              }
            if (featuredAds.isNotEmpty() && !hasActiveFilterOrSearch) {
              item(span = { GridItemSpan(maxLineSpan) }, key = "top_featured_ads") {
                Column(
                  modifier = Modifier.fillMaxWidth().testTag("top_featured_ads_section"),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "إعلانات مميزة",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = WarmAmber,
                  )
                  androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    items(
                      count = featuredAds.size,
                      key = { idx -> "featured_${featuredAds[idx].id}" },
                    ) { idx ->
                      val ad = featuredAds[idx]
                      Box(modifier = Modifier.width(178.dp)) {
                        AdvertiserCard(
                          ad = ad,
                          isFavorite = ad.id in uiState.favoriteAdIds,
                          isOwner = ad.isOwnedBy(currentUserUid),
                          unreadSendersCount = uiState.unreadSendersCountByAdId[ad.id] ?: 0,
                          extraAllowedPlatforms = extraAllowedPlatforms,
                          onToggleFavorite = { viewModel.toggleFavorite(ad.id) },
                          onCardClick = { viewModel.openConnectSheet(ad) },
                          onSocialClick = openSocialLink,
                          onOpenChat = viewModel::openChatModal,
                        )
                      }
                    }
                  }
                }
              }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "filter_chips") {
              FilterChipsRow(
                totalCount = uiState.ads.size,
                filteredCount = filteredAds.size,
                favoritesCount = uiState.favoriteAdIds.size,
                availableCountries = uiState.availableCountries,
                selectedFilter = uiState.selectedFilter,
                searchQuery = uiState.searchQuery,
                lastUpdatedLabel = uiState.lastUpdatedLabel,
                onRegisterClick = viewModel::openRegisterModal,
                onSelectFilter = viewModel::selectFilter,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onClearAllFilters = viewModel::clearFilter,
              )
            }

            when {
              uiState.isLoadingAds && uiState.ads.isEmpty() -> {
                item(span = { GridItemSpan(maxLineSpan) }, key = "loading_ads_state") {
                  FeedLoadingCard()
                }
              }

              uiState.feedErrorMessage != null && uiState.ads.isEmpty() -> {
                item(span = { GridItemSpan(maxLineSpan) }, key = "error_ads_state") {
                  FeedErrorCard(
                    message = uiState.feedErrorMessage.orEmpty(),
                    onRetry = { viewModel.loadAds(isPullRefresh = false) },
                  )
                }
              }

              uiState.ads.isEmpty() -> {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_feed_state") {
                  EmptyFeedStateCard(onAddFirstCard = viewModel::openRegisterModal)
                }
              }

              filteredAds.isEmpty() && hasActiveFilterOrSearch -> {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_filter_state") {
                  EmptyFilterStateCard(
                    isFavoritesFilter = uiState.selectedFilter == MainUiState.FILTER_FAVORITES,
                    searchQuery = uiState.searchQuery,
                    onResetFilter = viewModel::clearFilter,
                  )
                }
              }

              else -> {
                items(
                  items = filteredAds,
                  key = { ad -> ad.id },
                ) { ad ->
                  AdvertiserCard(
                    ad = ad,
                    isFavorite = ad.id in uiState.favoriteAdIds,
                    isOwner = ad.isOwnedBy(currentUserUid),
                    unreadSendersCount = uiState.unreadSendersCountByAdId[ad.id] ?: 0,
                    extraAllowedPlatforms = extraAllowedPlatforms,
                    onToggleFavorite = { viewModel.toggleFavorite(ad.id) },
                    onCardClick = { viewModel.openConnectSheet(ad) },
                    onSocialClick = openSocialLink,
                    onOpenChat = viewModel::openChatModal,
                    modifier = Modifier.padding(bottom = 12.dp),
                  )
                }
              }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "bottom_nav_spacer") {
              Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(20.dp))
                Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
              }
            }
          }
        }
      }

      if (!authUiState.isAccountModalOpen && authViewModel != null) {
        AuthTopNotificationBanner(
          banner = authUiState.topBanner,
          onDismiss = authViewModel::dismissTopBanner,
          modifier = Modifier.align(Alignment.TopCenter),
        )
      }
    }
  }

  if (uiState.isRegisterModalOpen) {
    RegisterModal(
      editingAd = uiState.editingAd,
      isSubmitting = uiState.isSubmittingAd,
      submitError = uiState.registerSubmitError,
      onClearSubmitError = viewModel::clearRegisterSubmitError,
      onDismiss = viewModel::closeRegisterModal,
      approvedDefaultGlowTheme = adminUiState.publishedCardPolicy.defaultGlowTheme,
      approvedDefaultFrameStyle = adminUiState.publishedCardPolicy.defaultFrameStyle,
      extraAllowedPlatforms = extraAllowedPlatforms,
      onSubmit = { editingId, name, country, flag, dialCode, glowTheme, frameStyle, pickedPhotoUri, waNumber, additionalLinks ->
        viewModel.addOrUpdateAdvertiser(
          editingAdId = editingId,
          name = name,
          country = country,
          countryFlag = flag,
          countryDialCode = dialCode,
          glowTheme = glowTheme,
          frameStyle = frameStyle,
          pickedLocalPhotoUri = pickedPhotoUri,
          whatsappNumberInput = waNumber,
          additionalLinks = additionalLinks,
          onSuccess = { savedAd ->
            scope.launch {
              val msg =
                if (editingId != null) {
                  "تم تحديث بطاقة ${savedAd.name} بنجاح!"
                } else {
                  "تم نشر بطاقة ${savedAd.name} بنجاح!"
                }
              snackbarHostState.showSnackbar(msg)
            }
          },
        )
      },
    )
  }

  if (uiState.isPromoModalOpen) {
    PromoFeaturesModal(
      onDismiss = viewModel::closePromoModal,
      onStartRegister = viewModel::openRegisterModal,
    )
  }

  uiState.selectedAdForConnect?.let { selectedAd ->
    ConnectSheet(
      ad = selectedAd,
      isOwner = selectedAd.isOwnedBy(currentUserUid),
      isDeleting = uiState.isDeletingAd,
      extraAllowedPlatforms = extraAllowedPlatforms,
      onDismiss = viewModel::closeConnectSheet,
      onSocialClick = openSocialLink,
      onOpenChat = viewModel::openChatModal,
      onEditClick = viewModel::openEditModal,
      onDeleteClick = { adToDelete ->
        viewModel.deleteAdvertiser(
          adId = adToDelete.id,
          onSuccess = {
            scope.launch {
              snackbarHostState.showSnackbar("تم حذف بطاقة ${adToDelete.name}")
            }
          },
        )
      },
    )
  }

  uiState.selectedChatAd?.let { chatAd ->
    val activePartnerUid = uiState.selectedChatPartnerUid
    DirectChatModal(
      ad = chatAd,
      messages = uiState.chatMessagesByAdId[chatAd.id].orEmpty(),
      isLoading = uiState.isLoadingChat,
      isSending = uiState.isSendingMessage,
      errorMessage = uiState.chatErrorMessage,
      isOwner = chatAd.isOwnedBy(currentUserUid),
      threads = uiState.chatThreadsByAdId[chatAd.id].orEmpty(),
      selectedPartnerUid = activePartnerUid,
      isPartnerBlocked = activePartnerUid != null && activePartnerUid in uiState.blockedUserUids,
      isBlockedByPartner = activePartnerUid != null && activePartnerUid in uiState.blockedByOtherUids,
      isActionBusy = uiState.isChatActionBusy,
      onSelectPartner = viewModel::selectChatPartner,
      onDeleteThread = viewModel::deleteActiveChatThread,
      onToggleBlockPartner = viewModel::toggleBlockActiveChatPartner,
      onClearError = viewModel::clearChatError,
      onSendMessage = { text, onSent -> viewModel.sendChatMessage(chatAd.id, text, onSent) },
      onDismiss = viewModel::closeChatModal,
    )
  }

  if (publicChatUiState.isNicknameDialogOpen && publicChatViewModel != null) {
    PublicChatNicknameDialog(
      nicknameInput = publicChatUiState.nicknameInput,
      guestAvatarLocalUri = publicChatUiState.guestAvatarLocalUri,
      selectedColorKey = publicChatUiState.selectedColorKey,
      isRegisteredUser = publicChatUiState.isRegisteredUser,
      errorMessage = publicChatUiState.nicknameError,
      isConfirming = publicChatUiState.isConfirmingNickname,
      onNicknameChange = publicChatViewModel::updateNicknameInput,
      onAvatarSelected = publicChatViewModel::updateGuestAvatarLocalUri,
      onColorSelected = publicChatViewModel::updateSelectedColor,
      onConfirm = publicChatViewModel::confirmNicknameAndEnterChat,
      onDismiss = publicChatViewModel::dismissNicknameDialog,
    )
  }

  if (publicChatUiState.isPublicChatOpen && !authUiState.isAccountModalOpen && publicChatViewModel != null) {
    PublicChatFullScreenOverlay(
      uiState = publicChatUiState,
      onSendPublicMessage = { text, onSent -> publicChatViewModel.sendPublicMessage(text, onSent) },
      onLoadOlderPublic = publicChatViewModel::loadOlderPublicMessages,
      onRetryPublic = { publicChatViewModel.loadRecentPublicMessages(isRefresh = true) },
      onParticipantClick = publicChatViewModel::onParticipantClicked,
      onClearPublicBanner = publicChatViewModel::clearPublicMessagesBanner,
      onClosePublicChat = publicChatViewModel::closePublicChat,
      onSendPrivateMessage = { text, onSent -> publicChatViewModel.sendPrivateMessage(text, onSent) },
      onLoadOlderPrivate = publicChatViewModel::loadOlderPrivateMessages,
      onClearPrivateError = publicChatViewModel::clearPrivateError,
      onClosePrivateChat = publicChatViewModel::closePrivateChat,
      onOpenOnlineMembers = publicChatViewModel::openOnlineMembersSheet,
      onCloseOnlineMembers = publicChatViewModel::closeOnlineMembersSheet,
      onOpenPrivateInbox = publicChatViewModel::openPrivateInbox,
      onClosePrivateInbox = publicChatViewModel::closePrivateInbox,
      onRefreshPrivateInbox = { publicChatViewModel.refreshPrivateInboxAndRequests() },
      onDismissMemberAction = publicChatViewModel::dismissMemberActionDialog,
      onRequestPrivateChatWithSelected = publicChatViewModel::requestPrivateChatWithSelectedMember,
      onRespondPrivateRequest = publicChatViewModel::respondToPrivateChatRequest,
      onOpenAuthorizedConversation = publicChatViewModel::openAuthorizedPrivateConversation,
      onOpenMemberSettings = publicChatViewModel::openMemberSettingsDialog,
      onDismissMemberSettings = publicChatViewModel::dismissMemberSettingsDialog,
      onClearMemberSettingsError = publicChatViewModel::clearMemberSettingsError,
      onSaveMemberSettings = publicChatViewModel::saveMemberIdentitySettings,
      onDismissGuestReminder = publicChatViewModel::dismissGuestReminder,
      onDismissIncomingNotification = publicChatViewModel::dismissIncomingNotification,
    )
  }

  if (authUiState.isAccountModalOpen && authViewModel != null) {
    key(authUiState.currentUser?.uid ?: "signed_out") {
      AccountAuthModal(
        uiState = authUiState,
        promptMessage = activeAuthPrompt,
        onDismiss = {
          activeAuthPrompt = null
          if (authUiState.currentUser == null) {
            publicChatViewModel?.clearPendingPrivatePartner()
          }
          authViewModel.closeAccountModal()
        },
        onSignInWithGoogle = authViewModel::signInWithGoogle,
        onSignInWithEmail = authViewModel::signInWithEmail,
        onRegisterWithEmail = authViewModel::registerWithEmail,
        onSendPasswordReset = authViewModel::sendPasswordResetEmail,
        onOpenAdminHeaderSettings = {
          activeAuthPrompt = null
          authViewModel.closeAccountModal()
          if (adminControlViewModel != null) {
            adminControlViewModel.openControlCenter(AdminSection.HEADER)
          } else {
            headerSettingsViewModel?.openAdminStudio()
          }
        },
        onClearMessages = authViewModel::clearMessages,
        onDismissTopBanner = authViewModel::dismissTopBanner,
        onSignOut = authViewModel::signOut,
      )
    }
  }

  if (headerUiState.isStudioOpen &&
    authUiState.currentUser?.isAdmin == true &&
    headerSettingsViewModel != null
  ) {
    AdminHeaderStudioModal(
      uiState = headerUiState,
      onDismiss = headerSettingsViewModel::closeAdminStudio,
      onSelectPreset = headerSettingsViewModel::applyPreset,
      onUpdateDraft = headerSettingsViewModel::updateDraft,
      onAnalyzeImage = { uri -> headerSettingsViewModel.analyzeReferenceImage(context, uri) },
      onClearReferenceImage = headerSettingsViewModel::clearReferenceImage,
      onSaveDraft = headerSettingsViewModel::saveDraft,
      onPublish = headerSettingsViewModel::publishDraft,
      onResetToDefault = headerSettingsViewModel::resetDraftToDefault,
      onRevertUnpublished = headerSettingsViewModel::revertUnpublishedChanges,
    )
  }

  if (adminUiState.isControlCenterOpen &&
    authUiState.currentUser?.isAdmin == true &&
    adminControlViewModel != null
  ) {
    AdminControlCenterModal(
      uiState = adminUiState,
      onDismiss = adminControlViewModel::closeControlCenter,
      onSelectSection = adminControlViewModel::selectSection,
      onSelectHeaderPreset = adminControlViewModel::applyHeaderPreset,
      onUpdateHeaderDesign = adminControlViewModel::updateDraftHeader,
      onUpdateHeaderBase = adminControlViewModel::updateDraftHeaderBase,
      onAnalyzeHeaderRefImage = { uri -> adminControlViewModel.analyzeHeaderReferenceImage(context, uri) },
      onUploadHeaderBgImage = { uri -> adminControlViewModel.uploadHeaderBackgroundImage(context, uri) },
      onClearHeaderBgImage = adminControlViewModel::clearHeaderBackgroundImage,
      onSaveHeaderDraft = adminControlViewModel::saveHeaderDraft,
      onPublishHeader = adminControlViewModel::publishHeader,
      onRevertHeader = adminControlViewModel::revertHeaderToPublished,
      onRestorePreviousHeader = adminControlViewModel::restorePreviousHeader,
      onResetHeaderDefault = adminControlViewModel::resetHeaderToDefault,
      onPickSmartFrame = { uri -> adminControlViewModel.analyzeSmartFrameFromUri(context, uri) },
      onUpdateSmartFrameDescription = adminControlViewModel::updateSmartFrameDescription,
      onReanalyzeSmartFrame = { adminControlViewModel.reanalyzeSmartFrame(context) },
      onUpdateSmartFrame = adminControlViewModel::updateSmartFrameDraft,
      onApproveSmartFrame = adminControlViewModel::approveAndSaveSmartFrame,
      onRemoveSmartFrame = adminControlViewModel::removeSmartFrame,
      onUpdateTicker = adminControlViewModel::updateDraftTicker,
      onAddTickerMessage = adminControlViewModel::addTickerMessage,
      onUpdateTickerMessage = adminControlViewModel::updateTickerMessage,
      onRemoveTickerMessage = adminControlViewModel::removeTickerMessage,
      onMoveTickerMessage = adminControlViewModel::moveTickerMessage,
      onUploadTickerBgImage = { uri -> adminControlViewModel.uploadTickerBackgroundImage(context, uri) },
      onClearTickerBgImage = adminControlViewModel::clearTickerBackgroundImage,
      onSaveTickerDraft = adminControlViewModel::saveTickerDraft,
      onPublishTicker = adminControlViewModel::publishTicker,
      onRevertTicker = adminControlViewModel::revertTickerToPublished,
      onRestorePreviousTicker = adminControlViewModel::restorePreviousTicker,
      onResetTickerDefault = adminControlViewModel::resetTickerToDefault,
      onRefreshAdminAds = adminControlViewModel::loadAdminAds,
      onSaveAdminAd = { id, name, country, flag, dial, desc, placement, active, verified, order, starts, ends, glow, frame, existingPath, newUri, wa, links, onDone ->
        adminControlViewModel.adminSaveAd(
          editingAdId = id,
          name = name,
          country = country,
          countryFlag = flag,
          countryDialCode = dial,
          description = desc,
          placement = placement,
          isActive = active,
          isVerified = verified,
          displayOrder = order,
          startsAtIso = starts,
          endsAtIso = ends,
          glowTheme = glow,
          frameStyle = frame,
          existingPhotoPath = existingPath,
          newLocalPhotoUri = newUri,
          whatsappNumberInput = wa,
          additionalLinks = links,
          onSuccess = {
            onDone()
            viewModel.loadAds(isPullRefresh = false)
          },
        )
      },
      onToggleAdActive = { adId, active ->
        adminControlViewModel.adminToggleAdActive(adId, active) {
          viewModel.loadAds(isPullRefresh = false)
        }
      },
      onMoveAdOrder = { adId, moveUp ->
        adminControlViewModel.adminMoveAdOrder(adId, moveUp) {
          viewModel.loadAds(isPullRefresh = false)
        }
      },
      onDeleteAd = { ad ->
        adminControlViewModel.adminDeleteAd(ad) {
          viewModel.loadAds(isPullRefresh = false)
        }
      },
      onUpdateCardPolicy = adminControlViewModel::updateDraftCardPolicy,
      onAddExtraSocialPlatform = adminControlViewModel::addExtraSocialPlatform,
      onRemoveExtraSocialPlatform = adminControlViewModel::removeExtraSocialPlatform,
      onPublishCardPolicy = adminControlViewModel::publishCardPolicy,
    )
  }
}

@Composable
private fun FeedLoadingCard() {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(vertical = 18.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        .padding(horizontal = 20.dp, vertical = 32.dp)
        .testTag("feed_loading_state"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    CircularProgressIndicator(
      color = CyanFrameStart,
      strokeWidth = 3.dp,
      modifier = Modifier.size(36.dp),
    )
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = "جارٍ تحميل البطاقات...",
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = Color.White,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun FeedErrorCard(
  message: String,
  onRetry: () -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(vertical = 18.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        .padding(horizontal = 20.dp, vertical = 28.dp)
        .testTag("feed_error_state"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(52.dp)
          .clip(CircleShape)
          .background(VibrantPink.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = TarfIcons.CloudOff,
        contentDescription = null,
        tint = VibrantPink,
        modifier = Modifier.size(26.dp),
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "تعذر الاتصال بالخادم",
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = Color.White,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White.copy(alpha = 0.7f),
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Box(
      modifier =
        Modifier
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
          .clickable(role = Role.Button, onClick = onRetry)
          .padding(horizontal = 24.dp, vertical = 10.dp)
          .testTag("retry_load_ads_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "إعادة المحاولة",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )
    }
  }
}

@Composable
private fun EmptyFeedStateCard(
  onAddFirstCard: () -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(vertical = 18.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        .padding(horizontal = 20.dp, vertical = 28.dp)
        .testTag("empty_feed_state"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(52.dp)
          .clip(CircleShape)
          .background(WarmOrange.copy(alpha = 0.16f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = TarfIcons.PersonAddAlt1,
        contentDescription = null,
        tint = WarmAmber,
        modifier = Modifier.size(26.dp),
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text = "لا توجد بطاقات منشورة بعد",
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = Color.White,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "كن أول من يضيف بطاقته للتواصل مع الآخرين على تطبيق تعارف.",
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White.copy(alpha = 0.7f),
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Box(
      modifier =
        Modifier
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .background(Brush.horizontalGradient(listOf(WarmAmber, WarmOrange, VibrantPink)))
          .clickable(role = Role.Button, onClick = onAddFirstCard)
          .padding(horizontal = 24.dp, vertical = 10.dp)
          .testTag("add_first_card_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "أضف بطاقتك الآن",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )
    }
  }
}

@Composable
private fun EmptyFilterStateCard(
  isFavoritesFilter: Boolean,
  searchQuery: String,
  onResetFilter: () -> Unit,
) {
  val trimmedQuery = searchQuery.trim()
  val hasSearchQuery = trimmedQuery.isNotEmpty()
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(vertical = 18.dp)
        .clip(RoundedCornerShape(18.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(18.dp))
        .padding(horizontal = 20.dp, vertical = 28.dp)
        .testTag("empty_filter_state"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(52.dp)
          .clip(CircleShape)
          .background(
            if (hasSearchQuery) CyanFrameStart.copy(alpha = 0.16f) else VibrantPink.copy(alpha = 0.16f),
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (hasSearchQuery) TarfIcons.SearchOff else Icons.Filled.FavoriteBorder,
        contentDescription = null,
        tint = if (hasSearchQuery) CyanFrameStart else VibrantPink,
        modifier = Modifier.size(26.dp),
      )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
      text =
        when {
          hasSearchQuery -> "لا توجد نتائج مطابقة للبحث"
          isFavoritesFilter -> "لا توجد بطاقات في المفضلة بعد"
          else -> "لا توجد بطاقات مطابقة لهذا التصنيف"
        },
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = Color.White,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text =
        when {
          hasSearchQuery ->
            "لم يتم العثور على بطاقات تطابق «$trimmedQuery». جرّب كلمة بحث أخرى أو اعرض جميع البطاقات."
          isFavoritesFilter ->
            "اضغط على أيقونة القلب على أي بطاقة لإضافتها إلى قائمة المفضلة."
          else ->
            "جرّب عرض جميع البطاقات أو أضف بطاقتك من هذه الدولة."
        },
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White.copy(alpha = 0.7f),
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(16.dp))
    Box(
      modifier =
        Modifier
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
          .clickable(role = Role.Button, onClick = onResetFilter)
          .padding(horizontal = 20.dp, vertical = 9.dp)
          .testTag("reset_filter_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = "عرض جميع البطاقات",
        style = MaterialTheme.typography.labelLarge,
        color = Color.White,
      )
    }
  }
}
