package com.example.mydesktop

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ======================================================================= трей

/** Значки сети и батареи на панели задач. */
class TrayView(context: Context) : View(context) {
    private var net = 0          // 0 нет, 1 Wi-Fi, 2 мобильная
    private var level = -1
    private var charging = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun set(net: Int, level: Int, charging: Boolean) {
        if (this.net == net && this.level == level && this.charging == charging) return
        this.net = net
        this.level = level
        this.charging = charging
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cy = height / 2f
        p.strokeCap = Paint.Cap.ROUND

        // --- сеть ---
        val nx = 18f * d
        val base = cy + 7f * d
        p.color = Color.WHITE
        p.alpha = if (net == 0) 90 else 255
        if (net == 2) {
            p.style = Paint.Style.FILL
            for (i in 0..3) {
                val bh = (4f + i * 3f) * d
                val left = nx - 8f * d + i * 4.4f * d
                c.drawRoundRect(left, base - bh, left + 2.8f * d, base, d, d, p)
            }
        } else {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1.7f * d
            for (r in floatArrayOf(4.5f, 8.5f, 12.5f)) {
                rect.set(nx - r * d, base - r * d, nx + r * d, base + r * d)
                c.drawArc(rect, 225f, 90f, false, p)
            }
            p.style = Paint.Style.FILL
            c.drawCircle(nx, base, 1.6f * d, p)
        }
        p.alpha = 255

        // --- батарея ---
        val bx = 38f * d
        val bw = 22f * d
        val bh = 11f * d
        rect.set(bx, cy - bh / 2f, bx + bw, cy + bh / 2f)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 1.3f * d
        p.color = Color.WHITE
        c.drawRoundRect(rect, 2.5f * d, 2.5f * d, p)
        p.style = Paint.Style.FILL
        c.drawRect(bx + bw + 0.8f * d, cy - 2.5f * d, bx + bw + 2.6f * d, cy + 2.5f * d, p)
        if (level >= 0) {
            p.color = when {
                charging -> 0xFF4CAF50.toInt()
                level <= 15 -> 0xFFF44336.toInt()
                else -> Color.WHITE
            }
            val fw = (bw - 3f * d) * level / 100f
            rect.set(bx + 1.5f * d, cy - bh / 2f + 1.5f * d, bx + 1.5f * d + fw, cy + bh / 2f - 1.5f * d)
            c.drawRoundRect(rect, 1.2f * d, 1.2f * d, p)
            p.color = Color.WHITE
            p.textSize = 11f * d
            p.textAlign = Paint.Align.LEFT
            c.drawText("$level%", bx + bw + 6f * d, cy + 4f * d, p)
        }
    }
}

object Torch {
    var on = false

    fun toggle(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            on = !on
            cm.setTorchMode(id, on)
            true
        } catch (e: Exception) {
            false
        }
    }
}

// ======================================================================= часы и календарь

class ClockPanel(private val act: MainActivity) : LinearLayout(act) {
    private val cal = Calendar.getInstance()
    private val timeView = act.mkText("", 34f, Ui.TEXT, true)
    private val dateView = act.mkText("", 13f, Ui.MUTED)
    private val title = act.mkText("", 14f, Ui.TEXT, true)
    private val days = LinearLayout(act)
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateTime()
            handler.postDelayed(this, 1000)
        }
    }

    init {
        orientation = VERTICAL
        isClickable = true
        addView(timeView)
        addView(dateView)

        val head = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(title, LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(act.pill("‹") { cal.add(Calendar.MONTH, -1); render() })
        head.addView(act.pill("›") { cal.add(Calendar.MONTH, 1); render() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(6) })
        addView(head, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(14) })

        days.orientation = VERTICAL
        addView(days, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        render()
        updateTime()
    }

    private fun updateTime() {
        val now = Date()
        timeView.text = SimpleDateFormat(if (act.prefs.use24h) "HH:mm:ss" else "h:mm:ss a", Locale.getDefault()).format(now)
        dateView.text = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(now)
            .replaceFirstChar { it.uppercase() }
    }

    private fun render() {
        title.text = SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(cal.time)
            .replaceFirstChar { it.uppercase() }
        days.removeAllViews()
        val names = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        val head = LinearLayout(act)
        for (n in names) head.addView(cell(n, Ui.MUTED, false), LinearLayout.LayoutParams(0, dp(26), 1f))
        days.addView(head)

        val first = Calendar.getInstance().apply {
            time = cal.time
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDow = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val count = first.getActualMaximum(Calendar.DAY_OF_MONTH)
        val today = Calendar.getInstance()
        val thisMonth = today.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
            today.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
        var day = 1 - firstDow
        for (r in 0 until 6) {
            val row = LinearLayout(act)
            for (c in 0 until 7) {
                val isToday = thisMonth && day == today.get(Calendar.DAY_OF_MONTH)
                val txt = if (day in 1..count) day.toString() else ""
                row.addView(cell(txt, if (isToday) Color.WHITE else Ui.TEXT, isToday), LinearLayout.LayoutParams(0, dp(34), 1f))
                day++
            }
            days.addView(row)
        }
    }

    private fun cell(text: String, color: Int, mark: Boolean): TextView =
        act.mkText(text, 12.5f, color, mark).apply {
            gravity = Gravity.CENTER
            if (mark) background = act.roundRect(Ui.ACCENT, 17)
        }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(tick)
    }
}

// ======================================================================= быстрые настройки

class QuickPanel(private val act: MainActivity) : LinearLayout(act) {
    private class Tile(val icon: String, val name: String, val on: Boolean, val click: () -> Unit)

    private var askedPerm = false

    init {
        orientation = VERTICAL
        isClickable = true
        build()
    }

    private fun build() {
        removeAllViews()
        addView(act.mkText("Быстрые настройки", 14f, Ui.TEXT, true))

        val wifiOn = try {
            (act.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled
        } catch (e: Exception) { false }
        val rotOn = try {
            Settings.System.getInt(act.contentResolver, Settings.System.ACCELEROMETER_ROTATION) == 1
        } catch (e: Exception) { false }

        val tiles = listOf(
            Tile("📶", "Wi-Fi", wifiOn) {
                act.launchIntent(
                    if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                    else Intent(Settings.ACTION_WIFI_SETTINGS)
                )
            },
            Tile("🔵", "Bluetooth", false) { act.launchIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
            Tile("🔦", "Фонарик", Torch.on) {
                if (!Torch.toggle(act)) act.toast("Фонарик недоступен")
                build()
            },
            Tile("🔄", "Поворот", rotOn) {
                if (Settings.System.canWrite(act)) {
                    Settings.System.putInt(act.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (rotOn) 0 else 1)
                    build()
                } else askWrite()
            },
            Tile("✈", "Авиарежим", false) { act.launchIntent(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) },
            Tile("🔋", "Экономия", false) { act.launchIntent(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
        )
        for ((idx, rowTiles) in tiles.chunked(3).withIndex()) {
            val row = LinearLayout(act)
            for (t in rowTiles) row.addView(tileView(t), LinearLayout.LayoutParams(0, dp(62), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
            addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = if (idx == 0) dp(8) else 0 })
        }

        // Яркость
        addView(act.mkText("🔆  Яркость", 12f, Ui.MUTED), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(10) })
        val bright = SeekBar(act).apply {
            max = 255
            progress = try {
                Settings.System.getInt(act.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            } catch (e: Exception) { 128 }
            onUserChange { setBrightness(it) }
        }
        addView(bright, LinearLayout.LayoutParams(MATCH, WRAP))

        // Громкость
        val am = act.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        addView(act.mkText("🔊  Громкость", 12f, Ui.MUTED), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(6) })
        val vol = SeekBar(act).apply {
            max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            onUserChange { am.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
        }
        addView(vol, LinearLayout.LayoutParams(MATCH, WRAP))

        addView(
            act.pill("Все настройки телефона") { act.launchIntent(Intent(Settings.ACTION_SETTINGS)) },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) }
        )
    }

    private fun tileView(t: Tile): View =
        LinearLayout(act).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            background = act.rippleBg(10, if (t.on) Ui.ACCENT else Ui.FIELD)
            addView(TextView(act).apply { text = t.icon; textSize = 20f; gravity = Gravity.CENTER })
            addView(act.mkText(t.name, 11f).apply { gravity = Gravity.CENTER })
            setOnClickListener { t.click() }
        }

    private fun askWrite() {
        act.toast("Разрешите изменение системных настроек")
        act.launchIntent(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + act.packageName)))
    }

    private fun setBrightness(v: Int) {
        if (!Settings.System.canWrite(act)) {
            if (!askedPerm) {
                askedPerm = true
                askWrite()
            }
            return
        }
        Settings.System.putInt(act.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(act.contentResolver, Settings.System.SCREEN_BRIGHTNESS, v.coerceIn(1, 255))
    }
}

// ======================================================================= центр уведомлений

class NotifPanel(private val act: MainActivity) : LinearLayout(act) {
    private val listBox = LinearLayout(act)
    private val change: () -> Unit = { render() }

    init {
        orientation = VERTICAL
        isClickable = true
        val head = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(act.mkText("Уведомления", 14f, Ui.TEXT, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(act.pill("Очистить все") { NotifService.clearAll() })
        addView(head, LinearLayout.LayoutParams(MATCH, WRAP))

        listBox.orientation = VERTICAL
        val scroll = ScrollView(act).apply {
            isVerticalScrollBarEnabled = false
            addView(listBox)
        }
        val maxH = (resources.displayMetrics.heightPixels * 0.55f).toInt()
        addView(scroll, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        scroll.post {
            if (scroll.height > maxH) scroll.layoutParams = scroll.layoutParams.apply { height = maxH }
        }
        render()
    }

    private fun render() {
        listBox.removeAllViews()
        if (!NotifService.connected) {
            listBox.addView(act.mkText("Чтобы видеть уведомления здесь, включите доступ к уведомлениям для приложения.", 13f, Ui.MUTED))
            listBox.addView(
                act.pill("Включить доступ") {
                    act.launchIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) }
            )
            return
        }
        if (NotifService.items.isEmpty()) {
            listBox.addView(act.mkText("Новых уведомлений нет", 13f, Ui.MUTED), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(12) })
            return
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        for (n in ArrayList(NotifService.items)) {
            val card = LinearLayout(act).apply {
                orientation = VERTICAL
                background = act.rippleBg(10, Ui.FIELD)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener {
                    try { n.intent?.send() } catch (e: PendingIntent.CanceledException) { act.toast("Не удалось открыть") }
                    NotifService.dismiss(n)
                    act.hideFlyoutPublic()
                }
            }
            val top = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
            n.icon?.let {
                top.addView(ImageView(act).apply { setImageDrawable(it) }, LinearLayout.LayoutParams(dp(16), dp(16)).apply { rightMargin = dp(6) })
            }
            top.addView(act.mkText(n.appName, 11f, Ui.MUTED).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, WRAP, 1f))
            top.addView(act.mkText(fmt.format(Date(n.time)), 11f, Ui.MUTED))
            top.addView(act.mkText("✕", 13f, Ui.MUTED).apply {
                setPadding(dp(10), dp(2), dp(4), dp(2))
                setOnClickListener { NotifService.dismiss(n) }
            })
            card.addView(top)
            if (n.title.isNotEmpty()) card.addView(act.mkText(n.title, 14f, Ui.TEXT, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            if (n.text.isNotEmpty()) card.addView(act.mkText(n.text, 13f, 0xFFD0D3D8.toInt()).apply { maxLines = 3; ellipsize = TextUtils.TruncateAt.END })
            listBox.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        NotifService.listeners.add(change)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        NotifService.listeners.remove(change)
    }
}

// ======================================================================= плеер

class MediaPanel(private val act: MainActivity) : LinearLayout(act) {
    private val art = ImageView(act)
    private val titleV = act.mkText("", 15f, Ui.TEXT, true)
    private val artistV = act.mkText("", 12.5f, Ui.MUTED)
    private val seek = SeekBar(act)
    private val btnPlay = GlyphView(act, Glyph.PLAY)
    private val controls = LinearLayout(act)
    private val handler = Handler(Looper.getMainLooper())
    private val change: () -> Unit = { refresh() }
    private val tick = object : Runnable {
        override fun run() {
            updatePos()
            handler.postDelayed(this, 500)
        }
    }

    init {
        orientation = VERTICAL
        isClickable = true
        gravity = Gravity.CENTER_HORIZONTAL
        art.scaleType = ImageView.ScaleType.CENTER_CROP
        art.background = act.roundRect(Ui.FIELD, 12)
        art.outlineProvider = ViewOutlineProvider.BACKGROUND
        art.clipToOutline = true
        addView(art, LinearLayout.LayoutParams(dp(150), dp(150)))
        titleV.gravity = Gravity.CENTER
        titleV.maxLines = 2
        titleV.ellipsize = TextUtils.TruncateAt.END
        addView(titleV, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        artistV.gravity = Gravity.CENTER
        artistV.maxLines = 1
        addView(artistV, LinearLayout.LayoutParams(MATCH, WRAP))
        seek.onUserChange { p -> act.media.controller?.transportControls?.seekTo(p * 1000L) }
        addView(seek, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })

        controls.gravity = Gravity.CENTER
        val prev = GlyphView(act, Glyph.PREV).apply {
            background = act.rippleBg(24)
            setOnClickListener { act.media.controller?.transportControls?.skipToPrevious() }
        }
        btnPlay.background = act.rippleBg(24, Ui.ACCENT)
        btnPlay.setOnClickListener {
            val c = act.media.controller ?: return@setOnClickListener
            if (act.media.playing) c.transportControls.pause() else c.transportControls.play()
        }
        val next = GlyphView(act, Glyph.NEXT).apply {
            background = act.rippleBg(24)
            setOnClickListener { act.media.controller?.transportControls?.skipToNext() }
        }
        controls.addView(prev, LinearLayout.LayoutParams(dp(48), dp(48)))
        controls.addView(btnPlay, LinearLayout.LayoutParams(dp(52), dp(52)).apply { leftMargin = dp(14); rightMargin = dp(14) })
        controls.addView(next, LinearLayout.LayoutParams(dp(48), dp(48)))
        addView(controls, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(4) })
        refresh()
    }

    private fun refresh() {
        val m = act.media
        if (m.controller == null) {
            titleV.text = "Ничего не играет"
            artistV.text = if (NotifService.connected) "Запустите музыку в любом плеере" else "Включите доступ к уведомлениям в настройках"
            art.setImageDrawable(null)
            controls.visibility = View.GONE
            seek.visibility = View.GONE
            return
        }
        controls.visibility = View.VISIBLE
        seek.visibility = View.VISIBLE
        titleV.text = m.title.ifEmpty { "Без названия" }
        artistV.text = m.artist
        val bmp = m.art
        if (bmp != null) art.setImageBitmap(bmp) else art.setImageDrawable(null)
        btnPlay.glyph = if (m.playing) Glyph.PAUSE else Glyph.PLAY
        updatePos()
    }

    private fun updatePos() {
        val c = act.media.controller ?: return
        val dur = c.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val st = c.playbackState
        if (dur <= 0L || st == null) {
            seek.isEnabled = false
            return
        }
        seek.isEnabled = true
        var pos = st.position
        if (st.state == android.media.session.PlaybackState.STATE_PLAYING) {
            pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        }
        seek.max = (dur / 1000).toInt()
        seek.progress = (pos.coerceIn(0, dur) / 1000).toInt()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        act.media.listeners.add(change)
        handler.post(tick)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        act.media.listeners.remove(change)
        handler.removeCallbacks(tick)
    }
}
