package com.example.header

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import android.graphics.Bitmap
import android.graphics.Rect
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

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

data class FrameAnalysisResult(
  val detectedPart: FramePartType,
  val confidence: Float,
  val hasTransparency: Boolean,
  val sourceWidth: Int,
  val sourceHeight: Int,
  val processedWidth: Int,
  val processedHeight: Int,
  val nineSliceInsets: NineSliceInsets,
  val dominantColorHex: String,
  val needsDescription: Boolean,
  val canApprove: Boolean,
  val summaryAr: String,
  val originalPngBytes: ByteArray,
  val processedPngBytes: ByteArray?,
)

object SmartHeaderFrameProcessor {
  private val ALLOWED_FRAME_MIME_TYPES = setOf("image/png", "image/webp")
  private const val ALPHA_THRESHOLD = 28
  private const val MAX_DECODE_SIDE = 1024
  private const val TARGET_WIDTH_PX = 960

  private class PixelBuffer(
    val width: Int,
    val height: Int,
    val pixels: IntArray = IntArray(width * height),
  ) {
    fun get(x: Int, y: Int): Int {
      val cx = x.coerceIn(0, width - 1)
      val cy = y.coerceIn(0, height - 1)
      return pixels[cy * width + cx]
    }

    fun blendOver(x: Int, y: Int, srcArgb: Int) {
      if (x !in 0 until width || y !in 0 until height) return
      val srcA = (srcArgb ushr 24) and 0xFF
      if (srcA == 0) return
      val idx = y * width + x
      if (srcA == 255) {
        pixels[idx] = srcArgb
        return
      }
      val dstArgb = pixels[idx]
      val dstA = (dstArgb ushr 24) and 0xFF
      if (dstA == 0) {
        pixels[idx] = srcArgb
        return
      }
      val sa = srcA / 255f
      val da = dstA / 255f
      val outA = sa + da * (1f - sa)
      if (outA <= 0.0001f) {
        pixels[idx] = 0
        return
      }
      val sr = (srcArgb ushr 16) and 0xFF
      val sg = (srcArgb ushr 8) and 0xFF
      val sb = srcArgb and 0xFF
      val dr = (dstArgb ushr 16) and 0xFF
      val dg = (dstArgb ushr 8) and 0xFF
      val db = dstArgb and 0xFF

      val or = ((sr * sa + dr * da * (1f - sa)) / outA).roundToInt().coerceIn(0, 255)
      val og = ((sg * sa + dg * da * (1f - sa)) / outA).roundToInt().coerceIn(0, 255)
      val ob = ((sb * sa + db * da * (1f - sa)) / outA).roundToInt().coerceIn(0, 255)
      val oa = (outA * 255f).roundToInt().coerceIn(0, 255)
      pixels[idx] = (oa shl 24) or (or shl 16) or (og shl 8) or ob
    }

    fun toBitmap(): Bitmap {
      val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      bmp.setHasAlpha(true)
      bmp.setPixels(pixels, 0, width, 0, 0, width, height)
      return bmp
    }
  }

  fun processFromUri(
    context: Context,
    uri: Uri,
    headerWidthDp: Float,
    headerHeightDp: Float,
    descriptionHint: String = "",
  ): Result<FrameAnalysisResult> =
    runCatching {
      val resolver = context.contentResolver
      val reportedMime = resolver.getType(uri)?.lowercase(Locale.US)?.trim()
      if (reportedMime != null && reportedMime !in ALLOWED_FRAME_MIME_TYPES) {
        error("يرجى اختيار ملف برواز بصيغة PNG أو WebP (يفضّل بخلفية شفافة).")
      }

      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      val boundsStream =
        resolver.openInputStream(uri) ?: error("تعذر قراءة ملف البرواز من الجهاز.")
      boundsStream.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }

      val decodedMime = boundsOptions.outMimeType?.lowercase(Locale.US)?.trim()
      if (decodedMime == null || decodedMime !in ALLOWED_FRAME_MIME_TYPES) {
        error("الملف المختار ليس صورة PNG أو WebP صالحة.")
      }
      if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
        error("أبعاد صورة البرواز غير صالحة.")
      }

      val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
      var sampleSize = 1
      while (maxSide / sampleSize > MAX_DECODE_SIDE) {
        sampleSize *= 2
      }

      val decodeOptions =
        BitmapFactory.Options().apply {
          inSampleSize = sampleSize
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }
      val bitmap =
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("تعذر فك ترميز صورة البرواز.")

      try {
        processBitmap(
          source = bitmap,
          headerWidthDp = headerWidthDp,
          headerHeightDp = headerHeightDp,
          descriptionHint = descriptionHint,
        )
      } finally {
        if (!bitmap.isRecycled) {
          bitmap.recycle()
        }
      }
    }

  fun processBitmap(
    source: Bitmap,
    headerWidthDp: Float = 360f,
    headerHeightDp: Float = 72f,
    descriptionHint: String = "",
  ): FrameAnalysisResult {
    val safeSource =
      if (source.config == Bitmap.Config.ARGB_8888) {
        source
      } else {
        source.copy(Bitmap.Config.ARGB_8888, false)
      }
    val shouldRecycleSafe = safeSource !== source

    try {
      val w = safeSource.width
      val h = safeSource.height
      val originalBytes = encodePng(safeSource)
      val pixels = IntArray(w * h)
      safeSource.getPixels(pixels, 0, w, 0, 0, w, h)
      val sourceBuffer = PixelBuffer(w, h, pixels)

      val analysis = analyzePixels(pixels, w, h, descriptionHint)
      val aspect = (headerWidthDp.coerceIn(220f, 600f) / headerHeightDp.coerceIn(52f, 140f))
      val targetWidth = TARGET_WIDTH_PX
      val targetHeight = (targetWidth / aspect).roundToInt().coerceIn(150, 420)

      if (analysis.partType == FramePartType.INSUFFICIENT_FRAGMENT) {
        return FrameAnalysisResult(
          detectedPart = FramePartType.INSUFFICIENT_FRAGMENT,
          confidence = analysis.confidence,
          hasTransparency = analysis.hasTransparency,
          sourceWidth = w,
          sourceHeight = h,
          processedWidth = w,
          processedHeight = h,
          nineSliceInsets = NineSliceInsets(),
          dominantColorHex = analysis.dominantColorHex,
          needsDescription = true,
          canApprove = false,
          summaryAr = analysis.summaryAr,
          originalPngBytes = originalBytes,
          processedPngBytes = null,
        )
      }

      val cropped = cropBuffer(sourceBuffer, analysis.bounds)
      val (processedBuffer, insets) =
        reconstructFrame(
          cropped = cropped,
          partType = analysis.partType,
          targetWidth = targetWidth,
          targetHeight = targetHeight,
          preserveThickness = analysis.preserveThicknessHint,
        )

      val processedBitmap = processedBuffer.toBitmap()
      val processedBytes =
        try {
          encodePng(processedBitmap)
        } finally {
          if (!processedBitmap.isRecycled) {
            processedBitmap.recycle()
          }
        }

      return FrameAnalysisResult(
        detectedPart = analysis.partType,
        confidence = analysis.confidence,
        hasTransparency = analysis.hasTransparency,
        sourceWidth = w,
        sourceHeight = h,
        processedWidth = targetWidth,
        processedHeight = targetHeight,
        nineSliceInsets = insets.sanitized(),
        dominantColorHex = analysis.dominantColorHex,
        needsDescription = false,
        canApprove = true,
        summaryAr = analysis.summaryAr,
        originalPngBytes = originalBytes,
        processedPngBytes = processedBytes,
      )
    } finally {
      if (shouldRecycleSafe && !safeSource.isRecycled) {
        safeSource.recycle()
      }
    }
  }

  private data class PixelAnalysis(
    val partType: FramePartType,
    val confidence: Float,
    val hasTransparency: Boolean,
    val bounds: Rect,
    val dominantColorHex: String,
    val preserveThicknessHint: Boolean,
    val summaryAr: String,
  )

  internal fun parseDescriptionHintPart(rawHint: String): FramePartType? {
    val text = rawHint.trim().lowercase(Locale.US)
    if (text.isEmpty()) return null
    val hasCorner =
      text.contains("زاوية") || text.contains("زاويه") || text.contains("corner") || text.contains("ركن")
    val hasTop = text.contains("علوي") || text.contains("أعلى") || text.contains("اعلى") || text.contains("top")
    val hasBottom = text.contains("سفلي") || text.contains("أسفل") || text.contains("اسفل") || text.contains("bottom")
    val hasRight = text.contains("يمنى") || text.contains("يمين") || text.contains("أيمن") || text.contains("ايمن") || text.contains("right")
    val hasLeft = text.contains("يسرى") || text.contains("يسار") || text.contains("أيسر") || text.contains("ايسر") || text.contains("left")

    return when {
      text.contains("إطار كامل") || text.contains("اطار كامل") || text.contains("برواز كامل") || text.contains("full frame") ->
        FramePartType.FULL_FRAME
      hasCorner && hasTop && hasRight -> FramePartType.TOP_RIGHT_CORNER
      hasCorner && hasTop && hasLeft -> FramePartType.TOP_LEFT_CORNER
      hasCorner && hasBottom && hasRight -> FramePartType.BOTTOM_RIGHT_CORNER
      hasCorner && hasBottom && hasLeft -> FramePartType.BOTTOM_LEFT_CORNER
      hasCorner -> FramePartType.TOP_RIGHT_CORNER
      text.contains("أفقي") || text.contains("افقي") || text.contains("حافة علوية") || text.contains("طرف علوي") || text.contains("horizontal") ->
        FramePartType.HORIZONTAL_EDGE
      text.contains("عمودي") || text.contains("حافة جانبية") || text.contains("طرف أيمن") || text.contains("طرف أيسر") || text.contains("vertical") ->
        FramePartType.VERTICAL_EDGE
      else -> null
    }
  }

  private fun analyzePixels(
    pixels: IntArray,
    width: Int,
    height: Int,
    descriptionHint: String,
  ): PixelAnalysis {
    val totalPixels = (width * height).coerceAtLeast(1)
    var opaqueCount = 0
    var transparentCount = 0
    var minX = width
    var minY = height
    var maxX = -1
    var maxY = -1

    var sumR = 0L
    var sumG = 0L
    var sumB = 0L

    var qTL = 0
    var qTR = 0
    var qBL = 0
    var qBR = 0
    var centerOpaque = 0
    var centerTotal = 0

    var topBandOpaque = 0
    var bottomBandOpaque = 0
    var leftBandOpaque = 0
    var rightBandOpaque = 0

    val bandY = max(1, (height * 0.22f).roundToInt())
    val bandX = max(1, (width * 0.22f).roundToInt())
    val centerMinX = (width * 0.30f).roundToInt()
    val centerMaxX = (width * 0.70f).roundToInt()
    val centerMinY = (height * 0.30f).roundToInt()
    val centerMaxY = (height * 0.70f).roundToInt()
    val halfW = width / 2
    val halfH = height / 2

    for (y in 0 until height) {
      val rowOffset = y * width
      for (x in 0 until width) {
        val c = pixels[rowOffset + x]
        val alpha = (c ushr 24) and 0xFF
        val inCenter = x in centerMinX until centerMaxX && y in centerMinY until centerMaxY
        if (inCenter) centerTotal++

        if (alpha >= ALPHA_THRESHOLD) {
          opaqueCount++
          if (x < minX) minX = x
          if (x > maxX) maxX = x
          if (y < minY) minY = y
          if (y > maxY) maxY = y

          sumR += (c ushr 16) and 0xFF
          sumG += (c ushr 8) and 0xFF
          sumB += c and 0xFF

          if (inCenter) centerOpaque++
          if (y < halfH && x < halfW) qTL++
          if (y < halfH && x >= halfW) qTR++
          if (y >= halfH && x < halfW) qBL++
          if (y >= halfH && x >= halfW) qBR++

          if (y < bandY) topBandOpaque++
          if (y >= height - bandY) bottomBandOpaque++
          if (x < bandX) leftBandOpaque++
          if (x >= width - bandX) rightBandOpaque++
        } else {
          transparentCount++
        }
      }
    }

    val safeOpaque = max(1, opaqueCount)
    val dominantHex =
      String.format(
        Locale.US,
        "#%02X%02X%02X",
        (sumR / safeOpaque).toInt().coerceIn(0, 255),
        (sumG / safeOpaque).toInt().coerceIn(0, 255),
        (sumB / safeOpaque).toInt().coerceIn(0, 255),
      )

    val hasTransparency = transparentCount.toFloat() / totalPixels.toFloat() >= 0.04f
    val opaqueRatio = opaqueCount.toFloat() / totalPixels.toFloat()
    val centerFillRatio = centerOpaque.toFloat() / max(1, centerTotal).toFloat()
    val preserveThickness =
      descriptionHint.contains("سماكة") ||
        descriptionHint.contains("سمك") ||
        descriptionHint.contains("thickness", ignoreCase = true)

    val bounds =
      if (maxX >= minX && maxY >= minY) {
        Rect(minX, minY, maxX + 1, maxY + 1)
      } else {
        Rect(0, 0, width, height)
      }
    val cropW = max(1, bounds.width())
    val cropH = max(1, bounds.height())
    val hintPart = parseDescriptionHintPart(descriptionHint)

    if (width < 12 || height < 12 || opaqueRatio < 0.015f || cropW < 8 || cropH < 8) {
      return PixelAnalysis(
        partType = FramePartType.INSUFFICIENT_FRAGMENT,
        confidence = 0.1f,
        hasTransparency = hasTransparency,
        bounds = bounds,
        dominantColorHex = dominantHex,
        preserveThicknessHint = preserveThickness,
        summaryAr = "الصورة صغيرة جداً أو فارغة ولا تحتوي على تفاصيل كافية لاستنتاج البرواز. يرجى رفع صورة أوضح أو إضافة وصف في حقل «وصف البرواز».",
      )
    }

    if (hintPart != null) {
      return PixelAnalysis(
        partType = hintPart,
        confidence = 0.94f,
        hasTransparency = hasTransparency,
        bounds = bounds,
        dominantColorHex = dominantHex,
        preserveThicknessHint = preserveThickness,
        summaryAr = "تم تحليل البرواز وفق وصف الأدمن (${hintPart.labelAr}) وتجهيزه بأبعاد متناسقة مع الترويسة مع تقنية 9-Slice.",
      )
    }

    val topRatio = topBandOpaque.toFloat() / max(1, width * bandY).toFloat()
    val bottomRatio = bottomBandOpaque.toFloat() / max(1, width * bandY).toFloat()
    val leftRatio = leftBandOpaque.toFloat() / max(1, height * bandX).toFloat()
    val rightRatio = rightBandOpaque.toFloat() / max(1, height * bandX).toFloat()

    val allFourEdgesPresent =
      topRatio >= 0.08f && bottomRatio >= 0.08f && leftRatio >= 0.08f && rightRatio >= 0.08f
    if (allFourEdgesPresent && hasTransparency && centerFillRatio < 0.32f) {
      return PixelAnalysis(
        partType = FramePartType.FULL_FRAME,
        confidence = 0.95f,
        hasTransparency = true,
        bounds = bounds,
        dominantColorHex = dominantHex,
        preserveThicknessHint = preserveThickness,
        summaryAr = "تم التعرف على برواز كامل بخلفية شفافة. تم ضبط تقسيم 9-Slice لحماية الزوايا والنقوش من التمدد.",
      )
    }

    val qTotal = max(1, qTL + qTR + qBL + qBR).toFloat()
    val rTL = qTL / qTotal
    val rTR = qTR / qTotal
    val rBL = qBL / qTotal
    val rBR = qBR / qTotal

    val detectedCorner =
      when {
        rBR < 0.07f && (rTL >= 0.35f || (topRatio > bottomRatio * 1.6f && leftRatio > rightRatio * 1.6f)) ->
          FramePartType.TOP_LEFT_CORNER
        rBL < 0.07f && (rTR >= 0.35f || (topRatio > bottomRatio * 1.6f && rightRatio > leftRatio * 1.6f)) ->
          FramePartType.TOP_RIGHT_CORNER
        rTR < 0.07f && (rBL >= 0.35f || (bottomRatio > topRatio * 1.6f && leftRatio > rightRatio * 1.6f)) ->
          FramePartType.BOTTOM_LEFT_CORNER
        rTL < 0.07f && (rBR >= 0.35f || (bottomRatio > topRatio * 1.6f && rightRatio > leftRatio * 1.6f)) ->
          FramePartType.BOTTOM_RIGHT_CORNER
        else -> null
      }

    if (detectedCorner != null) {
      return PixelAnalysis(
        partType = detectedCorner,
        confidence = 0.86f,
        hasTransparency = hasTransparency,
        bounds = bounds,
        dominantColorHex = dominantHex,
        preserveThicknessHint = preserveThickness,
        summaryAr = "تم اكتشاف جزء برواز (${detectedCorner.labelAr}) وإكمال بقية الزوايا والأطراف تلقائياً بالتناظر دون تشويه النقوش.",
      )
    }

    val cropAspect = cropW.toFloat() / cropH.toFloat()
    if (cropAspect >= 2.1f) {
      return PixelAnalysis(
        partType = FramePartType.HORIZONTAL_EDGE,
        confidence = 0.84f,
        hasTransparency = hasTransparency,
        bounds = bounds,
        dominantColorHex = dominantHex,
        preserveThicknessHint = preserveThickness,
        summaryAr = "تم اكتشاف حافة أفقية للبرواز وإكمال بقية الأضلاع والزوايا بشكل متناسق مع الترويسة.",
      )
    }
    if (cropAspect <= 0.48f) {
      return PixelAnalysis(
        partType = FramePartType.VERTICAL_EDGE,
        confidence = 0.84f,
        hasTransparency = hasTransparency,
        bounds = bounds,
        dominantColorHex = dominantHex,
        preserveThicknessHint = preserveThickness,
        summaryAr = "تم اكتشاف حافة عمودية للبرواز وإكمال بقية الأضلاع والزوايا بشكل متناسق مع الترويسة.",
      )
    }

    return PixelAnalysis(
      partType = FramePartType.INSUFFICIENT_FRAGMENT,
      confidence = 0.35f,
      hasTransparency = hasTransparency,
      bounds = bounds,
      dominantColorHex = dominantHex,
      preserveThicknessHint = preserveThickness,
      summaryAr = "الجزء المرفوع غير كافٍ لتحديد موقع البرواز بدقة (قد تكون الصورة ممتلئة بدون خلفية شفافة أو زاوية غير محددة). يرجى كتابة توضيح في «وصف البرواز» مثل: «هذا الجزء يمثل الزاوية العلوية اليمنى» ثم إعادة التحليل.",
    )
  }

  private fun reconstructFrame(
    cropped: PixelBuffer,
    partType: FramePartType,
    targetWidth: Int,
    targetHeight: Int,
    preserveThickness: Boolean,
  ): Pair<PixelBuffer, NineSliceInsets> =
    when (partType) {
      FramePartType.FULL_FRAME -> buildFullFrame(cropped, targetWidth, targetHeight)
      FramePartType.TOP_LEFT_CORNER,
      FramePartType.TOP_RIGHT_CORNER,
      FramePartType.BOTTOM_LEFT_CORNER,
      FramePartType.BOTTOM_RIGHT_CORNER,
      -> buildFromCornerFragment(cropped, partType, targetWidth, targetHeight, preserveThickness)
      FramePartType.HORIZONTAL_EDGE ->
        buildFromHorizontalEdge(cropped, targetWidth, targetHeight, preserveThickness)
      FramePartType.VERTICAL_EDGE ->
        buildFromVerticalEdge(cropped, targetWidth, targetHeight, preserveThickness)
      FramePartType.INSUFFICIENT_FRAGMENT ->
        buildFullFrame(cropped, targetWidth, targetHeight)
    }

  private fun buildFullFrame(
    cropped: PixelBuffer,
    targetWidth: Int,
    targetHeight: Int,
  ): Pair<PixelBuffer, NineSliceInsets> {
    val measuredInsets = measureFullFrameInsets(cropped)
    val output = PixelBuffer(targetWidth, targetHeight)
    val srcW = cropped.width
    val srcH = cropped.height
    val srcL = (srcW * measuredInsets.leftRatio).roundToInt().coerceIn(1, max(1, srcW / 2))
    val srcR = (srcW * measuredInsets.rightRatio).roundToInt().coerceIn(1, max(1, srcW / 2))
    val srcT = (srcH * measuredInsets.topRatio).roundToInt().coerceIn(1, max(1, srcH / 2))
    val srcB = (srcH * measuredInsets.bottomRatio).roundToInt().coerceIn(1, max(1, srcH / 2))

    val cornerScale = min(1f, (targetHeight * 0.40f) / max(1, max(srcT, srcB)))
    val dstL = (srcL * cornerScale).roundToInt().coerceIn(16, targetWidth / 3)
    val dstR = (srcR * cornerScale).roundToInt().coerceIn(16, targetWidth / 3)
    val dstT = (srcT * cornerScale).roundToInt().coerceIn(16, targetHeight / 2 - 4)
    val dstB = (srcB * cornerScale).roundToInt().coerceIn(16, targetHeight / 2 - 4)

    val srcMidR = max(srcL + 1, srcW - srcR)
    val srcMidB = max(srcT + 1, srcH - srcB)
    val dstMidR = max(dstL + 1, targetWidth - dstR)
    val dstMidB = max(dstT + 1, targetHeight - dstB)

    // 4 unstretched corners
    blitScaled(cropped, 0, 0, srcL, srcT, output, 0, 0, dstL, dstT)
    blitScaled(cropped, srcMidR, 0, srcW - srcMidR, srcT, output, dstMidR, 0, targetWidth - dstMidR, dstT)
    blitScaled(cropped, 0, srcMidB, srcL, srcH - srcMidB, output, 0, dstMidB, dstL, targetHeight - dstMidB)
    blitScaled(cropped, srcMidR, srcMidB, srcW - srcMidR, srcH - srcMidB, output, dstMidR, dstMidB, targetWidth - dstMidR, targetHeight - dstMidB)

    // 4 edges
    blitScaled(cropped, srcL, 0, srcMidR - srcL, srcT, output, dstL, 0, dstMidR - dstL, dstT)
    blitScaled(cropped, srcL, srcMidB, srcMidR - srcL, srcH - srcMidB, output, dstL, dstMidB, dstMidR - dstL, targetHeight - dstMidB)
    blitScaled(cropped, 0, srcT, srcL, srcMidB - srcT, output, 0, dstT, dstL, dstMidB - dstT)
    blitScaled(cropped, srcMidR, srcT, srcW - srcMidR, srcMidB - srcT, output, dstMidR, dstT, targetWidth - dstMidR, dstMidB - dstT)

    // Center
    blitScaled(cropped, srcL, srcT, srcMidR - srcL, srcMidB - srcT, output, dstL, dstT, dstMidR - dstL, dstMidB - dstT)

    val outInsets =
      NineSliceInsets(
        leftRatio = dstL.toFloat() / targetWidth.toFloat(),
        topRatio = dstT.toFloat() / targetHeight.toFloat(),
        rightRatio = dstR.toFloat() / targetWidth.toFloat(),
        bottomRatio = dstB.toFloat() / targetHeight.toFloat(),
      ).sanitized()
    return output to outInsets
  }

  private fun buildFromCornerFragment(
    cropped: PixelBuffer,
    partType: FramePartType,
    targetWidth: Int,
    targetHeight: Int,
    preserveThickness: Boolean,
  ): Pair<PixelBuffer, NineSliceInsets> {
    val flipX = partType == FramePartType.TOP_RIGHT_CORNER || partType == FramePartType.BOTTOM_RIGHT_CORNER
    val flipY = partType == FramePartType.BOTTOM_LEFT_CORNER || partType == FramePartType.BOTTOM_RIGHT_CORNER
    val canonicalTL = flipBuffer(cropped, flipX = flipX, flipY = flipY)

    val maxCornerH =
      (targetHeight * if (preserveThickness) 0.44f else 0.40f).roundToInt().coerceAtLeast(28)
    val maxCornerW = (targetWidth * 0.28f).roundToInt().coerceAtLeast(28)
    val scale = min(maxCornerW.toFloat() / canonicalTL.width, maxCornerH.toFloat() / canonicalTL.height)
    val cornerW = max(20, (canonicalTL.width * scale).roundToInt())
    val cornerH = max(20, (canonicalTL.height * scale).roundToInt())

    val tlScaled = scaleBufferBilinear(canonicalTL, cornerW, cornerH)
    val trScaled = flipBuffer(tlScaled, flipX = true, flipY = false)
    val blScaled = flipBuffer(tlScaled, flipX = false, flipY = true)
    val brScaled = flipBuffer(tlScaled, flipX = true, flipY = true)

    val output = PixelBuffer(targetWidth, targetHeight)

    // 1. Tile top & bottom connecting bars using the right-most edge strip of TL corner
    val hStripW = max(4, (cornerW * 0.25f).roundToInt())
    val gapW = max(0, targetWidth - cornerW * 2)
    if (gapW > 0) {
      val tiles = max(1, ceil(gapW.toFloat() / hStripW.toFloat()).toInt())
      val step = gapW.toFloat() / tiles.toFloat()
      for (i in 0 until tiles) {
        val left = cornerW + (i * step).roundToInt()
        val right = min(targetWidth - cornerW, cornerW + ((i + 1) * step).roundToInt() + 1)
        val drawW = right - left
        blitScaled(tlScaled, cornerW - hStripW, 0, hStripW, cornerH, output, left, 0, drawW, cornerH)
        blitScaled(blScaled, cornerW - hStripW, 0, hStripW, cornerH, output, left, targetHeight - cornerH, drawW, cornerH)
      }
    }

    // 2. Tile left & right connecting bars using the bottom-most edge strip of TL corner
    val vStripH = max(4, (cornerH * 0.25f).roundToInt())
    val gapH = max(0, targetHeight - cornerH * 2)
    if (gapH > 0) {
      val tiles = max(1, ceil(gapH.toFloat() / vStripH.toFloat()).toInt())
      val step = gapH.toFloat() / tiles.toFloat()
      for (i in 0 until tiles) {
        val top = cornerH + (i * step).roundToInt()
        val bottom = min(targetHeight - cornerH, cornerH + ((i + 1) * step).roundToInt() + 1)
        val drawH = bottom - top
        blitScaled(tlScaled, 0, cornerH - vStripH, cornerW, vStripH, output, 0, top, cornerW, drawH)
        blitScaled(trScaled, 0, cornerH - vStripH, cornerW, vStripH, output, targetWidth - cornerW, top, cornerW, drawH)
      }
    }

    // 3. Composite the 4 symmetrical corners sharply on top
    blitDirect(tlScaled, output, 0, 0)
    blitDirect(trScaled, output, targetWidth - cornerW, 0)
    blitDirect(blScaled, output, 0, targetHeight - cornerH)
    blitDirect(brScaled, output, targetWidth - cornerW, targetHeight - cornerH)

    val insets =
      NineSliceInsets(
        leftRatio = cornerW.toFloat() / targetWidth.toFloat(),
        topRatio = cornerH.toFloat() / targetHeight.toFloat(),
        rightRatio = cornerW.toFloat() / targetWidth.toFloat(),
        bottomRatio = cornerH.toFloat() / targetHeight.toFloat(),
      ).sanitized()
    return output to insets
  }

  private fun buildFromHorizontalEdge(
    cropped: PixelBuffer,
    targetWidth: Int,
    targetHeight: Int,
    preserveThickness: Boolean,
  ): Pair<PixelBuffer, NineSliceInsets> {
    val borderThickness =
      (targetHeight * if (preserveThickness) 0.24f else 0.19f).roundToInt().coerceIn(18, targetHeight / 3)
    val scale = borderThickness.toFloat() / cropped.height.toFloat()
    val tileW = max(borderThickness * 2, (cropped.width * scale).roundToInt()).coerceAtMost(targetWidth)
    val topTile = scaleBufferBilinear(cropped, tileW, borderThickness)
    val bottomTile = flipBuffer(topTile, flipX = false, flipY = true)
    val rightTile = rotateBuffer90(topTile, clockwise = true)
    val leftTile = rotateBuffer90(topTile, clockwise = false)

    val output = PixelBuffer(targetWidth, targetHeight)

    var x = 0
    while (x < targetWidth) {
      val drawW = min(tileW, targetWidth - x)
      blitScaled(topTile, 0, 0, drawW, borderThickness, output, x, 0, drawW, borderThickness)
      blitScaled(bottomTile, 0, 0, drawW, borderThickness, output, x, targetHeight - borderThickness, drawW, borderThickness)
      x += drawW
    }

    var y = borderThickness
    val maxY = targetHeight - borderThickness
    while (y < maxY) {
      val drawH = min(leftTile.height, maxY - y)
      blitScaled(leftTile, 0, 0, borderThickness, drawH, output, 0, y, borderThickness, drawH)
      blitScaled(rightTile, 0, 0, borderThickness, drawH, output, targetWidth - borderThickness, y, borderThickness, drawH)
      y += drawH
    }

    val insets =
      NineSliceInsets(
        leftRatio = (borderThickness + 6f) / targetWidth.toFloat(),
        topRatio = (borderThickness + 4f) / targetHeight.toFloat(),
        rightRatio = (borderThickness + 6f) / targetWidth.toFloat(),
        bottomRatio = (borderThickness + 4f) / targetHeight.toFloat(),
      ).sanitized()
    return output to insets
  }

  private fun buildFromVerticalEdge(
    cropped: PixelBuffer,
    targetWidth: Int,
    targetHeight: Int,
    preserveThickness: Boolean,
  ): Pair<PixelBuffer, NineSliceInsets> {
    val rotated = rotateBuffer90(cropped, clockwise = true)
    return buildFromHorizontalEdge(rotated, targetWidth, targetHeight, preserveThickness)
  }

  private fun measureFullFrameInsets(cropped: PixelBuffer): NineSliceInsets {
    val w = cropped.width
    val h = cropped.height
    val midY = h / 2
    val midX = w / 2

    var leftBorder = (w * 0.16f).roundToInt()
    for (x in 0 until w / 2) {
      if (((cropped.get(x, midY) ushr 24) and 0xFF) < ALPHA_THRESHOLD && x > 4) {
        leftBorder = x + 4
        break
      }
    }

    var rightBorder = (w * 0.16f).roundToInt()
    for (dx in 0 until w / 2) {
      val x = w - 1 - dx
      if (((cropped.get(x, midY) ushr 24) and 0xFF) < ALPHA_THRESHOLD && dx > 4) {
        rightBorder = dx + 4
        break
      }
    }

    var topBorder = (h * 0.22f).roundToInt()
    for (y in 0 until h / 2) {
      if (((cropped.get(midX, y) ushr 24) and 0xFF) < ALPHA_THRESHOLD && y > 4) {
        topBorder = y + 4
        break
      }
    }

    var bottomBorder = (h * 0.22f).roundToInt()
    for (dy in 0 until h / 2) {
      val y = h - 1 - dy
      if (((cropped.get(midX, y) ushr 24) and 0xFF) < ALPHA_THRESHOLD && dy > 4) {
        bottomBorder = dy + 4
        break
      }
    }

    return NineSliceInsets(
      leftRatio = leftBorder.toFloat() / max(1, w).toFloat(),
      topRatio = topBorder.toFloat() / max(1, h).toFloat(),
      rightRatio = rightBorder.toFloat() / max(1, w).toFloat(),
      bottomRatio = bottomBorder.toFloat() / max(1, h).toFloat(),
    ).sanitized()
  }

  private fun cropBuffer(source: PixelBuffer, bounds: Rect): PixelBuffer {
    val left = bounds.left.coerceIn(0, source.width - 1)
    val top = bounds.top.coerceIn(0, source.height - 1)
    val w = bounds.width().coerceIn(1, source.width - left)
    val h = bounds.height().coerceIn(1, source.height - top)
    val out = PixelBuffer(w, h)
    for (y in 0 until h) {
      System.arraycopy(source.pixels, (top + y) * source.width + left, out.pixels, y * w, w)
    }
    return out
  }

  private fun flipBuffer(source: PixelBuffer, flipX: Boolean, flipY: Boolean): PixelBuffer {
    val w = source.width
    val h = source.height
    val out = PixelBuffer(w, h)
    for (y in 0 until h) {
      val dstY = if (flipY) (h - 1 - y) else y
      val srcRow = y * w
      val dstRow = dstY * w
      for (x in 0 until w) {
        val dstX = if (flipX) (w - 1 - x) else x
        out.pixels[dstRow + dstX] = source.pixels[srcRow + x]
      }
    }
    return out
  }

  private fun rotateBuffer90(source: PixelBuffer, clockwise: Boolean): PixelBuffer {
    val w = source.width
    val h = source.height
    val dstW = h
    val dstH = w
    val out = PixelBuffer(dstW, dstH)
    for (y in 0 until h) {
      for (x in 0 until w) {
        val pixel = source.pixels[y * w + x]
        val dstX = if (clockwise) (h - 1 - y) else y
        val dstY = if (clockwise) x else (w - 1 - x)
        out.pixels[dstY * dstW + dstX] = pixel
      }
    }
    return out
  }

  private fun scaleBufferBilinear(source: PixelBuffer, dstW: Int, dstH: Int): PixelBuffer {
    val out = PixelBuffer(dstW.coerceAtLeast(1), dstH.coerceAtLeast(1))
    blitScaled(source, 0, 0, source.width, source.height, out, 0, 0, out.width, out.height)
    return out
  }

  private fun blitDirect(src: PixelBuffer, dst: PixelBuffer, dstX: Int, dstY: Int) {
    for (y in 0 until src.height) {
      val ty = dstY + y
      if (ty !in 0 until dst.height) continue
      val srcRow = y * src.width
      for (x in 0 until src.width) {
        val tx = dstX + x
        if (tx !in 0 until dst.width) continue
        dst.blendOver(tx, ty, src.pixels[srcRow + x])
      }
    }
  }

  private fun blitScaled(
    src: PixelBuffer,
    srcX: Int,
    srcY: Int,
    srcW: Int,
    srcH: Int,
    dst: PixelBuffer,
    dstX: Int,
    dstY: Int,
    dstW: Int,
    dstH: Int,
  ) {
    if (srcW <= 0 || srcH <= 0 || dstW <= 0 || dstH <= 0) return
    val scaleX = srcW.toFloat() / dstW.toFloat()
    val scaleY = srcH.toFloat() / dstH.toFloat()

    for (dy in 0 until dstH) {
      val ty = dstY + dy
      if (ty !in 0 until dst.height) continue
      val fy = srcY + (dy + 0.5f) * scaleY - 0.5f
      val y0 = floor(fy).toInt().coerceIn(srcY, srcY + srcH - 1)
      val y1 = min(srcY + srcH - 1, y0 + 1)
      val wy = (fy - y0).coerceIn(0f, 1f)

      for (dx in 0 until dstW) {
        val tx = dstX + dx
        if (tx !in 0 until dst.width) continue
        val fx = srcX + (dx + 0.5f) * scaleX - 0.5f
        val x0 = floor(fx).toInt().coerceIn(srcX, srcX + srcW - 1)
        val x1 = min(srcX + srcW - 1, x0 + 1)
        val wx = (fx - x0).coerceIn(0f, 1f)

        val sampled =
          samplePremulBilinear(
            c00 = src.get(x0, y0),
            c10 = src.get(x1, y0),
            c01 = src.get(x0, y1),
            c11 = src.get(x1, y1),
            wx = wx,
            wy = wy,
          )
        dst.blendOver(tx, ty, sampled)
      }
    }
  }

  private fun samplePremulBilinear(
    c00: Int,
    c10: Int,
    c01: Int,
    c11: Int,
    wx: Float,
    wy: Float,
  ): Int {
    val w00 = (1f - wx) * (1f - wy)
    val w10 = wx * (1f - wy)
    val w01 = (1f - wx) * wy
    val w11 = wx * wy

    val a00 = ((c00 ushr 24) and 0xFF) / 255f
    val a10 = ((c10 ushr 24) and 0xFF) / 255f
    val a01 = ((c01 ushr 24) and 0xFF) / 255f
    val a11 = ((c11 ushr 24) and 0xFF) / 255f

    val outA = a00 * w00 + a10 * w10 + a01 * w01 + a11 * w11
    if (outA <= 0.002f) return 0

    val pr =
      (((c00 ushr 16) and 0xFF) * a00 * w00) +
        (((c10 ushr 16) and 0xFF) * a10 * w10) +
        (((c01 ushr 16) and 0xFF) * a01 * w01) +
        (((c11 ushr 16) and 0xFF) * a11 * w11)
    val pg =
      (((c00 ushr 8) and 0xFF) * a00 * w00) +
        (((c10 ushr 8) and 0xFF) * a10 * w10) +
        (((c01 ushr 8) and 0xFF) * a01 * w01) +
        (((c11 ushr 8) and 0xFF) * a11 * w11)
    val pb =
      ((c00 and 0xFF) * a00 * w00) +
        ((c10 and 0xFF) * a10 * w10) +
        ((c01 and 0xFF) * a01 * w01) +
        ((c11 and 0xFF) * a11 * w11)

    val oa = (outA * 255f).roundToInt().coerceIn(0, 255)
    val or = (pr / outA).roundToInt().coerceIn(0, 255)
    val og = (pg / outA).roundToInt().coerceIn(0, 255)
    val ob = (pb / outA).roundToInt().coerceIn(0, 255)
    return (oa shl 24) or (or shl 16) or (og shl 8) or ob
  }

  private fun encodePng(bitmap: Bitmap): ByteArray {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    return out.toByteArray()
  }
}
