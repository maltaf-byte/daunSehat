package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class LeafVisualMetrics(
    val healthyGreenRatio: Float,
    val yellowChlorosisRatio: Float,
    val brownNecroticRatio: Float,
    val whitePowderyRatio: Float,
    val rustOrangeRatio: Float,
    val dominantTrigger: String
)

data class PreprocessedLeafResult(
    val originalPreview: Bitmap,
    val roiEnhancedBitmap: Bitmap,
    val thumbnailBase64: String,
    val metrics: LeafVisualMetrics
)

object ImagePreprocessor {

    fun decodeSampledBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 1280): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (max(origW / sampleSize, origH / sampleSize) > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = try {
            resolver.openInputStream(uri)?.use { exifStream ->
                val exif = ExifInterface(exifStream)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }

        if (rotationDegrees == 0f) return decoded
        val matrix = Matrix().apply { postRotate(rotationDegrees) }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    /**
     * Auto-crops to central ROI framing area, scales to max 1024px, stretches contrast & saturation
     * to highlight fungal/bacterial lesions, generates a compact Base64 thumbnail, and computes
     * HSV color distribution for offline heuristic analysis.
     */
    fun preprocessLeafBitmap(
        source: Bitmap,
        roiFraction: Float = 0.84f
    ): PreprocessedLeafResult {
        val clampedFraction = roiFraction.coerceIn(0.55f, 1.0f)
        val srcW = source.width
        val srcH = source.height

        // 1. Center ROI Auto-Crop
        val cropW = (srcW * clampedFraction).roundToInt().coerceAtLeast(1)
        val cropH = (srcH * clampedFraction).roundToInt().coerceAtLeast(1)
        val startX = ((srcW - cropW) / 2).coerceAtLeast(0)
        val startY = ((srcH - cropH) / 2).coerceAtLeast(0)
        val roiCropped = Bitmap.createBitmap(source, startX, startY, cropW, cropH)

        // 2. Resize to <= 1024px while keeping aspect ratio
        val scaled = scaleBitmapMax(roiCropped, 1024)
        if (scaled !== roiCropped && roiCropped !== source) roiCropped.recycle()

        // 3. Adaptive Contrast Stretching + Saturation Boost & HSV Pixel Telemetry
        val enhanced = enhanceLeafContrastAndComputeMetrics(scaled)
        val previewScaled = scaleBitmapMax(source, 720)
        val thumbBase64 = encodeThumbnailBase64(enhanced.first)

        return PreprocessedLeafResult(
            originalPreview = previewScaled,
            roiEnhancedBitmap = enhanced.first,
            thumbnailBase64 = thumbBase64,
            metrics = enhanced.second
        )
    }

    private fun scaleBitmapMax(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (w * ratio).roundToInt().coerceAtLeast(1)
        val newH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun enhanceLeafContrastAndComputeMetrics(bitmap: Bitmap): Pair<Bitmap, LeafVisualMetrics> {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // Find 2nd and 98th percentile luminance approximation for contrast stretching
        val lumHist = IntArray(256)
        for (i in pixels.indices step 2) {
            val c = pixels[i]
            val lum = (((Color.red(c) * 299) + (Color.green(c) * 587) + (Color.blue(c) * 114)) / 1000)
                .coerceIn(0, 255)
            lumHist[lum]++
        }
        val sampleTotal = (pixels.size + 1) / 2
        val lowTarget = (sampleTotal * 0.02f).toInt()
        val highTarget = (sampleTotal * 0.98f).toInt()
        var acc = 0
        var minLum = 0
        var maxLum = 255
        for (i in 0..255) {
            acc += lumHist[i]
            if (acc <= lowTarget) minLum = i
            if (acc <= highTarget) maxLum = i
        }
        val span = max(24, maxLum - minLum)

        val outPixels = IntArray(pixels.size)
        val hsv = FloatArray(3)

        var leafPixelCount = 0
        var greenCount = 0
        var yellowCount = 0
        var brownCount = 0
        var whiteCount = 0
        var rustCount = 0

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)

            // Contrast stretch
            val nr = (((r - minLum) * 255) / span).coerceIn(0, 255)
            val ng = (((g - minLum) * 255) / span).coerceIn(0, 255)
            val nb = (((b - minLum) * 255) / span).coerceIn(0, 255)

            Color.RGBToHSV(nr, ng, nb, hsv)
            // Subtle saturation boost (+12%) so necrotic lesions and chlorosis separate clearly
            hsv[1] = min(1.0f, hsv[1] * 1.12f)
            val enhancedColor = Color.HSVToColor(hsv)
            outPixels[i] = enhancedColor

            // Sample every 4th pixel for HSV symptom distribution
            if (i % 4 == 0) {
                val hue = hsv[0]
                val sat = hsv[1]
                val valB = hsv[2]
                // Exclude pure background extremes
                if (valB > 0.10f) {
                    leafPixelCount++
                    when {
                        sat < 0.18f && valB > 0.72f -> whiteCount++
                        hue in 68f..165f && sat > 0.22f && valB > 0.18f -> greenCount++
                        hue in 38f..67f && sat > 0.25f && valB > 0.35f -> yellowCount++
                        hue in 14f..37f && sat > 0.35f && valB > 0.32f -> rustCount++
                        (hue < 42f || hue > 340f) && valB in 0.12f..0.48f -> brownCount++
                    }
                }
            }
        }

        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(outPixels, 0, w, 0, 0, w, h)

        val denom = max(1, leafPixelCount).toFloat()
        val greenRatio = greenCount / denom
        val yellowRatio = yellowCount / denom
        val brownRatio = brownCount / denom
        val whiteRatio = whiteCount / denom
        val rustRatio = rustCount / denom

        val dominant = when {
            brownRatio >= max(yellowRatio, max(whiteRatio, rustRatio)) && brownRatio > 0.08f -> "BROWN_NECROTIC"
            rustRatio >= max(yellowRatio, whiteRatio) && rustRatio > 0.07f -> "RUST_ORANGE"
            whiteRatio >= yellowRatio && whiteRatio > 0.10f -> "WHITE_POWDERY"
            yellowRatio > 0.11f -> "YELLOW_CHLOROSIS"
            else -> "HEALTHY"
        }

        return outBitmap to LeafVisualMetrics(
            healthyGreenRatio = greenRatio,
            yellowChlorosisRatio = yellowRatio,
            brownNecroticRatio = brownRatio,
            whitePowderyRatio = whiteRatio,
            rustOrangeRatio = rustRatio,
            dominantTrigger = dominant
        )
    }

    private fun encodeThumbnailBase64(bitmap: Bitmap): String {
        val thumb = scaleBitmapMax(bitmap, 220)
        val baos = ByteArrayOutputStream()
        thumb.compress(Bitmap.CompressFormat.JPEG, 65, baos)
        if (thumb !== bitmap) thumb.recycle()
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }
}
