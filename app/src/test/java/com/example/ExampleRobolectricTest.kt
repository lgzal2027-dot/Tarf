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
    composeTestRule.onNodeWithTag("app_promo_banner").assertIsDisplayed()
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
