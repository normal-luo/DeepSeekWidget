package com.overwater.deepseekwidget.data

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * The home-screen balance card keeps its own optional background image so that
 * choosing a picture for the desktop widget never changes the app's home card
 * (and vice versa). Stored privately, cropped before saving, never uploaded.
 */
object HomeImageStore {
    const val MAX_DIMENSION = 1024
    private const val FILE_NAME = "home_custom_background.jpg"
    private const val TEMP_SUFFIX = ".tmp"

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    fun exists(context: Context): Boolean = file(context).let { it.isFile && it.length() > 0L }

    fun delete(context: Context): Boolean {
        val target = file(context)
        val temp = File(target.parentFile, target.name + TEMP_SUFFIX)
        runCatching { if (temp.exists()) temp.delete() }
        val deleted = runCatching { !target.exists() || target.delete() }.getOrDefault(false)
        if (deleted) SettingsStore(context).bumpHomeImageVersion()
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
        if (written) SettingsStore(context).bumpHomeImageVersion()
        return written
    }

    fun loadBitmap(context: Context, maxDim: Int): Bitmap? {
        val target = file(context)
        if (!target.isFile || target.length() <= 0L) return null
        return try {
            val bytes = target.readBytes()
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val longest = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (longest / (sample * 2) > maxDim) sample *= 2
            val options = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: Throwable) {
            null
        }
    }
}
