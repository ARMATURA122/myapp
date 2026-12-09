package com.armatura.deskos

import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService

class LiveWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = object : Engine() {
        val h = Handler(Looper.getMainLooper())
        var t = 0f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val loop = object : Runnable { override fun run() { draw(); h.postDelayed(this, 33) } }
        override fun onVisibilityChanged(visible: Boolean) { h.removeCallbacks(loop); if (visible) h.post(loop) }
        override fun onDestroy() { h.removeCallbacks(loop) }
        fun draw() {
            val sh = surfaceHolder
            val c = sh.lockCanvas() ?: return
            try {
                val w = c.width.toFloat(); val hh = c.height.toFloat(); t += 1f
                paint.shader = LinearGradient(0f, 0f, 0f, hh, 0xFF0B1020.toInt(), 0xFF2B1B4D.toInt(), Shader.TileMode.CLAMP)
                c.drawPaint(paint); paint.shader = null
                paint.color = 0x55FFFFFF
                for (i in 0 until 45) {
                    val x = w * ((i * 0.37f) % 1f)
                    val y = hh - ((t * (1 + i % 3) * 1.5f + i * 97f) % hh)
                    c.drawCircle(x, y, 2f + i % 4, paint)
                }
            } finally { sh.unlockCanvasAndPost(c) }
        }
    }
}
