package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.model.AdvertiserAd
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.SocialPlatform
import com.example.ui.MainViewModel
import com.example.ui.theme.TaarufTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.header.AdminControlViewModel
import com.example.header.FramePartType
import com.example.header.SmartHeaderFrameProcessor
import com.example.auth.AuthService
import com.example.auth.AuthUserSession
import com.example.auth.AuthViewModel
import com.example.auth.UserDataService
import com.example.auth.UserProfile
import com.example.auth.UserProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTextClearance
import com.example.model.CardFrameStyle
import com.example.model.SocialLinkValidator
import com.example.ui.components.ConnectSheet
import com.example.ui.components.RegisterModal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun sampleAds(): List<AdvertiserAd> =
    listOf(
      AdvertiserAd(
        id = "ad_1",
        ownerUid = "uid_ahmed",
        name = "أحمد",
        country = "السعودية",
        countryFlag = "🇸🇦",
        isVerified = false,
        glowTheme = CardGlowTheme.PURPLE,
        socialLinks = listOf(SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966500000001")),
      ),
      AdvertiserAd(
        id = "ad_2",
        ownerUid = "uid_sara",
        name = "سارة",
        country = "الإمارات",
        countryFlag = "🇦🇪",
        isVerified = false,
        glowTheme = CardGlowTheme.CYAN,
        socialLinks = listOf(SocialLink(SocialPlatform.INSTAGRAM, "https://instagram.com/sara")),
      ),
    )

  @Test
  fun `app name matches localized Arabic title`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("تعارف", appName)
  }

  @Test
  fun `main screen renders header, refresh button, promo banner, ticker, search filter sheet, and advertiser cards`() {
    val repo = FakeAdsCloudRepository(sampleAds())
    val viewModel = MainViewModel(repository = repo, ioDispatcher = Dispatchers.Unconfined)
    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("header_card_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("header_app_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("auth_account_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("refresh_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("register_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_filter_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_chip_favorites").assertIsDisplayed()
    composeTestRule.onNodeWithTag("last_updated_label").assertIsDisplayed()
    composeTestRule.onNodeWithTag("live_chat_minimized_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ticker_bar").assertIsDisplayed()
    composeTestRule.onNodeWithText("أحمد").assertIsDisplayed()
    composeTestRule.onNodeWithText("سارة").assertIsDisplayed()

    composeTestRule.onNodeWithTag("search_filter_button").performClick()
    composeTestRule.onNodeWithTag("search_filter_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_query_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_chip_all").assertIsDisplayed()
  }

  @Test
  fun `register modal creates and displays new advertiser card when signed in`() {
    val repo = FakeAdsCloudRepository(sampleAds())
    val viewModel = MainViewModel(repository = repo, ioDispatcher = Dispatchers.Unconfined)
    viewModel.onUserSessionChanged("uid_rayan")
    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("register_button").performClick()
    composeTestRule.onNodeWithTag("register_name_input").performTextInput("ريان")
    composeTestRule.onNodeWithTag("register_whatsapp_input").performScrollTo().performTextInput("966500009999")
    composeTestRule.onNodeWithTag("submit_register_button").performScrollTo().performClick()

    composeTestRule.onNodeWithText("ريان").assertIsDisplayed()
  }

  @Test
  fun `favorites filter shows favorited card when signed in`() {
    val repo = FakeAdsCloudRepository(sampleAds())
    val viewModel = MainViewModel(repository = repo, ioDispatcher = Dispatchers.Unconfined)
    viewModel.onUserSessionChanged("uid_tester")
    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(viewModel = viewModel)
      }
    }

    composeTestRule.onNodeWithTag("filter_chip_favorites").performClick()
    composeTestRule.onNodeWithTag("empty_filter_state").assertIsDisplayed()

    composeTestRule.onNodeWithTag("reset_filter_button").performClick()
    composeTestRule.onNodeWithTag("favorite_button_ad_1").performClick()
    composeTestRule.onNodeWithTag("filter_chip_favorites").performClick()
    composeTestRule.onNodeWithText("أحمد").assertIsDisplayed()
  }

  @Test
  fun `photo upload compressor and header style extractor decode real image URIs without failing on inJustDecodeBounds`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val bitmap = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(android.graphics.Color.rgb(30, 80, 160))

    val imageFile = java.io.File(context.cacheDir, "test_photo_upload.png")
    java.io.FileOutputStream(imageFile).use { out ->
      bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
    }
    bitmap.recycle()

    val fileUri = android.net.Uri.fromFile(imageFile)

    val compressed = com.example.data.PhotoUploadCompressor.compressAndValidate(context, fileUri.toString())
    org.junit.Assert.assertTrue(
      "PhotoUploadCompressor failed: ${compressed.exceptionOrNull()?.message}",
      compressed.isSuccess,
    )
    org.junit.Assert.assertTrue(compressed.getOrThrow().isNotEmpty())

    val extracted =
      com.example.header.HeaderImageStyleExtractor.extractFromUri(
        context = context,
        uri = fileUri,
        currentConfig = com.example.header.HeaderConfig.Default,
      )
    org.junit.Assert.assertTrue(
      "HeaderImageStyleExtractor failed: ${extracted.exceptionOrNull()?.message}",
      extracted.isSuccess,
    )
    org.junit.Assert.assertEquals("image_inspired", extracted.getOrThrow().config.presetId)

    imageFile.delete()
  }

  @Test
  fun `auth top notification banner shows green success and red error states then fades out`() {
    var activeBanner by androidx.compose.runtime.mutableStateOf<com.example.auth.AuthBannerNotification?>(
      com.example.auth.AuthBannerNotification(
        id = 1L,
        message = com.example.auth.AuthViewModel.LOGIN_SUCCESS_BANNER_MESSAGE,
        type = com.example.auth.AuthBannerType.SUCCESS,
      ),
    )
    val dismissedIds = mutableListOf<Long>()

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      TaarufTheme {
        com.example.ui.components.AuthTopNotificationBanner(
          banner = activeBanner,
          onDismiss = { id ->
            dismissedIds.add(id)
            if (activeBanner?.id == id) activeBanner = null
          },
          displayDurationMs = 200L,
          fadeOutDurationMs = 100L,
        )
      }
    }

    composeTestRule.mainClock.advanceTimeBy(50L)
    composeTestRule.onNodeWithTag("auth_top_notification_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("auth_top_notification_success").assertIsDisplayed()
    composeTestRule.onNodeWithText("تم تسجيل الدخول بنجاح").assertIsDisplayed()

    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.waitForIdle()
    org.junit.Assert.assertTrue(1L in dismissedIds)
    composeTestRule.onNodeWithTag("auth_top_notification_banner").assertDoesNotExist()

    // Now emit red error banner for invalid credentials
    activeBanner =
      com.example.auth.AuthBannerNotification(
        id = 2L,
        message = com.example.auth.AuthViewModel.LOGIN_CREDENTIAL_ERROR_MESSAGE,
        type = com.example.auth.AuthBannerType.ERROR,
      )
    composeTestRule.mainClock.advanceTimeBy(50L)
    composeTestRule.onNodeWithTag("auth_top_notification_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("auth_top_notification_error").assertIsDisplayed()
    composeTestRule
      .onNodeWithText("خطأ في الدخول، تأكد من البريد الإلكتروني أو كلمة المرور")
      .assertIsDisplayed()

    composeTestRule.mainClock.advanceTimeBy(400L)
    composeTestRule.waitForIdle()
    org.junit.Assert.assertTrue(2L in dismissedIds)
    composeTestRule.onNodeWithTag("auth_top_notification_banner").assertDoesNotExist()
  }
}

private class SessionStubAuthService(initialSession: AuthUserSession?) : AuthService {
  val flow = MutableStateFlow(initialSession)
  override val isAvailable: Boolean = true
  override val currentUser: AuthUserSession? get() = flow.value
  override fun observeAuthState(): Flow<AuthUserSession?> = flow
  override suspend fun signInWithGoogle(activity: Activity) = Result.failure<AuthUserSession>(UnsupportedOperationException())
  override suspend fun registerWithEmail(displayName: String, email: String, password: String) = Result.failure<AuthUserSession>(UnsupportedOperationException())
  override suspend fun signInWithEmail(email: String, password: String) = Result.failure<AuthUserSession>(UnsupportedOperationException())
  override suspend fun sendPasswordResetEmail(email: String) = Result.success(Unit)
  override suspend fun signOut(context: Context): Result<Unit> {
    flow.value = null
    return Result.success(Unit)
  }
}

private class NoOpUserDataService : UserDataService {
  override fun observeUserProfile(uid: String): Flow<UserProfile?> = flowOf(null)
  override suspend fun ensureUserProfile(session: AuthUserSession) =
    Result.success(UserProfile(uid = session.uid, displayName = session.displayName, email = session.email))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class AdminControlUiRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val adminSession =
    AuthUserSession(
      uid = "admin_1",
      displayName = "الأدمن",
      email = "lgzal2027@gmail.com",
      emailVerified = true,
      isAdmin = true,
    )

  private val regularSession =
    AuthUserSession(
      uid = "user_2",
      displayName = "مستخدم عادي",
      email = "user@example.com",
      emailVerified = true,
      isAdmin = false,
    )

  private fun sampleAds(): List<AdvertiserAd> =
    listOf(
      AdvertiserAd(
        id = "ad_1",
        ownerUid = "uid_1",
        name = "خالد",
        country = "السعودية",
        countryFlag = "🇸🇦",
        glowTheme = CardGlowTheme.PURPLE,
        socialLinks = listOf(SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966500000001")),
      ),
    )

  @Test
  fun `admin control button is visible ONLY for admin and opens all four control center tabs`() {
    val authService = SessionStubAuthService(adminSession)
    val authVm = AuthViewModel(UserProfileRepository(authService, NoOpUserDataService()))
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
    val adsRepo = InMemoryAdminAdsRepository(sampleAds(), callerIsAdmin = true)
    val mainVm = MainViewModel(repository = adsRepo, ioDispatcher = Dispatchers.Unconfined)
    val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = Dispatchers.Unconfined)

    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(
          viewModel = mainVm,
          authViewModel = authVm,
          adminControlViewModel = adminVm,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_control_center_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("لوحة تحكم الأدمن").assertIsDisplayed()

    // Open Admin Control Center and switch across all 4 sections
    composeTestRule.onNodeWithTag("admin_control_center_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_control_center_modal").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_tab_header").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_tab_smart_frame").performClick()
    composeTestRule.onNodeWithTag("upload_smart_frame_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("smart_frame_description_input").assertIsDisplayed()

    composeTestRule.onNodeWithTag("admin_tab_ticker").performClick()
    composeTestRule.onNodeWithTag("ticker_add_message_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("admin_tab_ads").performClick()
    composeTestRule.onNodeWithTag("admin_add_new_ad_button").assertIsDisplayed()
  }

  @Test
  fun `admin control button is strictly hidden for regular users`() {
    val authService = SessionStubAuthService(regularSession)
    val authVm = AuthViewModel(UserProfileRepository(authService, NoOpUserDataService()))
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = false)
    val adsRepo = InMemoryAdminAdsRepository(sampleAds(), callerIsAdmin = false)
    val mainVm = MainViewModel(repository = adsRepo, ioDispatcher = Dispatchers.Unconfined)
    val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = Dispatchers.Unconfined)

    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(
          viewModel = mainVm,
          authViewModel = authVm,
          adminControlViewModel = adminVm,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_control_center_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("admin_control_center_modal").assertDoesNotExist()
  }

  @Test
  fun `smart header frame processor detects corner fragment completes all four sides and approves with original and processed assets`() {
    // 1. Create a real transparent PNG containing ONLY a Top-Right golden corner L-ornament
    val cornerBmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
    cornerBmp.setHasAlpha(true)
    val goldArgb = Color.argb(255, 245, 180, 40)
    val srcPixels = IntArray(120 * 120)
    for (y in 0 until 120) {
      for (x in 0 until 120) {
        if ((x in 30..119 && y in 0..21) || (x in 98..119 && y in 0..94)) {
          srcPixels[y * 120 + x] = goldArgb
        }
      }
    }
    cornerBmp.setPixels(srcPixels, 0, 120, 0, 0, 120, 120)

    val analysis =
      SmartHeaderFrameProcessor.processBitmap(
        source = cornerBmp,
        headerWidthDp = 360f,
        headerHeightDp = 72f,
      )
    assertEquals(FramePartType.TOP_RIGHT_CORNER, analysis.detectedPart)
    assertTrue(analysis.canApprove)
    assertFalse(analysis.needsDescription)
    assertTrue(analysis.hasTransparency)
    assertNotNull(analysis.processedPngBytes)

    // Verify reconstructed bitmap actually populated ALL 4 corners while keeping center transparent
    val processedBytes = analysis.processedPngBytes!!
    val reconstructed =
      BitmapFactory.decodeByteArray(
        processedBytes,
        0,
        processedBytes.size,
      )
    assertNotNull(reconstructed)
    val w = reconstructed.width
    val h = reconstructed.height
    assertTrue("Top-left corner should be completed", Color.alpha(reconstructed.getPixel(4, 4)) > 100)
    assertTrue("Top-right corner should be completed", Color.alpha(reconstructed.getPixel(w - 5, 4)) > 100)
    assertTrue("Bottom-left corner should be completed", Color.alpha(reconstructed.getPixel(4, h - 5)) > 100)
    assertTrue("Bottom-right corner should be completed", Color.alpha(reconstructed.getPixel(w - 5, h - 5)) > 100)
    assertTrue("Center of frame must stay transparent", Color.alpha(reconstructed.getPixel(w / 2, h / 2)) < 20)

    // Verify ViewModel approves frame, stores BOTH original + processed PNGs, modifies color/thickness, and publishes
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
    val adsRepo = InMemoryAdminAdsRepository(sampleAds(), callerIsAdmin = true)
    val vm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = Dispatchers.Unconfined)
    vm.onSessionChanged(adminSession)
    vm.openControlCenter(com.example.header.AdminSection.SMART_FRAME)

    vm.analyzeSmartFrameBitmap(cornerBmp)
    vm.updateSmartFrameDraft {
      it.copy(
        tintEnabled = true,
        tintColorHex = "#22D3EE",
        thicknessScale = 1.3f,
        offsetXDp = 2f,
        offsetYDp = -2f,
        opacity = 0.92f,
      )
    }
    vm.approveAndSaveSmartFrame()

    val savedFrame = vm.uiState.value.draftHeader.smartFrame
    assertTrue(savedFrame.enabled)
    assertNotNull(savedFrame.originalFrameUrl)
    assertNotNull(savedFrame.processedFrameUrl)
    assertEquals(2, adminRepo.uploadedAssets.size) // Both original + processed uploaded
    assertEquals("#22D3EE", savedFrame.tintColorHex)
    assertEquals(1.3f, savedFrame.thicknessScale)

    vm.publishHeader()
    assertTrue(adminRepo.publishedHeader.smartFrame.enabled)
    assertEquals(savedFrame.processedFrameUrl, adminRepo.publishedHeader.smartFrame.processedFrameUrl)

    reconstructed.recycle()
    cornerBmp.recycle()
  }

  @Test
  fun `smart header frame processor asks for description when fragment is ambiguous then completes once admin provides Arabic hint`() {
    // Solid opaque square without transparent interior -> ambiguous without description
    val ambiguousBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    ambiguousBmp.eraseColor(Color.rgb(200, 150, 50))

    val firstPass = SmartHeaderFrameProcessor.processBitmap(ambiguousBmp)
    assertEquals(FramePartType.INSUFFICIENT_FRAGMENT, firstPass.detectedPart)
    assertTrue(firstPass.needsDescription)
    assertFalse(firstPass.canApprove)
    assertNull(firstPass.processedPngBytes)

    // Once admin provides Arabic description hint, processor completes frame cleanly
    val secondPass =
      SmartHeaderFrameProcessor.processBitmap(
        source = ambiguousBmp,
        descriptionHint = "هذا الجزء يمثل الزاوية العلوية اليمنى، أكمل بقية الأطراف بنفس النقوش",
      )
    assertEquals(FramePartType.TOP_RIGHT_CORNER, secondPass.detectedPart)
    assertFalse(secondPass.needsDescription)
    assertTrue(secondPass.canApprove)
    assertNotNull(secondPass.processedPngBytes)

    ambiguousBmp.recycle()
  }

  @Test
  fun `design configs roundtrip JSON losslessly including smart frame and ticker`() {
    val header =
      com.example.header.HeaderDesignConfig(
        widthPercent = 92f,
        innerBorderEnabled = true,
        innerBorderColorHex = "#F59E0B",
        textBadgeEnabled = true,
        titleOffsetXDp = 6f,
        smartFrame =
          com.example.header.SmartFrameConfig(
            enabled = true,
            originalFrameUrl = "https://example.supabase.co/orig.png",
            processedFrameUrl = "https://example.supabase.co/proc.png",
            detectedPart = FramePartType.TOP_RIGHT_CORNER,
            descriptionHint = "الزاوية العلوية اليمنى",
            nineSliceEnabled = true,
            nineSliceInsets = com.example.header.NineSliceInsets(0.15f, 0.22f, 0.15f, 0.22f),
            thicknessScale = 1.25f,
            opacity = 0.9f,
            tintEnabled = true,
            tintColorHex = "#22D3EE",
          ),
      ).sanitized()

    val parsedHeader =
      com.example.header.HeaderDesignConfig.fromJson(
        header.toJson(),
        version = 4,
        updatedByUid = "admin_1",
      )
    assertEquals(header.widthPercent, parsedHeader.widthPercent)
    assertEquals(header.innerBorderColorHex, parsedHeader.innerBorderColorHex)
    assertEquals(header.smartFrame.originalFrameUrl, parsedHeader.smartFrame.originalFrameUrl)
    assertEquals(header.smartFrame.processedFrameUrl, parsedHeader.smartFrame.processedFrameUrl)
    assertEquals(FramePartType.TOP_RIGHT_CORNER, parsedHeader.smartFrame.detectedPart)
    assertEquals("#22D3EE", parsedHeader.smartFrame.tintColorHex)
    assertEquals(4, parsedHeader.version)

    val ticker =
      com.example.header.TickerConfig(
        enabled = true,
        displayMode = com.example.header.TickerDisplayMode.TIMED_ROTATION,
        direction = com.example.header.TickerDirection.LTR,
        speedDpPerSec = 72f,
        glowEnabled = true,
        glowColorHex = "#A855F7",
      ).sanitized()
    val parsedTicker = com.example.header.TickerConfig.fromJson(ticker.toJson(), version = 7)
    assertEquals(com.example.header.TickerDisplayMode.TIMED_ROTATION, parsedTicker.displayMode)
    assertEquals(com.example.header.TickerDirection.LTR, parsedTicker.direction)
    assertEquals(72f, parsedTicker.speedDpPerSec)
    assertEquals("#A855F7", parsedTicker.glowColorHex)
    assertEquals(7, parsedTicker.version)
  }
}

private class UiTestAuthService(initialSession: AuthUserSession?) : AuthService {
  private val flow = MutableStateFlow(initialSession)
  override val isAvailable: Boolean = true
  override val currentUser: AuthUserSession? get() = flow.value
  override fun observeAuthState(): Flow<AuthUserSession?> = flow
  override suspend fun signInWithGoogle(activity: Activity) = Result.failure<AuthUserSession>(UnsupportedOperationException())
  override suspend fun registerWithEmail(displayName: String, email: String, password: String) = Result.failure<AuthUserSession>(UnsupportedOperationException())
  override suspend fun signInWithEmail(email: String, password: String) = Result.failure<AuthUserSession>(UnsupportedOperationException())
  override suspend fun sendPasswordResetEmail(email: String) = Result.success(Unit)
  override suspend fun signOut(context: Context): Result<Unit> = Result.success(Unit)
}

private class UiTestUserDataService : UserDataService {
  override fun observeUserProfile(uid: String): Flow<UserProfile?> = flowOf(null)
  override suspend fun ensureUserProfile(session: AuthUserSession) =
    Result.success(UserProfile(uid = session.uid, displayName = session.displayName, email = session.email))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class CardSecurityUiRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val regularUser =
    AuthUserSession(
      uid = "uid_user_ui",
      displayName = "فيصل",
      email = "faisal@example.com",
      emailVerified = true,
      isAdmin = false,
    )

  private val adminUser =
    AuthUserSession(
      uid = "uid_admin_ui",
      displayName = "الأدمن",
      email = "lgzal2027@gmail.com",
      emailVerified = true,
      isAdmin = true,
    )

  // Checks 1, 2, 3: Main screen button displays "+ إنشاء بطاقة تعارف", opens RegisterModal, and frame picker is hidden from regular users
  @Test
  fun `main screen button shows create card Arabic text and regular user modal has no frame picker`() {
    val authVm = AuthViewModel(UserProfileRepository(UiTestAuthService(regularUser), UiTestUserDataService()))
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = false)
    val adsRepo = InMemoryAdminAdsRepository(emptyList(), callerIsAdmin = false)
    val mainVm = MainViewModel(repository = adsRepo, ioDispatcher = Dispatchers.Unconfined)
    val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = Dispatchers.Unconfined)

    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(
          viewModel = mainVm,
          authViewModel = authVm,
          adminControlViewModel = adminVm,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("register_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("+ إنشاء بطاقة تعارف").assertIsDisplayed()
    composeTestRule.onNodeWithText("تسجيل").assertDoesNotExist()

    // Clicking opens card creation modal with NO frame picker
    composeTestRule.onNodeWithTag("register_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("register_card_modal").assertIsDisplayed()
    composeTestRule.onNodeWithTag("select_frame_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("تخصيص الإطار").assertDoesNotExist()
  }

  // Checks 3, 8, 13: Edit modal has no frame picker; live rejected & duplicate alerts appear with exact Arabic copy and clear on fix without wiping form inputs
  @Test
  fun `register modal shows immediate rejected and duplicate alerts preserves form inputs and clears on valid input`() {
    val existingCard =
      AdvertiserAd(
        id = "card_edit_1",
        ownerUid = regularUser.uid,
        name = "فيصل",
        country = "السعودية",
        countryFlag = "🇸🇦",
        glowTheme = CardGlowTheme.GOLD,
        frameStyle = CardFrameStyle.NEON_BOLD,
        socialLinks = listOf(SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966501234567")),
      )

    composeTestRule.setContent {
      TaarufTheme {
        RegisterModal(
          editingAd = existingCard,
          onDismiss = {},
          onSubmit = { _, _, _, _, _, _, _, _, _, _ -> },
        )
      }
    }

    composeTestRule.waitForIdle()
    // Edit mode also has NO frame picker
    composeTestRule.onNodeWithTag("select_frame_button").assertDoesNotExist()

    // Enter forbidden website -> immediate rejected alert with exact Arabic message
    composeTestRule.onNodeWithTag("register_social_input_0").performScrollTo().performTextInput("google.com")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("social_link_rejected_alert_0").performScrollTo().assertIsDisplayed()
    composeTestRule.onAllNodesWithText(SocialLinkValidator.REJECTED_TITLE, substring = true)[0].assertIsDisplayed()
    // Form name & WhatsApp remain intact
    composeTestRule.onAllNodesWithText("فيصل", substring = true)[0].assertExists()

    // Replace with valid Instagram -> alert clears automatically
    composeTestRule.onNodeWithTag("register_social_input_0").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("register_social_input_0").performTextInput("instagram.com/faisal_sa")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("social_link_rejected_alert_0").assertDoesNotExist()

    // Add second social field and type duplicate Instagram -> immediate duplicate alert
    composeTestRule.onNodeWithTag("add_social_link_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("register_social_input_1").performScrollTo().performTextInput("www.instagram.com/faisal_2")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("social_link_duplicate_alert_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onAllNodesWithText(SocialLinkValidator.DUPLICATE_TITLE, substring = true)[0].assertIsDisplayed()

    // Change second field to TikTok -> duplicate alert clears
    composeTestRule.onNodeWithTag("register_social_input_1").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("register_social_input_1").performTextInput("tiktok.com/@faisal_tk")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("social_link_duplicate_alert_1").assertDoesNotExist()
  }

  // Checks 4, 21: Admin retains full frame policy controls & sees legacy card compliance audit panel
  @Test
  fun `admin control center retains card frame policy controls and displays legacy audit alert`() {
    val legacyAd =
      AdvertiserAd(
        id = "legacy_ui_1",
        ownerUid = "old_uid",
        name = "بطاقة قديمة للمراجعة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        socialLinks =
          listOf(
            SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966509998888"),
            SocialLink(SocialPlatform.OTHER, "https://old-non-social.example/page"),
          ),
      )

    val authVm = AuthViewModel(UserProfileRepository(UiTestAuthService(adminUser), UiTestUserDataService()))
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
    val adsRepo = InMemoryAdminAdsRepository(listOf(legacyAd), callerIsAdmin = true)
    val mainVm = MainViewModel(repository = adsRepo, ioDispatcher = Dispatchers.Unconfined)
    val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = Dispatchers.Unconfined)

    composeTestRule.setContent {
      TaarufTheme {
        TaarufMainScreen(
          viewModel = mainVm,
          authViewModel = authVm,
          adminControlViewModel = adminVm,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_control_center_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_tab_ads").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_legacy_audit_panel").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_card_policy_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_publish_card_policy_button").performScrollTo().assertIsDisplayed()
  }

  // Check 21: ConnectSheet does not render non-compliant legacy links as clickable while keeping WhatsApp clickable
  @Test
  fun `connect sheet filters non-compliant legacy links and keeps WhatsApp clickable`() {
    var clickedWhatsApp = false
    val legacyAd =
      AdvertiserAd(
        id = "legacy_sheet_1",
        ownerUid = regularUser.uid,
        name = "حسام",
        country = "السعودية",
        countryFlag = "🇸🇦",
        socialLinks =
          listOf(
            SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966500001111"),
            SocialLink(SocialPlatform.OTHER, "https://not-social-store.com/item"),
          ),
      )

    composeTestRule.setContent {
      TaarufTheme {
        ConnectSheet(
          ad = legacyAd,
          isOwner = true,
          onDismiss = {},
          onSocialClick = { link ->
            if (link.platform == SocialPlatform.WHATSAPP) clickedWhatsApp = true
          },
          onOpenChat = {},
          onEditClick = {},
          onDeleteClick = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("التواصل عبر واتساب").assertIsDisplayed().performClick()
    assertTrue(clickedWhatsApp)
    // Non-compliant link must NOT be rendered clickable
    composeTestRule.onNodeWithText("التواصل عبر رابط").assertDoesNotExist()
    // Owner sees non-blocking notice to update legacy link
    composeTestRule.onNodeWithTag("connect_sheet_legacy_notice").assertIsDisplayed()
  }
}
