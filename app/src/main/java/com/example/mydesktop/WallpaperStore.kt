package com.example.mydesktop

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.widget.Toast
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

/**
 * Свои обои лаунчера. Картинка копируется в приватную папку приложения,
 * поэтому обои телефона (WallpaperManager) вообще не используются и не меняются.
 */
object WallpaperStore {
    private const val NAME = "wallpaper.jpg"
    private const val MAX_SIDE = 3000

    fun file(ctx: Context) = File(ctx.filesDir, NAME)
    fun exists(ctx: Context) = file(ctx).exists()
    fun videoFile(ctx: Context) = File(ctx.filesDir, "wallpaper.mp4")
    fun version(ctx: Context): Long = maxOf(file(ctx).lastModified(), videoFile(ctx).lastModified())

    /** Копирование видео-обоев внутрь приложения. */
    fun importVideoAsync(activity: Activity, uri: Uri, onDone: (Boolean) -> Unit) {
        Thread {
            val ok = try {
                val tmp = File(activity.filesDir, "wallpaper_video.tmp")
                activity.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmp).use { out -> input.copyTo(out, 64 * 1024) }
                } ?: throw IllegalStateException("no stream")
                val target = videoFile(activity)
                if (target.exists()) target.delete()
                tmp.renameTo(target)
            } catch (e: Exception) {
                false
            }
            activity.runOnUiThread {
                if (ok) Prefs(activity).wallpaperMode = "video"
                else Toast.makeText(activity, "Не удалось загрузить видео", Toast.LENGTH_SHORT).show()
                onDone(ok)
            }
        }.start()
    }

    fun clear(ctx: Context) {
        file(ctx).delete()
        videoFile(ctx).delete()
    }

    /** Импорт в фоне. onDone вызывается в UI-потоке. */
    fun importAsync(activity: Activity, uri: Uri, onDone: (Boolean) -> Unit) {
        Thread {
            val ok = import(activity, uri)
            activity.runOnUiThread {
                if (ok) {
                    Prefs(activity).wallpaperMode = "image"
                } else {
                    Toast.makeText(activity, "Не удалось загрузить изображение", Toast.LENGTH_SHORT).show()
                }
                onDone(ok)
            }
        }.start()
    }

    private fun import(ctx: Context, uri: Uri): Boolean {
        return try {
            val cr = ctx.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false

            val degrees = try {
                cr.openInputStream(uri)?.use { exifDegrees(it) } ?: 0
            } catch (e: Exception) {
                0
            }
            val result = if (degrees != 0) {
                val m = Matrix().apply { postRotate(degrees.toFloat()) }
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            } else bmp

            val tmp = File(ctx.filesDir, "wallpaper.tmp")
            FileOutputStream(tmp).use { result.compress(Bitmap.CompressFormat.JPEG, 92, it) }
            val target = file(ctx)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        } catch (e: Exception) {
            false
        } catch (e: OutOfMemoryError) {
            false
        }
    }

    private fun exifDegrees(stream: InputStream): Int {
        val exif = ExifInterface(stream)
        return when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }

    /** Загрузка с уменьшением под размер экрана, чтобы не расходовать память. */
    fun load(ctx: Context, reqW: Int, reqH: Int): Bitmap? {
        val f = file(ctx)
        if (!f.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) sample *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (e: OutOfMemoryError) {
            null
        }
    }
}
