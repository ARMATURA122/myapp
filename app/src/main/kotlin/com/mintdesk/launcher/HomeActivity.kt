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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView

class HomeActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var wall: WallpaperView
    private lateinit var layer: FrameLayout
    private lateinit var bar: TaskbarBar
    private lateinit var menu: StartMenu
    private val windows = ArrayList<WindowFrame>()
    private val chips = HashMap<WindowFrame, TextView>()
    private var launched = 0

    private val reqWall = 11
    private val reqView = 12

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
        immersive()

        val root = FrameLayout(this)
        wall = WallpaperView(this)
        root.addView(wall, FrameLayout.LayoutParams(MATCH, MATCH))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        layer = FrameLayout(this)
        col.addView(layer, LinearLayout.LayoutParams(MATCH, 0, 1f))
        bar = TaskbarBar(this, prefs)
        col.addView(bar, LinearLayout.LayoutParams(MATCH, dp(48)))
        root.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))

        val side: List<Pair<String, () -> Unit>> = listOf(
            "Просмотр медиа" to { hideMenu(); pick(reqView) },
            "Монитор системы" to { hideMenu(); openMonitor() },
            "Настройки" to { hideMenu(); openSettings() }
        )
        menu = StartMenu(this, prefs, Apps.load(this), side) { a ->
            hideMenu()
            Apps.launch(this, a.pkg, Apps.cascadeBounds(this, launched++))
        }
        val mlp = FrameLayout.LayoutParams(dp(520), dp(420), Gravity.BOTTOM or Gravity.START)
        mlp.bottomMargin = dp(54)
        mlp.leftMargin = dp(6)
        root.addView(menu, mlp)
        menu.visibility = View.GONE

        bar.startButton.setOnClickListener {
            menu.visibility = if (menu.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        layer.setOnClickListener { hideMenu() }
        layer.setOnLongClickListener { desktopMenu(); true }

        setContentView(root)
        wall.set(prefs.wallpaper)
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
    private fun openWindow(title: String, content: View): WindowFrame {
        val w = WindowFrame(this, title, content, prefs, { closeWindow(it) }, { toggleMin(it) })
        val lw = maxOf(layer.width, dp(600))
        val lh = maxOf(layer.height, dp(360))
        layer.addView(w, FrameLayout.LayoutParams((lw * 0.55).toInt(), (lh * 0.72).toInt()))
        val n = windows.size % 6
        w.x = (dp(30) + n * dp(30)).toFloat()
        w.y = (dp(16) + n * dp(26)).toFloat()
        windows.add(w)

        val chip = TextView(this)
        chip.text = title
        chip.maxLines = 1
        chip.textSize = 13f
        chip.setTextColor(prefs.fg)
        chip.gravity = Gravity.CENTER
        chip.setPadding(dp(12), 0, dp(12), 0)
        chip.background = roundedBg(prefs.bar2, dp(8), dp(1), prefs.accent)
        chip.setOnClickListener { toggleMin(w) }
        val clp = LinearLayout.LayoutParams(WRAP, dp(34))
        clp.rightMargin = dp(6)
        bar.middle.addView(chip, clp)
        chips[w] = chip
        return w
    }

    private fun closeWindow(w: WindowFrame) {
        layer.removeView(w)
        windows.remove(w)
        chips.remove(w)?.let { bar.middle.removeView(it) }
    }

    private fun toggleMin(w: WindowFrame) {
        if (w.visibility == View.VISIBLE) {
            w.visibility = View.GONE
        } else {
            w.visibility = View.VISIBLE
            w.bringToFront()
        }
    }

    private fun desktopMenu() {
        AlertDialog.Builder(this)
            .setItems(arrayOf("Сменить обои", "Просмотр медиа", "Монитор системы", "Настройки")) { _, i ->
                when (i) {
                    0 -> pick(reqWall)
                    1 -> pick(reqView)
                    2 -> openMonitor()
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
        openWindow(uri.lastPathSegment?.substringAfterLast('/') ?: "Медиа", box)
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
        tv.setPadding(dp(14), dp(12), dp(14), dp(12))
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
        openWindow("Монитор системы", tv)
    }

    // ---------- настройки ----------
    private fun openSettings() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(14), dp(10), dp(14), dp(14))

        fun head(t: String) {
            val v = TextView(this)
            v.text = t
            v.textSize = 15f
            v.setTypeface(null, Typeface.BOLD)
            v.setTextColor(prefs.accent)
            v.setPadding(0, dp(14), 0, dp(4))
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
            v.setTextColor(0xFF1B1B1B.toInt())
            v.gravity = Gravity.CENTER
            v.background = roundedBg(prefs.accent, dp(8))
            v.setOnClickListener { f() }
            val lp = LinearLayout.LayoutParams(MATCH, dp(40))
            lp.topMargin = dp(6)
            col.addView(v, lp)
        }

        head("Обои")
        btn("Выбрать фото / GIF / видео") { pick(reqWall) }
        btn("Сбросить обои") { prefs.wallpaper = null; wall.set(null) }

        head("Акцентный цвет")
        val row = LinearLayout(this)
        for (c in listOf(0xFF87CF3E, 0xFF00BFA5, 0xFFFF5252, 0xFFFFB300, 0xFF448AFF, 0xFFB388FF)) {
            val dot = View(this)
            dot.background = roundedBg(c.toInt(), dp(18))
            dot.setOnClickListener { prefs.accent = c.toInt(); recreate() }
            val lp = LinearLayout.LayoutParams(dp(36), dp(36))
            lp.rightMargin = dp(10)
            row.addView(dot, lp)
        }
        col.addView(row)

        head("Тема")
        btn(if (prefs.dark) "Переключить на светлую" else "Переключить на тёмную") {
            prefs.dark = !prefs.dark
            recreate()
        }

        head("Окна для чужих приложений")
        hint("Нужно включить в «Для разработчиков»: «Окна произвольной формы» (freeform) и «Изменение размера всех приложений». Затем перезагрузить телефон.")
        btn("Открыть «Для разработчиков»") { safeStart(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }

        head("Панель поверх приложений")
        hint("Включи «MintDesk» в специальных возможностях: панель с Назад / Домой / Обзор и меню «Пуск» появятся над любым приложением.")
        btn("Открыть спец. возможности") { safeStart(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }

        head("Главный экран")
        btn("Сделать MintDesk лаунчером") { safeStart(Intent(Settings.ACTION_HOME_SETTINGS)) }

        val sv = ScrollView(this)
        sv.addView(col)
        openWindow("Настройки", sv)
    }
}
