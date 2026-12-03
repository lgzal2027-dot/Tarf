package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Validates and compresses user-selected images to JPEG (<= 960px, <= 5MB)
 * before uploading them to Supabase Storage.
 */
internal object PhotoUploadCompressor {
  private const val MAX_DIMENSION_PX = 960
  private const val TARGET_UPLOAD_BYTES = 400 * 1024
  private const val MAX_FILE_BYTES = 5 * 1024 * 1024
  private const val INITIAL_JPEG_QUALITY = 80
  private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

  fun compressAndValidate(context: Context, uriString: String): Result<ByteArray> =
    runCatching {
      val uri = Uri.parse(uriString)
      val resolver = context.contentResolver
      val reportedMime = resolver.getType(uri)?.lowercase(Locale.US)?.trim()
      if (reportedMime != null && reportedMime !in ALLOWED_MIME_TYPES) {
        error("نوع الصورة غير مدعوم. يرجى اختيار صورة بصيغة JPG أو PNG أو WebP.")
      }

      val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      val boundsStream =
        resolver.openInputStream(uri) ?: error("تعذر قراءة الصورة المختارة من الجهاز.")
      boundsStream.use { stream ->
        BitmapFactory.decodeStream(stream, null, boundsOptions)
      }

      val decodedMime = boundsOptions.outMimeType?.lowercase(Locale.US)?.trim()
      if (decodedMime == null || decodedMime !in ALLOWED_MIME_TYPES) {
        error("الملف المختار ليس صورة صالحة بصيغة JPG أو PNG أو WebP.")
      }

      val srcWidth = boundsOptions.outWidth
      val srcHeight = boundsOptions.outHeight
      if (srcWidth <= 0 || srcHeight <= 0) {
        error("أبعاد الصورة غير صالحة.")
      }

      val exifOrientation =
        runCatching {
          resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
              ExifInterface.TAG_ORIENTATION,
              ExifInterface.ORIENTATION_NORMAL,
            )
          } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

      var sampleSize = 1
      val maxSrc = max(srcWidth, srcHeight)
      while (maxSrc / (sampleSize * 2) >= MAX_DIMENSION_PX) {
        sampleSize *= 2
      }

      val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decodedBitmap =
        resolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("تعذر معالجة الصورة المختارة.")

      val orientedBitmap =
        try {
          applyExifOrientation(decodedBitmap, exifOrientation)
        } catch (e: Throwable) {
          decodedBitmap.recycle()
          throw e
        }

      val finalBitmap =
        try {
          val maxCurrent = max(orientedBitmap.width, orientedBitmap.height)
          if (maxCurrent > MAX_DIMENSION_PX) {
            val scale = MAX_DIMENSION_PX.toFloat() / maxCurrent.toFloat()
            val targetW = (orientedBitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (orientedBitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(orientedBitmap, targetW, targetH, true).also {
              if (it !== orientedBitmap) orientedBitmap.recycle()
            }
          } else {
            orientedBitmap
          }
        } catch (e: Throwable) {
          orientedBitmap.recycle()
          throw e
        }

      try {
        var quality = INITIAL_JPEG_QUALITY
        var bytes: ByteArray
        do {
          val output = ByteArrayOutputStream()
          if (!finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
            error("تعذر ضغط الصورة قبل الرفع.")
          }
          bytes = output.toByteArray()
          quality -= 10
        } while (
          (bytes.size > TARGET_UPLOAD_BYTES && quality >= 62) ||
          (bytes.size > MAX_FILE_BYTES && quality >= 34)
        )

        if (bytes.isEmpty() || bytes.size > MAX_FILE_BYTES) {
          error("حجم الصورة يتجاوز الحد الأقصى المسموح به (5 ميجابايت).")
        }
        bytes
      } finally {
        finalBitmap.recycle()
      }
    }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
        matrix.setRotate(180f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_TRANSPOSE -> {
        matrix.setRotate(90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
      ExifInterface.ORIENTATION_TRANSVERSE -> {
        matrix.setRotate(-90f)
        matrix.postScale(-1f, 1f)
      }
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
      else -> return bitmap
    }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) {
      bitmap.recycle()
    }
    return rotated
  }
}
