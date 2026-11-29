package com.example.header

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ExtractedImageDesign(
  val config: HeaderConfig,
  val sampledSwatchesHex: List<String>,
  val summaryAr: String,
)

/**
 * Deterministic on-device color, gradient, contrast, and accent extractor.
 * Generates real Jetpack Compose HeaderConfig properties from a picked reference photo
 * without using the uploaded photo itself as the header or calling external APIs.
 */
object HeaderImageStyleExtractor {

  fun extractFromUri(
    context: Context,
    uri: Uri,
    currentConfig: HeaderConfig,
  ): Result<ExtractedImageDesign> =
    runCatching {
      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      val boundsStream =
        context.contentResolver.openInputStream(uri) ?: error("تعذر قراءة الصورة المختارة.")
      boundsStream.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }

      if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
        error("الملف المختار ليس صورة صالحة.")
      }

      val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight).coerceAtLeast(1)
      var sampleSize = 1
      while (maxSide / sampleSize > 128) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val bitmap =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("تعذر فك ترميز الصورة المرجعية.")

      try {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        extractFromPixels(pixels, width, height, currentConfig)
      } finally {
        bitmap.recycle()
      }
    }

  /**
   * Pure-JVM pixel analyzer (unit-testable without Android Bitmap runtime).
   */
  fun extractFromPixels(
    pixels: IntArray,
    width: Int,
    height: Int,
    currentConfig: HeaderConfig,
  ): ExtractedImageDesign {
    require(pixels.isNotEmpty() && width > 0 && height > 0) { "الصورة المرجعية فارغة." }

    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var leftR = 0L
    var leftG = 0L
    var leftB = 0L
    var leftCount = 0
    var rightR = 0L
    var rightG = 0L
    var rightB = 0L
    var rightCount = 0
    var topR = 0L
    var topG = 0L
    var topB = 0L
    var topCount = 0
    var bottomR = 0L
    var bottomG = 0L
    var bottomB = 0L
    var bottomCount = 0

    var bestAccentScore = -1f
    var accentR = 0
    var accentG = 229
    var accentB = 255

    var edgeContrastAcc = 0f
    var edgeSamples = 0

    val step = max(1, (width * height) / 4096)
    var totalCount = 0

    var idx = 0
    while (idx < pixels.size) {
      val argb = pixels[idx]
      val r = (argb shr 16) and 0xFF
      val g = (argb shr 8) and 0xFF
      val b = argb and 0xFF
      val x = idx % width
      val y = idx / width

      sumR += r
      sumG += g
      sumB += b
      totalCount++

      if (x < width / 2) {
        leftR += r
        leftG += g
        leftB += b
        leftCount++
      } else {
        rightR += r
        rightG += g
        rightB += b
        rightCount++
      }

      if (y < height / 2) {
        topR += r
        topG += g
        topB += b
        topCount++
      } else {
        bottomR += r
        bottomG += g
        bottomB += b
        bottomCount++
      }

      // Track most vibrant readable pixel as border/glow accent
      val maxC = max(r, max(g, b))
      val minC = min(r, min(g, b))
      val sat = if (maxC == 0) 0f else (maxC - minC).toFloat() / maxC.toFloat()
      val value = maxC / 255f
      val accentScore = sat * (0.4f + 0.6f * value)
      if (accentScore > bestAccentScore && value > 0.25f) {
        bestAccentScore = accentScore
        accentR = r
        accentG = g
        accentB = b
      }

      if (x < width - 1 && idx + 1 < pixels.size) {
        val next = pixels[idx + 1]
        val nr = (next shr 16) and 0xFF
        val ng = (next shr 8) and 0xFF
        val nb = next and 0xFF
        edgeContrastAcc += abs(r - nr) + abs(g - ng) + abs(b - nb)
        edgeSamples++
      }

      idx += step
    }

    val safeTotal = max(1, totalCount)
    val avgR = (sumR / safeTotal).toInt()
    val avgG = (sumG / safeTotal).toInt()
    val avgB = (sumB / safeTotal).toInt()

    val lR = if (leftCount > 0) (leftR / leftCount).toInt() else avgR
    val lG = if (leftCount > 0) (leftG / leftCount).toInt() else avgG
    val lB = if (leftCount > 0) (leftB / leftCount).toInt() else avgB
    val rR = if (rightCount > 0) (rightR / rightCount).toInt() else avgR
    val rG = if (rightCount > 0) (rightG / rightCount).toInt() else avgG
    val rB = if (rightCount > 0) (rightB / rightCount).toInt() else avgB

    val tR = if (topCount > 0) (topR / topCount).toInt() else avgR
    val tG = if (topCount > 0) (topG / topCount).toInt() else avgG
    val tB = if (topCount > 0) (topB / topCount).toInt() else avgB
    val bR = if (bottomCount > 0) (bottomR / bottomCount).toInt() else avgR
    val bG = if (bottomCount > 0) (bottomG / bottomCount).toInt() else avgG
    val bB = if (bottomCount > 0) (bottomB / bottomCount).toInt() else avgB

    val horizDist = colorDistance(lR, lG, lB, rR, rG, rB)
    val vertDist = colorDistance(tR, tG, tB, bR, bG, bB)
    val useGradient = max(horizDist, vertDist) >= 24f

    val gradientDirection: HeaderGradientDirection
    val gradStartHex: String
    val gradEndHex: String
    if (horizDist >= vertDist) {
      gradientDirection =
        if (vertDist >= 24f) HeaderGradientDirection.DIAGONAL else HeaderGradientDirection.HORIZONTAL
      gradStartHex = rgbToHex(lR, lG, lB)
      gradEndHex = rgbToHex(rR, rG, rB)
    } else {
      gradientDirection = HeaderGradientDirection.VERTICAL
      gradStartHex = rgbToHex(tR, tG, tB)
      gradEndHex = rgbToHex(bR, bG, bB)
    }

    val bgHex = rgbToHex(avgR, avgG, avgB)
    val accentHex = rgbToHex(accentR, accentG, accentB)

    // Choose high-contrast text color based on relative luminance
    val luminance = relativeLuminance(avgR, avgG, avgB)
    val isDarkSurface = luminance < 0.48f
    val textColorHex = if (isDarkSurface) "#FFFFFF" else "#0F172A"
    val shadowColorHex = if (isDarkSurface) "#000000" else "#FFFFFF"

    val avgEdgeEnergy = if (edgeSamples > 0) edgeContrastAcc / edgeSamples else 0f
    val highDetail = avgEdgeEnergy > 22f
    val strongAccent = bestAccentScore > 0.35f

    val extractedConfig =
      currentConfig
        .copy(
          presetId = "image_inspired",
          textColorHex = textColorHex,
          textAlpha = 1.0f,
          textShadowEnabled = true,
          textShadowColorHex = shadowColorHex,
          textShadowBlur = if (isDarkSurface) 6f else 3f,
          textShadowOffsetX = 0f,
          textShadowOffsetY = 2f,
          textStrokeEnabled = false,
          backgroundColorHex = bgHex,
          useGradient = useGradient,
          gradientStartHex = gradStartHex,
          gradientEndHex = gradEndHex,
          gradientDirection = gradientDirection.key,
          backgroundAlpha = if (isDarkSurface) 0.92f else 0.95f,
          glassEffectEnabled = !highDetail,
          cornerRadiusDp = if (strongAccent) 18f else 14f,
          borderColorHex = accentHex,
          borderWidthDp = if (strongAccent) 1.6f else 1.0f,
          elevationDp = if (strongAccent) 14f else 8f,
          glowColorHex = accentHex,
          glowIntensity = if (strongAccent) 0.62f else 0.35f,
        )
        .sanitized()

    val swatches = listOf(bgHex, gradStartHex, gradEndHex, accentHex, textColorHex).distinct()
    val summaryAr =
      buildString {
        append("تم استخراج الألوان والتباين محلياً من الصورة المرجعية: ")
        append(if (useGradient) "تدرج لوني (${gradientDirection.labelAr})" else "لون خلفية موحّد")
        append("، ولون إبراز للإطار ($accentHex)")
        append(if (isDarkSurface) " مع خط فاتح عالي التباين." else " مع خط داكن عالي التباين.")
        append(" يمكنك تعديل كل خاصية يدوياً أدناه.")
      }

    return ExtractedImageDesign(
      config = extractedConfig,
      sampledSwatchesHex = swatches,
      summaryAr = summaryAr,
    )
  }

  private fun colorDistance(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Float {
    val dr = (r1 - r2).toFloat()
    val dg = (g1 - g2).toFloat()
    val db = (b1 - b2).toFloat()
    return sqrt(dr * dr + dg * dg + db * db)
  }

  private fun relativeLuminance(r: Int, g: Int, b: Int): Float =
    (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f

  private fun rgbToHex(r: Int, g: Int, b: Int): String =
    String.format(Locale.US, "#%02X%02X%02X", r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
}
