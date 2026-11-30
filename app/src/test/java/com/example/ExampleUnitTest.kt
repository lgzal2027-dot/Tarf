package com.example

import com.example.data.AdsCloudRepository
import com.example.data.arabCountries
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.SocialPlatform
import com.example.model.buildWhatsAppLink
import com.example.model.detectSocialPlatform
import com.example.model.extractLocalWhatsAppNumber
import com.example.model.normalizeExternalUrl
import com.example.ui.ChatMessageItem
import com.example.ui.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

internal class FakeAdsCloudRepository(
  initialAds: List<AdvertiserAd> = emptyList(),
) : AdsCloudRepository {
  val ads = initialAds.toMutableList()
  val favoritesByUser = mutableMapOf<String, MutableSet<String>>()
  val messagesByAdId = mutableMapOf<String, MutableList<ChatMessageItem>>()
  val deletedPhotoPaths = mutableListOf<String>()

  var failFetchAds: Throwable? = null
  var failCreateAd: Throwable? = null
  var failToggleFavorite: Throwable? = null
  var failSendMessage: Throwable? = null
  private var nextId = 100

  override suspend fun fetchAds(): Result<List<AdvertiserAd>> {
    failFetchAds?.let { return Result.failure(it) }
    return Result.success(ads.toList())
  }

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
    failCreateAd?.let { return Result.failure(it) }
    val id = "ad_${++nextId}"
    val photoPath = localPhotoUri?.let { "$ownerUid/$id.jpg" }
    val signedUrl = photoPath?.let { "https://example.supabase.co/storage/v1/object/sign/public-assets/$it?token=abc" }
    val created =
      AdvertiserAd(
        id = id,
        ownerUid = ownerUid,
        name = name,
        country = country,
        countryFlag = countryFlag,
        isVerified = false,
        glowTheme = glowTheme,
        frameStyle = frameStyle,
        photoPath = photoPath,
        customPhotoUri = signedUrl,
        socialLinks = socialLinks,
      )
    ads.add(0, created)
    return Result.success(created)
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
  ): Result<AdvertiserAd> {
    val idx = ads.indexOfFirst { it.id == adId && it.ownerUid == ownerUid }
    if (idx < 0) return Result.failure(IllegalAccessException("Forbidden"))
    val newPath = newLocalPhotoUri?.let { "$ownerUid/updated_${++nextId}.jpg" } ?: existingPhotoPath
    if (newLocalPhotoUri != null && !existingPhotoPath.isNullOrBlank()) {
      deletedPhotoPaths.add(existingPhotoPath)
    }
    val signedUrl = newPath?.let { "https://example.supabase.co/storage/v1/object/sign/public-assets/$it?token=xyz" }
    val updated =
      ads[idx].copy(
        name = name,
        country = country,
        countryFlag = countryFlag,
        glowTheme = glowTheme,
        frameStyle = frameStyle,
        photoPath = newPath,
        customPhotoUri = signedUrl,
        socialLinks = socialLinks,
      )
    ads[idx] = updated
    return Result.success(updated)
  }

  override suspend fun deleteAd(
    adId: String,
    ownerUid: String,
    photoPath: String?,
  ): Result<Unit> {
    val removed = ads.removeAll { it.id == adId && it.ownerUid == ownerUid }
    if (!removed) return Result.failure(IllegalAccessException("Forbidden"))
    if (!photoPath.isNullOrBlank()) {
      deletedPhotoPaths.add(photoPath)
    }
    return Result.success(Unit)
  }

  override suspend fun fetchFavoriteIds(uid: String): Result<Set<String>> =
    Result.success(favoritesByUser[uid]?.toSet().orEmpty())

  override suspend fun addFavorite(uid: String, adId: String): Result<Unit> {
    failToggleFavorite?.let { return Result.failure(it) }
    favoritesByUser.getOrPut(uid) { mutableSetOf() }.add(adId)
    return Result.success(Unit)
  }

  override suspend fun removeFavorite(uid: String, adId: String): Result<Unit> {
    failToggleFavorite?.let { return Result.failure(it) }
    favoritesByUser[uid]?.remove(adId)
    return Result.success(Unit)
  }

  override suspend fun fetchChatMessages(
    adId: String,
    currentUid: String,
    otherUid: String,
  ): Result<List<ChatMessageItem>> {
    if (currentUid == otherUid) return Result.failure(IllegalArgumentException("Self chat blocked"))
    return Result.success(messagesByAdId[adId]?.toList().orEmpty())
  }

  override suspend fun sendChatMessage(
    adId: String,
    senderUid: String,
    recipientUid: String,
    body: String,
  ): Result<ChatMessageItem> {
    failSendMessage?.let { return Result.failure(it) }
    if (senderUid == recipientUid) return Result.failure(IllegalArgumentException("Self chat blocked"))
    val item = ChatMessageItem(id = "msg_${++nextId}", text = body, isFromUser = true)
    messagesByAdId.getOrPut(adId) { mutableListOf() }.add(item)
    return Result.success(item)
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {
  private val testDispatcher = UnconfinedTestDispatcher()

  private val sampleRemoteAds =
    listOf(
      AdvertiserAd(
        id = "remote_1",
        ownerUid = "uid_sara",
        name = "سارة",
        country = "الإمارات",
        countryFlag = "🇦🇪",
        isVerified = false,
        glowTheme = CardGlowTheme.CYAN,
        socialLinks = listOf(SocialLink(SocialPlatform.WHATSAPP, "https://wa.me/971500000002")),
      ),
      AdvertiserAd(
        id = "remote_2",
        ownerUid = "uid_ahmed",
        name = "أحمد",
        country = "السعودية",
        countryFlag = "🇸🇦",
        isVerified = true,
        glowTheme = CardGlowTheme.PURPLE,
        socialLinks = listOf(SocialLink(SocialPlatform.INSTAGRAM, "https://instagram.com/ahmed")),
      ),
    )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun fetches_real_ads_from_repository_with_no_hardcoded_mock_ads_and_keeps_22_arab_countries() {
    val emptyRepo = FakeAdsCloudRepository()
    val emptyVm = MainViewModel(repository = emptyRepo, ioDispatcher = testDispatcher)
    assertFalse(emptyVm.uiState.value.isLoadingAds)
    assertTrue(emptyVm.uiState.value.ads.isEmpty())

    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)
    assertFalse(vm.uiState.value.isLoadingAds)
    assertEquals(2, vm.uiState.value.ads.size)
    assertEquals("سارة", vm.uiState.value.ads[0].name)
    assertEquals("أحمد", vm.uiState.value.ads[1].name)

    assertEquals(22, arabCountries.size)
    assertTrue(arabCountries.any { it.name == "اليمن" && it.dialCode == "+967" })
    assertTrue(arabCountries.any { it.name == "جزر القمر" && it.dialCode == "+269" })
  }

  @Test
  fun signed_out_user_is_blocked_from_publish_favorites_and_chat_with_auth_prompt() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)

    vm.openRegisterModal()
    assertFalse(vm.uiState.value.isRegisterModalOpen)
    assertNotNull(vm.uiState.value.authPromptMessage)
    vm.consumeAuthPrompt()

    vm.toggleFavorite("remote_1")
    assertTrue(vm.uiState.value.favoriteAdIds.isEmpty())
    assertNotNull(vm.uiState.value.authPromptMessage)
    vm.consumeAuthPrompt()

    vm.openChatModal(sampleRemoteAds.first())
    assertNull(vm.uiState.value.selectedChatAd)
    assertNotNull(vm.uiState.value.authPromptMessage)
  }

  @Test
  fun create_update_and_delete_enforces_ownership_unverified_default_and_photo_cleanup() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)
    vm.onUserSessionChanged("uid_rayan")

    vm.openRegisterModal()
    assertTrue(vm.uiState.value.isRegisterModalOpen)

    // Configure admin-approved default card policy (regular users receive it automatically)
    vm.updateCardPolicy(
      com.example.admin.CardPolicyConfig(
        defaultGlowTheme = CardGlowTheme.EMERALD,
        defaultFrameStyle = CardFrameStyle.DOUBLE,
      ),
    )

    var callbackAd: AdvertiserAd? = null
    vm.addOrUpdateAdvertiser(
      editingAdId = null,
      name = "ريان",
      country = "السعودية",
      countryFlag = "🇸🇦",
      countryDialCode = "+966",
      glowTheme = CardGlowTheme.SUNSET, // Regular user cannot override admin-approved default
      frameStyle = CardFrameStyle.CUT_CORNER,
      pickedLocalPhotoUri = "content://media/picker/1",
      whatsappNumberInput = "050 123 4567",
      additionalLinks =
        listOf(
          "instagram.com/rayan_sa",
          "https://t.me/rayan_tg",
          "x.com/rayan_x",
          "youtube.com/@rayan_yt",
          "linkedin.com/in/rayan-sa",
        ),
      onSuccess = { callbackAd = it },
    )

    val state = vm.uiState.value
    assertFalse(state.isRegisterModalOpen)
    assertFalse(state.isSubmittingAd)
    assertNotNull(callbackAd)
    val added = state.ads.first()
    assertEquals("uid_rayan", added.ownerUid)
    assertTrue(added.isOwnedBy("uid_rayan"))
    assertFalse(added.isOwnedBy("uid_other"))
    assertFalse(added.isVerified)
    assertEquals(CardGlowTheme.EMERALD, added.glowTheme)
    assertEquals(CardFrameStyle.DOUBLE, added.frameStyle)
    assertNotNull(added.photoPath)
    assertTrue(added.customPhotoUri!!.startsWith("https://"))
    assertEquals(6, added.socialLinks.size)
    assertEquals("https://wa.me/966501234567", added.socialLinks.first { it.platform == SocialPlatform.WHATSAPP }.url)
    assertEquals("https://instagram.com/rayan_sa", added.socialLinks.first { it.platform == SocialPlatform.INSTAGRAM }.url)
    assertEquals("https://t.me/rayan_tg", added.socialLinks.first { it.platform == SocialPlatform.TELEGRAM }.url)
    assertEquals("https://x.com/rayan_x", added.socialLinks.first { it.platform == SocialPlatform.X }.url)
    assertEquals("https://www.youtube.com/@rayan_yt", added.socialLinks.first { it.platform == SocialPlatform.YOUTUBE }.url)
    assertEquals("https://www.linkedin.com/in/rayan-sa", added.socialLinks.first { it.platform == SocialPlatform.LINKEDIN }.url)

    // Non-owner cannot edit or delete someone else's card
    vm.openEditModal(sampleRemoteAds.first())
    assertFalse(vm.uiState.value.isRegisterModalOpen)
    assertNotNull(vm.uiState.value.errorMessage)
    vm.consumeErrorMessage()

    val firstPhotoPath = added.photoPath!!
    vm.addOrUpdateAdvertiser(
      editingAdId = added.id,
      name = "ريان المحدث",
      country = "الإمارات",
      countryFlag = "🇦🇪",
      countryDialCode = "+971",
      glowTheme = CardGlowTheme.SUNSET, // Ignored for regular user on edit; existing frame preserved
      frameStyle = CardFrameStyle.CUT_CORNER,
      pickedLocalPhotoUri = "content://media/picker/2",
      whatsappNumberInput = "+971 50 123 4567",
      additionalLinks = listOf("facebook.com/rayan.ae"),
    )
    assertEquals(listOf(firstPhotoPath), repo.deletedPhotoPaths)

    val updated = vm.uiState.value.ads.first { it.id == added.id }
    assertEquals("ريان المحدث", updated.name)
    assertEquals(CardGlowTheme.EMERALD, updated.glowTheme)
    assertEquals(CardFrameStyle.DOUBLE, updated.frameStyle)
    val secondPhotoPath = updated.photoPath!!

    vm.deleteAdvertiser(updated.id)
    assertFalse(vm.uiState.value.ads.any { it.id == updated.id })
    assertEquals(listOf(firstPhotoPath, secondPhotoPath), repo.deletedPhotoPaths)
  }

  @Test
  fun real_chat_blocks_self_messaging_has_no_fake_welcome_and_persists_messages() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher, chatPollIntervalMs = 60_000L)
    vm.onUserSessionChanged("uid_sara")

    // Self-chat must be rejected
    val ownAd = sampleRemoteAds.first { it.ownerUid == "uid_sara" }
    vm.openChatModal(ownAd)
    assertNull(vm.uiState.value.selectedChatAd)
    assertEquals("لا يمكنك مراسلة نفسك.", vm.uiState.value.errorMessage)
    vm.consumeErrorMessage()

    // Chat with another advertiser starts empty (NO fake welcome message)
    val otherAd = sampleRemoteAds.first { it.ownerUid == "uid_ahmed" }
    vm.openChatModal(otherAd)
    assertEquals(otherAd, vm.uiState.value.selectedChatAd)
    assertTrue(vm.uiState.value.chatMessagesByAdId[otherAd.id].orEmpty().isEmpty())

    // Sending a message writes to repository and updates UI state
    vm.sendChatMessage(otherAd.id, "أهلاً أحمد!")
    val msgs = vm.uiState.value.chatMessagesByAdId[otherAd.id].orEmpty()
    assertEquals(1, msgs.size)
    assertEquals("أهلاً أحمد!", msgs.first().text)
    assertTrue(msgs.first().isFromUser)
    assertFalse(vm.uiState.value.isSendingMessage)

    // Closing modal stops polling cleanly
    vm.closeChatModal()
    assertNull(vm.uiState.value.selectedChatAd)
  }

  @Test
  fun network_errors_reset_loading_and_preserve_form_and_rollback_favorite() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds).apply {
      failFetchAds = IOException("انقطع الاتصال")
    }
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)
    assertFalse(vm.uiState.value.isLoadingAds)
    assertEquals("انقطع الاتصال", vm.uiState.value.feedErrorMessage)

    // Recover fetch
    repo.failFetchAds = null
    vm.loadAds()
    assertNull(vm.uiState.value.feedErrorMessage)
    assertEquals(2, vm.uiState.value.ads.size)

    // Favorite failure rolls back optimistic state
    vm.onUserSessionChanged("uid_tester")
    repo.failToggleFavorite = IOException("فشل حفظ المفضلة")
    vm.toggleFavorite("remote_1")
    assertFalse("remote_1" in vm.uiState.value.favoriteAdIds)
    assertEquals("فشل حفظ المفضلة", vm.uiState.value.errorMessage)
    vm.consumeErrorMessage()

    // Create failure resets isSubmittingAd and keeps RegisterModal open
    repo.failCreateAd = IOException("فشل النشر")
    vm.openRegisterModal()
    vm.addOrUpdateAdvertiser(
      editingAdId = null,
      name = "تجربة",
      country = "السعودية",
      countryFlag = "🇸🇦",
      countryDialCode = "+966",
      glowTheme = CardGlowTheme.PURPLE,
      pickedLocalPhotoUri = null,
      whatsappNumberInput = "500000001",
      additionalLinks = emptyList(),
    )
    assertFalse(vm.uiState.value.isSubmittingAd)
    assertTrue(vm.uiState.value.isRegisterModalOpen)
    assertEquals("فشل النشر", vm.uiState.value.registerSubmitError)
    assertNull(vm.uiState.value.errorMessage)

    vm.clearRegisterSubmitError()
    assertNull(vm.uiState.value.registerSubmitError)
  }

  @Test
  fun submit_while_signed_out_closes_register_modal_and_normalizes_schemeless_urls() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)

    // Submitting while signed out closes RegisterModal and prompts sign-in
    vm.addOrUpdateAdvertiser(
      editingAdId = null,
      name = "مستخدم زائر",
      country = "السعودية",
      countryFlag = "🇸🇦",
      countryDialCode = "+966",
      glowTheme = CardGlowTheme.PURPLE,
      pickedLocalPhotoUri = null,
      whatsappNumberInput = "",
      additionalLinks = listOf("www.facebook.com/share/123456"),
    )
    assertFalse(vm.uiState.value.isRegisterModalOpen)
    assertFalse(vm.uiState.value.isSubmittingAd)
    assertEquals("يرجى تسجيل الدخول أولاً لنشر بطاقتك.", vm.uiState.value.authPromptMessage)
    vm.consumeAuthPrompt()

    // Signed-in submit accepts schemeless www.facebook.com/share/... and instagram.com/... and prepends https://
    vm.onUserSessionChanged("uid_nadia")
    vm.openRegisterModal()
    vm.addOrUpdateAdvertiser(
      editingAdId = null,
      name = "نادية",
      country = "مصر",
      countryFlag = "🇪🇬",
      countryDialCode = "+20",
      glowTheme = CardGlowTheme.PINK,
      pickedLocalPhotoUri = null,
      whatsappNumberInput = "",
      additionalLinks = listOf("www.facebook.com/share/123456", "instagram.com/nadia.eg"),
    )

    assertFalse(vm.uiState.value.isRegisterModalOpen)
    assertFalse(vm.uiState.value.isSubmittingAd)
    assertNull(vm.uiState.value.registerSubmitError)
    val saved = vm.uiState.value.ads.first()
    assertEquals("نادية", saved.name)
    assertEquals(2, saved.socialLinks.size)
    assertEquals(SocialPlatform.FACEBOOK, saved.socialLinks[0].platform)
    assertEquals("https://www.facebook.com/share/123456", saved.socialLinks[0].url)
    assertEquals(SocialPlatform.INSTAGRAM, saved.socialLinks[1].platform)
    assertEquals("https://instagram.com/nadia.eg", saved.socialLinks[1].url)
  }

  @Test
  fun social_platform_detection_and_whatsapp_helpers_handle_edge_cases() {
    assertEquals(SocialPlatform.INSTAGRAM, detectSocialPlatform("https://www.instagram.com/user"))
    assertEquals(SocialPlatform.INSTAGRAM, detectSocialPlatform("instagr.am/user"))
    assertEquals(SocialPlatform.SNAPCHAT, detectSocialPlatform("snapchat.com/add/user"))
    assertEquals(SocialPlatform.TIKTOK, detectSocialPlatform("tiktok.com/@user"))
    assertEquals(SocialPlatform.TELEGRAM, detectSocialPlatform("t.me/channel"))
    assertEquals(SocialPlatform.TELEGRAM, detectSocialPlatform("telegram.me/channel"))
    assertEquals(SocialPlatform.FACEBOOK, detectSocialPlatform("fb.com/page"))
    assertEquals(SocialPlatform.X, detectSocialPlatform("twitter.com/handle"))
    assertEquals(SocialPlatform.X, detectSocialPlatform("x.com/handle"))
    assertEquals(SocialPlatform.YOUTUBE, detectSocialPlatform("youtube.com/@creator"))
    assertEquals(SocialPlatform.YOUTUBE, detectSocialPlatform("youtu.be/xyz"))
    assertEquals(SocialPlatform.OTHER, detectSocialPlatform("https://example.org/me"))
    assertEquals(SocialPlatform.OTHER, detectSocialPlatform("portfolio.dev"))
    assertNull(detectSocialPlatform("   "))

    assertEquals("https://wa.me/967771234567", buildWhatsAppLink("٠٧٧١٢٣٤٥٦٧", "+967")?.url)
    assertEquals("https://wa.me/966551112222", buildWhatsAppLink("00966 551112222", "+966")?.url)
    assertEquals("501234567", extractLocalWhatsAppNumber("https://wa.me/966501234567", "+966"))
    assertEquals("771234567", extractLocalWhatsAppNumber("https://wa.me/967771234567", "+967"))
  }

  @Test
  fun search_query_filters_by_name_and_country_and_clear_filter_resets_both() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)

    vm.updateSearchQuery("  سارة  ")
    assertEquals(1, vm.uiState.value.filteredAds.size)
    assertEquals("سارة", vm.uiState.value.filteredAds.first().name)

    vm.updateSearchQuery("السعودية")
    assertEquals(1, vm.uiState.value.filteredAds.size)
    assertEquals("أحمد", vm.uiState.value.filteredAds.first().name)

    vm.selectFilter("الإمارات")
    vm.updateSearchQuery("سارة")
    assertEquals(1, vm.uiState.value.filteredAds.size)

    vm.updateSearchQuery("لا_يوجد_اسم")
    assertTrue(vm.uiState.value.filteredAds.isEmpty())

    vm.clearFilter()
    assertNull(vm.uiState.value.selectedFilter)
    assertEquals("", vm.uiState.value.searchQuery)
    assertEquals(2, vm.uiState.value.filteredAds.size)
  }

  @Test
  fun normalize_external_url_rejects_unsafe_schemes_whitespace_and_invalid_hosts() {
    assertNull(normalizeExternalUrl(""))
    assertNull(normalizeExternalUrl("   "))
    assertNull(normalizeExternalUrl("javascript:alert(1)"))
    assertNull(normalizeExternalUrl("file:///etc/passwd"))
    assertNull(normalizeExternalUrl("data:text/html,<script>alert(1)</script>"))
    assertNull(normalizeExternalUrl("https://example.com/with space"))
    assertNull(normalizeExternalUrl("notadomain"))
    assertNull(normalizeExternalUrl("http://localhost/test"))

    assertEquals("https://instagram.com/user", normalizeExternalUrl("instagram.com/user"))
    assertEquals("https://www.facebook.com/share/123", normalizeExternalUrl("www.facebook.com/share/123"))
    assertEquals("http://example.org/path", normalizeExternalUrl("http://example.org/path"))
  }

  @Test
  fun blank_name_is_rejected_and_chat_error_preserves_draft_until_confirmed_send() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher, chatPollIntervalMs = 60_000L)
    vm.onUserSessionChanged("uid_tester")

    // Blank name rejected in ViewModel without creating ad
    vm.openRegisterModal()
    vm.addOrUpdateAdvertiser(
      editingAdId = null,
      name = "   ",
      country = "السعودية",
      countryFlag = "🇸🇦",
      countryDialCode = "+966",
      glowTheme = CardGlowTheme.PURPLE,
      pickedLocalPhotoUri = null,
      whatsappNumberInput = "501234567",
      additionalLinks = emptyList(),
    )
    assertTrue(vm.uiState.value.isRegisterModalOpen)
    assertEquals("يرجى إدخال الاسم المعروض أولاً.", vm.uiState.value.registerSubmitError)
    assertEquals(2, vm.uiState.value.ads.size)

    // Chat send failure populates chatErrorMessage and does NOT invoke onSent
    val targetAd = sampleRemoteAds.first()
    vm.openChatModal(targetAd)
    repo.failSendMessage = IOException("انقطع الاتصال بالمحادثة")
    var sentCallbackInvoked = false
    vm.sendChatMessage(targetAd.id, "مرحبا") { sentCallbackInvoked = true }
    assertFalse(sentCallbackInvoked)
    assertEquals("انقطع الاتصال بالمحادثة", vm.uiState.value.chatErrorMessage)
    assertNull(vm.uiState.value.errorMessage)
    assertFalse(vm.uiState.value.isSendingMessage)

    // Clear error and retry successfully -> invokes onSent
    vm.clearChatError()
    assertNull(vm.uiState.value.chatErrorMessage)
    repo.failSendMessage = null
    vm.sendChatMessage(targetAd.id, "مرحبا") { sentCallbackInvoked = true }
    assertTrue(sentCallbackInvoked)
    assertNull(vm.uiState.value.chatErrorMessage)
    assertEquals(1, vm.uiState.value.chatMessagesByAdId[targetAd.id]?.size)

    vm.closeChatModal()
  }

  @Test
  fun whatsapp_link_validation_rejects_non_whatsapp_and_malformed_urls() {
    assertNull(buildWhatsAppLink("https://evil.example/phish", "+966"))
    assertNull(buildWhatsAppLink("https://wa.me/123 456", "+966"))
    assertNull(buildWhatsAppLink("https://", "+966"))
    assertEquals(
      "https://wa.me/966501234567",
      buildWhatsAppLink("https://wa.me/966501234567", "+966")?.url,
    )
    assertEquals(
      "https://api.whatsapp.com/send?phone=966501234567",
      buildWhatsAppLink("https://api.whatsapp.com/send?phone=966501234567", "+966")?.url,
    )
  }

  @Test
  fun chat_fetch_error_surfaces_in_chat_error_message_and_clears_loading() {
    val repo =
      object : AdsCloudRepository by FakeAdsCloudRepository(sampleRemoteAds) {
        override suspend fun fetchChatMessages(
          adId: String,
          currentUid: String,
          otherUid: String,
        ): Result<List<ChatMessageItem>> = Result.failure(IOException("تعذر جلب الرسائل"))
      }
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher, chatPollIntervalMs = 60_000L)
    vm.onUserSessionChanged("uid_tester")

    vm.openChatModal(sampleRemoteAds.first())
    assertFalse(vm.uiState.value.isLoadingChat)
    assertEquals("تعذر جلب الرسائل", vm.uiState.value.chatErrorMessage)
    vm.closeChatModal()
  }

  @Test
  fun feed_auto_retries_after_sign_in_when_initial_fetch_failed() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds).apply {
      failFetchAds = IOException("فشل التحقق من المصادقة (401)")
    }
    val vm = MainViewModel(repository = repo, ioDispatcher = testDispatcher)
    assertTrue(vm.uiState.value.ads.isEmpty())
    assertNotNull(vm.uiState.value.feedErrorMessage)

    // Once user signs in and server accepts authenticated fetch, feed recovers automatically
    repo.failFetchAds = null
    vm.onUserSessionChanged("uid_signed_in")
    assertNull(vm.uiState.value.feedErrorMessage)
    assertEquals(2, vm.uiState.value.ads.size)
  }
}
