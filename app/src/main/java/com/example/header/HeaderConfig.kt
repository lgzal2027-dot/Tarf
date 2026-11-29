package com.example.header

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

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
