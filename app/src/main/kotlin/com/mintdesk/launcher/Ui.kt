package com.mintdesk.launcher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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

fun Drawable.copy(): Drawable = constantState?.newDrawable()?.mutate() ?: this

fun roundedBg(color: Int, radius: Int, stroke: Int = 0, strokeColor: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
        if (stroke > 0) setStroke(stroke, strokeColor)
    }

/** «Стеклянная» панель: полупрозрачный фон, тонкая светлая рамка, скругление. */
fun glassBg(p: Prefs, ctx: Context, radiusDp: Int): GradientDrawable =
    roundedBg(p.panel, ctx.dp(radiusDp), ctx.dp(1), p.hair)

fun batteryPercent(ctx: Context): Int {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val lvl = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val sc = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return if (lvl >= 0 && sc > 0) lvl * 100 / sc else -1
}

/** Плавающий док по центру внизу: кнопка меню + иконки + окна. */
class DockView(ctx: Context, private val prefs: Prefs) : LinearLayout(ctx) {
    val startButton = ImageView(ctx)
    val items = LinearLayout(ctx)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = glassBg(prefs, ctx, prefs.radius + 6)
        setPadding(dp(8), dp(6), dp(8), dp(6))
        elevation = dp(10).toFloat()
        startButton.setImageResource(R.drawable.ic_grid)
        startButton.setColorFilter(0xFF111111.toInt())
        startButton.setPadding(dp(11), dp(11), dp(11), dp(11))
        startButton.background = roundedBg(prefs.accent, dp(prefs.radius))
        addView(startButton, LayoutParams(dp(46), dp(46)))
        items.orientation = HORIZONTAL
        items.gravity = Gravity.CENTER_VERTICAL
        addView(items, LayoutParams(WRAP, dp(46)).apply { leftMargin = dp(6) })
    }

    fun icon(d: Drawable, onClick: () -> Unit, onLong: (() -> Unit)? = null) {
        val v = ImageView(context)
        v.setImageDrawable(d)
        v.setPadding(dp(4), dp(4), dp(4), dp(4))
        v.setOnClickListener { onClick() }
        if (onLong != null) v.setOnLongClickListener { onLong(); true }
        items.addView(v, LayoutParams(dp(46), dp(46)).apply { leftMargin = dp(4) })
    }

    fun chip(label: String, active: Boolean, onClick: () -> Unit) {
        val t = TextView(context)
        t.text = label
        t.textSize = 18f
        t.gravity = Gravity.CENTER
        t.setTextColor(prefs.fg)
        t.background = roundedBg(prefs.soft, dp(prefs.radius), dp(2), if (active) prefs.accent else Color.TRANSPARENT)
        t.setOnClickListener { onClick() }
        items.addView(t, LayoutParams(dp(42), dp(42)).apply { leftMargin = dp(6) })
    }

    fun separator() {
        val v = View(context)
        v.setBackgroundColor(prefs.hair)
        items.addView(v, LayoutParams(dp(1), dp(28)).apply { leftMargin = dp(8); rightMargin = dp(4) })
    }
}

/** Верхняя панель: меню слева, дата и время по центру, трей справа. */
class TopBar(ctx: Context, private val prefs: Prefs) : LinearLayout(ctx) {
    val menuLabel = TextView(ctx)
    val wifi = ImageView(ctx)
    val vol = LinearLayout(ctx)
    val batt = LinearLayout(ctx)
    private val volText = TextView(ctx)
    private val battText = TextView(ctx)
    private val clock = TextView(ctx)
    private val tick = object : Runnable {
        override fun run() {
            update()
            postDelayed(this, 10000)
        }
    }

    private fun group(g: LinearLayout, res: Int, t: TextView) {
        val iv = ImageView(context)
        iv.setImageResource(res)
        iv.setColorFilter(prefs.fg)
        g.orientation = HORIZONTAL
        g.gravity = Gravity.CENTER_VERTICAL
        g.setPadding(dp(8), 0, dp(8), 0)
        g.addView(iv, LayoutParams(dp(16), dp(16)))
        t.setTextColor(prefs.fg)
        t.textSize = 12f
        t.setPadding(dp(4), 0, 0, 0)
        g.addView(t)
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(prefs.panel)
        setPadding(dp(12), 0, dp(8), 0)

        menuLabel.text = "MintDesk  ▾"
        menuLabel.setTextColor(prefs.fg)
        menuLabel.textSize = 13f
        menuLabel.gravity = Gravity.CENTER_VERTICAL
        addView(menuLabel, LayoutParams(0, MATCH, 1f))

        clock.setTextColor(prefs.fg)
        clock.textSize = 13f
        clock.gravity = Gravity.CENTER
        addView(clock, LayoutParams(WRAP, MATCH))

        val right = LinearLayout(ctx)
        right.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        wifi.setImageResource(R.drawable.ic_wifi)
        wifi.setColorFilter(prefs.fg)
        wifi.setPadding(dp(8), 0, dp(8), 0)
        right.addView(wifi, LayoutParams(dp(32), dp(16)))
        group(vol, R.drawable.ic_volume, volText)
        group(batt, R.drawable.ic_battery, battText)
        right.addView(vol)
        right.addView(batt)
        addView(right, LayoutParams(0, MATCH, 1f))
        update()
    }

    private fun update() {
        clock.text = SimpleDateFormat("EEE, d MMM   HH:mm", Locale.getDefault()).format(Date())
        val b = batteryPercent(context)
        battText.text = if (b >= 0) "$b%" else ""
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            wifi.alpha = if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) 1f else 0.35f
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = maxOf(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 1)
            volText.text = "${am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max}%"
        } catch (e: Exception) { }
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
