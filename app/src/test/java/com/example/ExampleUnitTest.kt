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
import com.example.ui.ChatThreadSummary
import com.example.ui.ChatUserSummaries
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
import com.example.header.AdminControlRepository
import com.example.header.AdminControlViewModel
import com.example.header.AdminDesignWorkspace
import com.example.header.AdminSection
import com.example.header.FrameAnalysisResult
import com.example.header.FramePartType
import com.example.header.HeaderDesignConfig
import com.example.header.NineSliceInsets
import com.example.header.PublishedAppDesign
import com.example.header.SmartFrameConfig
import com.example.header.TickerConfig
import com.example.header.TickerDirection
import com.example.header.TickerDisplayMode
import com.example.header.UploadedAssetResult
import com.example.auth.AuthUserSession
import com.example.model.AdPlacement
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.util.UUID
import com.example.header.CardPolicyConfig
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLinkFieldState
import com.example.model.SocialLinkValidator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import java.util.concurrent.atomic.AtomicInteger

internal class FakeAdsCloudRepository(
  initialAds: List<AdvertiserAd> = emptyList(),
) : AdsCloudRepository {
  val ads = initialAds.toMutableList()
  val favoritesByUser = mutableMapOf<String, MutableSet<String>>()
  val messagesByAdId = mutableMapOf<String, MutableList<ChatMessageItem>>()
  val chatBlocks = mutableSetOf<Pair<String, String>>()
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
    val filtered =
      messagesByAdId[adId]
        .orEmpty()
        .filter { msg ->
          (msg.senderUid == currentUid && msg.recipientUid == otherUid) ||
            (msg.senderUid == otherUid && msg.recipientUid == currentUid)
        }
        .map { msg -> msg.copy(isFromUser = msg.senderUid == currentUid) }
    return Result.success(filtered)
  }

  override suspend fun sendChatMessage(
    adId: String,
    senderUid: String,
    recipientUid: String,
    body: String,
    senderName: String,
  ): Result<ChatMessageItem> {
    failSendMessage?.let { return Result.failure(it) }
    if (senderUid == recipientUid) return Result.failure(IllegalArgumentException("Self chat blocked"))
    if ((senderUid to recipientUid) in chatBlocks || (recipientUid to senderUid) in chatBlocks) {
      return Result.failure(IllegalStateException("لا يمكن إرسال الرسالة لوجود حظر بين الطرفين."))
    }
    val idNum = ++nextId
    val item =
      ChatMessageItem(
        id = "msg_$idNum",
        text = body,
        isFromUser = true,
        senderUid = senderUid,
        recipientUid = recipientUid,
        senderName = senderName,
        isRead = false,
        createdAt = "2026-01-01T00:${idNum.toString().padStart(2, '0')}:00Z",
      )
    messagesByAdId.getOrPut(adId) { mutableListOf() }.add(item)
    return Result.success(item)
  }

  override suspend fun fetchChatSummariesForUser(currentUid: String): Result<ChatUserSummaries> {
    val blockedByMe = chatBlocks.filter { it.first == currentUid }.mapTo(LinkedHashSet()) { it.second }
    val blockedByOther = chatBlocks.filter { it.second == currentUid }.mapTo(LinkedHashSet()) { it.first }
    val threadsByAd = LinkedHashMap<String, List<ChatThreadSummary>>()

    messagesByAdId.forEach { (adId, list) ->
      val relevant = list.filter { it.senderUid == currentUid || it.recipientUid == currentUid }
      val grouped =
        relevant.groupBy { msg ->
          if (msg.senderUid == currentUid) msg.recipientUid else msg.senderUid
        }
      val summaries =
        grouped.mapNotNull { (partnerUid, msgs) ->
          if (partnerUid.isBlank() || partnerUid == currentUid || msgs.isEmpty()) return@mapNotNull null
          val partnerName =
            msgs.lastOrNull { it.senderUid == partnerUid && it.senderName.isNotBlank() }?.senderName ?: "عضو"
          val unreadCount = msgs.count { it.senderUid == partnerUid && it.recipientUid == currentUid && !it.isRead }
          val last = msgs.last()
          ChatThreadSummary(
            adId = adId,
            partnerUid = partnerUid,
            partnerName = partnerName,
            totalMessagesCount = msgs.size,
            unreadCount = unreadCount,
            lastMessageText = last.text,
            lastMessageTimestamp = last.createdAt,
            isBlockedByMe = partnerUid in blockedByMe,
            isBlockedByPartner = partnerUid in blockedByOther,
          )
        }.sortedWith(
          compareBy<ChatThreadSummary> { if (it.isBlockedByMe) 1 else 0 }
            .thenByDescending { it.unreadCount > 0 }
            .thenByDescending { it.lastMessageTimestamp },
        )
      if (summaries.isNotEmpty()) {
        threadsByAd[adId] = summaries
      }
    }

    return Result.success(
      ChatUserSummaries(
        threadsByAdId = threadsByAd,
        blockedByMeUids = blockedByMe,
        blockedByOtherUids = blockedByOther,
      ),
    )
  }

  override suspend fun markChatThreadAsRead(
    adId: String,
    currentUid: String,
    partnerUid: String,
  ): Result<Unit> {
    val list = messagesByAdId[adId] ?: return Result.success(Unit)
    for (i in list.indices) {
      val msg = list[i]
      if (msg.senderUid == partnerUid && msg.recipientUid == currentUid && !msg.isRead) {
        list[i] = msg.copy(isRead = true)
      }
    }
    return Result.success(Unit)
  }

  override suspend fun deleteChatThread(
    adId: String,
    currentUid: String,
    partnerUid: String,
  ): Result<Unit> {
    messagesByAdId[adId]?.removeAll { msg ->
      (msg.senderUid == currentUid && msg.recipientUid == partnerUid) ||
        (msg.senderUid == partnerUid && msg.recipientUid == currentUid)
    }
    return Result.success(Unit)
  }

  override suspend fun blockChatUser(blockerUid: String, blockedUid: String): Result<Unit> {
    chatBlocks.add(blockerUid to blockedUid)
    return Result.success(Unit)
  }

  override suspend fun unblockChatUser(blockerUid: String, blockedUid: String): Result<Unit> {
    chatBlocks.remove(blockerUid to blockedUid)
    return Result.success(Unit)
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
      com.example.header.CardPolicyConfig(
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
    vm.onUserSessionChanged("uid_sara", displayName = "سارة")

    // Card owner can open chat modal on own card, but self-messaging without a partner is rejected
    val ownAd = sampleRemoteAds.first { it.ownerUid == "uid_sara" }
    vm.openChatModal(ownAd)
    assertEquals(ownAd, vm.uiState.value.selectedChatAd)
    assertNull(vm.uiState.value.selectedChatPartnerUid)
    vm.sendChatMessage(ownAd.id, "رسالة لنفسي")
    assertEquals("لا يمكنك مراسلة نفسك.", vm.uiState.value.chatErrorMessage)
    vm.closeChatModal()

    // Clicking chat on another advertiser when user owns a card redirects to user's own card workspace
    // with the selected member appearing in the top bubble (name + photo)
    val otherAd = sampleRemoteAds.first { it.ownerUid == "uid_ahmed" }
    vm.openChatModal(otherAd)
    assertEquals(ownAd, vm.uiState.value.selectedChatAd)
    assertEquals("uid_ahmed", vm.uiState.value.selectedChatPartnerUid)
    val topBubbles = vm.uiState.value.chatThreadsByAdId[ownAd.id].orEmpty()
    assertTrue(topBubbles.any { it.partnerUid == "uid_ahmed" && it.partnerName == otherAd.name && it.partnerPhotoUrl == otherAd.customPhotoUri })
    assertTrue(vm.uiState.value.chatMessagesByAdId[ownAd.id].orEmpty().isEmpty())

    // Sending a message writes to repository and updates UI state
    vm.sendChatMessage(ownAd.id, "أهلاً أحمد!")
    val msgs = vm.uiState.value.chatMessagesByAdId[ownAd.id].orEmpty()
    assertEquals(1, msgs.size)
    assertEquals("أهلاً أحمد!", msgs.first().text)
    assertTrue(msgs.first().isFromUser)
    assertFalse(vm.uiState.value.isSendingMessage)

    // Changing name in live chat syncs to owned advertiser card immediately
    vm.syncOwnedCardDisplayName("سارة المطيري")
    assertEquals("سارة المطيري", vm.uiState.value.ads.first { it.id == ownAd.id }.name)

    // Closing modal stops polling cleanly
    vm.closeChatModal()
    assertNull(vm.uiState.value.selectedChatAd)
  }

  @Test
  fun private_card_chat_isolates_threads_tracks_unread_senders_and_supports_delete_and_block() {
    val repo = FakeAdsCloudRepository(sampleRemoteAds)
    val saraAd = sampleRemoteAds.first { it.ownerUid == "uid_sara" }

    // Visitor 1 (خالد) messages Sara's card
    val khaledVm = MainViewModel(repository = repo, ioDispatcher = testDispatcher, chatPollIntervalMs = 60_000L)
    khaledVm.onUserSessionChanged("uid_khaled", displayName = "خالد")
    khaledVm.openChatModal(saraAd)
    khaledVm.sendChatMessage(saraAd.id, "مرحبا سارة من خالد")
    khaledVm.closeChatModal()

    // Visitor 2 (عمر) messages Sara's card
    val omarVm = MainViewModel(repository = repo, ioDispatcher = testDispatcher, chatPollIntervalMs = 60_000L)
    omarVm.onUserSessionChanged("uid_omar", displayName = "عمر")
    omarVm.openChatModal(saraAd)
    // Strict privacy isolation: Omar must NOT see Khaled's message
    assertTrue(omarVm.uiState.value.chatMessagesByAdId[saraAd.id].orEmpty().isEmpty())
    omarVm.sendChatMessage(saraAd.id, "السلام عليكم من عمر")
    assertEquals(1, omarVm.uiState.value.chatMessagesByAdId[saraAd.id]?.size)
    omarVm.closeChatModal()

    // Card owner (سارة) logs in -> sees red badge count = 2 unread senders on her card
    val saraVm = MainViewModel(repository = repo, ioDispatcher = testDispatcher, chatPollIntervalMs = 60_000L)
    saraVm.onUserSessionChanged("uid_sara", displayName = "سارة")
    assertEquals(2, saraVm.uiState.value.unreadSendersCountByAdId[saraAd.id])
    val threads = saraVm.uiState.value.chatThreadsByAdId[saraAd.id].orEmpty()
    assertEquals(2, threads.size)
    assertTrue(threads.any { it.partnerUid == "uid_khaled" && it.partnerName == "خالد" && it.unreadCount == 1 })
    assertTrue(threads.any { it.partnerUid == "uid_omar" && it.partnerName == "عمر" && it.unreadCount == 1 })

    // Sara opens chat on her own card -> auto-selects first unread partner and marks them read (badge drops to 1)
    saraVm.openChatModal(saraAd)
    val firstPartner = saraVm.uiState.value.selectedChatPartnerUid!!
    assertEquals(1, saraVm.uiState.value.unreadSendersCountByAdId[saraAd.id])
    assertEquals(1, saraVm.uiState.value.chatMessagesByAdId[saraAd.id]?.size)

    // Switching to the second partner isolates their messages and clears remaining unread badge
    val secondPartner = if (firstPartner == "uid_khaled") "uid_omar" else "uid_khaled"
    saraVm.selectChatPartner(secondPartner)
    assertEquals(secondPartner, saraVm.uiState.value.selectedChatPartnerUid)
    assertNull(saraVm.uiState.value.unreadSendersCountByAdId[saraAd.id])
    val secondMsgs = saraVm.uiState.value.chatMessagesByAdId[saraAd.id].orEmpty()
    assertEquals(1, secondMsgs.size)

    // Sara replies to second partner -> reply only appears in second partner's thread
    saraVm.sendChatMessage(saraAd.id, "أهلاً بك!")
    assertEquals(2, saraVm.uiState.value.chatMessagesByAdId[saraAd.id]?.size)

    // Sara blocks second partner -> prevents both from sending
    saraVm.toggleBlockActiveChatPartner()
    assertTrue(secondPartner in saraVm.uiState.value.blockedUserUids)
    saraVm.sendChatMessage(saraAd.id, "رسالة أثناء الحظر")
    assertNotNull(saraVm.uiState.value.chatErrorMessage)

    // Unblock re-enables messaging
    saraVm.toggleBlockActiveChatPartner()
    assertFalse(secondPartner in saraVm.uiState.value.blockedUserUids)

    // Delete active thread removes only secondPartner and switches back to firstPartner
    saraVm.deleteActiveChatThread()
    val remainingThreads = saraVm.uiState.value.chatThreadsByAdId[saraAd.id].orEmpty()
    assertEquals(1, remainingThreads.size)
    assertEquals(firstPartner, remainingThreads.first().partnerUid)
    assertEquals(firstPartner, saraVm.uiState.value.selectedChatPartnerUid)
    saraVm.closeChatModal()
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

internal class InMemoryAdminControlRepository(
  var callerIsAdmin: Boolean = true,
) : AdminControlRepository {
  var publishedHeader: HeaderDesignConfig = HeaderDesignConfig.Default
  var draftHeader: HeaderDesignConfig? = null
  var previousHeader: HeaderDesignConfig? = null

  var publishedTicker: TickerConfig = TickerConfig.Default
  var draftTicker: TickerConfig? = null
  var previousTicker: TickerConfig? = null

  var publishedCardPolicy: com.example.header.CardPolicyConfig = com.example.header.CardPolicyConfig.Default

  val uploadedAssets = mutableMapOf<String, ByteArray>()

  private fun requireAdmin() {
    if (!callerIsAdmin) throw SecurityException("RLS PERMISSION_DENIED: admin only")
  }

  override suspend fun fetchPublishedDesign(): Result<PublishedAppDesign> =
    Result.success(
      PublishedAppDesign(
        header = publishedHeader,
        ticker = publishedTicker,
        cardPolicy = publishedCardPolicy,
      ),
    )

  override suspend fun fetchAdminWorkspace(): Result<AdminDesignWorkspace> =
    runCatching {
      requireAdmin()
      AdminDesignWorkspace(
        publishedHeader = publishedHeader,
        draftHeader = draftHeader,
        previousHeader = previousHeader,
        publishedTicker = publishedTicker,
        draftTicker = draftTicker,
        previousTicker = previousTicker,
        publishedCardPolicy = publishedCardPolicy,
      )
    }

  override suspend fun publishCardPolicy(
    policy: com.example.header.CardPolicyConfig,
  ): Result<com.example.header.CardPolicyConfig> =
    runCatching {
      requireAdmin()
      val next = policy.sanitized().copy(version = maxOf(publishedCardPolicy.version, policy.version) + 1)
      publishedCardPolicy = next
      next
    }

  override suspend fun saveHeaderDraft(config: HeaderDesignConfig): Result<HeaderDesignConfig> =
    runCatching {
      requireAdmin()
      val saved = config.sanitized().copy(updatedByUid = "admin_1")
      draftHeader = saved
      saved
    }

  override suspend fun publishHeader(
    config: HeaderDesignConfig,
    previousPublished: HeaderDesignConfig,
  ): Result<HeaderDesignConfig> =
    runCatching {
      requireAdmin()
      previousHeader = publishedHeader
      val nextVersion = maxOf(publishedHeader.version, config.version) + 1
      val published = config.sanitized().copy(version = nextVersion, updatedByUid = "admin_1")
      publishedHeader = published
      draftHeader = published
      published
    }

  override suspend fun restorePreviousHeader(): Result<HeaderDesignConfig> =
    runCatching {
      requireAdmin()
      val prev = previousHeader ?: error("لا توجد نسخة سابقة")
      val restored = prev.copy(version = publishedHeader.version + 1, updatedByUid = "admin_1")
      publishedHeader = restored
      draftHeader = restored
      restored
    }

  override suspend fun saveTickerDraft(config: TickerConfig): Result<TickerConfig> =
    runCatching {
      requireAdmin()
      val saved = config.sanitized().copy(updatedByUid = "admin_1")
      draftTicker = saved
      saved
    }

  override suspend fun publishTicker(
    config: TickerConfig,
    previousPublished: TickerConfig,
  ): Result<TickerConfig> =
    runCatching {
      requireAdmin()
      previousTicker = publishedTicker
      val nextVersion = maxOf(publishedTicker.version, config.version) + 1
      val published = config.sanitized().copy(version = nextVersion, updatedByUid = "admin_1")
      publishedTicker = published
      draftTicker = published
      published
    }

  override suspend fun restorePreviousTicker(): Result<TickerConfig> =
    runCatching {
      requireAdmin()
      val prev = previousTicker ?: error("لا توجد نسخة سابقة")
      val restored = prev.copy(version = publishedTicker.version + 1, updatedByUid = "admin_1")
      publishedTicker = restored
      draftTicker = restored
      restored
    }

  override suspend fun uploadAdminImageBytes(
    folder: String,
    extension: String,
    bytes: ByteArray,
    contentType: String,
  ): Result<UploadedAssetResult> =
    runCatching {
      requireAdmin()
      val path = "admin/$folder/${UUID.randomUUID()}.$extension"
      uploadedAssets[path] = bytes
      UploadedAssetResult(
        storagePath = path,
        publicHttpsUrl = "https://example.supabase.co/storage/v1/object/public/public-assets/$path",
      )
    }

  override suspend fun saveApprovedSmartFrame(
    analysis: FrameAnalysisResult,
    frameConfig: SmartFrameConfig,
  ): Result<SmartFrameConfig> =
    runCatching {
      requireAdmin()
      val processed = analysis.processedPngBytes ?: error("Missing processed frame")
      val orig = uploadAdminImageBytes("frames", "png", analysis.originalPngBytes, "image/png").getOrThrow()
      val proc = uploadAdminImageBytes("frames", "png", processed, "image/png").getOrThrow()
      frameConfig.copy(
        enabled = true,
        assetId = "asset_${UUID.randomUUID()}",
        originalFramePath = orig.storagePath,
        originalFrameUrl = orig.publicHttpsUrl,
        processedFramePath = proc.storagePath,
        processedFrameUrl = proc.publicHttpsUrl,
        detectedPart = analysis.detectedPart,
        nineSliceInsets = analysis.nineSliceInsets,
      ).sanitized()
    }
}

internal class InMemoryAdminAdsRepository(
  initialAds: List<AdvertiserAd> = emptyList(),
  var callerIsAdmin: Boolean = true,
) : AdsCloudRepository by FakeAdsCloudRepository(initialAds) {
  val allAds = initialAds.toMutableList()

  override suspend fun fetchAds(): Result<List<AdvertiserAd>> =
    Result.success(allAds.filter { it.isVisibleAt() }.sortedBy { it.displayOrder })

  override suspend fun fetchAllAdsForAdmin(): Result<List<AdvertiserAd>> =
    runCatching {
      if (!callerIsAdmin) throw SecurityException("RLS PERMISSION_DENIED")
      allAds.sortedBy { it.displayOrder }
    }

  override suspend fun adminSaveAd(
    editingAdId: String?,
    ownerUid: String,
    name: String,
    country: String,
    countryFlag: String,
    description: String,
    placement: AdPlacement,
    isActive: Boolean,
    isVerified: Boolean,
    displayOrder: Int,
    startsAtIso: String?,
    endsAtIso: String?,
    glowTheme: CardGlowTheme,
    frameStyle: CardFrameStyle,
    existingPhotoPath: String?,
    newLocalPhotoUri: String?,
    socialLinks: List<SocialLink>,
  ): Result<AdvertiserAd> =
    runCatching {
      if (!callerIsAdmin) throw SecurityException("RLS PERMISSION_DENIED")
      val id = editingAdId ?: "ad_${allAds.size + 1}"
      val ad =
        AdvertiserAd(
          id = id,
          ownerUid = ownerUid,
          name = name,
          country = country,
          countryFlag = countryFlag,
          isVerified = isVerified,
          glowTheme = glowTheme,
          frameStyle = frameStyle,
          photoPath = newLocalPhotoUri ?: existingPhotoPath,
          customPhotoUri = newLocalPhotoUri ?: existingPhotoPath,
          socialLinks = socialLinks,
          description = description,
          placement = placement,
          isActive = isActive,
          displayOrder = displayOrder,
          startsAtIso = startsAtIso,
          endsAtIso = endsAtIso,
        )
      val idx = allAds.indexOfFirst { it.id == id }
      if (idx >= 0) allAds[idx] = ad else allAds.add(ad)
      ad
    }

  override suspend fun adminDeleteAd(adId: String, photoPath: String?): Result<Unit> =
    runCatching {
      if (!callerIsAdmin) throw SecurityException("RLS PERMISSION_DENIED")
      allAds.removeAll { it.id == adId }
    }

  override suspend fun adminSetAdActive(adId: String, isActive: Boolean): Result<Unit> =
    runCatching {
      if (!callerIsAdmin) throw SecurityException("RLS PERMISSION_DENIED")
      val idx = allAds.indexOfFirst { it.id == adId }
      if (idx >= 0) allAds[idx] = allAds[idx].copy(isActive = isActive)
    }

  override suspend fun adminSetAdDisplayOrder(adId: String, displayOrder: Int): Result<Unit> =
    runCatching {
      if (!callerIsAdmin) throw SecurityException("RLS PERMISSION_DENIED")
      val idx = allAds.indexOfFirst { it.id == adId }
      if (idx >= 0) allAds[idx] = allAds[idx].copy(displayOrder = displayOrder)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdminControlCenterTest {
  private val testDispatcher = StandardTestDispatcher()

  private val adminSession =
    AuthUserSession(
      uid = "admin_main_uid",
      displayName = "الأدمن الرئيسي",
      email = "lgzal2027@gmail.com",
      emailVerified = true,
      isAdmin = true,
    )

  private val regularSession =
    AuthUserSession(
      uid = "regular_user_uid",
      displayName = "مستخدم عادي",
      email = "user@example.com",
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

  @Test
  fun regular_user_is_blocked_from_opening_control_center_and_all_admin_mutations() = runTest {
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = false)
    val adsRepo = InMemoryAdminAdsRepository(callerIsAdmin = false)
    val vm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)
    vm.onSessionChanged(regularSession)
    advanceUntilIdle()

    assertFalse(vm.uiState.value.isAdmin)

    vm.openControlCenter(AdminSection.HEADER)
    advanceUntilIdle()
    assertFalse(vm.uiState.value.isControlCenterOpen)
    assertNotNull(vm.uiState.value.errorMessage)

    vm.updateDraftHeaderBase { it.copy(titleText = "اختراق") }
    vm.publishHeader()
    vm.updateDraftTicker { it.copy(enabled = false) }
    vm.publishTicker()
    advanceUntilIdle()

    assertEquals(HeaderDesignConfig.Default.base.titleText, adminRepo.publishedHeader.base.titleText)
    assertTrue(adminRepo.publishedTicker.enabled)

    // Backend repository RLS layer also rejects direct calls from non-admin
    assertTrue(adminRepo.saveHeaderDraft(HeaderDesignConfig.Default).isFailure)
    assertTrue(adminRepo.publishTicker(TickerConfig.Default, TickerConfig.Default).isFailure)
    assertTrue(adsRepo.adminDeleteAd("ad_1", null).isFailure)
  }

  @Test
  fun admin_edits_header_saves_draft_publishes_to_all_users_and_restores_previous_version() = runTest {
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
    val adsRepo = InMemoryAdminAdsRepository(callerIsAdmin = true)
    val adminVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)

    adminVm.onSessionChanged(adminSession)
    adminVm.openControlCenter(AdminSection.HEADER)
    advanceUntilIdle()
    assertTrue(adminVm.uiState.value.isControlCenterOpen)

    // Modify header: title, inner border, text badge, width, margins
    adminVm.updateDraftHeaderBase { it.copy(titleText = "تعارف VIP", fontSizeSp = 22f, borderColorHex = "#F59E0B") }
    adminVm.updateDraftHeader {
      it.copy(
        widthPercent = 94f,
        innerBorderEnabled = true,
        innerBorderColorHex = "#22D3EE",
        textBadgeEnabled = true,
        textBadgeBgColorHex = "#191336",
      )
    }

    adminVm.saveHeaderDraft()
    advanceUntilIdle()
    assertEquals("تعارف VIP", adminRepo.draftHeader?.base?.titleText)
    // Not published yet
    assertEquals("تعارف", adminRepo.publishedHeader.base.titleText)

    adminVm.publishHeader()
    advanceUntilIdle()
    assertEquals("تعارف VIP", adminRepo.publishedHeader.base.titleText)
    assertEquals(2, adminRepo.publishedHeader.version)
    assertTrue(adminVm.uiState.value.hasPreviousHeaderBackup)

    // Verify regular user immediately receives published header design
    val userVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)
    userVm.onSessionChanged(regularSession)
    advanceUntilIdle()
    assertEquals("تعارف VIP", userVm.uiState.value.publishedHeader.base.titleText)
    assertEquals(94f, userVm.uiState.value.publishedHeader.widthPercent)
    assertTrue(userVm.uiState.value.publishedHeader.innerBorderEnabled)
    assertTrue(userVm.uiState.value.publishedHeader.textBadgeEnabled)

    // Verify settings persist after sign-out and sign back in
    adminVm.onSessionChanged(null)
    advanceUntilIdle()
    assertEquals("تعارف VIP", adminVm.uiState.value.publishedHeader.base.titleText)

    adminVm.onSessionChanged(adminSession)
    advanceUntilIdle()
    assertEquals("تعارف VIP", adminVm.uiState.value.publishedHeader.base.titleText)

    // Restore previous version
    adminVm.restorePreviousHeader()
    advanceUntilIdle()
    assertEquals("تعارف", adminRepo.publishedHeader.base.titleText)
    assertEquals(3, adminRepo.publishedHeader.version)
  }

  @Test
  fun admin_edits_ticker_messages_style_and_publishes_with_persistence_for_all_users() = runTest {
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
    val adsRepo = InMemoryAdminAdsRepository(callerIsAdmin = true)
    val vm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)

    vm.onSessionChanged(adminSession)
    vm.openControlCenter(AdminSection.TICKER)
    advanceUntilIdle()

    vm.addTickerMessage("إعلان إداري جديد للجميع", durationSeconds = 8)
    vm.updateDraftTicker {
      it.copy(
        displayMode = TickerDisplayMode.TIMED_ROTATION,
        direction = TickerDirection.LTR,
        speedDpPerSec = 64f,
        textColorHex = "#FDE047",
        borderColorHex = "#EC4899",
        borderWidthDp = 2.5f,
        heightDp = 52f,
        glowEnabled = true,
      )
    }

    vm.saveTickerDraft()
    advanceUntilIdle()
    assertTrue(adminRepo.draftTicker!!.messages.any { it.text == "إعلان إداري جديد للجميع" })

    vm.publishTicker()
    advanceUntilIdle()
    assertEquals(2, adminRepo.publishedTicker.version)
    assertEquals("#FDE047", adminRepo.publishedTicker.textColorHex)
    assertEquals(TickerDirection.LTR, adminRepo.publishedTicker.direction)

    // Regular user sees the published ticker
    val userVm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)
    userVm.onSessionChanged(regularSession)
    advanceUntilIdle()
    assertTrue(userVm.uiState.value.publishedTicker.combinedText().contains("إعلان إداري جديد للجميع"))
    assertEquals("#EC4899", userVm.uiState.value.publishedTicker.borderColorHex)

    // Admin disables ticker and publishes
    vm.updateDraftTicker { it.copy(enabled = false) }
    vm.publishTicker()
    advanceUntilIdle()
    assertFalse(adminRepo.publishedTicker.enabled)

    // Restore previous ticker re-enables it
    vm.restorePreviousTicker()
    advanceUntilIdle()
    assertTrue(adminRepo.publishedTicker.enabled)
  }

  @Test
  fun admin_manages_ads_crud_placement_schedule_visibility_and_order() = runTest {
    val adminRepo = InMemoryAdminControlRepository(callerIsAdmin = true)
    val adsRepo = InMemoryAdminAdsRepository(callerIsAdmin = true)
    val vm = AdminControlViewModel(adminRepo, adsRepo, ioDispatcher = testDispatcher)

    vm.onSessionChanged(adminSession)
    vm.openControlCenter(AdminSection.ADS)
    advanceUntilIdle()

    // Create 2 ads
    vm.adminSaveAd(
      editingAdId = null,
      name = "عرض رمضان",
      country = "السعودية",
      countryFlag = "🇸🇦",
      countryDialCode = "+966",
      description = "إعلان مميز في الأعلى",
      placement = AdPlacement.TOP_FEATURED,
      isActive = true,
      isVerified = true,
      displayOrder = 1,
      startsAtIso = "2020-01-01",
      endsAtIso = "2099-12-31",
      glowTheme = CardGlowTheme.GOLD,
      frameStyle = CardFrameStyle.NEON_BOLD,
      existingPhotoPath = null,
      newLocalPhotoUri = null,
      whatsappNumberInput = "501234567",
      additionalLinks = listOf("instagram.com/ramadan_offer"),
    )
    advanceUntilIdle()

    vm.adminSaveAd(
      editingAdId = null,
      name = "إعلان ثانٍ",
      country = "الإمارات",
      countryFlag = "🇦🇪",
      countryDialCode = "+971",
      description = "إعلان عادي",
      placement = AdPlacement.FEED,
      isActive = true,
      isVerified = false,
      displayOrder = 0,
      startsAtIso = null,
      endsAtIso = null,
      glowTheme = CardGlowTheme.CYAN,
      frameStyle = CardFrameStyle.GLOW,
      existingPhotoPath = null,
      newLocalPhotoUri = null,
      whatsappNumberInput = "509876543",
      additionalLinks = emptyList(),
    )
    advanceUntilIdle()

    assertEquals(2, vm.uiState.value.adminAds.size)
    assertEquals("إعلان ثانٍ", vm.uiState.value.adminAds.first().name)

    // Reorder: move "عرض رمضان" up to position 0
    val ramadanAd = vm.uiState.value.adminAds.first { it.name == "عرض رمضان" }
    vm.adminMoveAdOrder(ramadanAd.id, moveUp = true)
    advanceUntilIdle()
    assertEquals("عرض رمضان", vm.uiState.value.adminAds.first().name)
    assertEquals(0, vm.uiState.value.adminAds.first().displayOrder)

    // Hide ad -> hidden from public fetchAds(), still visible in admin list
    vm.adminToggleAdActive(ramadanAd.id, active = false)
    advanceUntilIdle()
    val publicAds = adsRepo.fetchAds().getOrThrow()
    assertEquals(1, publicAds.size)
    assertFalse(publicAds.any { it.id == ramadanAd.id })
    assertEquals(2, vm.uiState.value.adminAds.size)

    // Edit ad and re-enable
    vm.adminSaveAd(
      editingAdId = ramadanAd.id,
      name = "عرض رمضان المحدث",
      country = "السعودية",
      countryFlag = "🇸🇦",
      countryDialCode = "+966",
      description = "محتوى محدث",
      placement = AdPlacement.BOTH,
      isActive = true,
      isVerified = true,
      displayOrder = 0,
      startsAtIso = "2020-01-01",
      endsAtIso = "2099-12-31",
      glowTheme = CardGlowTheme.GOLD,
      frameStyle = CardFrameStyle.DOUBLE,
      existingPhotoPath = null,
      newLocalPhotoUri = null,
      whatsappNumberInput = "501234567",
      additionalLinks = emptyList(),
    )
    advanceUntilIdle()
    assertEquals(2, adsRepo.fetchAds().getOrThrow().size)
    assertEquals("عرض رمضان المحدث", adsRepo.fetchAds().getOrThrow().first().name)

    // Delete ad
    val updatedRamadan = vm.uiState.value.adminAds.first { it.id == ramadanAd.id }
    vm.adminDeleteAd(updatedRamadan)
    advanceUntilIdle()
    assertEquals(1, vm.uiState.value.adminAds.size)
    assertEquals(1, adsRepo.fetchAds().getOrThrow().size)
  }
}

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

          override suspend fun sendChatMessage(
            adId: String,
            senderUid: String,
            recipientUid: String,
            body: String,
            senderName: String,
          ) = Result.failure<ChatMessageItem>(UnsupportedOperationException())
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
      adminVm.openControlCenter(com.example.header.AdminSection.ADS)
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
