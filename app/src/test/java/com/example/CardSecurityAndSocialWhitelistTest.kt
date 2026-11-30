package com.example

import com.example.admin.AdminControlViewModel
import com.example.admin.CardPolicyConfig
import com.example.auth.AuthUserSession
import com.example.data.AdsCloudRepository
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLink
import com.example.model.SocialLinkFieldState
import com.example.model.SocialLinkValidator
import com.example.model.SocialPlatform
import com.example.ui.ChatMessageItem
import com.example.ui.MainViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class CardSecurityAndSocialWhitelistTest {

  private val testDispatcher = StandardTestDispatcher()

  private val adminSession =
    AuthUserSession(
      uid = "admin_uid",
      displayName = "الأدمن",
      email = "lgzal2027@gmail.com",
      emailVerified = true,
      isAdmin = true,
    )

  private val regularSession =
    AuthUserSession(
      uid = "user_uid",
      displayName = "مستخدم عادي",
      email = "regular@example.com",
      emailVerified = true,
      isAdmin = false,
    )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  // Checks 6, 7: Accept all 8 whitelisted platforms + admin-configured extra platform
  @Test
  fun `accepts valid profile URLs for all 8 whitelisted social platforms and admin-added platform`() {
    val validUrls =
      listOf(
        "facebook.com/ahmed.sa" to SocialPlatform.FACEBOOK,
        "https://www.facebook.com/profile.php?id=100012345678" to SocialPlatform.FACEBOOK,
        "instagram.com/ahmed_ig" to SocialPlatform.INSTAGRAM,
        "www.instagram.com/ahmed_ig/" to SocialPlatform.INSTAGRAM,
        "tiktok.com/@ahmed_tk" to SocialPlatform.TIKTOK,
        "snapchat.com/add/ahmed_snap" to SocialPlatform.SNAPCHAT,
        "x.com/ahmed_x" to SocialPlatform.X,
        "https://twitter.com/ahmed_tw" to SocialPlatform.X,
        "t.me/ahmed_tg" to SocialPlatform.TELEGRAM,
        "youtube.com/@ahmed_channel" to SocialPlatform.YOUTUBE,
        "linkedin.com/in/ahmed-dev" to SocialPlatform.LINKEDIN,
      )

    validUrls.forEach { (url, expectedPlatform) ->
      val state = SocialLinkValidator.validateSingleSocialUrl(url)
      assertTrue("Expected $url to be valid but got $state", state is SocialLinkFieldState.Valid)
      val validated = (state as SocialLinkFieldState.Valid).validated
      assertEquals("Wrong platform for $url", expectedPlatform, validated.platform)
      assertTrue("Must normalize to https://", validated.normalizedUrl.startsWith("https://"))
    }

    // Facebook profile.php?id=... preserves significant query parameter in normalized identity
    val fbProfile =
      (SocialLinkValidator.validateSingleSocialUrl("https://www.facebook.com/profile.php?id=1000999&ref=share") as SocialLinkFieldState.Valid).validated
    assertEquals("https://www.facebook.com/profile.php?id=1000999", fbProfile.normalizedUrl)
    assertEquals("profile:1000999", fbProfile.canonicalAccountId)
    assertEquals("FACEBOOK:profile:1000999", fbProfile.accountSignature)

    // Admin-added extra platform (e.g. threads.net)
    val extraPlatforms =
      listOf(CustomSocialPlatformRule(key = "threads", displayNameAr = "ثريدز", domain = "threads.net"))
    val threadsCheck = SocialLinkValidator.validateSingleSocialUrl("https://www.threads.net/@ahmed_th", extraPlatforms)
    assertTrue(threadsCheck is SocialLinkFieldState.Valid)
    assertEquals("CUSTOM_THREADS", (threadsCheck as SocialLinkFieldState.Valid).validated.platformKey)
  }

  // Checks 8, 9, 10, 11, 12: Reject non-social sites, stores, downloads, shorteners, IPs, spoofed domains, dangerous schemes, bare homepages
  @Test
  fun `rejects non-social sites downloads shorteners IPs spoofed domains dangerous schemes and bare homepages`() {
    val forbidden =
      listOf(
        // Regular & commercial sites
        "google.com",
        "https://google.com/search?q=instagram",
        "https://example.com/profile",
        "https://myshop.sa/products/123",
        // App downloads / file downloads
        "https://play.google.com/store/apps/details?id=com.example",
        "https://instagram.com/user/download.apk",
        "https://t.me/channel/file.exe",
        // URL shorteners
        "https://bit.ly/3xyz",
        "https://tinyurl.com/myprofile",
        "https://t.co/abcdef",
        "https://youtu.be/dQw4w9WgXcQ",
        "https://fb.me/myaccount",
        // IP literals (IPv4, IPv6, decimal integer)
        "https://192.168.1.1/instagram",
        "https://127.0.0.1/user",
        "https://[::1]/user",
        "https://2130706433/user",
        // Spoofed / lookalike / path-trick domains
        "https://instagram.com.evil.com/user",
        "https://my-facebook.com/user",
        "https://evil.com/instagram.com/user",
        "https://fake-tiktok.net/@user",
        // Dangerous schemes, non-HTTPS, credentials, custom ports
        "javascript:alert(1)",
        "data:text/html,<script>alert(1)</script>",
        "file:///etc/passwd",
        "http://instagram.com/user",
        "https://user:pass@instagram.com/user",
        "https://instagram.com:8443/user",
        // Bare platform homepages without profile/account path
        "https://instagram.com/",
        "https://facebook.com",
        "https://x.com/",
        "https://tiktok.com/",
        "https://linkedin.com/",
        "https://t.me/",
        "https://youtube.com/",
        "https://snapchat.com/",
        // Invalid LinkedIn / Snapchat subpaths
        "https://linkedin.com/feed",
        "https://snapchat.com/discover",
      )

    forbidden.forEach { raw ->
      val state = SocialLinkValidator.validateSingleSocialUrl(raw)
      assertTrue("Expected '$raw' to be REJECTED but got $state", state is SocialLinkFieldState.Rejected)
      val rejected = state as SocialLinkFieldState.Rejected
      assertEquals(SocialLinkValidator.REJECTED_TITLE, rejected.title)
      assertEquals(SocialLinkValidator.REJECTED_MESSAGE, rejected.message)
    }
  }

  // Checks 13, 14, 15, 16, 17, 18: Duplicate platform/account blocking, multi-platform coexistence, delete & re-add, edit & replace
  @Test
  fun `blocks duplicate platforms across URL variations while allowing distinct platforms delete-readd and edit-replace`() =
    runTest {
      // 13. Instagram twice
      val igDup =
        SocialLinkValidator.validateSocialLinksList(
          listOf("instagram.com/user_one", "https://instagram.com/user_two"),
        )
      assertTrue(igDup.hasErrors)
      assertTrue(igDup.fieldStates[0] is SocialLinkFieldState.Valid)
      assertTrue(igDup.fieldStates[1] is SocialLinkFieldState.Duplicate)
      val dupState = igDup.fieldStates[1] as SocialLinkFieldState.Duplicate
      assertEquals(SocialLinkValidator.DUPLICATE_TITLE, dupState.title)
      assertEquals(SocialLinkValidator.DUPLICATE_MESSAGE, dupState.message)

      // 14. Facebook twice in different URL formats (case, www, trailing slash, tracking query)
      val fbDup =
        SocialLinkValidator.validateSocialLinksList(
          listOf(
            "facebook.com/khalid.sa",
            "HTTPS://WWW.FACEBOOK.COM/KHALID.SA/?utm_source=ig",
          ),
        )
      assertTrue(fbDup.hasErrors)
      assertTrue(fbDup.fieldStates[1] is SocialLinkFieldState.Duplicate)

      // X vs Twitter alias duplicate detection
      val xTwitterDup =
        SocialLinkValidator.validateSocialLinksList(
          listOf("x.com/tarf_app", "https://twitter.com/tarf_app"),
        )
      assertTrue(xTwitterDup.hasErrors)
      assertTrue(xTwitterDup.fieldStates[1] is SocialLinkFieldState.Duplicate)

      // 15. Distinct platforms together (Instagram + TikTok + LinkedIn)
      val multi =
        SocialLinkValidator.validateSocialLinksList(
          listOf("instagram.com/sara", "tiktok.com/@sara", "linkedin.com/in/sara-dev"),
        )
      assertFalse(multi.hasErrors)
      assertEquals(3, multi.validLinks.size)

      // 16, 17, 18. ViewModel end-to-end: create -> delete & re-add -> edit & replace -> block duplicate on edit
      val repo = InMemoryAdminAdsRepository(emptyList(), callerIsAdmin = false)
      val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)
      vm.onUserSessionChanged(regularSession.uid, isAdmin = false)
      advanceUntilIdle()

      // Reject duplicate Instagram at ViewModel layer
      vm.addOrUpdateAdvertiser(
        editingAdId = null,
        name = "سارة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.PURPLE,
        frameStyle = CardFrameStyle.GLOW,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0501112222",
        additionalLinks = listOf("instagram.com/sara_1", "www.instagram.com/sara_2"),
      )
      advanceUntilIdle()
      assertTrue(vm.uiState.value.ads.isEmpty())
      assertEquals(
        "${SocialLinkValidator.DUPLICATE_TITLE}\n${SocialLinkValidator.DUPLICATE_MESSAGE}",
        vm.uiState.value.registerSubmitError,
      )

      // Create cleanly with Instagram + TikTok + WhatsApp (WhatsApp independent!)
      vm.addOrUpdateAdvertiser(
        editingAdId = null,
        name = "سارة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.PURPLE,
        frameStyle = CardFrameStyle.GLOW,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0501112222",
        additionalLinks = listOf("instagram.com/sara_1", "tiktok.com/@sara_tk"),
      )
      advanceUntilIdle()
      assertEquals(1, vm.uiState.value.ads.size)
      val created = vm.uiState.value.ads.first()
      assertEquals(3, created.socialLinks.size) // WhatsApp + Instagram + TikTok

      // Edit: delete Instagram -> save -> re-add a new Instagram link
      vm.addOrUpdateAdvertiser(
        editingAdId = created.id,
        name = "سارة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.PURPLE,
        frameStyle = CardFrameStyle.GLOW,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0501112222",
        additionalLinks = listOf("tiktok.com/@sara_tk"),
      )
      advanceUntilIdle()
      assertEquals(2, vm.uiState.value.ads.first().socialLinks.size)

      // Re-add Instagram with new account
      vm.addOrUpdateAdvertiser(
        editingAdId = created.id,
        name = "سارة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.PURPLE,
        frameStyle = CardFrameStyle.GLOW,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0501112222",
        additionalLinks = listOf("tiktok.com/@sara_tk", "instagram.com/sara_new"),
      )
      advanceUntilIdle()
      assertEquals(
        "https://instagram.com/sara_new",
        vm.uiState.value.ads.first().socialLinks.first { it.platform == SocialPlatform.INSTAGRAM }.url,
      )

      // Edit & directly replace Instagram account in-place (must NOT falsely trigger self-duplicate!)
      vm.addOrUpdateAdvertiser(
        editingAdId = created.id,
        name = "سارة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.PURPLE,
        frameStyle = CardFrameStyle.GLOW,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0501112222",
        additionalLinks = listOf("tiktok.com/@sara_tk", "instagram.com/sara_v3"),
      )
      advanceUntilIdle()
      assertNull(vm.uiState.value.registerSubmitError)
      assertEquals(
        "https://instagram.com/sara_v3",
        vm.uiState.value.ads.first().socialLinks.first { it.platform == SocialPlatform.INSTAGRAM }.url,
      )

      // Attempt to add duplicate TikTok on edit -> MUST be blocked
      vm.addOrUpdateAdvertiser(
        editingAdId = created.id,
        name = "سارة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.PURPLE,
        frameStyle = CardFrameStyle.GLOW,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0501112222",
        additionalLinks = listOf("tiktok.com/@sara_tk", "https://www.tiktok.com/@sara_other"),
      )
      advanceUntilIdle()
      assertEquals(
        "${SocialLinkValidator.DUPLICATE_TITLE}\n${SocialLinkValidator.DUPLICATE_MESSAGE}",
        vm.uiState.value.registerSubmitError,
      )
    }

  // Check 19: Direct backend/repository validation blocks bypassed invalid & duplicate payloads
  @Test
  fun `backend validator blocks invalid and duplicate social links even when UI is bypassed`() {
    val invalidDirect =
      SocialLinkValidator.validateSubmittedCardLinks(
        listOf(
          SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966501112222"),
          SocialLink(SocialPlatform.OTHER, "https://google.com/user"),
        ),
      )
    assertTrue(invalidDirect.isFailure)
    assertEquals(
      "${SocialLinkValidator.REJECTED_TITLE}\n${SocialLinkValidator.REJECTED_MESSAGE}",
      invalidDirect.exceptionOrNull()?.message,
    )

    val duplicateDirect =
      SocialLinkValidator.validateSubmittedCardLinks(
        listOf(
          SocialLink(SocialPlatform.INSTAGRAM, "https://instagram.com/a"),
          SocialLink(SocialPlatform.INSTAGRAM, "https://www.instagram.com/b"),
        ),
      )
    assertTrue(duplicateDirect.isFailure)
    assertEquals(
      "${SocialLinkValidator.DUPLICATE_TITLE}\n${SocialLinkValidator.DUPLICATE_MESSAGE}",
      duplicateDirect.exceptionOrNull()?.message,
    )

    val validDirect =
      SocialLinkValidator.validateSubmittedCardLinks(
        listOf(
          SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/966501112222"),
          SocialLink(SocialPlatform.INSTAGRAM, "https://www.instagram.com/ahmed_sa/"),
          SocialLink(SocialPlatform.LINKEDIN, "https://www.linkedin.com/in/ahmed-sa/"),
        ),
      )
    assertTrue(validDirect.isSuccess)
    assertEquals(3, validDirect.getOrThrow().size)
  }

  // Check 20: Concurrent rapid submissions are serialized via submitMutex so no duplicate race occurs
  @Test
  fun `concurrent duplicate submissions are atomically blocked by submitMutex`() =
    runTest {
      val createCalls = AtomicInteger(0)
      val gate = CompletableDeferred<Unit>()
      val slowRepo =
        object : AdsCloudRepository {
          override suspend fun fetchAds() = Result.success(emptyList<AdvertiserAd>())

          override suspend fun createAd(
            ownerUid: String,
            name: String,
            country: String,
            countryFlag: String,
            glowTheme: CardGlowTheme,
            frameStyle: CardFrameStyle,
            localPhotoUri: String?,
            socialLinks: List<SocialLink>,
          ): Result<AdvertiserAd> {
            createCalls.incrementAndGet()
            gate.await()
            return Result.success(
              AdvertiserAd(
                id = "ad_${createCalls.get()}",
                ownerUid = ownerUid,
                name = name,
                country = country,
                countryFlag = countryFlag,
                glowTheme = glowTheme,
                frameStyle = frameStyle,
                socialLinks = socialLinks,
              ),
            )
          }

          override suspend fun updateAd(
            adId: String,
            ownerUid: String,
            name: String,
            country: String,
            countryFlag: String,
            glowTheme: CardGlowTheme,
            frameStyle: CardFrameStyle,
            existingPhotoPath: String?,
            newLocalPhotoUri: String?,
            socialLinks: List<SocialLink>,
          ) = Result.failure<AdvertiserAd>(UnsupportedOperationException())

          override suspend fun deleteAd(adId: String, ownerUid: String, photoPath: String?) = Result.success(Unit)

          override suspend fun fetchFavoriteIds(uid: String) = Result.success(emptySet<String>())

          override suspend fun addFavorite(uid: String, adId: String) = Result.success(Unit)

          override suspend fun removeFavorite(uid: String, adId: String) = Result.success(Unit)

          override suspend fun fetchChatMessages(adId: String, currentUid: String, otherUid: String) =
            Result.success(emptyList<ChatMessageItem>())

          override suspend fun sendChatMessage(adId: String, senderUid: String, recipientUid: String, body: String) =
            Result.failure<ChatMessageItem>(UnsupportedOperationException())
        }

      val vm = MainViewModel(repository = slowRepo, ioDispatcher = testDispatcher)
      vm.onUserSessionChanged(regularSession.uid, isAdmin = false)
      advanceUntilIdle()

      // Fire 3 concurrent submissions before the first one finishes
      val jobs =
        List(3) {
          async {
            vm.addOrUpdateAdvertiser(
              editingAdId = null,
              name = "خالد",
              country = "السعودية",
              countryFlag = "🇸🇦",
              countryDialCode = "+966",
              glowTheme = CardGlowTheme.PURPLE,
              frameStyle = CardFrameStyle.GLOW,
              pickedLocalPhotoUri = null,
              whatsappNumberInput = "0509998888",
              additionalLinks = listOf("instagram.com/khalid_sa"),
            )
          }
        }
      jobs.forEach { it.await() }
      gate.complete(Unit)
      advanceUntilIdle()

      assertEquals("Concurrent race must only allow 1 submission at a time", 1, createCalls.get())
      assertEquals(1, vm.uiState.value.ads.size)
    }

  // Checks 4, 5: Admin-approved default frame applies automatically & regular users cannot override it
  @Test
  fun `admin publishes default card frame policy and regular users automatically receive it without override`() =
    runTest {
      val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
      val adsRepo = InMemoryAdminAdsRepository(emptyList(), callerIsAdmin = true)
      val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)
      adminVm.onSessionChanged(adminSession)
      advanceUntilIdle()

      // Admin updates & publishes GOLD + NEON_BOLD + extra platform threads.net
      adminVm.updateDraftCardPolicy {
        it.copy(defaultGlowTheme = CardGlowTheme.GOLD, defaultFrameStyle = CardFrameStyle.NEON_BOLD)
      }
      adminVm.addExtraSocialPlatform("ثريدز", "threads.net")
      adminVm.publishCardPolicy()
      advanceUntilIdle()

      val publishedPolicy = adminVm.uiState.value.publishedCardPolicy
      assertEquals(CardGlowTheme.GOLD, publishedPolicy.defaultGlowTheme)
      assertEquals(CardFrameStyle.NEON_BOLD, publishedPolicy.defaultFrameStyle)
      assertEquals(1, publishedPolicy.extraPlatforms.size)

      // Regular user tries to spoof SUNSET + CUT_CORNER -> MainViewModel enforces GOLD + NEON_BOLD
      val mainVm = MainViewModel(repository = adsRepo, ioDispatcher = testDispatcher)
      mainVm.updateCardPolicy(publishedPolicy)
      mainVm.onUserSessionChanged(regularSession.uid, isAdmin = false)
      advanceUntilIdle()

      mainVm.addOrUpdateAdvertiser(
        editingAdId = null,
        name = "نورة",
        country = "السعودية",
        countryFlag = "🇸🇦",
        countryDialCode = "+966",
        glowTheme = CardGlowTheme.SUNSET,
        frameStyle = CardFrameStyle.CUT_CORNER,
        pickedLocalPhotoUri = null,
        whatsappNumberInput = "0505554444",
        additionalLinks = listOf("threads.net/@noura_sa"),
      )
      advanceUntilIdle()

      val saved = mainVm.uiState.value.ads.first()
      assertEquals(CardGlowTheme.GOLD, saved.glowTheme)
      assertEquals(CardFrameStyle.NEON_BOLD, saved.frameStyle)

      // Non-admin cannot publish card policy
      val nonAdminRepo = InMemoryAdminControlRepository(callerIsAdmin = false)
      val blocked = nonAdminRepo.publishCardPolicy(CardPolicyConfig(CardGlowTheme.PINK, CardFrameStyle.DOUBLE))
      assertTrue(blocked.isFailure)
    }

  // Checks 21, 22: Legacy cards are never auto-deleted, audited for admin, non-compliant links hidden from click, WhatsApp/existing features preserved
  @Test
  fun `legacy cards with old non-compliant or duplicate links are preserved audited for admin and filtered safely`() =
    runTest {
      val legacyCard =
        AdvertiserAd(
          id = "legacy_1",
          ownerUid = "old_user",
          name = "بطاقة قديمة",
          country = "مصر",
          countryFlag = "🇪🇬",
          glowTheme = CardGlowTheme.CYAN,
          frameStyle = CardFrameStyle.GLOW,
          socialLinks =
            listOf(
              SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/201001234567"),
              SocialLink(SocialPlatform.INSTAGRAM, "https://instagram.com/old_acc"),
              SocialLink(SocialPlatform.INSTAGRAM, "https://www.instagram.com/old_acc_2"),
              SocialLink(SocialPlatform.OTHER, "https://myoldwebsite.com/about"),
            ),
        )

      // 1. Safe clickable filtering keeps WhatsApp + first valid Instagram, hides non-compliant website & duplicate Instagram
      val safeClickable = SocialLinkValidator.filterSafeClickableLinks(legacyCard.socialLinks)
      assertEquals(2, safeClickable.size)
      assertEquals(SocialPlatform.WHATSAPP, safeClickable[0].platform)
      assertEquals(SocialPlatform.INSTAGRAM, safeClickable[1].platform)
      assertEquals("https://instagram.com/old_acc", safeClickable[1].url)

      // 2. Admin audit detects non-compliant + duplicate links WITHOUT deleting card or links
      val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
      val adsRepo = InMemoryAdminAdsRepository(listOf(legacyCard), callerIsAdmin = true)
      val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)
      adminVm.onSessionChanged(adminSession)
      adminVm.openControlCenter(com.example.admin.AdminSection.ADS)
      advanceUntilIdle()

      // Original legacy card is completely intact (never deleted)
      assertEquals(1, adminVm.uiState.value.adminAds.size)
      assertEquals(4, adminVm.uiState.value.adminAds.first().socialLinks.size)

      // Admin receives audit report
      val reports = adminVm.uiState.value.legacyAuditReports
      assertEquals(1, reports.size)
      assertEquals("legacy_1", reports.first().adId)
      assertEquals(1, reports.first().invalidLinks.size)
      assertEquals("https://myoldwebsite.com/about", reports.first().invalidLinks.first().url)
      assertEquals(1, reports.first().duplicateLinks.size)
    }
}
