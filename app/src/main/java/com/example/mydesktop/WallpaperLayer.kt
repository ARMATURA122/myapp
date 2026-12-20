package com.example.mydesktop

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SurfaceTexture
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import kotlin.math.cos
import kotlin.math.sin

/** Слой обоев: картинка, цвет, видео или встроенная анимация. */
class WallpaperLayer(context: Context) : FrameLayout(context) {
    private val image = ImageView(context)
    private val anim = AnimatedBgView(context)
    private var texture: TextureView? = null
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var sig = ""
    private var resumed = false
    private var videoW = 0
    private var videoH = 0
    private var cover = true

    init {
        addView(image, LayoutParams(MATCH, MATCH))
        addView(anim, LayoutParams(MATCH, MATCH))
        anim.visibility = View.GONE
    }

    fun update(prefs: Prefs) {
        val v = listOf(
            prefs.wallpaperMode, prefs.wallpaperScale, prefs.wallpaperColor,
            prefs.animStyle, WallpaperStore.version(context)
        ).joinToString(",")
        if (v == sig) return
        sig = v

        stopVideo()
        anim.visibility = View.GONE
        anim.running = false
        image.setImageDrawable(null)
        cover = prefs.wallpaperScale != "fit"
        image.scaleType = when (prefs.wallpaperScale) {
            "fit" -> ImageView.ScaleType.FIT_CENTER
            "center" -> ImageView.ScaleType.CENTER
            else -> ImageView.ScaleType.CENTER_CROP
        }

        when {
            prefs.wallpaperMode == "image" && WallpaperStore.exists(context) -> {
                background = ColorDrawable(prefs.wallpaperColor)
                val dm = resources.displayMetrics
                Thread {
                    val bmp = WallpaperStore.load(context, dm.widthPixels, dm.heightPixels)
                    post { if (v == sig) image.setImageBitmap(bmp) }
                }.start()
            }
            prefs.wallpaperMode == "video" && WallpaperStore.videoFile(context).exists() -> {
                background = ColorDrawable(Color.BLACK)
                startVideo()
            }
            prefs.wallpaperMode == "anim" -> {
                background = ColorDrawable(Color.BLACK)
                anim.style = prefs.animStyle
                anim.visibility = View.VISIBLE
                anim.running = resumed
            }
            prefs.wallpaperMode == "color" -> background = ColorDrawable(prefs.wallpaperColor)
            else -> background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt())
            )
        }
    }

    fun onResume() {
        resumed = true
        if (anim.visibility == View.VISIBLE) anim.running = true
        try { player?.start() } catch (e: Exception) { }
    }

    fun onPause() {
        resumed = false
        anim.running = false
        try { player?.pause() } catch (e: Exception) { }
    }

    // ---------------------------------------------------------------- video

    private fun startVideo() {
        val tv = TextureView(context)
        texture = tv
        addView(tv, 1, LayoutParams(MATCH, MATCH))
        tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                createPlayer(Surface(st))
            }
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                transform()
            }
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                releasePlayer()
                return true
            }
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
    }

    private fun createPlayer(s: Surface) {
        try {
            surface = s
            val mp = MediaPlayer()
            mp.setSurface(s)
            mp.setDataSource(WallpaperStore.videoFile(context).path)
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setOnVideoSizeChangedListener { _, w, h ->
                videoW = w
                videoH = h
                transform()
            }
            mp.setOnPreparedListener { if (resumed) it.start() }
            mp.prepareAsync()
            player = mp
        } catch (e: Exception) {
            player = null
        }
    }

    private fun transform() {
        val tv = texture ?: return
        val w = tv.width.toFloat()
        val h = tv.height.toFloat()
        if (videoW == 0 || videoH == 0 || w == 0f || h == 0f) return
        val viewRatio = w / h
        val videoRatio = videoW.toFloat() / videoH
        var sx = 1f
        var sy = 1f
        if (cover) {
            if (videoRatio > viewRatio) sx = videoRatio / viewRatio else sy = viewRatio / videoRatio
        } else {
            if (videoRatio > viewRatio) sy = viewRatio / videoRatio else sx = videoRatio / viewRatio
        }
        val m = Matrix()
        m.setScale(sx, sy, w / 2f, h / 2f)
        tv.setTransform(m)
    }

    private fun releasePlayer() {
        try { player?.release() } catch (e: Exception) { }
        player = null
        try { surface?.release() } catch (e: Exception) { }
        surface = null
    }

    private fun stopVideo() {
        releasePlayer()
        texture?.let { removeView(it) }
        texture = null
        videoW = 0
        videoH = 0
    }
}

/** Встроенные анимированные обои: aurora, stars, waves, gradient. */
class AnimatedBgView(context: Context) : View(context), Choreographer.FrameCallback {
    var style: String = "aurora"
        set(v) {
            field = v
            initScene()
        }
    var running: Boolean = false
        set(v) {
            if (field == v) return
            field = v
            lastNanos = 0L
            if (v) Choreographer.getInstance().postFrameCallback(this)
            else Choreographer.getInstance().removeFrameCallback(this)
        }

    private var t = 0f
    private var dt = 0f
    private var lastNanos = 0L
    private var skip = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rnd = java.util.Random(11)
    private var stars = FloatArray(0)
    private val auroraColors = intArrayOf(
        0xAA3B82F6.toInt(), 0xAA8B5CF6.toInt(), 0xAA10B981.toInt(), 0xAA06B6D4.toInt()
    )

    init { initScene() }

    private fun initScene() {
        val n = 160
        stars = FloatArray(n * 3) { i ->
            when (i % 3) {
                0 -> rnd.nextFloat() * 2f - 1f
                1 -> rnd.nextFloat() * 2f - 1f
                else -> rnd.nextFloat() * 0.95f + 0.05f
            }
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        dt = if (lastNanos == 0L) 0f else (frameTimeNanos - lastNanos) / 1e9f
        lastNanos = frameTimeNanos
        t += dt
        skip = !skip           // рисуем через кадр: ~30 к/с экономит батарею
        if (!skip) invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (running) Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w == 0f || h == 0f) return
        when (style) {
            "stars" -> drawStars(c, w, h)
            "waves" -> drawWaves(c, w, h)
            "gradient" -> drawGradient(c, w, h)
            else -> drawAurora(c, w, h)
        }
    }

    private fun drawAurora(c: Canvas, w: Float, h: Float) {
        c.drawColor(0xFF080D1A.toInt())
        val r = maxOf(w, h) * 0.55f
        for (i in 0..3) {
            val cx = w * (0.5f + 0.42f * sin(t * 0.13f * (i + 1) + i * 1.7f))
            val cy = h * (0.5f + 0.38f * cos(t * 0.10f * (i + 2) + i))
            val col = auroraColors[i]
            paint.shader = RadialGradient(
                cx, cy, r, intArrayOf(col, col and 0x00FFFFFF), null, Shader.TileMode.CLAMP
            )
            c.drawCircle(cx, cy, r, paint)
        }
        paint.shader = null
    }

    private fun drawStars(c: Canvas, w: Float, h: Float) {
        c.drawColor(0xFF04060D.toInt())
        paint.shader = null
        val d = resources.displayMetrics.density
        for (k in 0 until stars.size / 3) {
            var x = stars[k * 3]
            var y = stars[k * 3 + 1]
            var z = stars[k * 3 + 2]
            z -= dt * 0.10f
            if (z <= 0.03f) {
                x = rnd.nextFloat() * 2f - 1f
                y = rnd.nextFloat() * 2f - 1f
                z = 1f
            }
            stars[k * 3] = x
            stars[k * 3 + 1] = y
            stars[k * 3 + 2] = z
            val sx = w / 2f + x / z * w * 0.3f
            val sy = h / 2f + y / z * h * 0.3f
            if (sx < 0 || sx > w || sy < 0 || sy > h) continue
            paint.color = Color.argb(((1f - z) * 255).toInt().coerceIn(40, 255), 255, 255, 255)
            c.drawCircle(sx, sy, (1f - z) * 2.6f * d + 0.5f, paint)
        }
    }

    private fun drawWaves(c: Canvas, w: Float, h: Float) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, h, 0xFF0B132B.toInt(), 0xFF1C4E6B.toInt(), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
        for (i in 0..3) {
            path.reset()
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w + 12f) {
                val y = h * (0.55f + 0.08f * i) +
                    sin(x * 0.006f * (1f + i * 0.35f) + t * (0.5f + 0.18f * i) + i) * h * 0.035f
                path.lineTo(x, y)
                x += 12f
            }
            path.lineTo(w + 12f, h)
            path.close()
            paint.color = Color.argb(40 + i * 12, 120, 200, 255)
            c.drawPath(path, paint)
        }
    }

    private fun drawGradient(c: Canvas, w: Float, h: Float) {
        val hue = (t * 6f) % 360f
        val c1 = Color.HSVToColor(floatArrayOf(hue, 0.65f, 0.40f))
        val c2 = Color.HSVToColor(floatArrayOf((hue + 70f) % 360f, 0.65f, 0.30f))
        val c3 = Color.HSVToColor(floatArrayOf((hue + 140f) % 360f, 0.60f, 0.45f))
        val a = t * 0.12f
        val dx = cos(a) * w
        val dy = sin(a) * h
        paint.shader = LinearGradient(
            w / 2f - dx / 2f, h / 2f - dy / 2f, w / 2f + dx / 2f, h / 2f + dy / 2f,
            intArrayOf(c1, c2, c3), null, Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }
}
