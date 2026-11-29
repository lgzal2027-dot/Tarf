package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.header.HeaderConfig
import com.example.header.HeaderSettingsUiState
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MidnightBottom
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber

private enum class HeaderStudioTab(val labelAr: String, val tag: String) {
  PRESETS("النماذج", "header_tab_presets"),
  IMAGE("محاكاة صورة", "header_tab_image"),
  TYPOGRAPHY("الاسم والخط", "header_tab_typography"),
  BACKGROUND("الخلفية", "header_tab_background"),
}

@OptIn(ExperimentalMaterial3Api::class)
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
  val currentIsBusy by rememberUpdatedState(uiState.isBusy)
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { !currentIsBusy },
    )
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

  ModalBottomSheet(
    onDismissRequest = { if (!uiState.isBusy) onDismiss() },
    sheetState = sheetState,
    containerColor = MidnightBottom,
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
          .padding(bottom = 18.dp)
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
            imageVector = Icons.Filled.Tune,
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
              imageVector = Icons.Filled.Publish,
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
            imageVector = Icons.Filled.Save,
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
            imageVector = Icons.AutoMirrored.Filled.Undo,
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
            imageVector = Icons.Filled.Restore,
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
