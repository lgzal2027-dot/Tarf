package com.example

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.admin.AdminControlViewModel
import com.example.admin.FramePartType
import com.example.admin.SmartHeaderFrameProcessor
import com.example.auth.AuthService
import com.example.auth.AuthUserSession
import com.example.auth.AuthViewModel
import com.example.auth.UserDataService
import com.example.auth.UserProfile
import com.example.auth.UserProfileRepository
import com.example.model.AdvertiserAd
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.SocialPlatform
import com.example.ui.MainViewModel
import com.example.ui.theme.TaarufTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
    vm.openControlCenter(com.example.admin.AdminSection.SMART_FRAME)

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
      com.example.admin.HeaderDesignConfig(
        widthPercent = 92f,
        innerBorderEnabled = true,
        innerBorderColorHex = "#F59E0B",
        textBadgeEnabled = true,
        titleOffsetXDp = 6f,
        smartFrame =
          com.example.admin.SmartFrameConfig(
            enabled = true,
            originalFrameUrl = "https://example.supabase.co/orig.png",
            processedFrameUrl = "https://example.supabase.co/proc.png",
            detectedPart = FramePartType.TOP_RIGHT_CORNER,
            descriptionHint = "الزاوية العلوية اليمنى",
            nineSliceEnabled = true,
            nineSliceInsets = com.example.admin.NineSliceInsets(0.15f, 0.22f, 0.15f, 0.22f),
            thicknessScale = 1.25f,
            opacity = 0.9f,
            tintEnabled = true,
            tintColorHex = "#22D3EE",
          ),
      ).sanitized()

    val parsedHeader =
      com.example.admin.HeaderDesignConfig.fromJson(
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
      com.example.admin.TickerConfig(
        enabled = true,
        displayMode = com.example.admin.TickerDisplayMode.TIMED_ROTATION,
        direction = com.example.admin.TickerDirection.LTR,
        speedDpPerSec = 72f,
        glowEnabled = true,
        glowColorHex = "#A855F7",
      ).sanitized()
    val parsedTicker = com.example.admin.TickerConfig.fromJson(ticker.toJson(), version = 7)
    assertEquals(com.example.admin.TickerDisplayMode.TIMED_ROTATION, parsedTicker.displayMode)
    assertEquals(com.example.admin.TickerDirection.LTR, parsedTicker.direction)
    assertEquals(72f, parsedTicker.speedDpPerSec)
    assertEquals("#A855F7", parsedTicker.glowColorHex)
    assertEquals(7, parsedTicker.version)
  }
}
