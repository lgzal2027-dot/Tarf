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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.admin.AdminControlUiState
import com.example.admin.HeaderDesignConfig
import com.example.admin.HeaderVerticalAlignment
import com.example.header.HeaderConfig
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import java.util.Locale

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
              Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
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
                Icon(Icons.Filled.DeleteOutline, contentDescription = "إزالة", tint = VibrantPink, modifier = Modifier.size(18.dp))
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
          Icon(Icons.Filled.Publish, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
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
        Icon(Icons.Filled.Save, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(16.dp))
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
        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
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
          Icons.Filled.History,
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
        Icon(Icons.Filled.Restore, contentDescription = null, tint = VibrantPink, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("افتراضي", style = MaterialTheme.typography.labelSmall, color = VibrantPink)
      }
    }
  }
}
