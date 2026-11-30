package com.example

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.admin.AdminControlViewModel
import com.example.auth.AuthService
import com.example.auth.AuthUserSession
import com.example.auth.AuthViewModel
import com.example.auth.UserDataService
import com.example.auth.UserProfile
import com.example.auth.UserProfileRepository
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.SocialLinkValidator
import com.example.model.SocialPlatform
import com.example.ui.MainViewModel
import com.example.ui.components.ConnectSheet
import com.example.ui.components.RegisterModal
import com.example.ui.theme.TaarufTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
