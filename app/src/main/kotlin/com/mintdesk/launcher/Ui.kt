package com.mintdesk.launcher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun View.dp(v: Int): Int = context.dp(v)

fun roundedBg(color: Int, radius: Int, stroke: Int = 0, strokeColor: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
        if (stroke > 0) setStroke(stroke, strokeColor)
    }

fun batteryPercent(ctx: Context): Int {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val lvl = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val sc = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return if (lvl >= 0 && sc > 0) lvl * 100 / sc else -1
}

/** Панель задач в стиле Mint: кнопка «Пуск», середина (окна/кнопки), трей с батареей и часами. */
class TaskbarBar(ctx: Context, private val prefs: Prefs) : LinearLayout(ctx) {
    val startButton = ImageView(ctx)
    val middle = LinearLayout(ctx)
    private val battery = TextView(ctx)
    private val clock = TextView(ctx)
    private val tick = object : Runnable {
        override fun run() {
            update()
            postDelayed(this, 15000)
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(prefs.bg)
        setPadding(dp(6), 0, dp(12), 0)
        startButton.setImageResource(R.drawable.ic_start)
        startButton.setPadding(dp(8), dp(8), dp(8), dp(8))
        startButton.background = roundedBg(prefs.accent, dp(8))
        addView(startButton, LayoutParams(dp(40), dp(40)))
        middle.orientation = HORIZONTAL
        middle.gravity = Gravity.CENTER_VERTICAL
        addView(middle, LayoutParams(0, MATCH, 1f).apply { leftMargin = dp(10) })
        for (t in listOf(battery, clock)) {
            t.setTextColor(prefs.fg)
            t.textSize = 14f
            t.setPadding(dp(8), 0, dp(8), 0)
            addView(t)
        }
        update()
    }

    private fun update() {
        clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val b = batteryPercent(context)
        battery.text = if (b >= 0) "$b%" else ""
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        tick.run()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }
}
