package com.nighthex.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

internal data class PreparedMedia(
    val file: File?,
    val mimeType: String,
    val fileName: String,
    val length: Long
)

internal object MediaUploadOptimizer {
    private const val IMAGE_LIMIT_BYTES = 2L * 1024L * 1024L
    private const val VIDEO_LIMIT_BYTES = 12L * 1024L * 1024L
    private const val MAX_IMAGE_EDGE = 2560
    private const val JPEG_QUALITY = 85

    internal fun shouldOptimizeImage(length: Long, width: Int, height: Int): Boolean =
        length > IMAGE_LIMIT_BYTES || maxOf(width, height) > MAX_IMAGE_EDGE

    internal fun shouldOptimizeVideo(length: Long): Boolean = false

    internal fun shouldOptimizeVideo(length: Long): Boolean = length > VIDEO_LIMIT_BYTES

    suspend fun prepare(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileName: String,
        originalLength: Long
    ): PreparedMedia {
        return when {
            mimeType.equals("image/gif", ignoreCase = true) ->
                PreparedMedia(null, mimeType, fileName, originalLength)
            mimeType.startsWith("image/") ->
                optimizeImage(context, uri, mimeType, fileName, originalLength)
            // Skip expensive pre-upload transcoding so video upload starts immediately.
            mimeType.startsWith("video/") ->
                PreparedMedia(null, mimeType, fileName, originalLength)
            else -> PreparedMedia(null, mimeType, fileName, originalLength)
        }
    }

    private fun optimizeImage(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileName: String,
        originalLength: Long
    ): PreparedMedia {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return PreparedMedia(null, mimeType, fileName, originalLength)

        if (!shouldOptimizeImage(originalLength, bounds.outWidth, bounds.outHeight)) {
            return PreparedMedia(null, mimeType, fileName, originalLength)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return PreparedMedia(null, mimeType, fileName, originalLength)
        }

        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_IMAGE_EDGE) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return PreparedMedia(null, mimeType, fileName, originalLength)

        val rotated = applyExifOrientation(context, uri, decoded)
        val output = File.createTempFile("nhx_image_", ".jpg", context.cacheDir)
        try {
            FileOutputStream(output).use { stream ->
                if (!rotated.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                    error("Image compression failed.")
                }
            }
            if (rotated !== decoded) rotated.recycle()
            decoded.recycle()
            if (output.length() >= originalLength && originalLength > 0L) {
                output.delete()
                return PreparedMedia(null, mimeType, fileName, originalLength)
            }
            val safeBase = fileName.substringBeforeLast('.', fileName).ifBlank { "image" }
            return PreparedMedia(output, "image/jpeg", "$safeBase.jpg", output.length())
        } catch (error: Exception) {
            output.delete()
            if (rotated !== decoded) rotated.recycle()
            decoded.recycle()
            throw error
        }
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(
                ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
            ) } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix().apply {
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { postRotate(90f); postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { postRotate(270f); postScale(-1f, 1f) }
            }
        }
        if (matrix.isIdentity) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

}
