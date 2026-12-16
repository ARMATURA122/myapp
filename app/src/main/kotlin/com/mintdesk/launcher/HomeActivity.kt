package com.mintdesk.launcher

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView

class HomeActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var wall: WallpaperView
    private lateinit var layer: FrameLayout
    private lateinit var top: TopBar
    private lateinit var dock: DockView
    private lateinit var menu: StartMenu
    private lateinit var iconCol: LinearLayout
    private var allApps: List<AppInfo> = emptyList()
    private val windows = ArrayList<WindowFrame>()
    private var launched = 0

    private val reqWall = 11
    private val reqView = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
        val wlp = window.attributes
        wlp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        window.attributes = wlp
        immersive()
        allApps = Apps.load(this)

        val root = FrameLayout(this)
        wall = WallpaperView(this)
        root.addView(wall, FrameLayout.LayoutParams(MATCH, MATCH))

        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        top = TopBar(this, prefs)
        content.addView(top, LinearLayout.LayoutParams(MATCH, dp(30)))
        layer = FrameLayout(this)
        content.addView(layer, LinearLayout.LayoutParams(MATCH, 0, 1f))
        content.addView(View(this), LinearLayout.LayoutParams(MATCH, dp(72)))
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))

        dock = DockView(this, prefs)
        val dlp = FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        dlp.bottomMargin = dp(10)
        root.addView(dock, dlp)

        val actions: List<Pair<String, () -> Unit>> = listOf(
            "Медиа" to { hideMenu(); pick(reqView) },
            "Монитор" to { hideMenu(); openMonitor() },
            "Настройки" to { hideMenu(); openSettings() }
        )
        menu = StartMenu(this, prefs, allApps, actions,
            onApp = { a -> hideMenu(); launchApp(a.pkg) },
            onLong = { a -> appDialog(a) })
        val dm = resources.displayMetrics
        val mlp = FrameLayout.LayoutParams(
            minOf(dp(700), dm.widthPixels - dp(40)),
            minOf(dp(480), dm.heightPixels - dp(150)),
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        )
        mlp.bottomMargin = dp(86)
        root.addView(menu, mlp)
        menu.visibility = View.GONE

        dock.startButton.setOnClickListener { toggleMenu() }
        top.menuLabel.setOnClickListener { toggleMenu() }
        top.wifi.setOnClickListener { safeStart(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) }
        top.vol.setOnClickListener { safeStart(Intent(Settings.Panel.ACTION_VOLUME)) }
        top.batt.setOnClickListener { openMonitor() }
        layer.setOnClickListener { hideMenu() }
        layer.setOnLongClickListener { desktopMenu(); true }

        root.setOnApplyWindowInsetsListener { _, ins ->
            val c = ins.displayCutout
            content.setPadding(c?.safeInsetLeft ?: 0, 0, c?.safeInsetRight ?: 0, 0)
            ins
        }

        buildDesktop()
        setContentView(root)
        wall.set(prefs.wallpaper)
        refreshDock()
    }

    // ---------- рабочий стол ----------
    private fun buildDesktop() {
        if (prefs.widgets) {
            val w = LinearLayout(this)
            w.orientation = LinearLayout.VERTICAL
            w.addView(ClockWidget(this, prefs), LinearLayout.LayoutParams(MATCH, WRAP))
            w.addView(MonitorWidget(this, prefs),
                LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
            val lp = FrameLayout.LayoutParams(dp(250), WRAP, Gravity.TOP or Gravity.END)
            lp.topMargin = dp(10)
            lp.rightMargin = dp(14)
            layer.addView(w, lp)
        }
        val sv = ScrollView(this)
        sv.isVerticalScrollBarEnabled = false
        iconCol = LinearLayout(this)
        iconCol.orientation = LinearLayout.VERTICAL
        iconCol.setPadding(dp(8), dp(8), dp(8), dp(8))
        sv.addView(iconCol)
        layer.addView(sv, FrameLayout.LayoutParams(dp(104), MATCH, Gravity.START))
        refreshDesktop()
    }

    private fun refreshDesktop() {
        iconCol.removeAllViews()
        for (e in prefs.desk) {
            val item = desktopItem(e) ?: continue
            iconCol.addView(item, LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(6) })
        }
    }

    private fun desktopItem(e: String): View? {
        val label: String
        val icon: View
        if (e.startsWith("builtin:")) {
            val (g, l) = when (e.removePrefix("builtin:")) {
                "media" -> "🖼" to "Медиа"
                "monitor" -> "📈" to "Монитор"
                else -> "⚙" to "Настройки"
            }
            label = l
            val t = TextView(this)
            t.text = g
            t.textSize = 26f
            t.gravity = Gravity.CENTER
            t.background = roundedBg(prefs.panel, dp(prefs.radius), dp(1), prefs.hair)
            icon = t
        } else {
            val a = allApps.firstOrNull { it.pkg == e.removePrefix("app:") } ?: return null
            label = a.label
            val iv = ImageView(this)
            iv.setImageDrawable(a.icon.copy())
            icon = iv
        }
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.setPadding(dp(2), dp(6), dp(2), dp(4))
        box.addView(icon, LinearLayout.LayoutParams(dp(52), dp(52)))
        val tv = TextView(this)
        tv.text = label
        tv.textSize = 12f
        tv.maxLines = 2
        tv.gravity = Gravity.CENTER
        tv.setTextColor(Color.WHITE)
        tv.setShadowLayer(5f, 0f, 1f, Color.BLACK)
        tv.setPadding(0, dp(3), 0, 0)
        box.addView(tv, LinearLayout.LayoutParams(MATCH, WRAP))
        box.setOnClickListener { runEntry(e) }
        box.setOnLongClickListener {
            AlertDialog.Builder(this).setMessage("Убрать «$label» с рабочего стола?")
                .setPositiveButton("Убрать") { _, _ -> prefs.desk = prefs.desk - e; refreshDesktop() }
                .setNegativeButton("Отмена", null).show()
            true
        }
        return box
    }

    private fun runEntry(e: String) {
        when {
            e == "builtin:media" -> pick(reqView)
            e == "builtin:monitor" -> openMonitor()
            e == "builtin:settings" -> openSettings()
            e.startsWith("app:") -> launchApp(e.removePrefix("app:"))
        }
    }

    private fun launchApp(pkg: String) {
        Apps.launch(this, pkg, Apps.cascadeBounds(this, launched++))
    }

    private fun appDialog(a: AppInfo) {
        AlertDialog.Builder(this).setTitle(a.label)
            .setItems(arrayOf("Закрепить в доке", "Добавить на рабочий стол")) { _, i ->
                if (i == 0) {
                    if (!prefs.dock.contains(a.pkg)) prefs.dock = prefs.dock + a.pkg
                    refreshDock()
                } else {
                    val e = "app:${a.pkg}"
                    if (!prefs.desk.contains(e)) prefs.desk = prefs.desk + e
                    refreshDesktop()
                }
                Toast.makeText(this, "Готово", Toast.LENGTH_SHORT).show()
            }.show()
    }

    // ---------- док ----------
    private fun refreshDock() {
        dock.items.removeAllViews()
        for (pkg in prefs.dock) {
            val a = allApps.firstOrNull { it.pkg == pkg } ?: continue
            dock.icon(a.icon.copy(), { launchApp(pkg) }, {
                AlertDialog.Builder(this).setMessage("Убрать «${a.label}» из дока?")
                    .setPositiveButton("Убрать") { _, _ -> prefs.dock = prefs.dock - pkg; refreshDock() }
                    .setNegativeButton("Отмена", null).show()
            })
        }
        if (windows.isNotEmpty() && prefs.dock.isNotEmpty()) dock.separator()
        for (w in windows) {
            dock.chip(w.glyph, w.visibility == View.VISIBLE) { toggleMin(w) }
        }
    }

    private fun toggleMenu() {
        if (menu.visibility == View.VISIBLE) hideMenu() else {
            menu.visibility = View.VISIBLE
            menu.bringToFront()
        }
    }

    private fun hideMenu() { menu.visibility = View.GONE }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onResume() { super.onResume(); wall.resume() }
    override fun onPause() { super.onPause(); wall.pause() }
    override fun onNewIntent(intent: Intent?) { super.onNewIntent(intent); hideMenu() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { hideMenu() }

    // ---------- окна ----------
    private fun openWindow(title: String, glyph: String, content: View): WindowFrame {
        val w = WindowFrame(this, title, glyph, content, prefs, { closeWindow(it) }, { toggleMin(it) })
        val lw = maxOf(layer.width, dp(600))
        val lh = maxOf(layer.height, dp(360))
        layer.addView(w, FrameLayout.LayoutParams((lw * 0.5).toInt(), (lh * 0.72).toInt()))
        val n = windows.size % 6
        w.x = (dp(120) + n * dp(30)).toFloat()
        w.y = (dp(14) + n * dp(26)).toFloat()
        windows.add(w)
        refreshDock()
        return w
    }

    private fun closeWindow(w: WindowFrame) {
        layer.removeView(w)
        windows.remove(w)
        refreshDock()
    }

    private fun toggleMin(w: WindowFrame) {
        if (w.visibility == View.VISIBLE) {
            w.visibility = View.GONE
        } else {
            w.visibility = View.VISIBLE
            w.bringToFront()
        }
        refreshDock()
    }

    private fun desktopMenu() {
        val wl = if (prefs.widgets) "Скрыть виджеты" else "Показать виджеты"
        AlertDialog.Builder(this)
            .setItems(arrayOf("Сменить обои", wl, "Настройки")) { _, i ->
                when (i) {
                    0 -> pick(reqWall)
                    1 -> { prefs.widgets = !prefs.widgets; recreate() }
                    else -> openSettings()
                }
            }.show()
    }

    // ---------- выбор файлов ----------
    private fun pick(code: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        safeStart(i, code)
    }

    private fun safeStart(i: Intent, code: Int = -1) {
        try {
            if (code >= 0) startActivityForResult(i, code) else startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(this, "Недоступно: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) { }
        if (requestCode == reqWall) {
            prefs.wallpaper = uri.toString()
            wall.set(prefs.wallpaper)
        } else if (requestCode == reqView) {
            openMedia(uri)
        }
    }

    private fun openMedia(uri: Uri) {
        val box = FrameLayout(this)
        if (Media.isVideo(this, uri)) {
            val v = VideoView(this)
            v.setMediaController(MediaController(this).also { it.setAnchorView(v) })
            v.setOnPreparedListener { it.isLooping = true; v.start() }
            v.setVideoURI(uri)
            box.addView(v, FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER))
        } else {
            val iv = ImageView(this)
            iv.scaleType = ImageView.ScaleType.FIT_CENTER
            iv.setImageDrawable(Media.drawable(this, uri, 2048))
            box.addView(iv, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        openWindow(uri.lastPathSegment?.substringAfterLast('/') ?: "Медиа", "🖼", box)
    }

    // ---------- монитор ----------
    private fun monitorText(): String {
        val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val mb = 1024L * 1024L
        val st = StatFs(Environment.getDataDirectory().path)
        val gb = 1024L * 1024L * 1024L
        val bat = batteryPercent(this)
        return "RAM занято:   ${(mi.totalMem - mi.availMem) / mb} МБ\n" +
                "RAM свободно: ${mi.availMem / mb} МБ\n" +
                "RAM всего:    ${mi.totalMem / mb} МБ\n\n" +
                "Память свободно: ${st.availableBytes / gb} ГБ из ${st.totalBytes / gb} ГБ\n" +
                "Батарея: ${if (bat >= 0) "$bat%" else "—"}"
    }

    private fun openMonitor() {
        val tv = TextView(this)
        tv.setTextColor(prefs.fg)
        tv.textSize = 14f
        tv.typeface = Typeface.MONOSPACE
        tv.setPadding(dp(16), dp(14), dp(16), dp(14))
        val upd = object : Runnable {
            override fun run() {
                tv.text = monitorText()
                if (tv.isAttachedToWindow) tv.postDelayed(this, 1000)
            }
        }
        tv.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { upd.run() }
            override fun onViewDetachedFromWindow(v: View) { tv.removeCallbacks(upd) }
        })
        openWindow("Монитор системы", "📈", tv)
    }

    // ---------- настройки ----------
    private fun openSettings() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(8), dp(16), dp(16))

        fun head(t: String) {
            val v = TextView(this)
            v.text = t
            v.textSize = 15f
            v.setTypeface(null, Typeface.BOLD)
            v.setTextColor(prefs.accent)
            v.setPadding(0, dp(16), 0, dp(6))
            col.addView(v)
        }
        fun hint(t: String) {
            val v = TextView(this)
            v.text = t
            v.textSize = 12f
            v.setTextColor(prefs.fg)
            v.alpha = 0.75f
            col.addView(v)
        }
        fun btn(t: String, f: () -> Unit) {
            val v = TextView(this)
            v.text = t
            v.textSize = 14f
            v.setTextColor(0xFF111111.toInt())
            v.gravity = Gravity.CENTER
            v.background = roundedBg(prefs.accent, dp(prefs.radius))
            v.setOnClickListener { f() }
            col.addView(v, LinearLayout.LayoutParams(MATCH, dp(42)).apply { topMargin = dp(6) })
        }
        fun slider(min: Int, max: Int, value: Int, onDone: (Int) -> Unit) {
            val s = SeekBar(this)
            s.max = max - min
            s.progress = value - min
            s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) { onDone((sb?.progress ?: 0) + min) }
            })
            col.addView(s, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        head("Тема")
        val themes = LinearLayout(this)
        for ((i, p) in PRESETS.withIndex()) {
            val c = TextView(this)
            c.text = p.name
            c.textSize = 12f
            c.gravity = Gravity.CENTER
            c.setTextColor(if (p.dark) 0xFFF2F2F2.toInt() else 0xFF1B1B1B.toInt())
            c.background = roundedBg((0xFF shl 24) or p.panel, dp(10), dp(2),
                if (i == prefs.presetIdx) p.accent else Color.TRANSPARENT)
            c.setOnClickListener { prefs.presetIdx = i; recreate() }
            themes.addView(c, LinearLayout.LayoutParams(dp(62), dp(40)).apply { rightMargin = dp(6) })
        }
        val hs = android.widget.HorizontalScrollView(this)
        hs.addView(themes)
        col.addView(hs)

        head("Прозрачность панелей")
        slider(60, 255, prefs.alpha) { prefs.alpha = it; recreate() }
        head("Скругление")
        slider(0, 28, prefs.radius) { prefs.radius = it; recreate() }
        btn(if (prefs.lightsLeft) "Кнопки окон: слева (переключить)" else "Кнопки окон: справа (переключить)") {
            prefs.lightsLeft = !prefs.lightsLeft
            recreate()
        }
        btn(if (prefs.widgets) "Виджеты: включены" else "Виджеты: выключены") {
            prefs.widgets = !prefs.widgets
            recreate()
        }

        head("Обои")
        btn("Выбрать фото / GIF / видео") { pick(reqWall) }
        btn("Сбросить обои") { prefs.wallpaper = null; wall.set(null) }

        head("Окна для чужих приложений")
        hint("Нужно включить в «Для разработчиков»: «Окна произвольной формы» (freeform) и «Изменение размера всех приложений». Затем перезагрузить телефон.")
        btn("Открыть «Для разработчиков»") { safeStart(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }

        head("Панель поверх приложений")
        hint("Включи «MintDesk» в специальных возможностях: док с кнопками Назад / Домой / Обзор появится над любым приложением.")
        btn("Открыть спец. возможности") { safeStart(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

        head("Главный экран")
        btn("Сделать MintDesk лаунчером") { safeStart(Intent(Settings.ACTION_HOME_SETTINGS)) }

        val sv = ScrollView(this)
        sv.addView(col)
        openWindow("Настройки", "⚙", sv)
    }
}
