package com.example.core.identification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.core.model.ImageQualityReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.min

data class ProcessedImage(
    val savedFile: File,
    val modelInputBuffer: ByteBuffer,
    val qualityReport: ImageQualityReport
)

class ImageProcessor(private val context: Context) {

    private val photosDir: File
        get() = File(context.filesDir, "library_photos").apply { mkdirs() }

    /**
     * Safely decodes an image URI with memory-bounded downsampling, fixes EXIF orientation,
     * runs deterministic local image quality checks (brightness + blur variance), saves a
     * metadata-free JPEG copy inside app-private storage, and prepares a 224x224 RGB UINT8
     * ByteBuffer matching the verified Google AIY LiteRT tensor spec.
     */
    suspend fun processUri(
        uri: Uri,
        persistPhoto: Boolean = true,
        inputSize: Int = 224
    ): ProcessedImage = withContext(Dispatchers.Default) {
        val rawOrientation = readOrientation(uri)
        val (origWidth, origHeight) = readBounds(uri)
        require(origWidth > 0 && origHeight > 0) { "Selected file is not a readable image." }

        val sampleSize = calculateInSampleSize(origWidth, origHeight, MAX_DECODE_DIM)
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: error("Unable to open image stream.")

        val oriented = rotateIfNeeded(decoded, rawOrientation)
        if (oriented !== decoded) decoded.recycle()

        val scaledForSave = scaleDownIfLarger(oriented, MAX_SAVED_DIM)
        if (scaledForSave !== oriented) oriented.recycle()

        val quality = analyzeQuality(scaledForSave, origWidth, origHeight)

        // Save re-encoded JPEG strictly without EXIF/GPS tags
        val targetFile = if (persistPhoto) {
            File(photosDir, "nl_${UUID.randomUUID()}.jpg")
        } else {
            File(context.cacheDir, "nl_tmp_${UUID.randomUUID()}.jpg")
        }
        FileOutputStream(targetFile).use { out ->
            scaledForSave.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }

        val inputBuffer = bitmapToUint8Buffer(scaledForSave, inputSize)
        scaledForSave.recycle()

        ProcessedImage(
            savedFile = targetFile,
            modelInputBuffer = inputBuffer,
            qualityReport = quality
        )
    }

    /**
     * Re-prepares an already saved local image file for re-running inference (e.g. switching
     * between Plant and Insect models without forcing the user to pick the photo again).
     */
    suspend fun prepareFileForInference(
        file: File,
        inputSize: Int = 224
    ): Pair<ByteBuffer, ImageQualityReport> = withContext(Dispatchers.Default) {
        val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, optsBounds)
        val sampleSize = calculateInSampleSize(optsBounds.outWidth, optsBounds.outHeight, MAX_DECODE_DIM)
        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: error("Saved photo could not be read.")
        val report = analyzeQuality(bitmap, optsBounds.outWidth, optsBounds.outHeight)
        val buffer = bitmapToUint8Buffer(bitmap, inputSize)
        bitmap.recycle()
        buffer to report
    }

    fun deleteLocalPhoto(path: String?) {
        if (path.isNullOrBlank()) return
        val file = File(path)
        val allowedRoot = photosDir.canonicalFile
        val resolved = runCatching { file.canonicalFile }.getOrNull() ?: return
        if (resolved.path.startsWith(allowedRoot.path + File.separator) ||
            resolved.parentFile == context.cacheDir.canonicalFile
        ) {
            runCatching { resolved.delete() }
        }
    }

    fun clearAllPhotos() {
        photosDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun calculatePhotosSizeBytes(): Long =
        photosDir.listFiles()?.sumOf { it.length() } ?: 0L

    private fun readBounds(uri: Uri): Pair<Int, Int> {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        return opts.outWidth to opts.outHeight
    }

    private fun readOrientation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun rotateIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfLarger(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun bitmapToUint8Buffer(source: Bitmap, inputSize: Int): ByteBuffer {
        val side = min(source.width, source.height)
        val xOffset = (source.width - side) / 2
        val yOffset = (source.height - side) / 2
        val cropped = Bitmap.createBitmap(source, xOffset, yOffset, side, side)
        val resized = if (cropped.width == inputSize && cropped.height == inputSize) {
            cropped
        } else {
            Bitmap.createScaledBitmap(cropped, inputSize, inputSize, true)
        }

        val buffer = ByteBuffer.allocateDirect(inputSize * inputSize * 3).apply {
            order(ByteOrder.nativeOrder())
        }
        val pixels = IntArray(inputSize * inputSize)
        resized.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        for (pixel in pixels) {
            buffer.put(((pixel shr 16) and 0xFF).toByte())
            buffer.put(((pixel shr 8) and 0xFF).toByte())
            buffer.put((pixel and 0xFF).toByte())
        }
        buffer.rewind()
        if (resized !== cropped) resized.recycle()
        if (cropped !== source) cropped.recycle()
        return buffer
    }

    internal fun analyzeQuality(bitmap: Bitmap, origWidth: Int, origHeight: Int): ImageQualityReport {
        val smallSide = 96
        val sample = Bitmap.createScaledBitmap(bitmap, smallSide, smallSide, true)
        val pixels = IntArray(smallSide * smallSide)
        sample.getPixels(pixels, 0, smallSide, 0, 0, smallSide, smallSide)
        if (sample !== bitmap) sample.recycle()

        val luma = DoubleArray(pixels.size)
        var sum = 0.0
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val y = 0.299 * r + 0.587 * g + 0.114 * b
            luma[i] = y
            sum += y
        }
        val avgLuma = (sum / pixels.size).toFloat()

        // Discrete 3x3 Laplacian variance on center region to avoid shallow-DOF bokeh penalization
        val start = smallSide / 6
        val end = smallSide - start - 1
        var lapSum = 0.0
        var lapSqSum = 0.0
        var count = 0
        for (y in start..end) {
            val row = y * smallSide
            for (x in start..end) {
                val c = luma[row + x]
                val lap = luma[row + x - 1] + luma[row + x + 1] +
                    luma[row - smallSide + x] + luma[row + smallSide + x] - 4.0 * c
                lapSum += lap
                lapSqSum += lap * lap
                count++
            }
        }
        val lapMean = if (count > 0) lapSum / count else 0.0
        val lapVar = if (count > 0) (lapSqSum / count) - (lapMean * lapMean) else 0.0

        val warnings = mutableListOf<String>()
        if (min(origWidth, origHeight) < MIN_RECOMMENDED_DIM) {
            warnings += "Low resolution (${origWidth}×${origHeight}). Closer framing improves detail."
        }
        if (avgLuma < 42f) {
            warnings += "Photo appears dark. Brighter natural light helps leaf and wing traits stand out."
        } else if (avgLuma > 228f) {
            warnings += "Photo appears overexposed. Avoid harsh direct glare."
        }
        if (lapVar < 95.0) {
            warnings += "Photo may be slightly blurry or soft. Hold steady and tap to focus on the subject."
        }

        return ImageQualityReport(
            widthPx = origWidth,
            heightPx = origHeight,
            averageLuminance = avgLuma,
            blurVariance = lapVar,
            warnings = warnings,
            isAcceptable = warnings.isEmpty()
        )
    }

    companion object {
        private const val MAX_DECODE_DIM = 1440
        private const val MAX_SAVED_DIM = 1280
        private const val MIN_RECOMMENDED_DIM = 300

        fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
            var inSampleSize = 1
            var halfW = width / 2
            var halfH = height / 2
            while (halfW / inSampleSize >= maxDim && halfH / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
            return inSampleSize.coerceAtLeast(1)
        }
    }
}
