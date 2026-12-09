package com.nighthex.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Effects
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Transformer
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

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
            mimeType.startsWith("video/") ->
                optimizeVideo(context, uri, mimeType, fileName, originalLength)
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

    private suspend fun optimizeVideo(
        context: Context,
        uri: Uri,
        mimeType: String,
        fileName: String,
        originalLength: Long
    ): PreparedMedia {
        if (!shouldOptimizeVideo(originalLength)) {
            return PreparedMedia(null, mimeType, fileName, originalLength)
        }
        val retriever = MediaMetadataRetriever()
        val height = try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
        } finally {
            retriever.release()
        }
        if (height <= 0) return PreparedMedia(null, mimeType, fileName, originalLength)

        val output = File.createTempFile("nhx_video_", ".mp4", context.cacheDir)
        try {
            transcodeVideo(context, uri, output, height > 1080)
            if (!output.exists() || output.length() <= 0L || (originalLength > 0L && output.length() >= originalLength)) {
                output.delete()
                return PreparedMedia(null, mimeType, fileName, originalLength)
            }
            val safeBase = fileName.substringBeforeLast('.', fileName).ifBlank { "video" }
            return PreparedMedia(output, "video/mp4", "$safeBase.mp4", output.length())
        } catch (error: Exception) {
            output.delete()
            throw error
        }
    }

    private suspend fun transcodeVideo(context: Context, uri: Uri, output: File, downscale: Boolean) =
        suspendCancellableCoroutine<Unit> { continuation ->
            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, result: androidx.media3.transformer.ExportResult) {
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    result: androidx.media3.transformer.ExportResult,
                    exception: androidx.media3.transformer.ExportException
                ) {
                    if (continuation.isActive) continuation.resumeWithException(exception)
                }
            })
                .build()
            continuation.invokeOnCancellation { transformer.cancel() }
            val item = androidx.media3.transformer.EditedMediaItem.Builder(MediaItem.fromUri(uri))
                .setEffects(Effects(emptyList(), if (downscale) listOf(Presentation.createForHeight(1080)) else emptyList()))
                .build()
            transformer.start(item, output.absolutePath)
        }
}
