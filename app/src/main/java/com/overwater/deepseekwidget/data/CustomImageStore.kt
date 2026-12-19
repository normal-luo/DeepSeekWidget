package com.overwater.deepseekwidget.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Custom widget backgrounds are decoded, downscaled and re-encoded as JPEG
 * inside the app's private files dir. Widgets never read a content:// URI or
 * external storage directly.
 */
object CustomImageStore {
    const val MAX_DIMENSION = 1024
    private const val FILE_NAME = "widget_custom_background.jpg"
    private const val TEMP_SUFFIX = ".tmp"
    private const val JPEG_QUALITY = 88

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun exists(context: Context): Boolean = file(context).let { it.isFile && it.length() > 0L }

    fun delete(context: Context): Boolean {
        val target = file(context)
        val temp = File(target.parentFile, target.name + TEMP_SUFFIX)
        runCatching { if (temp.exists()) temp.delete() }
        val deleted = runCatching { !target.exists() || target.delete() }.getOrDefault(false)
        if (deleted) SettingsStore(context).bumpCustomImageVersion()
        return deleted
    }

    /** Writes already-compressed bytes atomically, then bumps the preview version. */
    fun importBytes(context: Context, bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        val target = file(context)
        val temp = File(target.parentFile, target.name + TEMP_SUFFIX)
        val written = try {
            FileOutputStream(temp).use { output ->
                output.write(bytes)
                output.flush()
            }
            if (temp.length() <= 0L) {
                false
            } else {
                if (target.exists()) target.delete()
                val renamed = temp.renameTo(target)
                if (!renamed) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                target.length() > 0L
            }
        } catch (_: Exception) {
            false
        } finally {
            runCatching { if (temp.exists()) temp.delete() }
        }
        if (written) SettingsStore(context).bumpCustomImageVersion()
        return written
    }

    /**
     * Decodes an image picked through the system photo picker (EXIF orientation
     * is applied by ImageDecoder on API 28+), downscales it and returns compact
     * JPEG bytes ready to preview or store. Never throws.
     */
    fun compressFromUri(context: Context, uri: Uri): ByteArray? {
        val bitmap = try {
            decodeUri(context, uri)
        } catch (_: Throwable) {
            null
        } ?: return null
        return try {
            val output = ByteArrayOutputStream()
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)) return null
            output.toByteArray().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /** Re-encodes a cropped bitmap as JPEG bytes; callers own and recycle the bitmap. */
    fun compressBitmap(bitmap: Bitmap, quality: Int = JPEG_QUALITY): ByteArray? {
        return try {
            val output = ByteArrayOutputStream()
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) return null
            output.toByteArray().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeUri(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_DIMENSION) {
                    decoder.setTargetSampleSize(max(1, longest / MAX_DIMENSION))
                }
            }
            scaleDown(decoded, MAX_DIMENSION)
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null
            scaleDown(decoded, MAX_DIMENSION)
        }
    }

    private fun sampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        val longest = max(width, height)
        while (longest / sample > maxDim * 2) sample *= 2
        return sample
    }

    private fun scaleDown(source: Bitmap, maxDim: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDim) return source
        val ratio = maxDim.toFloat() / longest
        val width = max(1, (source.width * ratio).toInt())
        val height = max(1, (source.height * ratio).toInt())
        val scaled = Bitmap.createScaledBitmap(source, width, height, true)
        if (scaled !== source) source.recycle()
        return scaled
    }

    /** Decodes compressed bytes with inSampleSize, never larger than maxDim. */
    fun decodeSampledBytes(bytes: ByteArray?, maxDim: Int): Bitmap? {
        if (bytes == null || bytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
            scaleDown(bitmap, maxDim)
        } catch (_: Throwable) {
            null
        }
    }

    fun loadBitmap(context: Context, maxDim: Int): Bitmap? {
        val target = file(context)
        if (!target.isFile || target.length() <= 0L) return null
        return try {
            decodeSampledBytes(target.readBytes(), maxDim)
        } catch (_: Throwable) {
            null
        }
    }
}
