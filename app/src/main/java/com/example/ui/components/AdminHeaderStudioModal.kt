package com.example.ui.components

import com.example.ui.theme.TarfIcons
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.header.HeaderConfig
import com.example.header.HeaderSettingsUiState
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextFieldColors
import com.example.header.AdminControlUiState
import com.example.header.AdminSection
import com.example.header.CardPolicyConfig
import com.example.header.HeaderDesignConfig
import com.example.header.SmartFrameConfig
import com.example.header.TickerConfig
import com.example.model.AdPlacement
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.header.HeaderVerticalAlignment
import java.util.Locale
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.graphics.asImageBitmap
import com.example.ui.theme.EmeraldFrameMid

private enum class HeaderStudioTab(val labelAr: String, val tag: String) {
  PRESETS("النماذج", "header_tab_presets"),
  IMAGE("محاكاة صورة", "header_tab_image"),
  TYPOGRAPHY("الاسم والخط", "header_tab_typography"),
  BACKGROUND("الخلفية", "header_tab_background"),
}

@Composable
fun AdminHeaderStudioModal(
  uiState: HeaderSettingsUiState,
  onDismiss: () -> Unit,
  onSelectPreset: (String) -> Unit,
  onUpdateDraft: ((HeaderConfig) -> HeaderConfig) -> Unit,
  onAnalyzeImage: (Uri) -> Unit,
  onClearReferenceImage: () -> Unit,
  onSaveDraft: () -> Unit,
  onPublish: () -> Unit,
  onResetToDefault: () -> Unit,
  onRevertUnpublished: () -> Unit,
) {
  var activeTab by remember { mutableStateOf(HeaderStudioTab.PRESETS) }

  // Zero-permission Android Photo Picker (Google Play compliant)
  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        onAnalyzeImage(uri)
      }
    }

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = Color.White,
      unfocusedTextColor = Color.White,
      focusedBorderColor = CyanFrameStart,
      unfocusedBorderColor = GlassBorder,
      focusedLabelColor = CyanFrameStart,
      unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
      cursorColor = CyanFrameStart,
    )

  Dialog(
    onDismissRequest = {},
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
      ),
  ) {
    Box(
      modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MidnightBottom,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .imePadding()
              .padding(horizontal = 16.dp)
              .padding(top = 12.dp, bottom = 18.dp)
              .testTag("admin_header_studio_modal"),
        ) {
      // Top title row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = TarfIcons.Tune,
            contentDescription = null,
            tint = CyanFrameStart,
            modifier = Modifier.size(22.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "إعدادات الترويسة",
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
              ),
          )
        }
        IconButton(
          onClick = onDismiss,
          enabled = !uiState.isBusy,
          modifier = Modifier.testTag("close_header_studio_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق إعدادات الترويسة",
            tint = Color.White.copy(alpha = 0.78f),
          )
        }
      }

      // Live WYSIWYG preview card (exact same HeaderCard composable)
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "معاينة مباشرة (الإصدار المنشور: v${uiState.publishedHeader.version})",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.78f),
          )
          Box(
            modifier =
              Modifier
                .clip(CircleShape)
                .background(
                  if (uiState.hasUnpublishedChanges) {
                    WarmAmber.copy(alpha = 0.2f)
                  } else {
                    CyanFrameStart.copy(alpha = 0.18f)
                  },
                )
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("header_draft_status_badge"),
          ) {
            Text(
              text = if (uiState.hasUnpublishedChanges) "تعديلات غير منشورة" else "مطابق للمنشور",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (uiState.hasUnpublishedChanges) WarmAmber else CyanFrameStart,
            )
          }
        }

        HeaderCard(
          onRefreshClick = {},
          isRefreshing = false,
          isSignedIn = true,
          onAccountClick = {},
          headerConfig = uiState.draftHeader,
          modifier = Modifier.testTag("header_live_preview"),
        )
      }

      if (uiState.statusMessage != null) {
        Spacer(modifier = Modifier.height(8.dp))
        StatusBanner(
          text = uiState.statusMessage,
          isError = false,
          testTag = "header_studio_status_banner",
        )
      }

      if (uiState.errorMessage != null) {
        Spacer(modifier = Modifier.height(8.dp))
        StatusBanner(
          text = uiState.errorMessage,
          isError = true,
          testTag = "header_studio_error_banner",
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 4-tab switcher
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        HeaderStudioTab.entries.forEach { tab ->
          val selected = activeTab == tab
          Box(
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
                .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(12.dp))
                .clickable(role = Role.Tab) { activeTab = tab }
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .testTag(tab.tag),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = tab.labelAr,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.78f),
              maxLines = 1,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Scrollable editor controls
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 320.dp)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
      ) {
        when (activeTab) {
          HeaderStudioTab.PRESETS ->
            PresetsTabContent(
              activePresetId = uiState.draftHeader.presetId,
              isBusy = uiState.isBusy,
              onSelectPreset = onSelectPreset,
            )

          HeaderStudioTab.IMAGE ->
            ImageSimulationTabContent(
              referenceImageUri = uiState.referenceImageUri,
              extractedSwatches = uiState.extractedSwatches,
              extractionSummary = uiState.extractionSummary,
              isBusy = uiState.isBusy,
              onPickReferenceImage = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
              },
              onClearReferenceImage = onClearReferenceImage,
              onApplySwatchToBackground = { hex ->
                onUpdateDraft { it.copy(useGradient = false, backgroundColorHex = hex) }
              },
              onApplySwatchToBorder = { hex ->
                onUpdateDraft { it.copy(borderColorHex = hex, glowColorHex = hex) }
              },
            )

          HeaderStudioTab.TYPOGRAPHY ->
            TypographyTabContent(
              config = uiState.draftHeader,
              fieldColors = fieldColors,
              onUpdate = onUpdateDraft,
            )

          HeaderStudioTab.BACKGROUND ->
            BackgroundSurfaceTabContent(
              config = uiState.draftHeader,
              fieldColors = fieldColors,
              onUpdate = onUpdateDraft,
            )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Primary actions: Publish + Save Draft
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1.2f)
              .heightIn(min = 48.dp)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onPublish)
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("publish_header_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (uiState.isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              color = Color.White,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = TarfIcons.Publish,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "اعتماد ونشر",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
          }
        }

        Row(
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(CircleShape)
              .background(WarmAmber.copy(alpha = 0.16f))
              .border(1.dp, WarmAmber.copy(alpha = 0.55f), CircleShape)
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onSaveDraft)
              .padding(horizontal = 10.dp, vertical = 10.dp)
              .testTag("save_draft_header_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = TarfIcons.Save,
            contentDescription = null,
            tint = WarmAmber,
            modifier = Modifier.size(17.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "حفظ كمسودة",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = WarmAmber,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Secondary actions: Revert unpublished + Reset to default
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(GlassSurface)
              .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onRevertUnpublished)
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("revert_header_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = TarfIcons.Undo,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "التراجع عن التغييرات",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White.copy(alpha = 0.85f),
          )
        }

        Row(
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(VibrantPink.copy(alpha = 0.14f))
              .border(1.dp, VibrantPink.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onResetToDefault)
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("reset_default_header_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = TarfIcons.Restore,
            contentDescription = null,
            tint = VibrantPink,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = "استعادة الافتراضي",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = VibrantPink,
          )
            }
          }
        }
      }
    }
  }
}

@Composable
fun AdminControlCenterModal(
  uiState: AdminControlUiState,
  onDismiss: () -> Unit,
  onSelectSection: (AdminSection) -> Unit,
  // Header callbacks
  onSelectHeaderPreset: (String) -> Unit,
  onUpdateHeaderDesign: ((HeaderDesignConfig) -> HeaderDesignConfig) -> Unit,
  onUpdateHeaderBase: ((HeaderConfig) -> HeaderConfig) -> Unit,
  onAnalyzeHeaderRefImage: (Uri) -> Unit,
  onUploadHeaderBgImage: (Uri) -> Unit,
  onClearHeaderBgImage: () -> Unit,
  onSaveHeaderDraft: () -> Unit,
  onPublishHeader: () -> Unit,
  onRevertHeader: () -> Unit,
  onRestorePreviousHeader: () -> Unit,
  onResetHeaderDefault: () -> Unit,
  // Smart Frame callbacks
  onPickSmartFrame: (Uri) -> Unit,
  onUpdateSmartFrameDescription: (String) -> Unit,
  onReanalyzeSmartFrame: () -> Unit,
  onUpdateSmartFrame: ((SmartFrameConfig) -> SmartFrameConfig) -> Unit,
  onApproveSmartFrame: () -> Unit,
  onRemoveSmartFrame: () -> Unit,
  // Ticker callbacks
  onUpdateTicker: ((TickerConfig) -> TickerConfig) -> Unit,
  onAddTickerMessage: (String, Int) -> Unit,
  onUpdateTickerMessage: (String, String, Int, Boolean) -> Unit,
  onRemoveTickerMessage: (String) -> Unit,
  onMoveTickerMessage: (String, Boolean) -> Unit,
  onUploadTickerBgImage: (Uri) -> Unit,
  onClearTickerBgImage: () -> Unit,
  onSaveTickerDraft: () -> Unit,
  onPublishTicker: () -> Unit,
  onRevertTicker: () -> Unit,
  onRestorePreviousTicker: () -> Unit,
  onResetTickerDefault: () -> Unit,
  // Ads callbacks
  onRefreshAdminAds: () -> Unit,
  onSaveAdminAd: (
    editingAdId: String?,
    name: String,
    country: String,
    countryFlag: String,
    countryDialCode: String,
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
    whatsappNumberInput: String,
    additionalLinks: List<String>,
    onSuccess: () -> Unit,
  ) -> Unit,
  onToggleAdActive: (String, Boolean) -> Unit,
  onMoveAdOrder: (String, Boolean) -> Unit,
  onDeleteAd: (AdvertiserAd) -> Unit,
  // Card Policy callbacks (admin-approved default frame & extra social platforms)
  onUpdateCardPolicy: ((CardPolicyConfig) -> CardPolicyConfig) -> Unit = {},
  onAddExtraSocialPlatform: (String, String) -> Unit = { _, _ -> },
  onRemoveExtraSocialPlatform: (String) -> Unit = {},
  onPublishCardPolicy: () -> Unit = {},
) {
  if (!uiState.isAdmin) return

  val isBusyNow = uiState.isBusy || uiState.isUploadingAsset

  val fieldColors =
    OutlinedTextFieldDefaults.colors(
      focusedTextColor = Color.White,
      unfocusedTextColor = Color.White,
      focusedBorderColor = CyanFrameStart,
      unfocusedBorderColor = GlassBorder,
      focusedLabelColor = CyanFrameStart,
      unfocusedLabelColor = Color.White.copy(alpha = 0.65f),
      cursorColor = CyanFrameStart,
    )

  Dialog(
    onDismissRequest = {},
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = false,
        dismissOnClickOutside = false,
      ),
  ) {
    Box(
      modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
      contentAlignment = Alignment.BottomCenter,
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MidnightBottom,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
      ) {
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .fillMaxHeight(0.92f)
              .navigationBarsPadding()
              .imePadding()
              .padding(horizontal = 16.dp)
              .padding(top = 12.dp, bottom = 16.dp)
              .testTag("admin_control_center_modal"),
        ) {
      // Top Title Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = TarfIcons.AdminPanelSettings,
            contentDescription = null,
            tint = WarmAmber,
            modifier = Modifier.size(24.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Column {
            Text(
              text = "لوحة تحكم الأدمن",
              style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
              color = Color.White,
            )
            Text(
              text = "تحكم شامل ومتصل بـ Supabase لجميع المستخدمين",
              style = MaterialTheme.typography.labelSmall,
              color = CyanFrameStart.copy(alpha = 0.85f),
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          enabled = !isBusyNow,
          modifier = Modifier.testTag("close_admin_control_center_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = "إغلاق لوحة التحكم",
            tint = Color.White.copy(alpha = 0.8f),
          )
        }
      }

      if (uiState.statusMessage != null) {
        Spacer(modifier = Modifier.height(6.dp))
        StatusBanner(
          text = uiState.statusMessage,
          isError = false,
          testTag = "admin_control_status_banner",
        )
      }

      if (uiState.errorMessage != null) {
        Spacer(modifier = Modifier.height(6.dp))
        StatusBanner(
          text = uiState.errorMessage,
          isError = true,
          testTag = "admin_control_error_banner",
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      // 4 Main Admin Sections Switcher
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AdminSection.entries.forEach { section ->
          val selected = uiState.activeSection == section
          Box(
            modifier =
              Modifier
                .weight(1f)
                .heightIn(min = 42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) WarmAmber.copy(alpha = 0.22f) else GlassSurface)
                .border(1.dp, if (selected) WarmAmber else GlassBorder, RoundedCornerShape(12.dp))
                .clickable(role = Role.Tab) { onSelectSection(section) }
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .testTag(section.tag),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = section.labelAr,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
              color = if (selected) WarmAmber else Color.White.copy(alpha = 0.8f),
              maxLines = 1,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Scrollable Active Section Body
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
      ) {
        when (uiState.activeSection) {
          AdminSection.HEADER ->
            AdminHeaderControlSection(
              uiState = uiState,
              fieldColors = fieldColors,
              onSelectPreset = onSelectHeaderPreset,
              onUpdateDesign = onUpdateHeaderDesign,
              onUpdateBase = onUpdateHeaderBase,
              onAnalyzeReferenceImage = onAnalyzeHeaderRefImage,
              onUploadBackgroundImage = onUploadHeaderBgImage,
              onClearBackgroundImage = onClearHeaderBgImage,
              onSaveDraft = onSaveHeaderDraft,
              onPublish = onPublishHeader,
              onRevert = onRevertHeader,
              onRestorePrevious = onRestorePreviousHeader,
              onResetDefault = onResetHeaderDefault,
            )

          AdminSection.SMART_FRAME ->
            AdminSmartFrameSection(
              uiState = uiState,
              fieldColors = fieldColors,
              onPickFrameImage = onPickSmartFrame,
              onUpdateDescription = onUpdateSmartFrameDescription,
              onReanalyze = onReanalyzeSmartFrame,
              onUpdateSmartFrame = onUpdateSmartFrame,
              onApproveFrame = onApproveSmartFrame,
              onRemoveFrame = onRemoveSmartFrame,
              onPublishHeader = onPublishHeader,
            )

          AdminSection.TICKER ->
            AdminTickerControlSection(
              uiState = uiState,
              fieldColors = fieldColors,
              onUpdateTicker = onUpdateTicker,
              onAddMessage = onAddTickerMessage,
              onUpdateMessage = onUpdateTickerMessage,
              onRemoveMessage = onRemoveTickerMessage,
              onMoveMessage = onMoveTickerMessage,
              onUploadBackgroundImage = onUploadTickerBgImage,
              onClearBackgroundImage = onClearTickerBgImage,
              onSaveDraft = onSaveTickerDraft,
              onPublish = onPublishTicker,
              onRevert = onRevertTicker,
              onRestorePrevious = onRestorePreviousTicker,
              onResetDefault = onResetTickerDefault,
            )

          AdminSection.ADS ->
            AdminAdsControlSection(
              uiState = uiState,
              fieldColors = fieldColors,
              onRefreshAds = onRefreshAdminAds,
              onSaveAd = onSaveAdminAd,
              onToggleAdActive = onToggleAdActive,
              onMoveAdOrder = onMoveAdOrder,
              onDeleteAd = onDeleteAd,
              onUpdateCardPolicy = onUpdateCardPolicy,
              onAddExtraSocialPlatform = onAddExtraSocialPlatform,
              onRemoveExtraSocialPlatform = onRemoveExtraSocialPlatform,
              onPublishCardPolicy = onPublishCardPolicy,
            )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun SectionCard(
  title: String,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = CyanFrameStart,
    )
    content()
  }
}

@Composable
internal fun LabeledSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
      Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = WarmAmber)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors =
        SliderDefaults.colors(
          thumbColor = CyanFrameStart,
          activeTrackColor = CyanFrameStart,
          inactiveTrackColor = GlassBorder,
        ),
    )
  }
}

@Composable
internal fun HexColorPickerRow(
  label: String,
  currentHex: String,
  fieldColors: TextFieldColors,
  onColorSelected: (String) -> Unit,
) {
  ColorPickerRow(
    label = label,
    selectedHex = currentHex,
    fieldColors = fieldColors,
    onSelectHex = onColorSelected,
  )
}

private enum class HeaderSubTab(val labelAr: String, val tag: String) {
  PRESETS("النماذج والمحاكاة", "admin_header_sub_presets"),
  TYPOGRAPHY("النص والموضع", "admin_header_sub_typo"),
  SURFACE("الخلفية والبراويز", "admin_header_sub_surface"),
  DIMENSIONS("الأبعاد والهوامش", "admin_header_sub_dims"),
}

@Composable
internal fun AdminHeaderControlSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onSelectPreset: (String) -> Unit,
  onUpdateDesign: ((HeaderDesignConfig) -> HeaderDesignConfig) -> Unit,
  onUpdateBase: ((HeaderConfig) -> HeaderConfig) -> Unit,
  onAnalyzeReferenceImage: (Uri) -> Unit,
  onUploadBackgroundImage: (Uri) -> Unit,
  onClearBackgroundImage: () -> Unit,
  onSaveDraft: () -> Unit,
  onPublish: () -> Unit,
  onRevert: () -> Unit,
  onRestorePrevious: () -> Unit,
  onResetDefault: () -> Unit,
) {
  var activeSubTab by remember { mutableStateOf(HeaderSubTab.PRESETS) }

  val refImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onAnalyzeReferenceImage(uri)
    }
  val bgImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onUploadBackgroundImage(uri)
    }

  val draft = uiState.draftHeader

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Live Header WYSIWYG Preview
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.Black.copy(alpha = 0.35f))
          .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
          .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "معاينة الترويسة المباشرة (v${uiState.publishedHeader.version})",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.78f),
        )
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(
                if (uiState.hasUnpublishedHeaderChanges) WarmAmber.copy(alpha = 0.2f)
                else CyanFrameStart.copy(alpha = 0.18f),
              )
              .padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
          Text(
            text = if (uiState.hasUnpublishedHeaderChanges) "تعديلات غير منشورة" else "مطابق للمنشور",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (uiState.hasUnpublishedHeaderChanges) WarmAmber else CyanFrameStart,
          )
        }
      }

      HeaderCard(
        onRefreshClick = {},
        isRefreshing = false,
        isSignedIn = true,
        onAccountClick = {},
        designConfig = draft,
        previewFrameBytes = uiState.pendingFrameAnalysis?.processedPngBytes,
        modifier = Modifier.testTag("admin_header_live_preview"),
      )
    }

    // Sub-tab switcher
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      HeaderSubTab.entries.forEach { tab ->
        val selected = activeSubTab == tab
        Box(
          modifier =
            Modifier
              .weight(1f)
              .heightIn(min = 38.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(10.dp))
              .clickable(role = Role.Tab) { activeSubTab = tab }
              .padding(horizontal = 4.dp, vertical = 6.dp)
              .testTag(tab.tag),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = tab.labelAr,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
            color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.78f),
            maxLines = 1,
          )
        }
      }
    }

    when (activeSubTab) {
      HeaderSubTab.PRESETS -> {
        PresetsTabContent(
          activePresetId = draft.base.presetId,
          isBusy = uiState.isBusy,
          onSelectPreset = onSelectPreset,
        )
        Spacer(modifier = Modifier.height(4.dp))
        ImageSimulationTabContent(
          referenceImageUri = uiState.headerReferenceImageUri,
          extractedSwatches = uiState.headerExtractedSwatches,
          extractionSummary = uiState.headerExtractionSummary,
          isBusy = uiState.isBusy,
          onPickReferenceImage = {
            refImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          onClearReferenceImage = {},
          onApplySwatchToBackground = { hex ->
            onUpdateBase { it.copy(useGradient = false, backgroundColorHex = hex) }
          },
          onApplySwatchToBorder = { hex ->
            onUpdateBase { it.copy(borderColorHex = hex, glowColorHex = hex) }
          },
        )
      }

      HeaderSubTab.TYPOGRAPHY -> {
        TypographyTabContent(
          config = draft.base,
          fieldColors = fieldColors,
          onUpdate = onUpdateBase,
        )

        // Extended Text Badge (Background + Border around text)
        SectionCard(title = "خلفية وإطار النص") {
          ToggleRow(
            label = "إضافة خلفية وإطار حول النص",
            checked = draft.textBadgeEnabled,
            onCheckedChange = { enabled -> onUpdateDesign { it.copy(textBadgeEnabled = enabled) } },
          )
          if (draft.textBadgeEnabled) {
            HexColorPickerRow(
              label = "لون خلفية النص",
              currentHex = draft.textBadgeBgColorHex,
              fieldColors = fieldColors,
              onColorSelected = { hex -> onUpdateDesign { it.copy(textBadgeBgColorHex = hex) } },
            )
            LabeledSlider(
              label = "شفافية خلفية النص",
              valueText = "${(draft.textBadgeBgAlpha * 100).toInt()}%",
              value = draft.textBadgeBgAlpha,
              range = 0.1f..1.0f,
              onValueChange = { v -> onUpdateDesign { it.copy(textBadgeBgAlpha = v) } },
            )
            HexColorPickerRow(
              label = "لون إطار النص",
              currentHex = draft.textBadgeBorderColorHex,
              fieldColors = fieldColors,
              onColorSelected = { hex -> onUpdateDesign { it.copy(textBadgeBorderColorHex = hex) } },
            )
            LabeledSlider(
              label = "سماكة إطار النص",
              valueText = String.format(Locale.US, "%.1f dp", draft.textBadgeBorderWidthDp),
              value = draft.textBadgeBorderWidthDp,
              range = 0f..4f,
              onValueChange = { v -> onUpdateDesign { it.copy(textBadgeBorderWidthDp = v) } },
            )
            LabeledSlider(
              label = "استدارة إطار النص",
              valueText = "${draft.textBadgeCornerRadiusDp.toInt()} dp",
              value = draft.textBadgeCornerRadiusDp,
              range = 0f..24f,
              onValueChange = { v -> onUpdateDesign { it.copy(textBadgeCornerRadiusDp = v) } },
            )
          }
        }

        // Extended Title Position inside header
        SectionCard(title = "موضع النص داخل الترويسة") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            HeaderVerticalAlignment.entries.forEach { option ->
              val selected = draft.titleVerticalAlignment == option.key
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                    .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) {
                      onUpdateDesign { it.copy(titleVerticalAlignment = option.key) }
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = option.labelAr,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.8f),
                )
              }
            }
          }
          LabeledSlider(
            label = "إزاحة النص أفقياً (X)",
            valueText = "${draft.titleOffsetXDp.toInt()} dp",
            value = draft.titleOffsetXDp,
            range = -36f..36f,
            onValueChange = { v -> onUpdateDesign { it.copy(titleOffsetXDp = v) } },
          )
          LabeledSlider(
            label = "إزاحة النص عمودياً (Y)",
            valueText = "${draft.titleOffsetYDp.toInt()} dp",
            value = draft.titleOffsetYDp,
            range = -20f..20f,
            onValueChange = { v -> onUpdateDesign { it.copy(titleOffsetYDp = v) } },
          )
        }
      }

      HeaderSubTab.SURFACE -> {
        // Uploaded Background Image (Supabase Storage)
        SectionCard(title = "صورة خلفية الترويسة (Supabase Storage)") {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
                .clickable(enabled = !uiState.isUploadingAsset && !uiState.isBusy, role = Role.Button) {
                  bgImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("upload_header_bg_image_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            if (uiState.isUploadingAsset) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
              Icon(TarfIcons.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "رفع صورة خلفية للترويسة",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
            }
          }

          if (!draft.backgroundImageUrl.isNullOrBlank()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              AsyncImage(
                model = draft.backgroundImageUrl,
                contentDescription = "صورة خلفية الترويسة",
                contentScale = ContentScale.Crop,
                modifier = Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(10.dp)),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Box(
                modifier =
                  Modifier
                    .clip(CircleShape)
                    .background(VibrantPink.copy(alpha = 0.16f))
                    .clickable(role = Role.Button, onClick = onClearBackgroundImage)
                    .padding(10.dp),
              ) {
                Icon(TarfIcons.DeleteOutline, contentDescription = "إزالة", tint = VibrantPink, modifier = Modifier.size(18.dp))
              }
            }
            LabeledSlider(
              label = "شفافية صورة الخلفية",
              valueText = "${(draft.backgroundImageAlpha * 100).toInt()}%",
              value = draft.backgroundImageAlpha,
              range = 0.1f..1.0f,
              onValueChange = { v -> onUpdateDesign { it.copy(backgroundImageAlpha = v) } },
            )
          }
        }

        BackgroundSurfaceTabContent(
          config = draft.base,
          fieldColors = fieldColors,
          onUpdate = onUpdateBase,
        )

        // Outer border alpha & Inner decorative border
        SectionCard(title = "البرواز الداخلي وشفافية الإطار") {
          LabeledSlider(
            label = "شفافية الإطار الخارجي",
            valueText = "${(draft.borderAlpha * 100).toInt()}%",
            value = draft.borderAlpha,
            range = 0.05f..1.0f,
            onValueChange = { v -> onUpdateDesign { it.copy(borderAlpha = v) } },
          )
          ToggleRow(
            label = "تفعيل برواز داخلي مزدوج",
            checked = draft.innerBorderEnabled,
            onCheckedChange = { enabled -> onUpdateDesign { it.copy(innerBorderEnabled = enabled) } },
          )
          if (draft.innerBorderEnabled) {
            HexColorPickerRow(
              label = "لون البرواز الداخلي",
              currentHex = draft.innerBorderColorHex,
              fieldColors = fieldColors,
              onColorSelected = { hex -> onUpdateDesign { it.copy(innerBorderColorHex = hex) } },
            )
            LabeledSlider(
              label = "سماكة البرواز الداخلي",
              valueText = String.format(Locale.US, "%.1f dp", draft.innerBorderWidthDp),
              value = draft.innerBorderWidthDp,
              range = 0.5f..6f,
              onValueChange = { v -> onUpdateDesign { it.copy(innerBorderWidthDp = v) } },
            )
            LabeledSlider(
              label = "المسافة الداخلية للبرواز",
              valueText = "${draft.innerBorderInsetDp.toInt()} dp",
              value = draft.innerBorderInsetDp,
              range = 2f..16f,
              onValueChange = { v -> onUpdateDesign { it.copy(innerBorderInsetDp = v) } },
            )
            LabeledSlider(
              label = "شفافية البرواز الداخلي",
              valueText = "${(draft.innerBorderAlpha * 100).toInt()}%",
              value = draft.innerBorderAlpha,
              range = 0.1f..1.0f,
              onValueChange = { v -> onUpdateDesign { it.copy(innerBorderAlpha = v) } },
            )
          }
        }
      }

      HeaderSubTab.DIMENSIONS -> {
        SectionCard(title = "أبعاد الترويسة والهوامش") {
          LabeledSlider(
            label = "عرض الترويسة (%)",
            valueText = "${draft.widthPercent.toInt()}%",
            value = draft.widthPercent,
            range = 70f..100f,
            onValueChange = { v -> onUpdateDesign { it.copy(widthPercent = v) } },
          )
          LabeledSlider(
            label = "ارتفاع الترويسة",
            valueText = "${draft.base.minHeightDp.toInt()} dp",
            value = draft.base.minHeightDp,
            range = 52f..108f,
            onValueChange = { v -> onUpdateBase { it.copy(minHeightDp = v) } },
          )
          LabeledSlider(
            label = "الحشوة الأفقية الداخلية",
            valueText = "${draft.base.paddingHorizontalDp.toInt()} dp",
            value = draft.base.paddingHorizontalDp,
            range = 8f..28f,
            onValueChange = { v -> onUpdateBase { it.copy(paddingHorizontalDp = v) } },
          )
          LabeledSlider(
            label = "الحشوة العمودية الداخلية",
            valueText = "${draft.base.paddingVerticalDp.toInt()} dp",
            value = draft.base.paddingVerticalDp,
            range = 6f..24f,
            onValueChange = { v -> onUpdateBase { it.copy(paddingVerticalDp = v) } },
          )
          LabeledSlider(
            label = "الهامش الأفقي الخارجي",
            valueText = "${draft.marginHorizontalDp.toInt()} dp",
            value = draft.marginHorizontalDp,
            range = 0f..24f,
            onValueChange = { v -> onUpdateDesign { it.copy(marginHorizontalDp = v) } },
          )
          LabeledSlider(
            label = "الهامش العمودي الخارجي",
            valueText = "${draft.marginVerticalDp.toInt()} dp",
            value = draft.marginVerticalDp,
            range = 0f..20f,
            onValueChange = { v -> onUpdateDesign { it.copy(marginVerticalDp = v) } },
          )
        }
      }
    }

    // Action Bar: Publish + Save Draft + Revert + Restore Previous + Reset
    AdminPublishActionBar(
      isBusy = uiState.isBusy || uiState.isUploadingAsset,
      hasPreviousBackup = uiState.hasPreviousHeaderBackup,
      publishTag = "admin_publish_header_button",
      saveTag = "admin_save_header_draft_button",
      restoreTag = "admin_restore_prev_header_button",
      onPublish = onPublish,
      onSaveDraft = onSaveDraft,
      onRevert = onRevert,
      onRestorePrevious = onRestorePrevious,
      onResetDefault = onResetDefault,
    )
  }
}

@Composable
internal fun AdminPublishActionBar(
  isBusy: Boolean,
  hasPreviousBackup: Boolean,
  publishTag: String,
  saveTag: String,
  restoreTag: String,
  onPublish: () -> Unit,
  onSaveDraft: () -> Unit,
  onRevert: () -> Unit,
  onRestorePrevious: () -> Unit,
  onResetDefault: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier =
          Modifier
            .weight(1.3f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onPublish)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(publishTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (isBusy) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
          Icon(TarfIcons.Publish, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "نشر لجميع المستخدمين",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 1,
          )
        }
      }

      Row(
        modifier =
          Modifier
            .weight(0.85f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(WarmAmber.copy(alpha = 0.16f))
            .border(1.dp, WarmAmber.copy(alpha = 0.55f), CircleShape)
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onSaveDraft)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(saveTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(TarfIcons.Save, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "حفظ",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = WarmAmber,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onRevert)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(TarfIcons.Undo, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("تراجع", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
      }

      Row(
        modifier =
          Modifier
            .weight(1.25f)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (hasPreviousBackup) CyanFrameStart.copy(alpha = 0.14f) else GlassSurface.copy(alpha = 0.5f))
            .border(
              1.dp,
              if (hasPreviousBackup) CyanFrameStart.copy(alpha = 0.45f) else GlassBorder,
              RoundedCornerShape(10.dp),
            )
            .clickable(enabled = !isBusy && hasPreviousBackup, role = Role.Button, onClick = onRestorePrevious)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(restoreTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(
          TarfIcons.History,
          contentDescription = null,
          tint = if (hasPreviousBackup) CyanFrameStart else Color.White.copy(alpha = 0.35f),
          modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = "استعادة السابق",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = if (hasPreviousBackup) CyanFrameStart else Color.White.copy(alpha = 0.35f),
          maxLines = 1,
        )
      }

      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(VibrantPink.copy(alpha = 0.14f))
            .border(1.dp, VibrantPink.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onResetDefault)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(TarfIcons.Restore, contentDescription = null, tint = VibrantPink, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("افتراضي", style = MaterialTheme.typography.labelSmall, color = VibrantPink)
      }
    }
  }
}

private val QUICK_FRAME_HINTS =
  listOf(
    "هذا الجزء يمثل الزاوية العلوية اليمنى، أكمل بقية الأطراف بنفس النقوش والألوان",
    "هذا الجزء يمثل الزاوية العلوية اليسرى، حافظ على سماكة الإطار وشكله الأصلي",
    "حافة أفقية علوية، اجعل البرواز متناسقاً مع أبعاد الترويسة",
    "إطار كامل، حافظ على الزوايا مع 9-Slice",
  )

@Composable
internal fun AdminSmartFrameSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onPickFrameImage: (Uri) -> Unit,
  onUpdateDescription: (String) -> Unit,
  onReanalyze: () -> Unit,
  onUpdateSmartFrame: ((SmartFrameConfig) -> SmartFrameConfig) -> Unit,
  onApproveFrame: () -> Unit,
  onRemoveFrame: () -> Unit,
  onPublishHeader: () -> Unit,
) {
  val framePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onPickFrameImage(uri)
    }

  val frame = uiState.draftHeader.smartFrame
  val analysis = uiState.pendingFrameAnalysis
  val previewProcessedBitmap =
    remember(analysis?.processedPngBytes) {
      analysis?.processedPngBytes?.let { bytes ->
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
      }
    }
  val previewOriginalBitmap =
    remember(analysis?.originalPngBytes) {
      analysis?.originalPngBytes?.let { bytes ->
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
      }
    }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Live Header Preview WITH the Smart Frame applied
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.Black.copy(alpha = 0.35f))
          .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
          .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(
        text = "معاينة فورية للبرواز على الترويسة الحقيقية",
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = CyanFrameStart,
      )
      HeaderCard(
        onRefreshClick = {},
        isRefreshing = false,
        isSignedIn = true,
        onAccountClick = {},
        designConfig = uiState.draftHeader,
        previewFrameBytes = analysis?.processedPngBytes,
        modifier = Modifier.testTag("smart_frame_header_preview"),
      )
    }

    // Step 1: Upload PNG/WebP Frame
    SectionCard(title = "1) رفع برواز الترويسة الذكي (PNG / WebP شفاف)") {
      Text(
        text = "ارفع بروازاً كاملاً أو جزءاً صغيراً فقط (مثل زاوية أو حافة) ليتم تحليله وإكمال بقية الأطراف وتجهيزه بتقنية 9-Slice دون تمدد أو تشوه.",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.78f),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier =
            Modifier
              .weight(1.4f)
              .heightIn(min = 48.dp)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
              .clickable(enabled = !uiState.isBusy && !uiState.isUploadingAsset, role = Role.Button) {
                framePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
              }
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("upload_smart_frame_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(TarfIcons.UploadFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "رفع برواز (PNG / WebP)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }

        if (frame.hasValidFrameAsset || analysis != null) {
          Row(
            modifier =
              Modifier
                .weight(0.65f)
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(VibrantPink.copy(alpha = 0.16f))
                .border(1.dp, VibrantPink.copy(alpha = 0.45f), CircleShape)
                .clickable(enabled = !uiState.isBusy && !uiState.isUploadingAsset, role = Role.Button, onClick = onRemoveFrame)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag("remove_smart_frame_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(TarfIcons.DeleteOutline, contentDescription = null, tint = VibrantPink, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("إزالة", style = MaterialTheme.typography.labelMedium, color = VibrantPink)
          }
        }
      }
    }

    // Step 2: Optional Frame Description ("وصف البرواز") + Re-analyze
    SectionCard(title = "2) وصف البرواز (اختياري لتوجيه الإكمال الذكي)") {
      OutlinedTextField(
        value = uiState.pendingFrameDescription,
        onValueChange = onUpdateDescription,
        label = { Text("وصف البرواز") },
        placeholder = {
          Text(
            "مثال: هذا الجزء يمثل الزاوية العلوية اليمنى، أكمل بقية الأطراف بنفس النقوش والألوان",
            color = Color.White.copy(alpha = 0.38f),
          )
        },
        minLines = 2,
        maxLines = 4,
        colors = fieldColors,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("smart_frame_description_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        QUICK_FRAME_HINTS.forEach { hint ->
          Box(
            modifier =
              Modifier
                .clip(CircleShape)
                .background(GlassSurface)
                .border(1.dp, GlassBorder, CircleShape)
                .clickable(role = Role.Button) { onUpdateDescription(hint) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(
              text = hint.take(36) + if (hint.length > 36) "..." else "",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.85f),
            )
          }
        }
      }

      if (uiState.pendingFrameLocalUri != null || analysis != null) {
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(CyanFrameStart.copy(alpha = 0.16f))
              .border(1.dp, CyanFrameStart.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onReanalyze)
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("reanalyze_smart_frame_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(TarfIcons.AutoFixHigh, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "إعادة التحليل وإكمال البرواز وفق الوصف",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = CyanFrameStart,
          )
        }
      }
    }

    // Analysis Feedback & Original vs Processed Comparison
    if (analysis != null) {
      val badgeColor = if (analysis.canApprove) EmeraldFrameMid else WarmAmber
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(badgeColor.copy(alpha = 0.12f))
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("smart_frame_analysis_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(
            imageVector = if (analysis.canApprove) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = badgeColor,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "التصنيف: ${analysis.detectedPart.labelAr} (${(analysis.confidence * 100).toInt()}%)",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
        Text(
          text = analysis.summaryAr,
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.88f),
        )
        Text(
          text =
            "الأصل: ${analysis.sourceWidth}×${analysis.sourceHeight}px • المعالج: ${analysis.processedWidth}×${analysis.processedHeight}px • الشفافية: ${if (analysis.hasTransparency) "مدعومة" else "بدون شفافية"}",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.72f),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (previewOriginalBitmap != null) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
              Text("النسخة الأصلية", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
              Spacer(modifier = Modifier.height(4.dp))
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  bitmap = previewOriginalBitmap,
                  contentDescription = "البرواز الأصلي",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxWidth().padding(4.dp),
                )
              }
            }
          }
          if (previewProcessedBitmap != null) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
              Text("النسخة المعالجة (9-Slice)", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
              Spacer(modifier = Modifier.height(4.dp))
              Box(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
                    .border(1.dp, CyanFrameStart.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Image(
                  bitmap = previewProcessedBitmap,
                  contentDescription = "البرواز المعالج",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxWidth().padding(4.dp),
                )
              }
            }
          }
        }
      }
    } else if (!frame.originalFrameUrl.isNullOrBlank()) {
      SectionCard(title = "النسخ المحفوظة في Supabase Storage") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("الأصلية المحفوظة", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
            AsyncImage(
              model = frame.originalFrameUrl,
              contentDescription = "الأصلية",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.3f)),
            )
          }
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("المعالجة المعتمدة", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
            AsyncImage(
              model = frame.processedFrameUrl,
              contentDescription = "المعالجة",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.3f)),
            )
          }
        }
      }
    }

    // Step 3: Manual Controls (9-Slice, Thickness, Margins, Position, Opacity, Color Tint)
    SectionCard(title = "3) التحكم اليدوي في البرواز واللون") {
      ToggleRow(
        label = "تفعيل تقسيم الإطار الذكي (9-Slice Scaling)",
        checked = frame.nineSliceEnabled,
        onCheckedChange = { v -> onUpdateSmartFrame { it.copy(nineSliceEnabled = v) } },
      )
      LabeledSlider(
        label = "سماكة ومقياس البرواز",
        valueText = String.format(Locale.US, "%.2fx", frame.thicknessScale),
        value = frame.thicknessScale,
        range = 0.45f..2.2f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(thicknessScale = v) } },
      )
      LabeledSlider(
        label = "الشفافية",
        valueText = "${(frame.opacity * 100).toInt()}%",
        value = frame.opacity,
        range = 0.1f..1.0f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(opacity = v) } },
      )
      LabeledSlider(
        label = "الهامش الأفقي",
        valueText = "${frame.marginHorizontalDp.toInt()} dp",
        value = frame.marginHorizontalDp,
        range = 0f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(marginHorizontalDp = v) } },
      )
      LabeledSlider(
        label = "الهامش العمودي",
        valueText = "${frame.marginVerticalDp.toInt()} dp",
        value = frame.marginVerticalDp,
        range = 0f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(marginVerticalDp = v) } },
      )
      LabeledSlider(
        label = "التموضع الأفقي (X)",
        valueText = "${frame.offsetXDp.toInt()} dp",
        value = frame.offsetXDp,
        range = -24f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(offsetXDp = v) } },
      )
      LabeledSlider(
        label = "التموضع العمودي (Y)",
        valueText = "${frame.offsetYDp.toInt()} dp",
        value = frame.offsetYDp,
        range = -24f..24f,
        onValueChange = { v -> onUpdateSmartFrame { it.copy(offsetYDp = v) } },
      )

      ToggleRow(
        label = "تطبيق لون بديل على البرواز (مع حفظ النقوش)",
        checked = frame.tintEnabled,
        onCheckedChange = { v -> onUpdateSmartFrame { it.copy(tintEnabled = v) } },
      )
      if (frame.tintEnabled) {
        HexColorPickerRow(
          label = "لون البرواز البديل",
          currentHex = frame.tintColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateSmartFrame { it.copy(tintColorHex = hex) } },
        )
      }
    }

    // Step 4: Approve Frame + Publish to All Users
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val canApproveNow = analysis != null && analysis.canApprove && !uiState.isBusy && !uiState.isUploadingAsset
      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(
              if (canApproveNow) {
                Brush.horizontalGradient(listOf(EmeraldFrameMid, CyanFrameStart))
              } else {
                Brush.horizontalGradient(listOf(GlassSurface, GlassSurface))
              },
            )
            .border(1.dp, if (canApproveNow) EmeraldFrameMid else GlassBorder, CircleShape)
            .clickable(enabled = canApproveNow, role = Role.Button, onClick = onApproveFrame)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("approve_smart_frame_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (uiState.isUploadingAsset) {
          CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
          Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (canApproveNow) Color.White else Color.White.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "اعتماد البرواز",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = if (canApproveNow) Color.White else Color.White.copy(alpha = 0.4f),
          )
        }
      }

      Row(
        modifier =
          Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !uiState.isBusy && !uiState.isUploadingAsset, role = Role.Button, onClick = onPublishHeader)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("publish_frame_to_all_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text = "نشر للجميع",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }
  }
}
