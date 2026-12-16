package com.mintdesk.launcher

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Стеклянное окно: тянется за заголовок, размер меняется за уголок, кнопки-кружки как в macOS. */
class WindowFrame(
    ctx: Context,
    val title: String,
    val glyph: String,
    content: View,
    private val prefs: Prefs,
    private val onClose: (WindowFrame) -> Unit,
    private val onMinimize: (WindowFrame) -> Unit
) : FrameLayout(ctx) {
    private var maximized = false
    private var saveX = 0f
    private var saveY = 0f
    private var saveW = 0
    private var saveH = 0
    private var dragX = 0f
    private var dragY = 0f
    private var resRawX = 0f
    private var resRawY = 0f
    private var resW = 0
    private var resH = 0

    init {
        background = roundedBg(prefs.winBg, dp(prefs.radius), dp(1), prefs.hair)
        elevation = dp(12).toFloat()
        clipToOutline = true

        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL

        val bar = LinearLayout(ctx)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(prefs.soft)
        bar.setPadding(dp(12), 0, dp(12), 0)

        fun light(color: Int, f: () -> Unit): View {
            val v = View(ctx)
            v.background = roundedBg(color, dp(7))
            v.setOnClickListener { f() }
            return v
        }
        val close = light(0xFFFF5F57.toInt()) { onClose(this) }
        val mini = light(0xFFFEBC2E.toInt()) { onMinimize(this) }
        val maxi = light(0xFF28C840.toInt()) { toggleMax() }

        val t = TextView(ctx)
        t.text = title
        t.setTextColor(prefs.fg)
        t.textSize = 13f
        t.maxLines = 1
        t.gravity = if (prefs.lightsLeft) Gravity.CENTER else Gravity.CENTER_VERTICAL

        fun addLights() {
            for (v in listOf(close, mini, maxi)) {
                val lp = LinearLayout.LayoutParams(dp(14), dp(14))
                lp.leftMargin = dp(4)
                lp.rightMargin = dp(4)
                bar.addView(v, lp)
            }
        }
        if (prefs.lightsLeft) {
            addLights()
            bar.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
            bar.addView(View(ctx), LinearLayout.LayoutParams(dp(54), 1))
        } else {
            bar.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
            addLights()
        }

        bar.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragX = x - e.rawX
                    dragY = y - e.rawY
                }
                MotionEvent.ACTION_MOVE -> if (!maximized) {
                    val p = parent as? View
                    var nx = e.rawX + dragX
                    var ny = e.rawY + dragY
                    if (p != null) {
                        nx = nx.coerceIn(-width * 0.7f, (p.width - dp(60)).toFloat())
                        ny = ny.coerceIn(0f, (p.height - dp(36)).toFloat())
                    }
                    x = nx
                    y = ny
                }
            }
            true
        }

        col.addView(bar, LinearLayout.LayoutParams(MATCH, dp(38)))
        col.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        addView(col, LayoutParams(MATCH, MATCH))

        val handle = View(ctx)
        handle.background = roundedBg(prefs.accent, dp(4))
        handle.alpha = 0.55f
        handle.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    resRawX = e.rawX
                    resRawY = e.rawY
                    resW = width
                    resH = height
                }
                MotionEvent.ACTION_MOVE -> if (!maximized) {
                    val lp = layoutParams
                    lp.width = maxOf(dp(280), resW + (e.rawX - resRawX).toInt())
                    lp.height = maxOf(dp(180), resH + (e.rawY - resRawY).toInt())
                    layoutParams = lp
                }
            }
            true
        }
        addView(handle, LayoutParams(dp(20), dp(20), Gravity.BOTTOM or Gravity.END))
    }

    private fun toggleMax() {
        val p = parent as? View ?: return
        val lp = layoutParams
        if (!maximized) {
            saveX = x; saveY = y; saveW = lp.width; saveH = lp.height
            x = 0f; y = 0f
            lp.width = p.width
            lp.height = p.height
            maximized = true
        } else {
            x = saveX; y = saveY
            lp.width = saveW
            lp.height = saveH
            maximized = false
        }
        layoutParams = lp
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) bringToFront()
        return super.dispatchTouchEvent(ev)
    }
}
