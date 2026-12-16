package com.mintdesk.launcher

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri

object Media {
    fun isVideo(ctx: Context, uri: Uri): Boolean =
        (ctx.contentResolver.getType(uri) ?: "").startsWith("video/")

    /** Картинка или анимация (GIF / animated WebP). */
    fun drawable(ctx: Context, uri: Uri, maxSide: Int): Drawable? = try {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        val d = ImageDecoder.decodeDrawable(src) { dec, info, _ ->
            var s = 1
            val m = maxOf(info.size.width, info.size.height)
            while (m / s > maxSide) s *= 2
            dec.setTargetSampleSize(s)
        }
        if (d is AnimatedImageDrawable) {
            d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
            d.start()
        }
        d
    } catch (e: Exception) {
        null
    }
}
