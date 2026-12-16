package com.mintdesk.launcher

import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/** Окно внутри рабочего стола: тянется за заголовок, меняет размер за уголок, свернуть / развернуть / закрыть. */
class WindowFrame(
    ctx: Context,
    val title: String,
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
        background = roundedBg(prefs.bg, dp(10), dp(1), prefs.accent)
        elevation = dp(8).toFloat()
        clipToOutline = true

        val col = LinearLayout(ctx)
        col.orientation = LinearLayout.VERTICAL

        val bar = LinearLayout(ctx)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(prefs.bar2)
        bar.setPadding(dp(12), 0, dp(6), 0)

        val t = TextView(ctx)
        t.text = title
        t.setTextColor(prefs.fg)
        t.textSize = 14f
        t.maxLines = 1
        bar.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))

        fun btn(sym: String, color: Int, f: () -> Unit) {
            val b = TextView(ctx)
            b.text = sym
            b.gravity = Gravity.CENTER
            b.textSize = 13f
            b.setTextColor(0xFF1B1B1B.toInt())
            b.background = roundedBg(color, dp(14))
            b.setOnClickListener { f() }
            val lp = LinearLayout.LayoutParams(dp(28), dp(28))
            lp.leftMargin = dp(6)
            bar.addView(b, lp)
        }
        btn("–", 0xFFFFCC4D.toInt()) { onMinimize(this) }
        btn("□", prefs.accent) { toggleMax() }
        btn("✕", 0xFFFF6B6B.toInt()) { onClose(this) }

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

        col.addView(bar, LinearLayout.LayoutParams(MATCH, dp(36)))
        col.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        addView(col, LayoutParams(MATCH, MATCH))

        val handle = View(ctx)
        handle.background = roundedBg(prefs.accent, dp(4))
        handle.alpha = 0.6f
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
        addView(handle, LayoutParams(dp(22), dp(22), Gravity.BOTTOM or Gravity.END))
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
