package com.example.mydesktop

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Область, в которой живут окна встроенных программ (как рабочая область Windows). */
class WindowHost(context: Context) : FrameLayout(context) {
    val windows = ArrayList<AppWindow>()
    var active: AppWindow? = null
        private set
    var onChanged: (() -> Unit)? = null
    private var cascade = 0

    fun find(id: String): AppWindow? = windows.firstOrNull { it.winId == id }

    fun hostW(): Int = if (width > 0) width else resources.displayMetrics.widthPixels
    fun hostH(): Int = if (height > 0) height else resources.displayMetrics.heightPixels - dp(100)

    fun open(w: AppWindow) {
        windows.add(w)
        val maxW = hostW() - dp(12)
        val maxH = hostH() - dp(8)
        val ww = minOf(w.wantW, maxW)
        val hh = minOf(w.wantH, maxH)
        val step = dp(28) * (cascade++ % 6)
        val px = ((hostW() - ww) / 2 + step - dp(50)).coerceIn(0, maxOf(0, hostW() - ww))
        val py = (dp(8) + step).coerceIn(0, maxOf(0, hostH() - hh))
        addView(w, LayoutParams(ww, hh))
        w.x = px.toFloat()
        w.y = py.toFloat()
        w.playOpen()
        focus(w)
    }

    fun focus(w: AppWindow?) {
        active = w
        if (w != null) {
            if (w.minimized) w.restoreFromMin()
            w.bringToFront()
        }
        for (win in windows) win.setActive(win === w)
        onChanged?.invoke()
    }

    /** Вызывается окном после сворачивания: активным становится верхнее видимое окно. */
    fun refreshActive() {
        var top: AppWindow? = null
        for (i in childCount - 1 downTo 0) {
            val c = getChildAt(i)
            if (c is AppWindow && !c.minimized) { top = c; break }
        }
        active = top
        for (win in windows) win.setActive(win === top)
        onChanged?.invoke()
    }

    fun closeWindow(w: AppWindow) {
        windows.remove(w)
        removeView(w)
        refreshActive()
    }

    fun minimizeAll() {
        for (w in windows) w.minimize(true)
        refreshActive()
    }

    fun cycle() {
        if (windows.isEmpty()) return
        val i = windows.indexOf(active)
        focus(windows[(i + 1) % windows.size])
    }

    fun taskbarToggle(w: AppWindow) {
        when {
            w.minimized -> focus(w)
            active === w -> {
                w.minimize(true)
                refreshActive()
            }
            else -> focus(w)
        }
    }
}

/** Окно в стиле Windows: заголовок, свернуть/развернуть/закрыть, перемещение и изменение размера. */
class AppWindow(
    private val host: WindowHost,
    val winId: String,
    var title: String,
    val emoji: String,
    val content: View,
    wDp: Int,
    hDp: Int
) : FrameLayout(host.context) {

    val wantW = dp(wDp)
    val wantH = dp(hDp)
    var maximized = false
        private set
    var snapped = false
        private set
    var minimized = false
        private set

    private var rx = 0f
    private var ry = 0f
    private var rw = 0
    private var rh = 0
    private val titleBar = LinearLayout(context)
    private val titleText = TextView(context)
    private val btnMax = GlyphView(context, Glyph.MAX)
    private val minW = dp(300)
    private val minH = dp(200)

    init {
        background = context.roundRect(Ui.SURFACE, 10)
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
        elevation = dp(14).toFloat()

        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        titleBar.orientation = LinearLayout.HORIZONTAL
        titleBar.gravity = Gravity.CENTER_VERTICAL
        titleBar.setBackgroundColor(Ui.TITLEBAR)
        titleBar.setPadding(dp(10), 0, 0, 0)
        titleBar.addView(
            TextView(context).apply { text = emoji; textSize = 14f },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) }
        )
        titleText.text = title
        titleText.textSize = 12.5f
        titleText.setTextColor(Color.WHITE)
        titleText.maxLines = 1
        titleText.ellipsize = TextUtils.TruncateAt.END
        titleBar.addView(titleText, LinearLayout.LayoutParams(0, WRAP, 1f))

        titleBar.addView(caption(Glyph.MIN, false) { minimize(true); host.refreshActive() }, LinearLayout.LayoutParams(dp(42), MATCH))
        btnMax.background = context.rippleBg(0)
        btnMax.setOnClickListener { toggleMax() }
        titleBar.addView(btnMax, LinearLayout.LayoutParams(dp(42), MATCH))
        titleBar.addView(caption(Glyph.CLOSE, true) { close() }, LinearLayout.LayoutParams(dp(42), MATCH))

        col.addView(titleBar, LinearLayout.LayoutParams(MATCH, dp(34)))
        col.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        addView(col, LayoutParams(MATCH, MATCH))

        val handle = View(context)
        addView(handle, LayoutParams(dp(26), dp(26), Gravity.BOTTOM or Gravity.END))
        setupResize(handle)
        setupDrag()
    }

    private fun caption(g: Glyph, danger: Boolean, onClick: () -> Unit): GlyphView =
        GlyphView(context, g).apply {
            background = context.rippleBg(0, Color.TRANSPARENT, if (danger) 0xAAE81123.toInt() else 0x40FFFFFF)
            setOnClickListener { onClick() }
        }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN && host.active !== this) host.focus(this)
        return false
    }

    fun setActive(a: Boolean) {
        titleBar.setBackgroundColor(if (a) Ui.TITLEBAR else Ui.TITLEBAR_INACTIVE)
        titleText.alpha = if (a) 1f else 0.6f
        elevation = dp(if (a) 18 else 8).toFloat()
    }

    private fun lp(): LayoutParams = layoutParams as LayoutParams

    private fun setSize(w: Int, h: Int) {
        val p = lp()
        p.width = w
        p.height = h
        layoutParams = p
    }

    // ------------------------------------------------------------ gestures

    private fun setupResize(handle: View) {
        var sx = 0f
        var sy = 0f
        var sw = 0
        var sh = 0
        handle.setOnTouchListener { _, e ->
            if (maximized || snapped) return@setOnTouchListener true
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; sw = lp().width; sh = lp().height
                }
                MotionEvent.ACTION_MOVE -> {
                    val nw = (sw + e.rawX - sx).toInt().coerceIn(minW, maxOf(minW, host.hostW() - x.toInt()))
                    val nh = (sh + e.rawY - sy).toInt().coerceIn(minH, maxOf(minH, host.hostH() - y.toInt()))
                    setSize(nw, nh)
                }
            }
            true
        }
    }

    private fun setupDrag() {
        val gd = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onDoubleTap(e: MotionEvent): Boolean {
                toggleMax()
                return true
            }
        })
        var dx = 0f
        var dy = 0f
        var moved = false
        titleBar.setOnTouchListener { _, e ->
            gd.onTouchEvent(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    moved = false
                    dx = this@AppWindow.x - e.rawX
                    dy = this@AppWindow.y - e.rawY
                }
                MotionEvent.ACTION_MOVE -> {
                    moved = true
                    if (maximized || snapped) {
                        val ratio = e.rawX / host.hostW().toFloat()
                        instantRestore()
                        this@AppWindow.x = e.rawX - rw * ratio
                        this@AppWindow.y = 0f
                        dx = this@AppWindow.x - e.rawX
                        dy = this@AppWindow.y - e.rawY
                    } else {
                        this@AppWindow.x = (e.rawX + dx).coerceIn(-lp().width * 0.7f, host.hostW() - dp(60).toFloat())
                        this@AppWindow.y = (e.rawY + dy).coerceIn(0f, host.hostH() - dp(34).toFloat())
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val loc = IntArray(2)
                    host.getLocationOnScreen(loc)
                    val px = e.rawX - loc[0]
                    val py = e.rawY - loc[1]
                    if (moved && !maximized && !snapped) {
                        when {
                            py < dp(8) -> maximize()
                            px < dp(8) -> snap(true)
                            px > host.hostW() - dp(8) -> snap(false)
                        }
                    }
                }
            }
            true
        }
    }

    // ------------------------------------------------------------ states

    private fun saveRestore() {
        rx = x
        ry = y
        rw = lp().width
        rh = lp().height
    }

    private fun instantRestore() {
        maximized = false
        snapped = false
        btnMax.glyph = Glyph.MAX
        setCorner(10)
        setSize(rw, rh)
    }

    private fun setCorner(r: Int) {
        background = context.roundRect(Ui.SURFACE, r)
        invalidateOutline()
    }

    fun toggleMax() {
        if (maximized || snapped) restoreBounds() else maximize()
    }

    fun maximize() {
        if (minimized) host.focus(this)
        if (!maximized && !snapped) saveRestore()
        maximized = true
        snapped = false
        btnMax.glyph = Glyph.RESTORE
        setCorner(0)
        animateTo(0f, 0f, host.hostW(), host.hostH())
    }

    fun snap(left: Boolean) {
        if (minimized) host.focus(this)
        if (!maximized && !snapped) saveRestore()
        maximized = false
        snapped = true
        btnMax.glyph = Glyph.RESTORE
        setCorner(0)
        val hw = host.hostW() / 2
        animateTo(if (left) 0f else hw.toFloat(), 0f, hw, host.hostH())
    }

    fun restoreBounds() {
        if (!maximized && !snapped) return
        maximized = false
        snapped = false
        btnMax.glyph = Glyph.MAX
        setCorner(10)
        animateTo(rx, ry, rw, rh)
    }

    private var animator: ValueAnimator? = null

    private fun animateTo(nx: Float, ny: Float, nw: Int, nh: Int) {
        animator?.cancel()
        val sx = x
        val sy = y
        val p = lp()
        val sw = p.width
        val sh = p.height
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 190
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val f = it.animatedFraction
                this@AppWindow.x = sx + (nx - sx) * f
                this@AppWindow.y = sy + (ny - sy) * f
                setSize((sw + (nw - sw) * f).toInt(), (sh + (nh - sh) * f).toInt())
            }
            start()
        }
    }

    fun playOpen() {
        alpha = 0f
        scaleX = 0.92f
        scaleY = 0.92f
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    fun minimize(anim: Boolean) {
        if (minimized) return
        minimized = true
        pivotX = width / 2f
        pivotY = height.toFloat()
        animate().cancel()
        if (anim) {
            animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(150)
                .withEndAction { visibility = View.GONE }.start()
        } else {
            alpha = 0f
            visibility = View.GONE
        }
    }

    fun restoreFromMin() {
        if (!minimized) return
        minimized = false
        visibility = View.VISIBLE
        animate().cancel()
        pivotX = width / 2f
        pivotY = height.toFloat()
        alpha = 0f
        scaleX = 0.8f
        scaleY = 0.8f
        animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180)
            .setInterpolator(DecelerateInterpolator()).start()
    }

    fun close() {
        animator?.cancel()
        animate().cancel()
        if (minimized) {
            host.closeWindow(this)
            return
        }
        animate().alpha(0f).scaleX(0.92f).scaleY(0.92f).setDuration(140)
            .withEndAction { host.closeWindow(this) }.start()
    }
}
