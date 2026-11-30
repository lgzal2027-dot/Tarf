package com.example.header

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class HeaderFontOption(val key: String, val labelAr: String) {
  CAIRO("cairo", "القاهرة (Cairo)"),
  TAJAWAL("tajawal", "تجول (Tajawal)"),
  ALMARAI("almarai", "المراعي (Almarai)"),
  CHANGA("changa", "تشانغا (Changa)"),
  AMIRI("amiri", "أميري (Amiri)"),
  ;

  companion object {
    fun fromKey(key: String?): HeaderFontOption =
      entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CAIRO
  }
}

enum class HeaderTitleAlignment(val key: String, val labelAr: String) {
  START("start", "يمين"),
  CENTER("center", "وسط"),
  END("end", "يسار"),
  ;

  fun toTextAlign(): TextAlign =
    when (this) {
      START -> TextAlign.Start
      CENTER -> TextAlign.Center
      END -> TextAlign.End
    }

  companion object {
    fun fromKey(key: String?): HeaderTitleAlignment =
      entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: START
  }
}

enum class HeaderGradientDirection(val key: String, val labelAr: String) {
  HORIZONTAL("horizontal", "أفقي"),
  VERTICAL("vertical", "عمودي"),
  DIAGONAL("diagonal", "قطري"),
  ;

  companion object {
    fun fromKey(key: String?): HeaderGradientDirection =
      entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: HORIZONTAL
  }
}

@Keep
@IgnoreExtraProperties
data class HeaderConfig(
  val titleText: String = DEFAULT_TITLE,
  val presetId: String = "glass",
  val fontFamily: String = HeaderFontOption.CAIRO.key,
  val fontWeight: Int = 800,
  val fontSizeSp: Float = 18f,
  val textColorHex: String = "#FFFFFF",
  val textAlpha: Float = 1.0f,
  val textShadowEnabled: Boolean = false,
  val textShadowColorHex: String = "#000000",
  val textShadowBlur: Float = 4f,
  val textShadowOffsetX: Float = 0f,
  val textShadowOffsetY: Float = 2f,
  val textStrokeEnabled: Boolean = false,
  val textStrokeColorHex: String = "#00E5FF",
  val textStrokeWidth: Float = 1.5f,
  val textLetterSpacing: Float = 0f,
  val titleAlignment: String = HeaderTitleAlignment.START.key,
  val backgroundColorHex: String = "#151A2E",
  val useGradient: Boolean = false,
  val gradientStartHex: String = "#1D1340",
  val gradientEndHex: String = "#0B253C",
  val gradientDirection: String = HeaderGradientDirection.HORIZONTAL.key,
  val backgroundAlpha: Float = 0.85f,
  val glassEffectEnabled: Boolean = true,
  val cornerRadiusDp: Float = 16f,
  val borderColorHex: String = "#33426E",
  val borderWidthDp: Float = 1f,
  val elevationDp: Float = 10f,
  val glowColorHex: String = "#000000",
  val glowIntensity: Float = 0.55f,
  val minHeightDp: Float = 60f,
  val paddingHorizontalDp: Float = 14f,
  val paddingVerticalDp: Float = 10f,
  val version: Int = 1,
  val updatedAt: Timestamp? = null,
  val updatedByUid: String = "",
) {

  fun resolvedFontWeight(): FontWeight =
    when {
      fontWeight >= 900 -> FontWeight.Black
      fontWeight >= 800 -> FontWeight.ExtraBold
      fontWeight >= 700 -> FontWeight.Bold
      fontWeight >= 600 -> FontWeight.SemiBold
      fontWeight >= 500 -> FontWeight.Medium
      else -> FontWeight.Normal
    }

  fun sanitized(): HeaderConfig {
    val cleanTitle = titleText.trim().ifEmpty { DEFAULT_TITLE }.take(MAX_TITLE_LENGTH)
    val cleanPreset =
      presetId.trim().lowercase(java.util.Locale.US).takeIf { PRESET_REGEX.matches(it) } ?: "glass"
    return copy(
      titleText = cleanTitle,
      presetId = cleanPreset,
      fontFamily = HeaderFontOption.fromKey(fontFamily).key,
      fontWeight = fontWeight.coerceIn(400, 900),
      fontSizeSp = fontSizeSp.coerceFiniteIn(14f, 28f, Default.fontSizeSp),
      textColorHex = normalizeHexColor(textColorHex, "#FFFFFF"),
      textAlpha = textAlpha.coerceFiniteIn(0.2f, 1.0f, Default.textAlpha),
      textShadowColorHex = normalizeHexColor(textShadowColorHex, "#000000"),
      textShadowBlur = textShadowBlur.coerceFiniteIn(0f, 24f, Default.textShadowBlur),
      textShadowOffsetX = textShadowOffsetX.coerceFiniteIn(-12f, 12f, Default.textShadowOffsetX),
      textShadowOffsetY = textShadowOffsetY.coerceFiniteIn(-12f, 12f, Default.textShadowOffsetY),
      textStrokeColorHex = normalizeHexColor(textStrokeColorHex, "#00E5FF"),
      textStrokeWidth = textStrokeWidth.coerceFiniteIn(0f, 6f, Default.textStrokeWidth),
      textLetterSpacing = textLetterSpacing.coerceFiniteIn(-1f, 6f, Default.textLetterSpacing),
      titleAlignment = HeaderTitleAlignment.fromKey(titleAlignment).key,
      backgroundColorHex = normalizeHexColor(backgroundColorHex, "#151A2E"),
      gradientStartHex = normalizeHexColor(gradientStartHex, "#1D1340"),
      gradientEndHex = normalizeHexColor(gradientEndHex, "#0B253C"),
      gradientDirection = HeaderGradientDirection.fromKey(gradientDirection).key,
      backgroundAlpha = backgroundAlpha.coerceFiniteIn(0.1f, 1.0f, Default.backgroundAlpha),
      cornerRadiusDp = cornerRadiusDp.coerceFiniteIn(0f, 32f, Default.cornerRadiusDp),
      borderColorHex = normalizeHexColor(borderColorHex, "#33426E"),
      borderWidthDp = borderWidthDp.coerceFiniteIn(0f, 6f, Default.borderWidthDp),
      elevationDp = elevationDp.coerceFiniteIn(0f, 28f, Default.elevationDp),
      glowColorHex = normalizeHexColor(glowColorHex, "#000000"),
      glowIntensity = glowIntensity.coerceFiniteIn(0f, 1.0f, Default.glowIntensity),
      minHeightDp = minHeightDp.coerceFiniteIn(52f, 108f, Default.minHeightDp),
      paddingHorizontalDp = paddingHorizontalDp.coerceFiniteIn(8f, 28f, Default.paddingHorizontalDp),
      paddingVerticalDp = paddingVerticalDp.coerceFiniteIn(6f, 24f, Default.paddingVerticalDp),
      version = version.coerceIn(1, 1_000_000),
    )
  }

  /**
   * Returns a visual-only copy ignoring metadata (version, updatedAt, updatedByUid)
   * so the editor can accurately detect unpublished visual differences.
   */
  fun visualSignature(): HeaderConfig =
    sanitized().copy(version = 1, updatedAt = null, updatedByUid = "")

  fun toFirestoreMap(adminUid: String, targetVersion: Int): Map<String, Any> {
    val safe = sanitized()
    return mapOf(
      "titleText" to safe.titleText,
      "presetId" to safe.presetId,
      "fontFamily" to safe.fontFamily,
      "fontWeight" to safe.fontWeight,
      "fontSizeSp" to safe.fontSizeSp.toDouble(),
      "textColorHex" to safe.textColorHex,
      "textAlpha" to safe.textAlpha.toDouble(),
      "textShadowEnabled" to safe.textShadowEnabled,
      "textShadowColorHex" to safe.textShadowColorHex,
      "textShadowBlur" to safe.textShadowBlur.toDouble(),
      "textShadowOffsetX" to safe.textShadowOffsetX.toDouble(),
      "textShadowOffsetY" to safe.textShadowOffsetY.toDouble(),
      "textStrokeEnabled" to safe.textStrokeEnabled,
      "textStrokeColorHex" to safe.textStrokeColorHex,
      "textStrokeWidth" to safe.textStrokeWidth.toDouble(),
      "textLetterSpacing" to safe.textLetterSpacing.toDouble(),
      "titleAlignment" to safe.titleAlignment,
      "backgroundColorHex" to safe.backgroundColorHex,
      "useGradient" to safe.useGradient,
      "gradientStartHex" to safe.gradientStartHex,
      "gradientEndHex" to safe.gradientEndHex,
      "gradientDirection" to safe.gradientDirection,
      "backgroundAlpha" to safe.backgroundAlpha.toDouble(),
      "glassEffectEnabled" to safe.glassEffectEnabled,
      "cornerRadiusDp" to safe.cornerRadiusDp.toDouble(),
      "borderColorHex" to safe.borderColorHex,
      "borderWidthDp" to safe.borderWidthDp.toDouble(),
      "elevationDp" to safe.elevationDp.toDouble(),
      "glowColorHex" to safe.glowColorHex,
      "glowIntensity" to safe.glowIntensity.toDouble(),
      "minHeightDp" to safe.minHeightDp.toDouble(),
      "paddingHorizontalDp" to safe.paddingHorizontalDp.toDouble(),
      "paddingVerticalDp" to safe.paddingVerticalDp.toDouble(),
      "version" to targetVersion.coerceIn(1, 1_000_000),
      "updatedAt" to FieldValue.serverTimestamp(),
      "updatedByUid" to adminUid,
    )
  }

  companion object {
    const val DEFAULT_TITLE = "تعارف"
    const val MAX_TITLE_LENGTH = 40
    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}([0-9A-Fa-f]{2})?$")
    private val PRESET_REGEX = Regex("^[a-z0-9_]{2,32}$")

    val Default = HeaderConfig()

    fun isValidHexColor(raw: String): Boolean = HEX_COLOR_REGEX.matches(raw.trim())

    fun normalizeHexColor(raw: String, fallback: String): String {
      val cleaned =
        raw.trim().let { if (it.startsWith("#")) it else "#$it" }.uppercase(java.util.Locale.US)
      return if (HEX_COLOR_REGEX.matches(cleaned)) cleaned else fallback
    }

    private fun Float.coerceFiniteIn(min: Float, max: Float, fallback: Float): Float =
      if (isFinite()) coerceIn(min, max) else fallback

    fun parseColorOr(hex: String, fallback: Color): Color {
      val normalized = normalizeHexColor(hex, "")
      if (normalized.isEmpty()) return fallback
      return runCatching {
        val raw = normalized.removePrefix("#")
        val argb =
          when (raw.length) {
            6 -> (0xFF000000L or raw.toLong(16))
            8 -> raw.toLong(16)
            else -> return fallback
          }
        Color(argb.toInt())
      }.getOrDefault(fallback)
    }

    fun fromDocument(snapshot: DocumentSnapshot): HeaderConfig? {
      if (!snapshot.exists()) return null
      val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      fun str(key: String, def: String): String = (data[key] as? String) ?: def
      fun flt(key: String, def: Float): Float = (data[key] as? Number)?.toFloat() ?: def
      fun intVal(key: String, def: Int): Int = (data[key] as? Number)?.toInt() ?: def
      fun bool(key: String, def: Boolean): Boolean = (data[key] as? Boolean) ?: def

      return HeaderConfig(
        titleText = str("titleText", Default.titleText),
        presetId = str("presetId", Default.presetId),
        fontFamily = str("fontFamily", Default.fontFamily),
        fontWeight = intVal("fontWeight", Default.fontWeight),
        fontSizeSp = flt("fontSizeSp", Default.fontSizeSp),
        textColorHex = str("textColorHex", Default.textColorHex),
        textAlpha = flt("textAlpha", Default.textAlpha),
        textShadowEnabled = bool("textShadowEnabled", Default.textShadowEnabled),
        textShadowColorHex = str("textShadowColorHex", Default.textShadowColorHex),
        textShadowBlur = flt("textShadowBlur", Default.textShadowBlur),
        textShadowOffsetX = flt("textShadowOffsetX", Default.textShadowOffsetX),
        textShadowOffsetY = flt("textShadowOffsetY", Default.textShadowOffsetY),
        textStrokeEnabled = bool("textStrokeEnabled", Default.textStrokeEnabled),
        textStrokeColorHex = str("textStrokeColorHex", Default.textStrokeColorHex),
        textStrokeWidth = flt("textStrokeWidth", Default.textStrokeWidth),
        textLetterSpacing = flt("textLetterSpacing", Default.textLetterSpacing),
        titleAlignment = str("titleAlignment", Default.titleAlignment),
        backgroundColorHex = str("backgroundColorHex", Default.backgroundColorHex),
        useGradient = bool("useGradient", Default.useGradient),
        gradientStartHex = str("gradientStartHex", Default.gradientStartHex),
        gradientEndHex = str("gradientEndHex", Default.gradientEndHex),
        gradientDirection = str("gradientDirection", Default.gradientDirection),
        backgroundAlpha = flt("backgroundAlpha", Default.backgroundAlpha),
        glassEffectEnabled = bool("glassEffectEnabled", Default.glassEffectEnabled),
        cornerRadiusDp = flt("cornerRadiusDp", Default.cornerRadiusDp),
        borderColorHex = str("borderColorHex", Default.borderColorHex),
        borderWidthDp = flt("borderWidthDp", Default.borderWidthDp),
        elevationDp = flt("elevationDp", Default.elevationDp),
        glowColorHex = str("glowColorHex", Default.glowColorHex),
        glowIntensity = flt("glowIntensity", Default.glowIntensity),
        minHeightDp = flt("minHeightDp", Default.minHeightDp),
        paddingHorizontalDp = flt("paddingHorizontalDp", Default.paddingHorizontalDp),
        paddingVerticalDp = flt("paddingVerticalDp", Default.paddingVerticalDp),
        version = intVal("version", 1),
        updatedAt = data["updatedAt"] as? Timestamp,
        updatedByUid = str("updatedByUid", ""),
      ).sanitized()
    }
  }
}

private fun Float.coerceFiniteIn(min: Float, max: Float, fallback: Float): Float =
  if (isFinite()) coerceIn(min, max) else fallback

enum class HeaderVerticalAlignment(val key: String, val labelAr: String) {
  TOP("top", "أعلى"),
  CENTER("center", "وسط"),
  BOTTOM("bottom", "أسفل"),
  ;

  companion object {
    fun fromKey(raw: String?): HeaderVerticalAlignment =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: CENTER
  }
}

enum class FramePartType(val key: String, val labelAr: String) {
  FULL_FRAME("FULL_FRAME", "برواز كامل"),
  TOP_LEFT_CORNER("TOP_LEFT_CORNER", "الزاوية العلوية اليسرى"),
  TOP_RIGHT_CORNER("TOP_RIGHT_CORNER", "الزاوية العلوية اليمنى"),
  BOTTOM_LEFT_CORNER("BOTTOM_LEFT_CORNER", "الزاوية السفلية اليسرى"),
  BOTTOM_RIGHT_CORNER("BOTTOM_RIGHT_CORNER", "الزاوية السفلية اليمنى"),
  HORIZONTAL_EDGE("HORIZONTAL_EDGE", "حافة أفقية (علوية/سفلية)"),
  VERTICAL_EDGE("VERTICAL_EDGE", "حافة عمودية (يمنى/يسرى)"),
  INSUFFICIENT_FRAGMENT("INSUFFICIENT_FRAGMENT", "جزء غير كافٍ — يرجى إضافة وصف"),
  ;

  companion object {
    fun fromKey(raw: String?): FramePartType =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: FULL_FRAME
  }
}

data class NineSliceInsets(
  val leftRatio: Float = 0.18f,
  val topRatio: Float = 0.24f,
  val rightRatio: Float = 0.18f,
  val bottomRatio: Float = 0.24f,
) {
  fun sanitized(): NineSliceInsets =
    copy(
      leftRatio = leftRatio.coerceFiniteIn(0.05f, 0.42f, 0.18f),
      topRatio = topRatio.coerceFiniteIn(0.05f, 0.42f, 0.24f),
      rightRatio = rightRatio.coerceFiniteIn(0.05f, 0.42f, 0.18f),
      bottomRatio = bottomRatio.coerceFiniteIn(0.05f, 0.42f, 0.24f),
    )

  fun toJson(): JSONObject {
    val safe = sanitized()
    return JSONObject().apply {
      put("left", safe.leftRatio.toDouble())
      put("top", safe.topRatio.toDouble())
      put("right", safe.rightRatio.toDouble())
      put("bottom", safe.bottomRatio.toDouble())
    }
  }

  companion object {
    fun fromJson(obj: JSONObject?): NineSliceInsets {
      if (obj == null) return NineSliceInsets()
      return NineSliceInsets(
        leftRatio = obj.optDouble("left", 0.18).toFloat(),
        topRatio = obj.optDouble("top", 0.24).toFloat(),
        rightRatio = obj.optDouble("right", 0.18).toFloat(),
        bottomRatio = obj.optDouble("bottom", 0.24).toFloat(),
      ).sanitized()
    }
  }
}

data class SmartFrameConfig(
  val enabled: Boolean = false,
  val assetId: String? = null,
  val originalFramePath: String? = null,
  val originalFrameUrl: String? = null,
  val processedFramePath: String? = null,
  val processedFrameUrl: String? = null,
  val detectedPart: FramePartType = FramePartType.FULL_FRAME,
  val descriptionHint: String = "",
  val nineSliceEnabled: Boolean = true,
  val nineSliceInsets: NineSliceInsets = NineSliceInsets(),
  val thicknessScale: Float = 1.0f,
  val marginHorizontalDp: Float = 0f,
  val marginVerticalDp: Float = 0f,
  val offsetXDp: Float = 0f,
  val offsetYDp: Float = 0f,
  val opacity: Float = 1.0f,
  val tintEnabled: Boolean = false,
  val tintColorHex: String = "#F59E0B",
) {
  val hasValidFrameAsset: Boolean
    get() = !processedFrameUrl.isNullOrBlank()

  fun sanitized(): SmartFrameConfig =
    copy(
      assetId = assetId?.trim()?.takeIf { it.isNotEmpty() },
      originalFramePath = originalFramePath?.trim()?.takeIf { it.isNotEmpty() },
      originalFrameUrl = originalFrameUrl?.trim()?.takeIf { it.isNotEmpty() },
      processedFramePath = processedFramePath?.trim()?.takeIf { it.isNotEmpty() },
      processedFrameUrl = processedFrameUrl?.trim()?.takeIf { it.isNotEmpty() },
      descriptionHint = descriptionHint.trim().take(400),
      nineSliceInsets = nineSliceInsets.sanitized(),
      thicknessScale = thicknessScale.coerceFiniteIn(0.45f, 2.2f, 1.0f),
      marginHorizontalDp = marginHorizontalDp.coerceFiniteIn(-16f, 24f, 0f),
      marginVerticalDp = marginVerticalDp.coerceFiniteIn(-16f, 24f, 0f),
      offsetXDp = offsetXDp.coerceFiniteIn(-24f, 24f, 0f),
      offsetYDp = offsetYDp.coerceFiniteIn(-24f, 24f, 0f),
      opacity = opacity.coerceFiniteIn(0.1f, 1.0f, 1.0f),
      tintColorHex = HeaderConfig.normalizeHexColor(tintColorHex, "#F59E0B"),
    )

  fun toJson(): JSONObject {
    val safe = sanitized()
    return JSONObject().apply {
      put("enabled", safe.enabled)
      put("asset_id", safe.assetId ?: JSONObject.NULL)
      put("original_frame_path", safe.originalFramePath ?: JSONObject.NULL)
      put("original_frame_url", safe.originalFrameUrl ?: JSONObject.NULL)
      put("processed_frame_path", safe.processedFramePath ?: JSONObject.NULL)
      put("processed_frame_url", safe.processedFrameUrl ?: JSONObject.NULL)
      put("detected_part", safe.detectedPart.key)
      put("description_hint", safe.descriptionHint)
      put("nine_slice_enabled", safe.nineSliceEnabled)
      put("nine_slice_insets", safe.nineSliceInsets.toJson())
      put("thickness_scale", safe.thicknessScale.toDouble())
      put("margin_horizontal_dp", safe.marginHorizontalDp.toDouble())
      put("margin_vertical_dp", safe.marginVerticalDp.toDouble())
      put("offset_x_dp", safe.offsetXDp.toDouble())
      put("offset_y_dp", safe.offsetYDp.toDouble())
      put("opacity", safe.opacity.toDouble())
      put("tint_enabled", safe.tintEnabled)
      put("tint_color_hex", safe.tintColorHex)
    }
  }

  companion object {
    val Disabled = SmartFrameConfig()

    fun fromJson(obj: JSONObject?): SmartFrameConfig {
      if (obj == null) return Disabled
      return SmartFrameConfig(
        enabled = obj.optBoolean("enabled", false),
        assetId = obj.optNullableString("asset_id"),
        originalFramePath = obj.optNullableString("original_frame_path"),
        originalFrameUrl = obj.optNullableString("original_frame_url"),
        processedFramePath = obj.optNullableString("processed_frame_path"),
        processedFrameUrl = obj.optNullableString("processed_frame_url"),
        detectedPart = FramePartType.fromKey(obj.optNullableString("detected_part")),
        descriptionHint = obj.optNullableString("description_hint").orEmpty(),
        nineSliceEnabled = obj.optBoolean("nine_slice_enabled", true),
        nineSliceInsets = NineSliceInsets.fromJson(obj.optJSONObject("nine_slice_insets")),
        thicknessScale = obj.optDouble("thickness_scale", 1.0).toFloat(),
        marginHorizontalDp = obj.optDouble("margin_horizontal_dp", 0.0).toFloat(),
        marginVerticalDp = obj.optDouble("margin_vertical_dp", 0.0).toFloat(),
        offsetXDp = obj.optDouble("offset_x_dp", 0.0).toFloat(),
        offsetYDp = obj.optDouble("offset_y_dp", 0.0).toFloat(),
        opacity = obj.optDouble("opacity", 1.0).toFloat(),
        tintEnabled = obj.optBoolean("tint_enabled", false),
        tintColorHex = obj.optNullableString("tint_color_hex") ?: "#F59E0B",
      ).sanitized()
    }
  }
}

/**
 * Full Header Design Configuration managed by the Admin Control Center and stored in Supabase.
 * Embeds the existing [HeaderConfig] so all existing presets, extractors, and rules remain compatible.
 */
data class HeaderDesignConfig(
  val base: HeaderConfig = HeaderConfig.Default,
  val widthPercent: Float = 100f,
  val marginHorizontalDp: Float = 0f,
  val marginVerticalDp: Float = 0f,
  val backgroundImagePath: String? = null,
  val backgroundImageUrl: String? = null,
  val backgroundImageAlpha: Float = 0.85f,
  val borderAlpha: Float = 1.0f,
  val innerBorderEnabled: Boolean = false,
  val innerBorderColorHex: String = "#22D3EE",
  val innerBorderWidthDp: Float = 1f,
  val innerBorderInsetDp: Float = 4f,
  val innerBorderAlpha: Float = 0.65f,
  val shadowOffsetXDp: Float = 0f,
  val shadowOffsetYDp: Float = 4f,
  val textBadgeEnabled: Boolean = false,
  val textBadgeBgColorHex: String = "#1D1340",
  val textBadgeBgAlpha: Float = 0.65f,
  val textBadgeBorderColorHex: String = "#22D3EE",
  val textBadgeBorderWidthDp: Float = 1f,
  val textBadgeCornerRadiusDp: Float = 10f,
  val titleVerticalAlignment: String = HeaderVerticalAlignment.CENTER.key,
  val titleOffsetXDp: Float = 0f,
  val titleOffsetYDp: Float = 0f,
  val smartFrame: SmartFrameConfig = SmartFrameConfig.Disabled,
  val version: Int = 1,
  val updatedByUid: String = "",
) {
  fun sanitized(): HeaderDesignConfig {
    val safeBase = base.sanitized().copy(version = version.coerceIn(1, 1_000_000))
    return copy(
      base = safeBase,
      widthPercent = widthPercent.coerceFiniteIn(70f, 100f, 100f),
      marginHorizontalDp = marginHorizontalDp.coerceFiniteIn(0f, 24f, 0f),
      marginVerticalDp = marginVerticalDp.coerceFiniteIn(0f, 20f, 0f),
      backgroundImagePath = backgroundImagePath?.trim()?.takeIf { it.isNotEmpty() },
      backgroundImageUrl = backgroundImageUrl?.trim()?.takeIf { it.isNotEmpty() },
      backgroundImageAlpha = backgroundImageAlpha.coerceFiniteIn(0.1f, 1.0f, 0.85f),
      borderAlpha = borderAlpha.coerceFiniteIn(0.05f, 1.0f, 1.0f),
      innerBorderColorHex = HeaderConfig.normalizeHexColor(innerBorderColorHex, "#22D3EE"),
      innerBorderWidthDp = innerBorderWidthDp.coerceFiniteIn(0.5f, 6f, 1f),
      innerBorderInsetDp = innerBorderInsetDp.coerceFiniteIn(2f, 16f, 4f),
      innerBorderAlpha = innerBorderAlpha.coerceFiniteIn(0.1f, 1.0f, 0.65f),
      shadowOffsetXDp = shadowOffsetXDp.coerceFiniteIn(-12f, 12f, 0f),
      shadowOffsetYDp = shadowOffsetYDp.coerceFiniteIn(-12f, 16f, 4f),
      textBadgeBgColorHex = HeaderConfig.normalizeHexColor(textBadgeBgColorHex, "#1D1340"),
      textBadgeBgAlpha = textBadgeBgAlpha.coerceFiniteIn(0.1f, 1.0f, 0.65f),
      textBadgeBorderColorHex = HeaderConfig.normalizeHexColor(textBadgeBorderColorHex, "#22D3EE"),
      textBadgeBorderWidthDp = textBadgeBorderWidthDp.coerceFiniteIn(0f, 4f, 1f),
      textBadgeCornerRadiusDp = textBadgeCornerRadiusDp.coerceFiniteIn(0f, 24f, 10f),
      titleVerticalAlignment = HeaderVerticalAlignment.fromKey(titleVerticalAlignment).key,
      titleOffsetXDp = titleOffsetXDp.coerceFiniteIn(-36f, 36f, 0f),
      titleOffsetYDp = titleOffsetYDp.coerceFiniteIn(-20f, 20f, 0f),
      smartFrame = smartFrame.sanitized(),
      version = version.coerceIn(1, 1_000_000),
    )
  }

  fun visualSignature(): HeaderDesignConfig =
    sanitized().copy(
      base = base.visualSignature(),
      version = 1,
      updatedByUid = "",
    )

  fun toJson(): JSONObject {
    val safe = sanitized()
    val b = safe.base
    return JSONObject().apply {
      put("title_text", b.titleText)
      put("preset_id", b.presetId)
      put("font_family", b.fontFamily)
      put("font_weight", b.fontWeight)
      put("font_size_sp", b.fontSizeSp.toDouble())
      put("text_color_hex", b.textColorHex)
      put("text_alpha", b.textAlpha.toDouble())
      put("text_shadow_enabled", b.textShadowEnabled)
      put("text_shadow_color_hex", b.textShadowColorHex)
      put("text_shadow_blur", b.textShadowBlur.toDouble())
      put("text_shadow_offset_x", b.textShadowOffsetX.toDouble())
      put("text_shadow_offset_y", b.textShadowOffsetY.toDouble())
      put("text_stroke_enabled", b.textStrokeEnabled)
      put("text_stroke_color_hex", b.textStrokeColorHex)
      put("text_stroke_width", b.textStrokeWidth.toDouble())
      put("text_letter_spacing", b.textLetterSpacing.toDouble())
      put("title_alignment", b.titleAlignment)
      put("background_color_hex", b.backgroundColorHex)
      put("use_gradient", b.useGradient)
      put("gradient_start_hex", b.gradientStartHex)
      put("gradient_end_hex", b.gradientEndHex)
      put("gradient_direction", b.gradientDirection)
      put("background_alpha", b.backgroundAlpha.toDouble())
      put("glass_effect_enabled", b.glassEffectEnabled)
      put("corner_radius_dp", b.cornerRadiusDp.toDouble())
      put("border_color_hex", b.borderColorHex)
      put("border_width_dp", b.borderWidthDp.toDouble())
      put("elevation_dp", b.elevationDp.toDouble())
      put("glow_color_hex", b.glowColorHex)
      put("glow_intensity", b.glowIntensity.toDouble())
      put("min_height_dp", b.minHeightDp.toDouble())
      put("padding_horizontal_dp", b.paddingHorizontalDp.toDouble())
      put("padding_vertical_dp", b.paddingVerticalDp.toDouble())
      put("width_percent", safe.widthPercent.toDouble())
      put("margin_horizontal_dp", safe.marginHorizontalDp.toDouble())
      put("margin_vertical_dp", safe.marginVerticalDp.toDouble())
      put("background_image_path", safe.backgroundImagePath ?: JSONObject.NULL)
      put("background_image_url", safe.backgroundImageUrl ?: JSONObject.NULL)
      put("background_image_alpha", safe.backgroundImageAlpha.toDouble())
      put("border_alpha", safe.borderAlpha.toDouble())
      put("inner_border_enabled", safe.innerBorderEnabled)
      put("inner_border_color_hex", safe.innerBorderColorHex)
      put("inner_border_width_dp", safe.innerBorderWidthDp.toDouble())
      put("inner_border_inset_dp", safe.innerBorderInsetDp.toDouble())
      put("inner_border_alpha", safe.innerBorderAlpha.toDouble())
      put("shadow_offset_x_dp", safe.shadowOffsetXDp.toDouble())
      put("shadow_offset_y_dp", safe.shadowOffsetYDp.toDouble())
      put("text_badge_enabled", safe.textBadgeEnabled)
      put("text_badge_bg_color_hex", safe.textBadgeBgColorHex)
      put("text_badge_bg_alpha", safe.textBadgeBgAlpha.toDouble())
      put("text_badge_border_color_hex", safe.textBadgeBorderColorHex)
      put("text_badge_border_width_dp", safe.textBadgeBorderWidthDp.toDouble())
      put("text_badge_corner_radius_dp", safe.textBadgeCornerRadiusDp.toDouble())
      put("title_vertical_alignment", safe.titleVerticalAlignment)
      put("title_offset_x_dp", safe.titleOffsetXDp.toDouble())
      put("title_offset_y_dp", safe.titleOffsetYDp.toDouble())
      put("smart_frame", safe.smartFrame.toJson())
    }
  }

  companion object {
    val Default = HeaderDesignConfig()

    fun fromJson(
      obj: JSONObject?,
      version: Int = 1,
      updatedByUid: String = "",
    ): HeaderDesignConfig {
      if (obj == null) return Default
      val def = HeaderConfig.Default
      val base =
        HeaderConfig(
          titleText = obj.optNullableString("title_text") ?: def.titleText,
          presetId = obj.optNullableString("preset_id") ?: def.presetId,
          fontFamily = obj.optNullableString("font_family") ?: def.fontFamily,
          fontWeight = obj.optInt("font_weight", def.fontWeight),
          fontSizeSp = obj.optDouble("font_size_sp", def.fontSizeSp.toDouble()).toFloat(),
          textColorHex = obj.optNullableString("text_color_hex") ?: def.textColorHex,
          textAlpha = obj.optDouble("text_alpha", def.textAlpha.toDouble()).toFloat(),
          textShadowEnabled = obj.optBoolean("text_shadow_enabled", def.textShadowEnabled),
          textShadowColorHex = obj.optNullableString("text_shadow_color_hex") ?: def.textShadowColorHex,
          textShadowBlur = obj.optDouble("text_shadow_blur", def.textShadowBlur.toDouble()).toFloat(),
          textShadowOffsetX = obj.optDouble("text_shadow_offset_x", def.textShadowOffsetX.toDouble()).toFloat(),
          textShadowOffsetY = obj.optDouble("text_shadow_offset_y", def.textShadowOffsetY.toDouble()).toFloat(),
          textStrokeEnabled = obj.optBoolean("text_stroke_enabled", def.textStrokeEnabled),
          textStrokeColorHex = obj.optNullableString("text_stroke_color_hex") ?: def.textStrokeColorHex,
          textStrokeWidth = obj.optDouble("text_stroke_width", def.textStrokeWidth.toDouble()).toFloat(),
          textLetterSpacing = obj.optDouble("text_letter_spacing", def.textLetterSpacing.toDouble()).toFloat(),
          titleAlignment = obj.optNullableString("title_alignment") ?: def.titleAlignment,
          backgroundColorHex = obj.optNullableString("background_color_hex") ?: def.backgroundColorHex,
          useGradient = obj.optBoolean("use_gradient", def.useGradient),
          gradientStartHex = obj.optNullableString("gradient_start_hex") ?: def.gradientStartHex,
          gradientEndHex = obj.optNullableString("gradient_end_hex") ?: def.gradientEndHex,
          gradientDirection = obj.optNullableString("gradient_direction") ?: def.gradientDirection,
          backgroundAlpha = obj.optDouble("background_alpha", def.backgroundAlpha.toDouble()).toFloat(),
          glassEffectEnabled = obj.optBoolean("glass_effect_enabled", def.glassEffectEnabled),
          cornerRadiusDp = obj.optDouble("corner_radius_dp", def.cornerRadiusDp.toDouble()).toFloat(),
          borderColorHex = obj.optNullableString("border_color_hex") ?: def.borderColorHex,
          borderWidthDp = obj.optDouble("border_width_dp", def.borderWidthDp.toDouble()).toFloat(),
          elevationDp = obj.optDouble("elevation_dp", def.elevationDp.toDouble()).toFloat(),
          glowColorHex = obj.optNullableString("glow_color_hex") ?: def.glowColorHex,
          glowIntensity = obj.optDouble("glow_intensity", def.glowIntensity.toDouble()).toFloat(),
          minHeightDp = obj.optDouble("min_height_dp", def.minHeightDp.toDouble()).toFloat(),
          paddingHorizontalDp = obj.optDouble("padding_horizontal_dp", def.paddingHorizontalDp.toDouble()).toFloat(),
          paddingVerticalDp = obj.optDouble("padding_vertical_dp", def.paddingVerticalDp.toDouble()).toFloat(),
          version = version,
          updatedByUid = updatedByUid,
        )
      return HeaderDesignConfig(
        base = base,
        widthPercent = obj.optDouble("width_percent", 100.0).toFloat(),
        marginHorizontalDp = obj.optDouble("margin_horizontal_dp", 0.0).toFloat(),
        marginVerticalDp = obj.optDouble("margin_vertical_dp", 0.0).toFloat(),
        backgroundImagePath = obj.optNullableString("background_image_path"),
        backgroundImageUrl = obj.optNullableString("background_image_url"),
        backgroundImageAlpha = obj.optDouble("background_image_alpha", 0.85).toFloat(),
        borderAlpha = obj.optDouble("border_alpha", 1.0).toFloat(),
        innerBorderEnabled = obj.optBoolean("inner_border_enabled", false),
        innerBorderColorHex = obj.optNullableString("inner_border_color_hex") ?: "#22D3EE",
        innerBorderWidthDp = obj.optDouble("inner_border_width_dp", 1.0).toFloat(),
        innerBorderInsetDp = obj.optDouble("inner_border_inset_dp", 4.0).toFloat(),
        innerBorderAlpha = obj.optDouble("inner_border_alpha", 0.65).toFloat(),
        shadowOffsetXDp = obj.optDouble("shadow_offset_x_dp", 0.0).toFloat(),
        shadowOffsetYDp = obj.optDouble("shadow_offset_y_dp", 4.0).toFloat(),
        textBadgeEnabled = obj.optBoolean("text_badge_enabled", false),
        textBadgeBgColorHex = obj.optNullableString("text_badge_bg_color_hex") ?: "#1D1340",
        textBadgeBgAlpha = obj.optDouble("text_badge_bg_alpha", 0.65).toFloat(),
        textBadgeBorderColorHex = obj.optNullableString("text_badge_border_color_hex") ?: "#22D3EE",
        textBadgeBorderWidthDp = obj.optDouble("text_badge_border_width_dp", 1.0).toFloat(),
        textBadgeCornerRadiusDp = obj.optDouble("text_badge_corner_radius_dp", 10.0).toFloat(),
        titleVerticalAlignment = obj.optNullableString("title_vertical_alignment") ?: HeaderVerticalAlignment.CENTER.key,
        titleOffsetXDp = obj.optDouble("title_offset_x_dp", 0.0).toFloat(),
        titleOffsetYDp = obj.optDouble("title_offset_y_dp", 0.0).toFloat(),
        smartFrame = SmartFrameConfig.fromJson(obj.optJSONObject("smart_frame")),
        version = version,
        updatedByUid = updatedByUid,
      ).sanitized()
    }
  }
}

enum class TickerDirection(val key: String, val labelAr: String) {
  RTL("rtl", "من اليمين لليسار"),
  LTR("ltr", "من اليسار لليمين"),
  ;

  companion object {
    fun fromKey(raw: String?): TickerDirection =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: RTL
  }
}

enum class TickerDisplayMode(val key: String, val labelAr: String) {
  CONTINUOUS("continuous", "شريط متصل متحرك"),
  TIMED_ROTATION("timed", "تبديل رسائل بمدة محددة"),
  ;

  companion object {
    fun fromKey(raw: String?): TickerDisplayMode =
      entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: CONTINUOUS
  }
}

data class TickerMessageItem(
  val id: String,
  val text: String,
  val durationSeconds: Int = 6,
  val order: Int = 0,
  val isEnabled: Boolean = true,
) {
  fun sanitized(fallbackOrder: Int): TickerMessageItem =
    copy(
      id = id.trim().ifEmpty { "msg_$fallbackOrder" },
      text = text.trim().take(240),
      durationSeconds = durationSeconds.coerceIn(2, 60),
      order = order.coerceAtLeast(0),
    )

  fun toJson(): JSONObject =
    JSONObject().apply {
      put("id", id)
      put("text", text)
      put("duration_seconds", durationSeconds)
      put("order", order)
      put("is_enabled", isEnabled)
    }

  companion object {
    fun fromJson(obj: JSONObject, index: Int): TickerMessageItem? {
      val text = obj.optNullableString("text")?.trim().orEmpty()
      if (text.isEmpty()) return null
      return TickerMessageItem(
        id = obj.optNullableString("id") ?: "msg_$index",
        text = text,
        durationSeconds = obj.optInt("duration_seconds", 6),
        order = obj.optInt("order", index),
        isEnabled = obj.optBoolean("is_enabled", true),
      ).sanitized(index)
    }
  }
}

data class TickerConfig(
  val enabled: Boolean = true,
  val displayMode: TickerDisplayMode = TickerDisplayMode.CONTINUOUS,
  val messages: List<TickerMessageItem> = DEFAULT_MESSAGES,
  val separator: String = "   •   ",
  val speedDpPerSec: Float = 38f,
  val direction: TickerDirection = TickerDirection.RTL,
  val fontFamily: String = HeaderFontOption.CAIRO.key,
  val fontSizeSp: Float = 13f,
  val fontWeight: Int = 500,
  val textColorHex: String = "#FFFFFF",
  val backgroundColorHex: String = "#151A2E",
  val useGradient: Boolean = false,
  val gradientStartHex: String = "#1D1340",
  val gradientEndHex: String = "#0B253C",
  val gradientDirection: String = HeaderGradientDirection.HORIZONTAL.key,
  val backgroundAlpha: Float = 0.35f,
  val backgroundImagePath: String? = null,
  val backgroundImageUrl: String? = null,
  val borderEnabled: Boolean = true,
  val borderColorHex: String = "#33426E",
  val borderWidthDp: Float = 1f,
  val heightDp: Float = 40f,
  val widthPercent: Float = 100f,
  val cornerRadiusDp: Float = 12f,
  val elevationDp: Float = 0f,
  val shadowColorHex: String = "#000000",
  val glowEnabled: Boolean = false,
  val glowColorHex: String = "#22D3EE",
  val version: Int = 1,
  val updatedByUid: String = "",
) {
  val activeOrderedMessages: List<TickerMessageItem>
    get() = messages.filter { it.isEnabled && it.text.isNotBlank() }.sortedBy { it.order }

  fun combinedText(): String =
    activeOrderedMessages.joinToString(separator = separator) { it.text }

  fun sanitized(): TickerConfig {
    val cleanMessages =
      messages
        .mapIndexedNotNull { idx, item ->
          val clean = item.sanitized(idx)
          clean.takeIf { it.text.isNotEmpty() }
        }
        .sortedBy { it.order }
        .mapIndexed { idx, item -> item.copy(order = idx) }
    return copy(
      messages = cleanMessages.ifEmpty { DEFAULT_MESSAGES },
      separator = separator.take(16).ifEmpty { "   •   " },
      speedDpPerSec = speedDpPerSec.coerceFiniteIn(12f, 150f, 38f),
      fontFamily = HeaderFontOption.fromKey(fontFamily).key,
      fontSizeSp = fontSizeSp.coerceFiniteIn(10f, 24f, 13f),
      fontWeight = fontWeight.coerceIn(400, 900),
      textColorHex = HeaderConfig.normalizeHexColor(textColorHex, "#FFFFFF"),
      backgroundColorHex = HeaderConfig.normalizeHexColor(backgroundColorHex, "#151A2E"),
      gradientStartHex = HeaderConfig.normalizeHexColor(gradientStartHex, "#1D1340"),
      gradientEndHex = HeaderConfig.normalizeHexColor(gradientEndHex, "#0B253C"),
      gradientDirection = HeaderGradientDirection.fromKey(gradientDirection).key,
      backgroundAlpha = backgroundAlpha.coerceFiniteIn(0.05f, 1.0f, 0.35f),
      backgroundImagePath = backgroundImagePath?.trim()?.takeIf { it.isNotEmpty() },
      backgroundImageUrl = backgroundImageUrl?.trim()?.takeIf { it.isNotEmpty() },
      borderColorHex = HeaderConfig.normalizeHexColor(borderColorHex, "#33426E"),
      borderWidthDp = borderWidthDp.coerceFiniteIn(0f, 6f, 1f),
      heightDp = heightDp.coerceFiniteIn(30f, 88f, 40f),
      widthPercent = widthPercent.coerceFiniteIn(70f, 100f, 100f),
      cornerRadiusDp = cornerRadiusDp.coerceFiniteIn(0f, 32f, 12f),
      elevationDp = elevationDp.coerceFiniteIn(0f, 24f, 0f),
      shadowColorHex = HeaderConfig.normalizeHexColor(shadowColorHex, "#000000"),
      glowColorHex = HeaderConfig.normalizeHexColor(glowColorHex, "#22D3EE"),
      version = version.coerceIn(1, 1_000_000),
    )
  }

  fun visualSignature(): TickerConfig =
    sanitized().copy(version = 1, updatedByUid = "")

  fun toJson(): JSONObject {
    val safe = sanitized()
    return JSONObject().apply {
      put("enabled", safe.enabled)
      put("display_mode", safe.displayMode.key)
      put(
        "messages",
        JSONArray().apply {
          safe.messages.forEach { put(it.toJson()) }
        },
      )
      put("separator", safe.separator)
      put("speed_dp_per_sec", safe.speedDpPerSec.toDouble())
      put("direction", safe.direction.key)
      put("font_family", safe.fontFamily)
      put("font_size_sp", safe.fontSizeSp.toDouble())
      put("font_weight", safe.fontWeight)
      put("text_color_hex", safe.textColorHex)
      put("background_color_hex", safe.backgroundColorHex)
      put("use_gradient", safe.useGradient)
      put("gradient_start_hex", safe.gradientStartHex)
      put("gradient_end_hex", safe.gradientEndHex)
      put("gradient_direction", safe.gradientDirection)
      put("background_alpha", safe.backgroundAlpha.toDouble())
      put("background_image_path", safe.backgroundImagePath ?: JSONObject.NULL)
      put("background_image_url", safe.backgroundImageUrl ?: JSONObject.NULL)
      put("border_enabled", safe.borderEnabled)
      put("border_color_hex", safe.borderColorHex)
      put("border_width_dp", safe.borderWidthDp.toDouble())
      put("height_dp", safe.heightDp.toDouble())
      put("width_percent", safe.widthPercent.toDouble())
      put("corner_radius_dp", safe.cornerRadiusDp.toDouble())
      put("elevation_dp", safe.elevationDp.toDouble())
      put("shadow_color_hex", safe.shadowColorHex)
      put("glow_enabled", safe.glowEnabled)
      put("glow_color_hex", safe.glowColorHex)
    }
  }

  companion object {
    val DEFAULT_MESSAGES =
      listOf(
        TickerMessageItem(
          id = "default_1",
          text = "تنبيه: عروض خاصة وحصرية لفترة محدودة... انشر حسابك الآن وابدأ بالتعارف",
          durationSeconds = 6,
          order = 0,
        ),
        TickerMessageItem(
          id = "default_2",
          text = "توثيق فوري للحسابات المميزة",
          durationSeconds = 5,
          order = 1,
        ),
        TickerMessageItem(
          id = "default_3",
          text = "تواصل مباشر وسريع عبر جميع المنصات",
          durationSeconds = 5,
          order = 2,
        ),
      )

    val Default = TickerConfig()

    fun fromJson(
      obj: JSONObject?,
      version: Int = 1,
      updatedByUid: String = "",
    ): TickerConfig {
      if (obj == null) return Default
      val messagesArr = obj.optJSONArray("messages")
      val parsedMessages =
        if (messagesArr != null) {
          buildList {
            for (i in 0 until messagesArr.length()) {
              val itemObj = messagesArr.optJSONObject(i) ?: continue
              TickerMessageItem.fromJson(itemObj, i)?.let { add(it) }
            }
          }
        } else {
          DEFAULT_MESSAGES
        }
      return TickerConfig(
        enabled = obj.optBoolean("enabled", true),
        displayMode = TickerDisplayMode.fromKey(obj.optNullableString("display_mode")),
        messages = parsedMessages.ifEmpty { DEFAULT_MESSAGES },
        separator = obj.optNullableString("separator") ?: "   •   ",
        speedDpPerSec = obj.optDouble("speed_dp_per_sec", 38.0).toFloat(),
        direction = TickerDirection.fromKey(obj.optNullableString("direction")),
        fontFamily = obj.optNullableString("font_family") ?: HeaderFontOption.CAIRO.key,
        fontSizeSp = obj.optDouble("font_size_sp", 13.0).toFloat(),
        fontWeight = obj.optInt("font_weight", 500),
        textColorHex = obj.optNullableString("text_color_hex") ?: "#FFFFFF",
        backgroundColorHex = obj.optNullableString("background_color_hex") ?: "#151A2E",
        useGradient = obj.optBoolean("use_gradient", false),
        gradientStartHex = obj.optNullableString("gradient_start_hex") ?: "#1D1340",
        gradientEndHex = obj.optNullableString("gradient_end_hex") ?: "#0B253C",
        gradientDirection = obj.optNullableString("gradient_direction") ?: HeaderGradientDirection.HORIZONTAL.key,
        backgroundAlpha = obj.optDouble("background_alpha", 0.35).toFloat(),
        backgroundImagePath = obj.optNullableString("background_image_path"),
        backgroundImageUrl = obj.optNullableString("background_image_url"),
        borderEnabled = obj.optBoolean("border_enabled", true),
        borderColorHex = obj.optNullableString("border_color_hex") ?: "#33426E",
        borderWidthDp = obj.optDouble("border_width_dp", 1.0).toFloat(),
        heightDp = obj.optDouble("height_dp", 40.0).toFloat(),
        widthPercent = obj.optDouble("width_percent", 100.0).toFloat(),
        cornerRadiusDp = obj.optDouble("corner_radius_dp", 12.0).toFloat(),
        elevationDp = obj.optDouble("elevation_dp", 0.0).toFloat(),
        shadowColorHex = obj.optNullableString("shadow_color_hex") ?: "#000000",
        glowEnabled = obj.optBoolean("glow_enabled", false),
        glowColorHex = obj.optNullableString("glow_color_hex") ?: "#22D3EE",
        version = version,
        updatedByUid = updatedByUid,
      ).sanitized()
    }
  }
}

private fun JSONObject.optNullableString(key: String): String? =
  if (!has(key) || isNull(key)) null else optString(key, "").trim().takeIf { it.isNotEmpty() }

/**
 * Admin-managed global policy for user dating cards:
 * - Approved default card glow theme & frame style applied automatically to regular users.
 * - Optional extra whitelisted social media platforms configurable by the admin.
 */
data class CardPolicyConfig(
  val defaultGlowTheme: com.example.model.CardGlowTheme = com.example.model.CardGlowTheme.PURPLE,
  val defaultFrameStyle: com.example.model.CardFrameStyle = com.example.model.CardFrameStyle.GLOW,
  val extraPlatforms: List<com.example.model.CustomSocialPlatformRule> = emptyList(),
  val version: Int = 1,
  val updatedByUid: String = "",
) {
  fun sanitized(): CardPolicyConfig =
    copy(
      extraPlatforms = extraPlatforms.mapNotNull { it.sanitized() }.distinctBy { it.domain },
      version = version.coerceIn(1, 1_000_000),
    )

  fun toJson(): JSONObject {
    val safe = sanitized()
    return JSONObject().apply {
      put("default_glow_theme", safe.defaultGlowTheme.name)
      put("default_frame_style", safe.defaultFrameStyle.name)
      put(
        "extra_platforms",
        JSONArray().apply {
          safe.extraPlatforms.forEach { rule ->
            put(
              JSONObject().apply {
                put("key", rule.key)
                put("display_name_ar", rule.displayNameAr)
                put("domain", rule.domain)
              },
            )
          }
        },
      )
    }
  }

  companion object {
    val Default = CardPolicyConfig()

    fun fromJson(
      obj: JSONObject?,
      version: Int = 1,
      updatedByUid: String = "",
    ): CardPolicyConfig {
      if (obj == null) return Default
      val glow =
        runCatching {
          com.example.model.CardGlowTheme.valueOf(obj.optNullableString("default_glow_theme") ?: "PURPLE")
        }.getOrDefault(com.example.model.CardGlowTheme.PURPLE)
      val frame =
        runCatching {
          com.example.model.CardFrameStyle.valueOf(obj.optNullableString("default_frame_style") ?: "GLOW")
        }.getOrDefault(com.example.model.CardFrameStyle.GLOW)
      val arr = obj.optJSONArray("extra_platforms")
      val extras =
        if (arr != null) {
          buildList {
            for (i in 0 until arr.length()) {
              val item = arr.optJSONObject(i) ?: continue
              val rule =
                com.example.model.CustomSocialPlatformRule(
                  key = item.optNullableString("key").orEmpty(),
                  displayNameAr = item.optNullableString("display_name_ar").orEmpty(),
                  domain = item.optNullableString("domain").orEmpty(),
                ).sanitized()
              if (rule != null) add(rule)
            }
          }
        } else {
          emptyList()
        }
      return CardPolicyConfig(
        defaultGlowTheme = glow,
        defaultFrameStyle = frame,
        extraPlatforms = extras,
        version = version,
        updatedByUid = updatedByUid,
      ).sanitized()
    }
  }
}
