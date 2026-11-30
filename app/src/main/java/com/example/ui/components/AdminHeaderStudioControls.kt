package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.header.HeaderConfig
import com.example.header.HeaderFontOption
import com.example.header.HeaderGradientDirection
import com.example.header.HeaderPresets
import com.example.header.HeaderTitleAlignment
import com.example.ui.theme.CyanFrameStart
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.PromoPurpleGlow
import com.example.ui.theme.VibrantPink
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.resolveArabicFontFamily
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun PresetsTabContent(
  activePresetId: String,
  isBusy: Boolean,
  onSelectPreset: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = "اختر نموذجاً جاهزاً كأساس ثم عدّل تفاصيله بحرية قبل النشر:",
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White.copy(alpha = 0.8f),
    )

    HeaderPresets.all.forEach { preset ->
      val isSelected = activePresetId.equals(preset.id, ignoreCase = true)
      val accent = HeaderConfig.parseColorOr(preset.previewAccentHex, CyanFrameStart)
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) accent.copy(alpha = 0.16f) else GlassSurface)
            .border(
              width = if (isSelected) 1.5.dp else 1.dp,
              color = if (isSelected) accent else GlassBorder,
              shape = RoundedCornerShape(14.dp),
            )
            .clickable(enabled = !isBusy, role = Role.Button) { onSelectPreset(preset.id) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("preset_option_${preset.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.28f))
                .border(1.5.dp, accent, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            if (isSelected) {
              Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "محدد",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(
              text = preset.labelAr,
              style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
              color = Color.White,
            )
            Text(
              text = preset.subtitleAr,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.68f),
            )
          }
        }
      }
    }
  }
}

@Composable
internal fun ImageSimulationTabContent(
  referenceImageUri: String?,
  extractedSwatches: List<String>,
  extractionSummary: String?,
  isBusy: Boolean,
  onPickReferenceImage: () -> Unit,
  onClearReferenceImage: () -> Unit,
  onApplySwatchToBackground: (String) -> Unit,
  onApplySwatchToBorder: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(
      text = "اختر صورة مرجعية من جهازك لاستخراج ألوانها وتدرجاتها وتباينها محلياً وتحويلها إلى ترويسة Compose قابلة للتعديل (لا تُستخدم الصورة نفسها كخلفية ثابتة).",
      style = MaterialTheme.typography.bodyMedium,
      color = Color.White.copy(alpha = 0.82f),
    )

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .clip(CircleShape)
          .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
          .clickable(enabled = !isBusy, role = Role.Button, onClick = onPickReferenceImage)
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag("pick_reference_image_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.AddPhotoAlternate,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "رفع صورة لمحاكاة تصميمها",
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White,
      )
    }

    if (!referenceImageUri.isNullOrBlank()) {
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
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "الصورة المرجعية (للمقارنة فقط)",
            style = MaterialTheme.typography.labelLarge,
            color = CyanFrameStart,
          )
          Row(
            modifier =
              Modifier
                .clip(CircleShape)
                .clickable(enabled = !isBusy, role = Role.Button, onClick = onClearReferenceImage)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("clear_reference_image_button"),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = "إزالة المرجع",
              tint = VibrantPink,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "إزالة",
              style = MaterialTheme.typography.labelSmall,
              color = VibrantPink,
            )
          }
        }

        AsyncImage(
          model = referenceImageUri,
          contentDescription = "الصورة المرجعية لمحاكاة الترويسة",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier
              .fillMaxWidth()
              .height(124.dp)
              .clip(RoundedCornerShape(12.dp))
              .border(1.dp, GlassBorder, RoundedCornerShape(12.dp)),
        )

        if (!extractionSummary.isNullOrBlank()) {
          Text(
            text = extractionSummary,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.85f),
          )
        }

        if (extractedSwatches.isNotEmpty()) {
          Text(
            text = "الألوان المستخرجة (اضغط لتطبيقها على الخلفية أو الإطار):",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            extractedSwatches.forEach { hex ->
              val swatchColor = HeaderConfig.parseColorOr(hex, CyanFrameStart)
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                    .padding(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(swatchColor)
                      .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                )
                Text(text = hex, style = MaterialTheme.typography.labelSmall, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  MiniTagButton("خلفية") { onApplySwatchToBackground(hex) }
                  MiniTagButton("إطار") { onApplySwatchToBorder(hex) }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun TypographyTabContent(
  config: HeaderConfig,
  fieldColors: TextFieldColors,
  onUpdate: ((HeaderConfig) -> HeaderConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    OutlinedTextField(
      value = config.titleText,
      onValueChange = { raw ->
        onUpdate { it.copy(titleText = raw.take(HeaderConfig.MAX_TITLE_LENGTH)) }
      },
      label = { Text("اسم التطبيق في الترويسة") },
      singleLine = true,
      shape = RoundedCornerShape(12.dp),
      colors = fieldColors,
      modifier = Modifier.fillMaxWidth().testTag("header_title_input"),
    )

    // Bundled Arabic font family selector
    ControlSectionTitle("نوع الخط العربي")
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HeaderFontOption.entries.forEach { font ->
        val selected = config.fontFamily.equals(font.key, ignoreCase = true)
        Box(
          modifier =
            Modifier
              .heightIn(min = 42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
              .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(12.dp))
              .clickable(role = Role.Button) { onUpdate { it.copy(fontFamily = font.key) } }
              .padding(horizontal = 12.dp, vertical = 8.dp)
              .testTag("font_option_${font.key}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = font.labelAr,
            style =
              MaterialTheme.typography.labelLarge.copy(
                fontFamily = resolveArabicFontFamily(font.key),
              ),
            color = if (selected) CyanFrameStart else Color.White,
          )
        }
      }
    }

    // Weight chips
    ControlSectionTitle("وزن الخط")
    val weights =
      listOf(
        400 to "عادي",
        500 to "متوسط",
        600 to "شبه عريض",
        700 to "عريض",
        800 to "عريض جداً",
        900 to "ثقيل",
      )
    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      weights.forEach { (w, label) ->
        val selected = config.fontWeight == w
        ChoicePill(label = label, selected = selected) {
          onUpdate { it.copy(fontWeight = w) }
        }
      }
    }

    SliderControlRow(
      label = "حجم الخط (${config.fontSizeSp.roundToInt()} sp)",
      value = config.fontSizeSp,
      range = 14f..28f,
      onValueChange = { v -> onUpdate { it.copy(fontSizeSp = v) } },
    )

    ColorPickerRow(
      label = "لون الخط",
      selectedHex = config.textColorHex,
      fieldColors = fieldColors,
      onSelectHex = { hex -> onUpdate { it.copy(textColorHex = hex) } },
    )

    SliderControlRow(
      label = "شفافية النص (${(config.textAlpha * 100).roundToInt()}%)",
      value = config.textAlpha,
      range = 0.2f..1.0f,
      onValueChange = { v -> onUpdate { it.copy(textAlpha = v) } },
    )

    // Alignment
    ControlSectionTitle("محاذاة الاسم")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      HeaderTitleAlignment.entries.forEach { align ->
        ChoicePill(
          label = align.labelAr,
          selected = config.titleAlignment.equals(align.key, ignoreCase = true),
          modifier = Modifier.weight(1f),
        ) {
          onUpdate { it.copy(titleAlignment = align.key) }
        }
      }
    }

    SliderControlRow(
      label = "تباعد الأحرف (${String.format(Locale.US, "%.1f", config.textLetterSpacing)} sp)",
      value = config.textLetterSpacing,
      range = -1f..6f,
      onValueChange = { v -> onUpdate { it.copy(textLetterSpacing = v) } },
    )

    // Text Shadow controls
    ToggleRow(
      label = "تفعيل ظل النص",
      checked = config.textShadowEnabled,
      onCheckedChange = { enabled -> onUpdate { it.copy(textShadowEnabled = enabled) } },
    )
    if (config.textShadowEnabled) {
      ColorPickerRow(
        label = "لون ظل النص",
        selectedHex = config.textShadowColorHex,
        fieldColors = fieldColors,
        onSelectHex = { hex -> onUpdate { it.copy(textShadowColorHex = hex) } },
      )
      SliderControlRow(
        label = "انتشار الظل (${config.textShadowBlur.roundToInt()})",
        value = config.textShadowBlur,
        range = 0f..24f,
        onValueChange = { v -> onUpdate { it.copy(textShadowBlur = v) } },
      )
      SliderControlRow(
        label = "إزاحة الظل أفقياً (${config.textShadowOffsetX.roundToInt()})",
        value = config.textShadowOffsetX,
        range = -12f..12f,
        onValueChange = { v -> onUpdate { it.copy(textShadowOffsetX = v) } },
      )
      SliderControlRow(
        label = "إزاحة الظل عمودياً (${config.textShadowOffsetY.roundToInt()})",
        value = config.textShadowOffsetY,
        range = -12f..12f,
        onValueChange = { v -> onUpdate { it.copy(textShadowOffsetY = v) } },
      )
    }

    // Text Stroke/Outline controls
    ToggleRow(
      label = "تفعيل إطار وحدود للنص",
      checked = config.textStrokeEnabled,
      onCheckedChange = { enabled -> onUpdate { it.copy(textStrokeEnabled = enabled) } },
    )
    if (config.textStrokeEnabled) {
      ColorPickerRow(
        label = "لون إطار النص",
        selectedHex = config.textStrokeColorHex,
        fieldColors = fieldColors,
        onSelectHex = { hex -> onUpdate { it.copy(textStrokeColorHex = hex) } },
      )
      SliderControlRow(
        label = "سماكة إطار النص (${String.format(Locale.US, "%.1f", config.textStrokeWidth)} dp)",
        value = config.textStrokeWidth,
        range = 0.5f..6f,
        onValueChange = { v -> onUpdate { it.copy(textStrokeWidth = v) } },
      )
    }
  }
}

@Composable
internal fun BackgroundSurfaceTabContent(
  config: HeaderConfig,
  fieldColors: TextFieldColors,
  onUpdate: ((HeaderConfig) -> HeaderConfig) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    ToggleRow(
      label = "تفعيل التدرج اللوني للخلفية",
      checked = config.useGradient,
      onCheckedChange = { enabled -> onUpdate { it.copy(useGradient = enabled) } },
    )

    if (!config.useGradient) {
      ColorPickerRow(
        label = "لون خلفية الترويسة",
        selectedHex = config.backgroundColorHex,
        fieldColors = fieldColors,
        onSelectHex = { hex -> onUpdate { it.copy(backgroundColorHex = hex) } },
      )
    } else {
      ColorPickerRow(
        label = "لون بداية التدرج",
        selectedHex = config.gradientStartHex,
        fieldColors = fieldColors,
        onSelectHex = { hex -> onUpdate { it.copy(gradientStartHex = hex) } },
      )
      ColorPickerRow(
        label = "لون نهاية التدرج",
        selectedHex = config.gradientEndHex,
        fieldColors = fieldColors,
        onSelectHex = { hex -> onUpdate { it.copy(gradientEndHex = hex) } },
      )
      ControlSectionTitle("اتجاه التدرج")
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HeaderGradientDirection.entries.forEach { dir ->
          ChoicePill(
            label = dir.labelAr,
            selected = config.gradientDirection.equals(dir.key, ignoreCase = true),
            modifier = Modifier.weight(1f),
          ) {
            onUpdate { it.copy(gradientDirection = dir.key) }
          }
        }
      }
    }

    SliderControlRow(
      label = "شفافية الخلفية (${(config.backgroundAlpha * 100).roundToInt()}%)",
      value = config.backgroundAlpha,
      range = 0.1f..1.0f,
      onValueChange = { v -> onUpdate { it.copy(backgroundAlpha = v) } },
    )

    ToggleRow(
      label = "تأثير الزجاج اللامع",
      checked = config.glassEffectEnabled,
      onCheckedChange = { enabled -> onUpdate { it.copy(glassEffectEnabled = enabled) } },
    )

    SliderControlRow(
      label = "استدارة الزوايا (${config.cornerRadiusDp.roundToInt()} dp)",
      value = config.cornerRadiusDp,
      range = 0f..32f,
      onValueChange = { v -> onUpdate { it.copy(cornerRadiusDp = v) } },
    )

    ColorPickerRow(
      label = "لون إطار الترويسة",
      selectedHex = config.borderColorHex,
      fieldColors = fieldColors,
      onSelectHex = { hex -> onUpdate { it.copy(borderColorHex = hex) } },
    )

    SliderControlRow(
      label = "سماكة الإطار (${String.format(Locale.US, "%.1f", config.borderWidthDp)} dp)",
      value = config.borderWidthDp,
      range = 0f..6f,
      onValueChange = { v -> onUpdate { it.copy(borderWidthDp = v) } },
    )

    ColorPickerRow(
      label = "لون الظل والإضاءة",
      selectedHex = config.glowColorHex,
      fieldColors = fieldColors,
      onSelectHex = { hex -> onUpdate { it.copy(glowColorHex = hex) } },
    )

    SliderControlRow(
      label = "قوة الظل والارتفاع (${config.elevationDp.roundToInt()} dp)",
      value = config.elevationDp,
      range = 0f..28f,
      onValueChange = { v -> onUpdate { it.copy(elevationDp = v) } },
    )

    SliderControlRow(
      label = "شدة الإضاءة (${(config.glowIntensity * 100).roundToInt()}%)",
      value = config.glowIntensity,
      range = 0f..1.0f,
      onValueChange = { v -> onUpdate { it.copy(glowIntensity = v) } },
    )

    SliderControlRow(
      label = "ارتفاع الترويسة (${config.minHeightDp.roundToInt()} dp)",
      value = config.minHeightDp,
      range = 52f..108f,
      onValueChange = { v -> onUpdate { it.copy(minHeightDp = v) } },
    )

    SliderControlRow(
      label = "الحاشية الأفقية (${config.paddingHorizontalDp.roundToInt()} dp)",
      value = config.paddingHorizontalDp,
      range = 8f..28f,
      onValueChange = { v -> onUpdate { it.copy(paddingHorizontalDp = v) } },
    )

    SliderControlRow(
      label = "الحاشية العمودية (${config.paddingVerticalDp.roundToInt()} dp)",
      value = config.paddingVerticalDp,
      range = 6f..24f,
      onValueChange = { v -> onUpdate { it.copy(paddingVerticalDp = v) } },
    )
  }
}

@Composable
private fun ControlSectionTitle(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
    color = Color.White.copy(alpha = 0.9f),
  )
}

@Composable
private fun ChoicePill(
  label: String,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      modifier
        .heightIn(min = 40.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
        .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(10.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 6.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
      color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.8f),
      maxLines = 1,
    )
  }
}

@Composable
internal fun ToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(GlassSurface)
        .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
        .padding(horizontal = 12.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = Color.White,
          checkedTrackColor = CyanFrameStart,
        ),
    )
  }
}

@Composable
private fun SliderControlRow(
  label: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White.copy(alpha = 0.85f),
    )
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
internal fun ColorPickerRow(
  label: String,
  selectedHex: String,
  fieldColors: TextFieldColors,
  onSelectHex: (String) -> Unit,
) {
  var hexDraft by remember(selectedHex) { mutableStateOf(selectedHex) }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = Color.White.copy(alpha = 0.9f),
      )
      Text(
        text = selectedHex.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = WarmAmber,
      )
    }

    Row(
      modifier = Modifier.horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      HeaderPresets.curatedPaletteHex.forEach { hex ->
        val isPicked = selectedHex.equals(hex, ignoreCase = true)
        val swatch = HeaderConfig.parseColorOr(hex, Color.White)
        Box(
          modifier =
            Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(swatch)
              .border(
                width = if (isPicked) 2.5.dp else 1.dp,
                color = if (isPicked) CyanFrameStart else Color.White.copy(alpha = 0.45f),
                shape = CircleShape,
              )
              .clickable(role = Role.Button) {
                hexDraft = hex
                onSelectHex(hex)
              },
        )
      }
    }

    val trimmedDraft = hexDraft.trim()
    val normalizedCandidate =
      if (trimmedDraft.isNotEmpty() && !trimmedDraft.startsWith("#")) "#$trimmedDraft" else trimmedDraft
    val isInvalidHex = trimmedDraft.isNotEmpty() && !HeaderConfig.isValidHexColor(normalizedCandidate)

    OutlinedTextField(
      value = hexDraft,
      onValueChange = { input ->
        val trimmed = input.take(9)
        hexDraft = trimmed
        val candidate =
          if (trimmed.trim().isNotEmpty() && !trimmed.trim().startsWith("#")) {
            "#${trimmed.trim()}"
          } else {
            trimmed.trim()
          }
        if (HeaderConfig.isValidHexColor(candidate)) {
          onSelectHex(candidate.uppercase(Locale.US))
        }
      },
      label = { Text("كود اللون (#RRGGBB)") },
      isError = isInvalidHex,
      supportingText =
        if (isInvalidHex) {
          { Text("أدخل كود لون صالح مثل #00E5FF", color = VibrantPink) }
        } else {
          null
        },
      singleLine = true,
      shape = RoundedCornerShape(10.dp),
      colors = fieldColors,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

@Composable
private fun MiniTagButton(
  label: String,
  onClick: () -> Unit,
) {
  Box(
    modifier =
      Modifier
        .clip(RoundedCornerShape(6.dp))
        .background(CyanFrameStart.copy(alpha = 0.18f))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Text(text = label, style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
  }
}
