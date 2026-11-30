package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.admin.AdminControlUiState
import com.example.admin.AdminSection
import com.example.admin.CardPolicyConfig
import com.example.admin.HeaderDesignConfig
import com.example.admin.SmartFrameConfig
import com.example.admin.TickerConfig
import com.example.header.HeaderConfig
import com.example.model.AdPlacement
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.WarmAmber

@OptIn(ExperimentalMaterial3Api::class)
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

  val isBusyNow by rememberUpdatedState(uiState.isBusy || uiState.isUploadingAsset)
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { !isBusyNow },
    )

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

  ModalBottomSheet(
    onDismissRequest = { if (!isBusyNow) onDismiss() },
    sheetState = sheetState,
    containerColor = MidnightBottom,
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
          .padding(bottom = 16.dp)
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
            imageVector = Icons.Filled.AdminPanelSettings,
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
