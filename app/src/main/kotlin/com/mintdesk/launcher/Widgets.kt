package com.mintdesk.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Environment
import android.os.StatFs
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClockWidget(ctx: Context, private val prefs: Prefs) : LinearLayout(ctx) {
    private val time = TextView(ctx)
    private val date = TextView(ctx)
    private val tick = object : Runnable {
        override fun run() {
            update()
            postDelayed(this, 10000)
        }
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        background = glassBg(prefs, ctx, prefs.radius)
        setPadding(dp(16), dp(10), dp(16), dp(12))
        time.textSize = 46f
        time.typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        time.setTextColor(prefs.fg)
        date.textSize = 14f
        date.setTextColor(prefs.accent)
        addView(time)
        addView(date)
        update()
    }

    private fun update() {
        val now = Date()
        time.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        date.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick.run() }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }
}

class MonitorWidget(ctx: Context, private val prefs: Prefs) : LinearLayout(ctx) {
    private val ramText = TextView(ctx)
    private val diskText = TextView(ctx)
    private val batText = TextView(ctx)
    private val ramBar = makeBar()
    private val diskBar = makeBar()
    private val batBar = makeBar()
    private val tick = object : Runnable {
        override fun run() {
            update()
            postDelayed(this, 2000)
        }
    }

    private fun makeBar(): ProgressBar {
        val b = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal)
        b.max = 100
        b.progressTintList = ColorStateList.valueOf(prefs.accent)
        b.progressBackgroundTintList = ColorStateList.valueOf(prefs.soft)
        return b
    }

    private fun row(t: TextView, bar: ProgressBar) {
        t.textSize = 12f
        t.setTextColor(prefs.fg)
        addView(t)
        addView(bar, LayoutParams(MATCH, dp(8)).apply { bottomMargin = dp(8) })
    }

    init {
        orientation = VERTICAL
        background = glassBg(prefs, ctx, prefs.radius)
        setPadding(dp(16), dp(12), dp(16), dp(6))
        row(ramText, ramBar)
        row(diskText, diskBar)
        row(batText, batBar)
        update()
    }

    private fun update() {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val gb = 1024.0 * 1024.0 * 1024.0
        val used = (mi.totalMem - mi.availMem) / gb
        val total = mi.totalMem / gb
        ramText.text = "RAM   ${"%.1f".format(used)} / ${"%.1f".format(total)} ГБ"
        ramBar.progress = (used * 100 / total).toInt()

        val st = StatFs(Environment.getDataDirectory().path)
        val dTotal = st.totalBytes / gb
        val dUsed = dTotal - st.availableBytes / gb
        diskText.text = "Память   ${"%.0f".format(dUsed)} / ${"%.0f".format(dTotal)} ГБ"
        diskBar.progress = (dUsed * 100 / dTotal).toInt()

        val b = batteryPercent(context)
        batText.text = "Батарея   ${if (b >= 0) "$b%" else "—"}"
        batBar.progress = maxOf(b, 0)
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); tick.run() }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }
}
