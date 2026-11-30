package com.example.ui.components

import com.example.ui.theme.TarfIcons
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
import androidx.compose.material.icons.filled.Check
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
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.KeyboardType
import com.example.header.AdminControlUiState
import com.example.header.TickerConfig
import com.example.header.TickerDirection
import com.example.header.TickerDisplayMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import com.example.header.CardPolicyConfig
import com.example.model.AdPlacement
import com.example.model.AdvertiserAd
import com.example.model.CardFrameStyle
import com.example.model.CardGlowTheme
import com.example.model.CustomSocialPlatformRule
import com.example.model.SocialLinkFieldState
import com.example.model.SocialLinkValidator
import com.example.model.SocialPlatform
import com.example.model.buildWhatsAppLink
import com.example.model.extractLocalWhatsAppNumber
import com.example.ui.theme.EmeraldFrameMid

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
        imageVector = TarfIcons.AddPhotoAlternate,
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
              imageVector = TarfIcons.DeleteOutline,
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

@Composable
internal fun AdminTickerControlSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onUpdateTicker: ((TickerConfig) -> TickerConfig) -> Unit,
  onAddMessage: (String, Int) -> Unit,
  onUpdateMessage: (String, String, Int, Boolean) -> Unit,
  onRemoveMessage: (String) -> Unit,
  onMoveMessage: (String, Boolean) -> Unit,
  onUploadBackgroundImage: (Uri) -> Unit,
  onClearBackgroundImage: () -> Unit,
  onSaveDraft: () -> Unit,
  onPublish: () -> Unit,
  onRevert: () -> Unit,
  onRestorePrevious: () -> Unit,
  onResetDefault: () -> Unit,
) {
  val ticker = uiState.draftTicker
  var newMessageText by remember { mutableStateOf("") }
  var newMessageDuration by remember { mutableStateOf("6") }

  val bgImagePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) onUploadBackgroundImage(uri)
    }

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Live Ticker Preview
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
          text = "معاينة الشريط النصي المتحرك (v${uiState.publishedTicker.version})",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.78f),
        )
        Text(
          text = if (ticker.enabled) "مفعّل" else "متوقف",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = if (ticker.enabled) CyanFrameStart else VibrantPink,
        )
      }
      if (ticker.enabled) {
        TickerBar(
          config = ticker,
          modifier = Modifier.testTag("admin_ticker_live_preview"),
        )
      } else {
        Text(
          text = "الشريط النصي متوقف حالياً ولن يظهر للمستخدمين.",
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.6f),
        )
      }
    }

    // Enable / Mode / Direction / Speed
    SectionCard(title = "التشغيل والحركة") {
      ToggleRow(
        label = "تشغيل الشريط النصي لجميع المستخدمين",
        checked = ticker.enabled,
        onCheckedChange = { enabled -> onUpdateTicker { it.copy(enabled = enabled) } },
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TickerDisplayMode.entries.forEach { mode ->
          val selected = ticker.displayMode == mode
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { onUpdateTicker { it.copy(displayMode = mode) } }
                .padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = mode.labelAr,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.8f),
              maxLines = 1,
            )
          }
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TickerDirection.entries.forEach { dir ->
          val selected = ticker.direction == dir
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) PromoPurpleGlow.copy(alpha = 0.2f) else GlassSurface)
                .border(1.dp, if (selected) PromoPurpleGlow else GlassBorder, RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { onUpdateTicker { it.copy(direction = dir) } }
                .padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = dir.labelAr,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) PromoPurpleGlow else Color.White.copy(alpha = 0.8f),
            )
          }
        }
      }

      LabeledSlider(
        label = "سرعة الحركة",
        valueText = "${ticker.speedDpPerSec.toInt()} dp/s",
        value = ticker.speedDpPerSec,
        range = 12f..150f,
        onValueChange = { v -> onUpdateTicker { it.copy(speedDpPerSec = v) } },
      )
    }

    // Messages CRUD + Ordering + Duration
    SectionCard(title = "رسائل الشريط وترتيبها ومدة عرضها") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = newMessageText,
          onValueChange = { newMessageText = it.take(240) },
          label = { Text("نص رسالة جديدة") },
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.weight(1f).testTag("ticker_new_message_input"),
        )
        OutlinedTextField(
          value = newMessageDuration,
          onValueChange = { newMessageDuration = it.filter(Char::isDigit).take(2) },
          label = { Text("ث") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          colors = fieldColors,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.width(56.dp),
        )
      }

      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .clip(CircleShape)
            .background(CyanFrameStart.copy(alpha = 0.18f))
            .border(1.dp, CyanFrameStart.copy(alpha = 0.55f), CircleShape)
            .clickable(role = Role.Button) {
              val dur = newMessageDuration.toIntOrNull()?.coerceIn(2, 60) ?: 6
              onAddMessage(newMessageText, dur)
              newMessageText = ""
            }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("ticker_add_message_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("إضافة رسالة للشريط", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = CyanFrameStart)
      }

      val sortedMessages = ticker.messages.sortedBy { it.order }
      sortedMessages.forEachIndexed { idx, item ->
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(Color.Black.copy(alpha = 0.28f))
              .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
              .padding(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedTextField(
            value = item.text,
            onValueChange = { updated ->
              onUpdateMessage(item.id, updated, item.durationSeconds, item.isEnabled)
            },
            label = { Text("الرسالة #${idx + 1} (${item.durationSeconds} ثانية)") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Switch(
                checked = item.isEnabled,
                onCheckedChange = { enabled ->
                  onUpdateMessage(item.id, item.text, item.durationSeconds, enabled)
                },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = CyanFrameStart),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = if (item.isEnabled) "ظاهرة" else "مخفية",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
              )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
              IconButton(
                onClick = { onMoveMessage(item.id, true) },
                enabled = idx > 0,
              ) {
                Icon(TarfIcons.ArrowUpward, contentDescription = "لأعلى", tint = Color.White.copy(alpha = if (idx > 0) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onMoveMessage(item.id, false) },
                enabled = idx < sortedMessages.lastIndex,
              ) {
                Icon(TarfIcons.ArrowDownward, contentDescription = "لأسفل", tint = Color.White.copy(alpha = if (idx < sortedMessages.lastIndex) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onRemoveMessage(item.id) },
                enabled = sortedMessages.size > 1,
              ) {
                Icon(TarfIcons.DeleteOutline, contentDescription = "حذف", tint = VibrantPink.copy(alpha = if (sortedMessages.size > 1) 0.9f else 0.3f), modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    }

    // Typography
    SectionCard(title = "الخط ولون النص") {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HeaderFontOption.entries.forEach { font ->
          val selected = ticker.fontFamily.equals(font.key, ignoreCase = true)
          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(8.dp))
                .clickable(role = Role.Button) { onUpdateTicker { it.copy(fontFamily = font.key) } }
                .padding(vertical = 7.dp, horizontal = 2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = font.key.replaceFirstChar { it.uppercase() },
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
              color = if (selected) CyanFrameStart else Color.White.copy(alpha = 0.8f),
              maxLines = 1,
            )
          }
        }
      }

      LabeledSlider(
        label = "حجم الخط",
        valueText = "${ticker.fontSizeSp.toInt()} sp",
        value = ticker.fontSizeSp,
        range = 10f..24f,
        onValueChange = { v -> onUpdateTicker { it.copy(fontSizeSp = v) } },
      )
      LabeledSlider(
        label = "وزن الخط",
        valueText = "${ticker.fontWeight}",
        value = ticker.fontWeight.toFloat(),
        range = 400f..900f,
        onValueChange = { v -> onUpdateTicker { it.copy(fontWeight = (v / 100f).toInt() * 100) } },
      )
      HexColorPickerRow(
        label = "لون النص",
        currentHex = ticker.textColorHex,
        fieldColors = fieldColors,
        onColorSelected = { hex -> onUpdateTicker { it.copy(textColorHex = hex) } },
      )
    }

    // Background (Solid / Gradient / Image), Border, Dimensions, Shadow & Glow
    SectionCard(title = "الخلفية والبرواز والأبعاد والتأثيرات") {
      ToggleRow(
        label = "استخدام تدرج لوني للخلفية",
        checked = ticker.useGradient,
        onCheckedChange = { useGrad -> onUpdateTicker { it.copy(useGradient = useGrad) } },
      )
      if (ticker.useGradient) {
        HexColorPickerRow(
          label = "بداية التدرج",
          currentHex = ticker.gradientStartHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(gradientStartHex = hex) } },
        )
        HexColorPickerRow(
          label = "نهاية التدرج",
          currentHex = ticker.gradientEndHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(gradientEndHex = hex) } },
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          HeaderGradientDirection.entries.forEach { dir ->
            val selected = ticker.gradientDirection == dir.key
            Box(
              modifier =
                Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (selected) CyanFrameStart.copy(alpha = 0.2f) else GlassSurface)
                  .border(1.dp, if (selected) CyanFrameStart else GlassBorder, RoundedCornerShape(8.dp))
                  .clickable(role = Role.Button) { onUpdateTicker { it.copy(gradientDirection = dir.key) } }
                  .padding(vertical = 7.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(dir.labelAr, style = MaterialTheme.typography.labelSmall, color = if (selected) CyanFrameStart else Color.White)
            }
          }
        }
      } else {
        HexColorPickerRow(
          label = "لون خلفية الشريط",
          currentHex = ticker.backgroundColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(backgroundColorHex = hex) } },
        )
      }

      LabeledSlider(
        label = "شفافية الخلفية",
        valueText = "${(ticker.backgroundAlpha * 100).toInt()}%",
        value = ticker.backgroundAlpha,
        range = 0.05f..1.0f,
        onValueChange = { v -> onUpdateTicker { it.copy(backgroundAlpha = v) } },
      )

      // Background Image Upload
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !uiState.isUploadingAsset && !uiState.isBusy, role = Role.Button) {
              bgImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        if (uiState.isUploadingAsset) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
        } else {
          Icon(TarfIcons.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("رفع صورة خلفية للشريط", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
      }

      if (!ticker.backgroundImageUrl.isNullOrBlank()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          AsyncImage(
            model = ticker.backgroundImageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp)),
          )
          IconButton(onClick = onClearBackgroundImage) {
            Icon(TarfIcons.DeleteOutline, contentDescription = "إزالة الصورة", tint = VibrantPink)
          }
        }
      }

      ToggleRow(
        label = "إظهار برواز الشريط",
        checked = ticker.borderEnabled,
        onCheckedChange = { enabled -> onUpdateTicker { it.copy(borderEnabled = enabled) } },
      )
      if (ticker.borderEnabled) {
        HexColorPickerRow(
          label = "لون برواز الشريط",
          currentHex = ticker.borderColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(borderColorHex = hex) } },
        )
        LabeledSlider(
          label = "سماكة البرواز",
          valueText = String.format(Locale.US, "%.1f dp", ticker.borderWidthDp),
          value = ticker.borderWidthDp,
          range = 0f..6f,
          onValueChange = { v -> onUpdateTicker { it.copy(borderWidthDp = v) } },
        )
      }

      LabeledSlider(
        label = "ارتفاع الشريط",
        valueText = "${ticker.heightDp.toInt()} dp",
        value = ticker.heightDp,
        range = 30f..88f,
        onValueChange = { v -> onUpdateTicker { it.copy(heightDp = v) } },
      )
      LabeledSlider(
        label = "عرض الشريط (%)",
        valueText = "${ticker.widthPercent.toInt()}%",
        value = ticker.widthPercent,
        range = 70f..100f,
        onValueChange = { v -> onUpdateTicker { it.copy(widthPercent = v) } },
      )
      LabeledSlider(
        label = "استدارة الزوايا",
        valueText = "${ticker.cornerRadiusDp.toInt()} dp",
        value = ticker.cornerRadiusDp,
        range = 0f..32f,
        onValueChange = { v -> onUpdateTicker { it.copy(cornerRadiusDp = v) } },
      )
      LabeledSlider(
        label = "الظل والارتفاع",
        valueText = "${ticker.elevationDp.toInt()} dp",
        value = ticker.elevationDp,
        range = 0f..24f,
        onValueChange = { v -> onUpdateTicker { it.copy(elevationDp = v) } },
      )
      ToggleRow(
        label = "تفعيل توهج الشريط",
        checked = ticker.glowEnabled,
        onCheckedChange = { glow -> onUpdateTicker { it.copy(glowEnabled = glow) } },
      )
      if (ticker.glowEnabled) {
        HexColorPickerRow(
          label = "لون التوهج",
          currentHex = ticker.glowColorHex,
          fieldColors = fieldColors,
          onColorSelected = { hex -> onUpdateTicker { it.copy(glowColorHex = hex) } },
        )
      }
    }

    // Publish / Save / Revert / Restore / Reset Bar
    AdminPublishActionBar(
      isBusy = uiState.isBusy || uiState.isUploadingAsset,
      hasPreviousBackup = uiState.hasPreviousTickerBackup,
      publishTag = "admin_publish_ticker_button",
      saveTag = "admin_save_ticker_draft_button",
      restoreTag = "admin_restore_prev_ticker_button",
      onPublish = onPublish,
      onSaveDraft = onSaveDraft,
      onRevert = onRevert,
      onRestorePrevious = onRestorePrevious,
      onResetDefault = onResetDefault,
    )
  }
}

private data class AdminCountryChoice(val name: String, val flag: String, val dialCode: String)

private val ADMIN_COUNTRIES =
  listOf(
    AdminCountryChoice("السعودية", "🇸🇦", "+966"),
    AdminCountryChoice("الإمارات", "🇦🇪", "+971"),
    AdminCountryChoice("مصر", "🇪🇬", "+20"),
    AdminCountryChoice("الكويت", "🇰🇼", "+965"),
    AdminCountryChoice("قطر", "🇶🇦", "+974"),
    AdminCountryChoice("الأردن", "🇯🇴", "+962"),
    AdminCountryChoice("المغرب", "🇲🇦", "+212"),
    AdminCountryChoice("العراق", "🇮🇶", "+964"),
  )

@Composable
internal fun AdminAdsControlSection(
  uiState: AdminControlUiState,
  fieldColors: TextFieldColors,
  onRefreshAds: () -> Unit,
  onSaveAd: (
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
  onUpdateCardPolicy: ((CardPolicyConfig) -> CardPolicyConfig) -> Unit = {},
  onAddExtraSocialPlatform: (String, String) -> Unit = { _, _ -> },
  onRemoveExtraSocialPlatform: (String) -> Unit = {},
  onPublishCardPolicy: () -> Unit = {},
) {
  var isFormOpen by remember { mutableStateOf(false) }
  var editingAd by remember { mutableStateOf<AdvertiserAd?>(null) }
  var pendingDeleteId by remember { mutableStateOf<String?>(null) }
  var newPlatformName by remember { mutableStateOf("") }
  var newPlatformDomain by remember { mutableStateOf("") }

  if (isFormOpen) {
    AdminAdEditorForm(
      editingAd = editingAd,
      nextOrderDefault = uiState.adminAds.size,
      isBusy = uiState.isBusy,
      extraAllowedPlatforms = uiState.publishedCardPolicy.extraPlatforms,
      fieldColors = fieldColors,
      onCancel = {
        isFormOpen = false
        editingAd = null
      },
      onSubmit = { id, name, country, flag, dial, desc, placement, active, verified, order, starts, ends, glow, frame, existingPath, newUri, wa, links ->
        onSaveAd(
          id, name, country, flag, dial, desc, placement, active, verified, order, starts, ends, glow, frame, existingPath, newUri, wa, links,
        ) {
          isFormOpen = false
          editingAd = null
        }
      },
    )
    return
  }

  val activeCount = uiState.adminAds.count { it.isActive }
  val hiddenCount = uiState.adminAds.size - activeCount

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Summary Metrics & Create Button
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MetricPill(label = "الإجمالي", value = "${uiState.adminAds.size}", accent = CyanFrameStart, modifier = Modifier.weight(1f))
      MetricPill(label = "نشط", value = "$activeCount", accent = EmeraldFrameMid, modifier = Modifier.weight(1f))
      MetricPill(label = "مخفي", value = "$hiddenCount", accent = WarmAmber, modifier = Modifier.weight(1f))
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier =
          Modifier
            .weight(1.4f)
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(PromoPurpleGlow, CyanFrameStart)))
            .clickable(enabled = !uiState.isBusy, role = Role.Button) {
              editingAd = null
              isFormOpen = true
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("admin_add_new_ad_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("إضافة إعلان جديد", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), color = Color.White)
      }

      Row(
        modifier =
          Modifier
            .weight(0.6f)
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .background(GlassSurface)
            .border(1.dp, GlassBorder, CircleShape)
            .clickable(enabled = !uiState.isLoadingAdminAds, role = Role.Button, onClick = onRefreshAds)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = "تحديث", tint = CyanFrameStart, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("تحديث", style = MaterialTheme.typography.labelMedium, color = CyanFrameStart)
      }
    }

    // Legacy Cards Safe Compliance Audit Panel (never deletes automatically)
    if (uiState.legacyAuditReports.isNotEmpty()) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WarmAmber.copy(alpha = 0.12f))
            .border(1.dp, WarmAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("admin_legacy_audit_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(TarfIcons.WarningAmber, contentDescription = null, tint = WarmAmber, modifier = Modifier.size(18.dp))
          Text(
            text = "تنبيه مراجعة الروابط القديمة (${uiState.legacyAuditReports.size} بطاقة)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = WarmAmber,
          )
        }
        Text(
          text = "لم يتم حذف أي بطاقة أو رابط قديم تلقائياً. الروابط غير المطابقة مخفية عن النقر للمستخدمين حتى يتم تصحيحها يدوياً:",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.85f),
        )
        uiState.legacyAuditReports.forEach { report ->
          val targetAd = uiState.adminAds.firstOrNull { it.id == report.adId }
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = report.adName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
              )
              if (report.invalidLinks.isNotEmpty()) {
                Text(
                  text = "روابط غير معتمدة: ${report.invalidLinks.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = VibrantPink,
                )
              }
              if (report.duplicateLinks.isNotEmpty()) {
                Text(
                  text = "منصات مكررة: ${report.duplicateLinks.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = WarmAmber,
                )
              }
            }
            if (targetAd != null) {
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CyanFrameStart.copy(alpha = 0.2f))
                    .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                      editingAd = targetAd
                      isFormOpen = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("admin_audit_edit_ad_${report.adId}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("مراجعة", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
              }
            }
          }
        }
      }
    }

    // Admin-Exclusive Card Frame Policy & Approved Social Platforms Whitelist
    SectionCard(title = "سياسة إطار البطاقات المعتمد ومنصات التواصل") {
      Column(
        modifier = Modifier.fillMaxWidth().testTag("admin_card_policy_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "يُطبّق هذا الإطار تلقائياً على بطاقات جميع المستخدمين ولا يمكن للمستخدم العادي تغييره.",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White.copy(alpha = 0.72f),
        )

        Text(
          text = "لون الإطار المعتمد للبطاقات",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.9f),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CardGlowTheme.entries.forEach { theme ->
            val selected = uiState.draftCardPolicy.defaultGlowTheme == theme
            Box(
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(if (selected) CyanFrameStart.copy(alpha = 0.24f) else GlassSurface)
                  .border(1.dp, if (selected) CyanFrameStart else GlassBorder, CircleShape)
                  .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                    onUpdateCardPolicy { it.copy(defaultGlowTheme = theme) }
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("admin_policy_glow_${theme.name}"),
            ) {
              Text(theme.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }

        Text(
          text = "شكل الإطار المعتمد للبطاقات",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.9f),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CardFrameStyle.entries.forEach { style ->
            val selected = uiState.draftCardPolicy.defaultFrameStyle == style
            Box(
              modifier =
                Modifier
                  .clip(CircleShape)
                  .background(if (selected) WarmAmber.copy(alpha = 0.24f) else GlassSurface)
                  .border(1.dp, if (selected) WarmAmber else GlassBorder, CircleShape)
                  .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                    onUpdateCardPolicy { it.copy(defaultFrameStyle = style) }
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("admin_policy_frame_${style.name}"),
            ) {
              Text(style.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }

        Text(
          text = "منصات تواصل إضافية معتمدة (بجانب المنصات الثماني الأساسية)",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White.copy(alpha = 0.9f),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = newPlatformName,
            onValueChange = { newPlatformName = it.take(30) },
            label = { Text("الاسم") },
            placeholder = { Text("ثريدز", color = Color.White.copy(alpha = 0.35f)) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(0.9f).testTag("admin_extra_platform_name_input"),
          )
          OutlinedTextField(
            value = newPlatformDomain,
            onValueChange = { newPlatformDomain = it.take(64) },
            label = { Text("النطاق") },
            placeholder = { Text("threads.net", color = Color.White.copy(alpha = 0.35f)) },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1.1f).testTag("admin_extra_platform_domain_input"),
          )
          IconButton(
            enabled = !uiState.isBusy && newPlatformName.isNotBlank() && newPlatformDomain.isNotBlank(),
            onClick = {
              onAddExtraSocialPlatform(newPlatformName, newPlatformDomain)
              newPlatformName = ""
              newPlatformDomain = ""
            },
            modifier = Modifier.testTag("admin_add_extra_platform_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = "إضافة منصة", tint = CyanFrameStart)
          }
        }

        if (uiState.draftCardPolicy.extraPlatforms.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            uiState.draftCardPolicy.extraPlatforms.forEach { rule ->
              Row(
                modifier =
                  Modifier
                    .clip(CircleShape)
                    .background(PromoPurpleGlow.copy(alpha = 0.2f))
                    .border(1.dp, PromoPurpleGlow.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${rule.displayNameAr} (${rule.domain})",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                )
                Icon(
                  imageVector = Icons.Filled.Close,
                  contentDescription = "إزالة ${rule.displayNameAr}",
                  tint = VibrantPink,
                  modifier =
                    Modifier
                      .size(16.dp)
                      .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                        onRemoveExtraSocialPlatform(rule.domain)
                      }
                      .testTag("admin_remove_extra_platform_${rule.domain}"),
                )
              }
            }
          }
        }

        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 44.dp)
              .clip(CircleShape)
              .background(Brush.horizontalGradient(listOf(EmeraldFrameMid, CyanFrameStart)))
              .clickable(enabled = !uiState.isBusy, role = Role.Button, onClick = onPublishCardPolicy)
              .padding(horizontal = 14.dp, vertical = 8.dp)
              .testTag("admin_publish_card_policy_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          Icon(TarfIcons.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "اعتماد إطار البطاقات والمنصات للجميع",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
          )
        }
      }
    }

    if (uiState.isLoadingAdminAds) {
      Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = CyanFrameStart, modifier = Modifier.size(28.dp))
      }
    } else if (uiState.adminAds.isEmpty()) {
      Text(
        text = "لا توجد إعلانات حالياً. اضغط «إضافة إعلان جديد» لإنشاء أول إعلان.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.7f),
        modifier = Modifier.padding(vertical = 16.dp),
      )
    } else {
      val ordered = uiState.adminAds.sortedBy { it.displayOrder }
      ordered.forEachIndexed { idx, ad ->
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(GlassSurface)
              .border(1.dp, if (ad.isActive) GlassBorder else WarmAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
              .padding(10.dp)
              .testTag("admin_ad_row_${ad.id}"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Box(modifier = Modifier.size(44.dp).clip(CircleShape)) {
                AdvertiserAvatarPlaceholder(name = ad.name, glowTheme = ad.glowTheme, compact = true, modifier = Modifier.size(44.dp))
                if (!ad.customPhotoUri.isNullOrBlank()) {
                  AsyncImage(
                    model = ad.customPhotoUri,
                    contentDescription = ad.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = "${ad.name} (${ad.countryFlag} ${ad.country})",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
                Text(
                  text = "الترتيب: #${ad.displayOrder + 1} • ${ad.placement.displayNameAr}",
                  style = MaterialTheme.typography.labelSmall,
                  color = CyanFrameStart.copy(alpha = 0.9f),
                )
                if (!ad.startsAtIso.isNullOrBlank() || !ad.endsAtIso.isNullOrBlank()) {
                  Text(
                    text = "الجدولة: ${ad.startsAtIso ?: "فوري"} ← ${ad.endsAtIso ?: "مفتوح"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                  )
                }
              }
            }

            Switch(
              checked = ad.isActive,
              enabled = !uiState.isBusy,
              onCheckedChange = { active -> onToggleAdActive(ad.id, active) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = EmeraldFrameMid),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              IconButton(
                onClick = { onMoveAdOrder(ad.id, true) },
                enabled = !uiState.isBusy && idx > 0,
              ) {
                Icon(TarfIcons.ArrowUpward, contentDescription = "تقديم", tint = Color.White.copy(alpha = if (idx > 0) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onMoveAdOrder(ad.id, false) },
                enabled = !uiState.isBusy && idx < ordered.lastIndex,
              ) {
                Icon(TarfIcons.ArrowDownward, contentDescription = "تأخير", tint = Color.White.copy(alpha = if (idx < ordered.lastIndex) 0.85f else 0.3f), modifier = Modifier.size(18.dp))
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier =
                  Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CyanFrameStart.copy(alpha = 0.16f))
                    .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                      editingAd = ad
                      isFormOpen = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("admin_edit_ad_${ad.id}"),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("تعديل", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
              }

              if (pendingDeleteId == ad.id) {
                Row(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(VibrantPink)
                      .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                        pendingDeleteId = null
                        onDeleteAd(ad)
                      }
                      .padding(horizontal = 10.dp, vertical = 6.dp)
                      .testTag("admin_confirm_delete_ad_${ad.id}"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("تأكيد الحذف", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
              } else {
                Row(
                  modifier =
                    Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(VibrantPink.copy(alpha = 0.16f))
                      .clickable(enabled = !uiState.isBusy, role = Role.Button) {
                        pendingDeleteId = ad.id
                      }
                      .padding(horizontal = 10.dp, vertical = 6.dp)
                      .testTag("admin_delete_ad_${ad.id}"),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(TarfIcons.DeleteOutline, contentDescription = null, tint = VibrantPink, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("حذف", style = MaterialTheme.typography.labelSmall, color = VibrantPink)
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
private fun AdminAdEditorForm(
  editingAd: AdvertiserAd?,
  nextOrderDefault: Int,
  isBusy: Boolean,
  extraAllowedPlatforms: List<CustomSocialPlatformRule>,
  fieldColors: TextFieldColors,
  onCancel: () -> Unit,
  onSubmit: (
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
  ) -> Unit,
) {
  val initialCountry =
    remember(editingAd?.id) {
      ADMIN_COUNTRIES.firstOrNull { it.name == editingAd?.country } ?: ADMIN_COUNTRIES.first()
    }
  var name by remember(editingAd?.id) { mutableStateOf(editingAd?.name.orEmpty()) }
  var selectedCountry by remember(editingAd?.id) { mutableStateOf(initialCountry) }
  var description by remember(editingAd?.id) { mutableStateOf(editingAd?.description.orEmpty()) }
  var placement by remember(editingAd?.id) { mutableStateOf(editingAd?.placement ?: AdPlacement.FEED) }
  var isActive by remember(editingAd?.id) { mutableStateOf(editingAd?.isActive ?: true) }
  var isVerified by remember(editingAd?.id) { mutableStateOf(editingAd?.isVerified ?: false) }
  var displayOrderStr by remember(editingAd?.id) { mutableStateOf((editingAd?.displayOrder ?: nextOrderDefault).toString()) }
  var startsAt by remember(editingAd?.id) { mutableStateOf(editingAd?.startsAtIso?.take(10).orEmpty()) }
  var endsAt by remember(editingAd?.id) { mutableStateOf(editingAd?.endsAtIso?.take(10).orEmpty()) }
  var glowTheme by remember(editingAd?.id) { mutableStateOf(editingAd?.glowTheme ?: CardGlowTheme.PURPLE) }
  var frameStyle by remember(editingAd?.id) { mutableStateOf(editingAd?.frameStyle ?: CardFrameStyle.GLOW) }
  var pickedPhotoUri by remember(editingAd?.id) { mutableStateOf<String?>(null) }
  var whatsappNumber by remember(editingAd?.id) {
    mutableStateOf(
      extractLocalWhatsAppNumber(
        editingAd?.socialLinks?.firstOrNull { it.platform == SocialPlatform.WHATSAPP }?.url,
        initialCountry.dialCode,
      ),
    )
  }
  var socialLinkInputs by remember(editingAd?.id) {
    val existing =
      editingAd?.socialLinks
        ?.filter { it.platform != SocialPlatform.WHATSAPP }
        ?.map { it.url }
        .orEmpty()
    mutableStateOf(if (existing.isEmpty()) listOf("") else existing)
  }

  val linkValidationBatch =
    remember(socialLinkInputs, extraAllowedPlatforms) {
      SocialLinkValidator.validateSocialLinksList(
        rawLinks = socialLinkInputs,
        extraPlatforms = extraAllowedPlatforms,
      )
    }

  val photoPicker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) pickedPhotoUri = uri.toString()
    }

  val previewAd =
    AdvertiserAd(
      id = editingAd?.id ?: "preview_ad",
      name = name.ifBlank { "معاينة الإعلان" },
      country = selectedCountry.name,
      countryFlag = selectedCountry.flag,
      isVerified = isVerified,
      glowTheme = glowTheme,
      frameStyle = frameStyle,
      customPhotoUri = pickedPhotoUri ?: editingAd?.customPhotoUri,
      socialLinks =
        buildList {
          buildWhatsAppLink(whatsappNumber, selectedCountry.dialCode)?.let { add(it) }
          linkValidationBatch.validLinks.forEach { add(it.toSocialLink()) }
        },
      description = description,
      placement = placement,
      isActive = isActive,
      displayOrder = displayOrderStr.toIntOrNull() ?: 0,
      startsAtIso = startsAt.ifBlank { null },
      endsAtIso = endsAt.ifBlank { null },
    )

  Column(
    modifier = Modifier.fillMaxWidth().testTag("admin_ad_editor_form"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = if (editingAd == null) "إضافة إعلان جديد" else "تعديل الإعلان",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = CyanFrameStart,
      )
      IconButton(onClick = onCancel) {
        Icon(Icons.Filled.Close, contentDescription = "إلغاء", tint = Color.White.copy(alpha = 0.8f))
      }
    }

    // Live Card Preview before publishing
    Box(
      modifier = Modifier.fillMaxWidth(),
      contentAlignment = Alignment.Center,
    ) {
      Box(modifier = Modifier.width(190.dp)) {
        AdvertiserCard(
          ad = previewAd,
          isFavorite = false,
          isOwner = false,
          extraAllowedPlatforms = extraAllowedPlatforms,
          onToggleFavorite = {},
          onCardClick = {},
          onSocialClick = {},
          onOpenChat = {},
        )
      }
    }

    // Photo Picker
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 44.dp)
          .clip(CircleShape)
          .background(GlassSurface)
          .border(1.dp, CyanFrameStart.copy(alpha = 0.5f), CircleShape)
          .clickable(enabled = !isBusy, role = Role.Button) {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          }
          .padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(TarfIcons.AddPhotoAlternate, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(6.dp))
      Text("اختيار صورة الإعلان", style = MaterialTheme.typography.labelLarge, color = CyanFrameStart)
    }

    OutlinedTextField(
      value = name,
      onValueChange = { name = it.take(60) },
      label = { Text("اسم المعلن / عنوان الإعلان *") },
      singleLine = true,
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_ad_name_input"),
    )

    OutlinedTextField(
      value = description,
      onValueChange = { description = it.take(400) },
      label = { Text("وصف ومحتوى الإعلان (اختياري)") },
      minLines = 2,
      maxLines = 3,
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_ad_desc_input"),
    )

    // Country chips
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      ADMIN_COUNTRIES.forEach { country ->
        val selected = selectedCountry.name == country.name
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) CyanFrameStart else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { selectedCountry = country }
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text("${country.flag} ${country.name}", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    OutlinedTextField(
      value = whatsappNumber,
      onValueChange = { whatsappNumber = it },
      label = { Text("رقم واتساب (${selectedCountry.dialCode})") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth().testTag("admin_ad_whatsapp_input"),
    )

    socialLinkInputs.forEachIndexed { idx, linkValue ->
      val fieldState = linkValidationBatch.fieldStates.getOrElse(idx) { SocialLinkFieldState.Empty }
      val hasError = fieldState is SocialLinkFieldState.Rejected || fieldState is SocialLinkFieldState.Duplicate
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = linkValue,
            onValueChange = { next ->
              socialLinkInputs = socialLinkInputs.toMutableList().also { it[idx] = next }
            },
            label = { Text("رابط حساب تواصل اجتماعي معتمد ${if (idx == 0) "(اختياري)" else "#${idx + 1}"}") },
            isError = hasError,
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).testTag("admin_ad_social_link_$idx"),
          )
          if (socialLinkInputs.size > 1) {
            IconButton(
              enabled = !isBusy,
              onClick = {
                socialLinkInputs = socialLinkInputs.toMutableList().also { it.removeAt(idx) }
              },
            ) {
              Icon(Icons.Filled.Close, contentDescription = "حذف الرابط", tint = VibrantPink)
            }
          }
        }
        when (fieldState) {
          is SocialLinkFieldState.Rejected ->
            Text(
              text = "${fieldState.title}: ${fieldState.message}",
              style = MaterialTheme.typography.labelSmall,
              color = VibrantPink,
            )
          is SocialLinkFieldState.Duplicate ->
            Text(
              text = "${fieldState.title}: ${fieldState.message}",
              style = MaterialTheme.typography.labelSmall,
              color = WarmAmber,
            )
          else -> Unit
        }
      }
    }

    if (socialLinkInputs.size < 6) {
      Row(
        modifier =
          Modifier
            .clip(CircleShape)
            .background(GlassSurface)
            .border(1.dp, CyanFrameStart.copy(alpha = 0.45f), CircleShape)
            .clickable(enabled = !isBusy, role = Role.Button) {
              socialLinkInputs = socialLinkInputs + ""
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = CyanFrameStart, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("إضافة حساب تواصل آخر", style = MaterialTheme.typography.labelSmall, color = CyanFrameStart)
      }
    }

    // Placement selection
    Text("مكان ظهور الإعلان", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      AdPlacement.entries.forEach { item ->
        val selected = placement == item
        Box(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) PromoPurpleGlow.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) PromoPurpleGlow else GlassBorder, RoundedCornerShape(10.dp))
              .clickable(role = Role.Button) { placement = item }
              .padding(vertical = 8.dp, horizontal = 4.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(item.displayNameAr, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = Color.White, maxLines = 1)
        }
      }
    }

    // Schedule dates + display order
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = startsAt,
        onValueChange = { startsAt = it.take(10) },
        label = { Text("تاريخ البداية") },
        placeholder = { Text("YYYY-MM-DD", color = Color.White.copy(alpha = 0.35f)) },
        singleLine = true,
        colors = fieldColors,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.weight(1f),
      )
      OutlinedTextField(
        value = endsAt,
        onValueChange = { endsAt = it.take(10) },
        label = { Text("تاريخ النهاية") },
        placeholder = { Text("YYYY-MM-DD", color = Color.White.copy(alpha = 0.35f)) },
        singleLine = true,
        colors = fieldColors,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.weight(1f),
      )
    }

    OutlinedTextField(
      value = displayOrderStr,
      onValueChange = { displayOrderStr = it.filter(Char::isDigit).take(4) },
      label = { Text("رقم الترتيب (0 يظهر أولاً)") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      colors = fieldColors,
      shape = RoundedCornerShape(10.dp),
      modifier = Modifier.fillMaxWidth(),
    )

    ToggleRow(label = "تفعيل الإعلان ونشره للجميع", checked = isActive, onCheckedChange = { isActive = it })
    ToggleRow(label = "علامة التوثيق الزرقاء", checked = isVerified, onCheckedChange = { isVerified = it })

    // Glow & Frame style selectors
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CardGlowTheme.entries.forEach { theme ->
        val selected = glowTheme == theme
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) CyanFrameStart.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) CyanFrameStart else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { glowTheme = theme }
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(theme.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      CardFrameStyle.entries.forEach { style ->
        val selected = frameStyle == style
        Box(
          modifier =
            Modifier
              .clip(CircleShape)
              .background(if (selected) WarmAmber.copy(alpha = 0.22f) else GlassSurface)
              .border(1.dp, if (selected) WarmAmber else GlassBorder, CircleShape)
              .clickable(role = Role.Button) { frameStyle = style }
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(style.displayNameAr, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
      }
    }

    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(CircleShape)
          .background(
            if (linkValidationBatch.hasErrors) {
              Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.55f), Color.Gray.copy(alpha = 0.45f)))
            } else {
              Brush.horizontalGradient(listOf(EmeraldFrameMid, CyanFrameStart))
            },
          )
          .clickable(enabled = !isBusy && !linkValidationBatch.hasErrors, role = Role.Button) {
            onSubmit(
              editingAd?.id,
              name,
              selectedCountry.name,
              selectedCountry.flag,
              selectedCountry.dialCode,
              description,
              placement,
              isActive,
              isVerified,
              displayOrderStr.toIntOrNull() ?: 0,
              startsAt.ifBlank { null },
              endsAt.ifBlank { null },
              glowTheme,
              frameStyle,
              editingAd?.photoPath,
              pickedPhotoUri,
              whatsappNumber,
              socialLinkInputs.map(String::trim).filter(String::isNotEmpty),
            )
          }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("admin_save_ad_submit_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (isBusy) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
      } else {
        Icon(TarfIcons.Save, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (editingAd == null) "حفظ ونشر الإعلان" else "حفظ تعديلات الإعلان",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
          color = Color.White,
        )
      }
    }
  }
}

@Composable
private fun MetricPill(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(accent.copy(alpha = 0.14f))
        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        .padding(vertical = 8.dp, horizontal = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = accent)
    Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
  }
}
