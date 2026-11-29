package com.example

import com.example.auth.AuthUserSession
import com.example.header.HeaderConfig
import com.example.header.HeaderFontOption
import com.example.header.HeaderGradientDirection
import com.example.header.HeaderImageStyleExtractor
import com.example.header.HeaderPresets
import com.example.header.HeaderSettingsDataService
import com.example.header.HeaderSettingsViewModel
import com.example.header.HeaderTitleAlignment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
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

private class FakeHeaderSettingsDataService(
  var failPublishedStream: Boolean = false,
  var enforceAdminWrites: Boolean = true,
  var callerIsAdmin: Boolean = false,
) : HeaderSettingsDataService {
  val publishedFlow = MutableStateFlow<HeaderConfig?>(null)
  var storedDraft: HeaderConfig? = null
  var failDiscardDraft: Boolean = false
  var publishCalls = 0
  var saveDraftCalls = 0

  override fun observePublishedHeader(): Flow<HeaderConfig?> {
    if (failPublishedStream) {
      return flow { throw IllegalStateException("UNAVAILABLE: network offline") }
    }
    return publishedFlow
  }

  override suspend fun fetchDraftHeader(): Result<HeaderConfig?> {
    if (enforceAdminWrites && !callerIsAdmin) {
      return Result.failure(SecurityException("PERMISSION_DENIED"))
    }
    return Result.success(storedDraft)
  }

  override suspend fun saveDraftHeader(config: HeaderConfig): Result<HeaderConfig> {
    if (enforceAdminWrites && !callerIsAdmin) {
      return Result.failure(SecurityException("PERMISSION_DENIED"))
    }
    saveDraftCalls++
    val saved = config.sanitized().copy(updatedByUid = "admin_1")
    storedDraft = saved
    return Result.success(saved)
  }

  override suspend fun publishHeader(
    config: HeaderConfig,
    currentPublishedVersion: Int,
  ): Result<HeaderConfig> {
    if (enforceAdminWrites && !callerIsAdmin) {
      return Result.failure(SecurityException("PERMISSION_DENIED"))
    }
    publishCalls++
    val remoteVersion = publishedFlow.value?.version ?: 0
    val nextVersion = maxOf(currentPublishedVersion, remoteVersion, 0) + 1
    val published = config.sanitized().copy(version = nextVersion, updatedByUid = "admin_1")
    publishedFlow.value = published
    storedDraft = published
    return Result.success(published)
  }

  override suspend fun discardDraftHeader(): Result<Unit> {
    if (enforceAdminWrites && !callerIsAdmin) {
      return Result.failure(SecurityException("PERMISSION_DENIED"))
    }
    if (failDiscardDraft) {
      return Result.failure(IllegalStateException("فشل مسح المسودة"))
    }
    storedDraft = null
    return Result.success(Unit)
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HeaderSettingsViewModelTest {
  private val testDispatcher = StandardTestDispatcher()

  private val adminSession =
    AuthUserSession(
      uid = "admin_uid_1",
      displayName = "المدير",
      email = "admin@example.com",
      emailVerified = true,
      isAdmin = true,
    )

  private val regularUserSession =
    AuthUserSession(
      uid = "user_uid_2",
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
  fun presets_include_all_six_required_templates_and_do_not_auto_publish() = runTest {
    val presetIds = HeaderPresets.all.map { it.id }.toSet()
    assertTrue(
      presetIds.containsAll(
        setOf("glass", "dark_glow", "gradient", "bordered", "minimal", "custom_bg"),
      ),
    )

    val service = FakeHeaderSettingsDataService(callerIsAdmin = true)
    val adminVm = HeaderSettingsViewModel(service)
    adminVm.onSessionChanged(adminSession)
    adminVm.openAdminStudio()
    advanceUntilIdle()

    adminVm.applyPreset("dark_glow")
    assertEquals("dark_glow", adminVm.uiState.value.draftHeader.presetId)
    assertEquals("glass", adminVm.uiState.value.publishedHeader.presetId)
    assertTrue(adminVm.uiState.value.hasUnpublishedChanges)
    assertEquals(0, service.publishCalls)
  }

  @Test
  fun regular_user_cannot_open_admin_studio_or_modify_draft() = runTest {
    val service = FakeHeaderSettingsDataService(callerIsAdmin = false)
    val userVm = HeaderSettingsViewModel(service)
    userVm.onSessionChanged(regularUserSession)
    advanceUntilIdle()

    userVm.openAdminStudio()
    advanceUntilIdle()
    assertFalse(userVm.uiState.value.isStudioOpen)
    assertNotNull(userVm.uiState.value.errorMessage)

    userVm.updateDraft { it.copy(titleText = "اختراق") }
    userVm.saveDraft()
    userVm.publishDraft()
    advanceUntilIdle()

    assertEquals(HeaderConfig.DEFAULT_TITLE, userVm.uiState.value.draftHeader.titleText)
    assertEquals(0, service.saveDraftCalls)
    assertEquals(0, service.publishCalls)
  }

  @Test
  fun save_draft_keeps_published_unchanged_and_publish_syncs_to_other_user_instance() = runTest {
    val sharedService = FakeHeaderSettingsDataService(callerIsAdmin = true)
    val adminVm = HeaderSettingsViewModel(sharedService)
    val regularUserVm = HeaderSettingsViewModel(sharedService)

    adminVm.onSessionChanged(adminSession)
    regularUserVm.onSessionChanged(regularUserSession)
    advanceUntilIdle()

    adminVm.openAdminStudio()
    advanceUntilIdle()

    // Customize title, Arabic font, colors, shadow, stroke, gradient, and borders
    adminVm.updateDraft {
      it.copy(
        titleText = "تعارف النخبة",
        fontFamily = HeaderFontOption.TAJAWAL.key,
        fontWeight = 900,
        fontSizeSp = 22f,
        textColorHex = "#FFF3D6",
        textShadowEnabled = true,
        textShadowColorHex = "#000000",
        textShadowBlur = 8f,
        textStrokeEnabled = true,
        textStrokeColorHex = "#FFB703",
        textStrokeWidth = 2f,
        titleAlignment = HeaderTitleAlignment.CENTER.key,
        useGradient = true,
        gradientStartHex = "#5A189A",
        gradientEndHex = "#0077B6",
        gradientDirection = HeaderGradientDirection.DIAGONAL.key,
        borderColorHex = "#00E5FF",
        borderWidthDp = 2f,
      )
    }

    // 1. Save as draft -> must NOT affect regular user's published header
    adminVm.saveDraft()
    advanceUntilIdle()
    assertEquals(1, sharedService.saveDraftCalls)
    assertEquals(0, sharedService.publishCalls)
    assertEquals("تعارف النخبة", sharedService.storedDraft?.titleText)
    assertEquals(HeaderConfig.DEFAULT_TITLE, regularUserVm.uiState.value.publishedHeader.titleText)

    // 2. Publish -> updates published header and propagates to regular user immediately
    adminVm.publishDraft()
    advanceUntilIdle()
    assertEquals(1, sharedService.publishCalls)
    assertEquals("تعارف النخبة", adminVm.uiState.value.publishedHeader.titleText)
    assertEquals("تعارف النخبة", regularUserVm.uiState.value.publishedHeader.titleText)
    assertEquals(HeaderFontOption.TAJAWAL.key, regularUserVm.uiState.value.publishedHeader.fontFamily)
    assertTrue(regularUserVm.uiState.value.publishedHeader.textStrokeEnabled)
    assertTrue(regularUserVm.uiState.value.publishedHeader.useGradient)
    assertFalse(adminVm.uiState.value.hasUnpublishedChanges)
  }

  @Test
  fun revert_and_reset_default_work_without_unexpected_auto_publish() = runTest {
    val service = FakeHeaderSettingsDataService(callerIsAdmin = true)
    val adminVm = HeaderSettingsViewModel(service)
    adminVm.onSessionChanged(adminSession)
    adminVm.openAdminStudio()
    advanceUntilIdle()

    // Publish a custom header first
    adminVm.applyPreset("gradient")
    adminVm.updateDraft { it.copy(titleText = "تعارف برو") }
    adminVm.publishDraft()
    advanceUntilIdle()
    assertEquals("تعارف برو", adminVm.uiState.value.publishedHeader.titleText)

    // Make unpublished edits and revert
    adminVm.updateDraft { it.copy(titleText = "تعديل مؤقت") }
    assertTrue(adminVm.uiState.value.hasUnpublishedChanges)
    adminVm.revertUnpublishedChanges()
    advanceUntilIdle()
    assertEquals("تعارف برو", adminVm.uiState.value.draftHeader.titleText)
    assertFalse(adminVm.uiState.value.hasUnpublishedChanges)

    // Reset to default updates preview draft only (does not auto-publish)
    adminVm.resetDraftToDefault()
    assertEquals(HeaderConfig.DEFAULT_TITLE, adminVm.uiState.value.draftHeader.titleText)
    assertEquals("تعارف برو", adminVm.uiState.value.publishedHeader.titleText)
    assertTrue(adminVm.uiState.value.hasUnpublishedChanges)
  }

  @Test
  fun image_style_extractor_extracts_gradient_accent_and_high_contrast_text_from_pixels() = runTest {
    // Construct a 16x8 synthetic dark purple-to-cyan gradient image with a bright magenta accent strip
    val width = 16
    val height = 8
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
      for (x in 0 until width) {
        pixels[y * width + x] =
          when {
            y == 0 && x == width / 2 -> 0xFFFF00A8.toInt() // vibrant accent
            x < width / 2 -> 0xFF1A0B3B.toInt() // dark purple left
            else -> 0xFF005F8F.toInt() // deep cyan right
          }
      }
    }

    val extracted =
      HeaderImageStyleExtractor.extractFromPixels(
        pixels = pixels,
        width = width,
        height = height,
        currentConfig = HeaderConfig.Default.copy(titleText = "تعارف"),
      )

    assertEquals("image_inspired", extracted.config.presetId)
    assertEquals("تعارف", extracted.config.titleText)
    assertTrue("Distinct left/right halves should enable gradient", extracted.config.useGradient)
    assertEquals("#FFFFFF", extracted.config.textColorHex)
    assertTrue(extracted.sampledSwatchesHex.isNotEmpty())
    assertTrue(extracted.summaryAr.isNotBlank())

    // Admin can still manually fine-tune extracted properties in ViewModel
    val service = FakeHeaderSettingsDataService(callerIsAdmin = true)
    val adminVm = HeaderSettingsViewModel(service)
    adminVm.onSessionChanged(adminSession)
    adminVm.openAdminStudio()
    advanceUntilIdle()

    adminVm.applyExtractedDesign(extracted, "content://photo/1")
    assertEquals("image_inspired", adminVm.uiState.value.draftHeader.presetId)
    adminVm.updateDraft { it.copy(cornerRadiusDp = 24f) }
    assertEquals(24f, adminVm.uiState.value.draftHeader.cornerRadiusDp)
    assertNull(adminVm.uiState.value.errorMessage)
  }

  @Test
  fun offline_or_failed_firestore_stream_keeps_default_header_safely() = runTest {
    val failingService = FakeHeaderSettingsDataService(failPublishedStream = true)
    val userVm = HeaderSettingsViewModel(failingService)

    userVm.onSessionChanged(regularUserSession)
    advanceUntilIdle()

    assertEquals(HeaderConfig.Default, userVm.uiState.value.publishedHeader)
    assertFalse(userVm.uiState.value.isSyncingPublished)
  }

  @Test
  fun verified_bootstrap_admin_email_and_custom_claim_are_recognized_safely() {
    assertTrue(
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = "lgzal2027@gmail.com",
        emailVerified = true,
        hasAdminCustomClaim = false,
      ),
    )
    assertTrue(
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = "LGZAL2027@GMAIL.COM",
        emailVerified = true,
        hasAdminCustomClaim = false,
      ),
    )
    assertFalse(
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = "lgzal2027@gmail.com",
        emailVerified = false,
        hasAdminCustomClaim = false,
      ),
    )
    assertFalse(
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = "other@gmail.com",
        emailVerified = true,
        hasAdminCustomClaim = false,
      ),
    )
    assertTrue(
      com.example.auth.FirebaseAuthService.isVerifiedAdminIdentity(
        email = "other@gmail.com",
        emailVerified = true,
        hasAdminCustomClaim = true,
      ),
    )
  }

  @Test
  fun revert_unpublished_changes_surfaces_error_when_discard_draft_fails() = runTest {
    val service = FakeHeaderSettingsDataService(callerIsAdmin = true)
    val adminVm = HeaderSettingsViewModel(service)
    adminVm.onSessionChanged(adminSession)
    adminVm.openAdminStudio()
    advanceUntilIdle()

    adminVm.updateDraft { it.copy(titleText = "مسودة مؤقتة") }
    assertTrue(adminVm.uiState.value.hasUnpublishedChanges)

    service.failDiscardDraft = true
    adminVm.revertUnpublishedChanges()
    advanceUntilIdle()

    assertNotNull(adminVm.uiState.value.errorMessage)
    assertNull(adminVm.uiState.value.statusMessage)
    assertEquals("مسودة مؤقتة", adminVm.uiState.value.draftHeader.titleText)
  }

  @Test
  fun header_config_sanitizes_non_finite_floats_and_narrow_images_preserve_color() {
    val broken =
      HeaderConfig.Default.copy(
        fontSizeSp = Float.NaN,
        backgroundAlpha = Float.POSITIVE_INFINITY,
        cornerRadiusDp = Float.NEGATIVE_INFINITY,
      ).sanitized()
    assertEquals(HeaderConfig.Default.fontSizeSp, broken.fontSizeSp)
    assertEquals(HeaderConfig.Default.backgroundAlpha, broken.backgroundAlpha)
    assertEquals(HeaderConfig.Default.cornerRadiusDp, broken.cornerRadiusDp)

    val singlePixel = intArrayOf(0xFF336699.toInt())
    val extracted =
      HeaderImageStyleExtractor.extractFromPixels(
        pixels = singlePixel,
        width = 1,
        height = 1,
        currentConfig = HeaderConfig.Default,
      )
    assertFalse("Single uniform pixel should not fabricate a black gradient", extracted.config.useGradient)
    assertEquals("#336699", extracted.config.backgroundColorHex)
  }
}
