package com.example

import com.example.admin.AdminControlRepository
import com.example.admin.AdminControlViewModel
import com.example.admin.AdminDesignWorkspace
import com.example.admin.AdminSection
import com.example.admin.FrameAnalysisResult
import com.example.admin.FramePartType
import com.example.admin.HeaderDesignConfig
import com.example.admin.NineSliceInsets
import com.example.admin.PublishedAppDesign
import com.example.admin.SmartFrameConfig
import com.example.admin.TickerConfig
import com.example.admin.TickerDirection
import com.example.admin.TickerDisplayMode
import com.example.admin.UploadedAssetResult
import com.example.auth.AuthUserSession
import com.example.data.AdsCloudRepository
import com.example.model.AdPlacement
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.SocialLink
import com.example.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.util.UUID

internal class InMemoryAdminControlRepository(
  var callerIsAdmin: Boolean = true,
) : AdminControlRepository {
  var publishedHeader: HeaderDesignConfig = HeaderDesignConfig.Default
  var draftHeader: HeaderDesignConfig? = null
  var previousHeader: HeaderDesignConfig? = null

  var publishedTicker: TickerConfig = TickerConfig.Default
  var draftTicker: TickerConfig? = null
  var previousTicker: TickerConfig? = null

  var publishedCardPolicy: com.example.admin.CardPolicyConfig = com.example.admin.CardPolicyConfig.Default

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
    policy: com.example.admin.CardPolicyConfig,
  ): Result<com.example.admin.CardPolicyConfig> =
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
