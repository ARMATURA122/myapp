package com.mintdesk.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.VideoView

/** Свои обои внутри лаунчера: фото, GIF или зацикленное видео без звука. */
class WallpaperView(ctx: Context) : FrameLayout(ctx) {
    private var video: VideoView? = null

    fun set(uri: String?) {
        removeAllViews()
        video = null
        if (uri == null) {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0B3D2E.toInt(), 0xFF1B6B4A.toInt(), 0xFF87CF3E.toInt())
            )
            return
        }
        background = ColorDrawable(Color.BLACK)
        val u = Uri.parse(uri)
        if (Media.isVideo(context, u)) addVideo(u) else addImage(u)
    }

    private fun addImage(u: Uri) {
        val d = Media.drawable(context, u, 2560) ?: return
        val iv = ImageView(context)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.setImageDrawable(d)
        addView(iv, LayoutParams(MATCH, MATCH))
    }

    private fun addVideo(u: Uri) {
        val v = VideoView(context)
        video = v
        addView(v, LayoutParams(MATCH, MATCH, Gravity.CENTER))
        v.setOnPreparedListener { mp ->
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            val vw = mp.videoWidth
            val vh = mp.videoHeight
            if (vw > 0 && vh > 0 && width > 0 && height > 0) {
                val s = maxOf(width.toFloat() / vw, height.toFloat() / vh)
                v.layoutParams = LayoutParams((vw * s).toInt(), (vh * s).toInt(), Gravity.CENTER)
            }
            v.start()
        }
        v.setVideoURI(u)
    }

    fun pause() { video?.pause() }
    fun resume() { video?.start() }
}
