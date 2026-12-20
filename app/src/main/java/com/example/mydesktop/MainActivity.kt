package com.example.mydesktop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.graphics.Rect
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    companion object {
        var current: MainActivity? = null
        var foreground = false
    }

    lateinit var prefs: Prefs
    lateinit var media: MediaMonitor
    lateinit var windowHost: WindowHost
    var apps: List<AppEntry> = emptyList()

    private lateinit var root: FrameLayout
    private lateinit var wallpaper: WallpaperLayer
    private lateinit var dimView: View
    private lateinit var ui: FrameLayout
    private lateinit var grid: GridView
    private lateinit var scrim: View
    private lateinit var startMenu: StartMenuView
    private lateinit var flyoutBox: FrameLayout
    private lateinit var menuAnchor: View

    private lateinit var taskbar: LinearLayout
    private lateinit var startButton: StartIconView
    private lateinit var pinnedRow: LinearLayout
    private lateinit var mini: LinearLayout
    private lateinit var miniArt: ImageView
    private lateinit var miniTitle: TextView
    private lateinit var miniPrev: GlyphView
    private lateinit var miniPlay: GlyphView
    private lateinit var miniNext: GlyphView
    private lateinit var trayView: TrayView
    private lateinit var clockTime: TextView
    private lateinit var clockDate: TextView
    private lateinit var bellBadge: TextView

    private lateinit var desktopAdapter: DesktopAdapter
    private var desktopItems: List<AppEntry> = emptyList()
    private var flyoutKind = ""
    private var cascadeN = 0
    private var receiverOn = false
    private val handler = Handler(Looper.getMainLooper())

    private val imagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) WallpaperStore.importAsync(this, uri) { applyAll(); reloadSettings() }
    }
    private val videoPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) WallpaperStore.importVideoAsync(this, uri) { applyAll(); reloadSettings() }
    }

    private val ticker = object : Runnable {
        override fun run() {
            updateTray()
            handler.postDelayed(this, 5000)
        }
    }

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = loadApps()
    }

    private val notifListener: () -> Unit = { runOnUiThread { updateTray() } }

    // ================================================================= жизненный цикл

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = this
        prefs = Prefs(this)
        media = MediaMonitor(this)
        media.listeners.add { runOnUiThread { updateMini() } }

        setupWindow()
        buildUi()
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val i = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            ui.setPadding(i.left, i.top, i.right, i.bottom)
            insets
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = hideAll()
        })
        NotifService.listeners.add(notifListener)
        loadApps()
        root.post { handleCmdIntent(intent) }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, pkgReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverOn = true
    }

    override fun onStop() {
        super.onStop()
        if (receiverOn) {
            unregisterReceiver(pkgReceiver)
            receiverOn = false
        }
    }

    override fun onResume() {
        super.onResume()
        foreground = true
        current = this
        applyAll()
        wallpaper.onResume()
        media.start()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        foreground = false
        wallpaper.onPause()
        handler.removeCallbacks(ticker)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (current === this) current = null
        NotifService.listeners.remove(notifListener)
        media.stop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Commands.ACTION) handleCmdIntent(intent) else hideAll()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        applyAll()
        ui.requestApplyInsets()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyBars()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_ESCAPE && event.action == KeyEvent.ACTION_DOWN &&
            (startMenu.visibility == View.VISIBLE || flyoutKind.isNotEmpty())
        ) {
            hideAll()
            return true
        }
        if (prefs.shortcutsOn && Shortcuts.handle(this, event)) return true
        return super.dispatchKeyEvent(event)
    }

    private fun handleCmdIntent(i: Intent?) {
        if (i != null && i.action == Commands.ACTION) {
            val cmd = i.getStringExtra("cmd")
            i.action = null
            if (cmd != null) runCommand(cmd)
        }
    }

    // ================================================================= полный экран

    private fun setupWindow() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
    }

    private fun applyBars() {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.show(WindowInsetsCompat.Type.systemBars())
        var types = 0
        if (prefs.hideStatusBar) types = types or WindowInsetsCompat.Type.statusBars()
        if (prefs.hideNav) types = types or WindowInsetsCompat.Type.navigationBars()
        if (types != 0) c.hide(types)
    }

    // ================================================================= интерфейс

    private fun buildUi() {
        root = FrameLayout(this)
        wallpaper = WallpaperLayer(this)
        root.addView(wallpaper, FrameLayout.LayoutParams(MATCH, MATCH))
        dimView = View(this)
        root.addView(dimView, FrameLayout.LayoutParams(MATCH, MATCH))
        ui = FrameLayout(this)
        root.addView(ui, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- рабочий стол ---
        desktopAdapter = DesktopAdapter()
        grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            stretchMode = GridView.NO_STRETCH
            verticalSpacing = dp(6)
            horizontalSpacing = dp(6)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            clipToPadding = false
            selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            adapter = desktopAdapter
            setOnItemClickListener { _, _, pos, _ -> openApp(desktopItems[pos], false) }
            setOnItemLongClickListener { _, view, pos, _ ->
                showAppMenu(view, desktopItems[pos]); true
            }
        }
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) {
                if (grid.pointToPosition(e.x.toInt(), e.y.toInt()) == AdapterView.INVALID_POSITION) {
                    showDesktopMenu(e.x, e.y)
                }
            }
        })
        grid.setOnTouchListener { _, ev ->
            gd.onTouchEvent(ev)
            if (ev.actionMasked == MotionEvent.ACTION_DOWN && (ev.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) {
                val pos = grid.pointToPosition(ev.x.toInt(), ev.y.toInt())
                if (pos == AdapterView.INVALID_POSITION || pos >= desktopItems.size) {
                    showDesktopMenu(ev.x, ev.y)
                } else {
                    val v = grid.getChildAt(pos - grid.firstVisiblePosition)
                    if (v != null) showAppMenu(v, desktopItems[pos])
                }
                true
            } else false
        }
        ui.addView(grid, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- окна ---
        windowHost = WindowHost(this)
        windowHost.onChanged = { refreshTaskbar() }
        ui.addView(windowHost, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- подложка для закрытия меню и панелей ---
        scrim = View(this).apply {
            visibility = View.GONE
            setOnClickListener { hideAll() }
        }
        ui.addView(scrim, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- «Пуск» ---
        startMenu = StartMenuView(this)
        startMenu.visibility = View.GONE
        ui.addView(startMenu, FrameLayout.LayoutParams(dp(340), dp(440), Gravity.BOTTOM or Gravity.START))

        // --- всплывающие панели ---
        flyoutBox = FrameLayout(this).apply { visibility = View.GONE }
        ui.addView(flyoutBox, FrameLayout.LayoutParams(MATCH, MATCH))

        buildTaskbar()

        menuAnchor = View(this)
        ui.addView(menuAnchor, FrameLayout.LayoutParams(1, 1))
    }

    private fun buildTaskbar() {
        taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(4), 0)
            isClickable = true
        }

        startButton = StartIconView(this).apply {
            background = rippleBg(8)
            setOnClickListener { toggleStart() }
        }
        taskbar.addView(startButton, LinearLayout.LayoutParams(dp(48), MATCH))

        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        pinnedRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scroll.addView(pinnedRow, FrameLayout.LayoutParams(WRAP, MATCH))
        taskbar.addView(scroll, LinearLayout.LayoutParams(0, MATCH, 1f))

        // --- мини-плеер ---
        miniArt = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = roundRect(Ui.FIELD, 6)
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
        }
        miniTitle = mkText("", 11.5f).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(110)
        }
        miniPrev = GlyphView(this, Glyph.PREV).apply {
            background = rippleBg(16)
            setOnClickListener { media.controller?.transportControls?.skipToPrevious() }
        }
        miniPlay = GlyphView(this, Glyph.PLAY).apply {
            background = rippleBg(16)
            setOnClickListener {
                val c = media.controller ?: return@setOnClickListener
                if (media.playing) c.transportControls.pause() else c.transportControls.play()
            }
        }
        miniNext = GlyphView(this, Glyph.NEXT).apply {
            background = rippleBg(16)
            setOnClickListener { media.controller?.transportControls?.skipToNext() }
        }
        mini = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(4), 0)
            background = rippleBg(8)
            visibility = View.GONE
            setOnClickListener { showFlyout("media", MediaPanel(this@MainActivity), 300) }
        }
        mini.addView(miniArt, LinearLayout.LayoutParams(dp(30), dp(30)))
        mini.addView(miniTitle, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8); rightMargin = dp(4) })
        mini.addView(miniPrev, LinearLayout.LayoutParams(dp(32), dp(36)))
        mini.addView(miniPlay, LinearLayout.LayoutParams(dp(32), dp(36)))
        mini.addView(miniNext, LinearLayout.LayoutParams(dp(32), dp(36)))
        taskbar.addView(mini, LinearLayout.LayoutParams(WRAP, dp(40)).apply { rightMargin = dp(4) })

        // --- трей: сеть и батарея ---
        trayView = TrayView(this).apply {
            background = rippleBg(8)
            setOnClickListener { showFlyout("quick", QuickPanel(this@MainActivity), 340) }
        }
        taskbar.addView(trayView, LinearLayout.LayoutParams(dp(92), MATCH))

        // --- часы ---
        clockTime = mkText("", 13f, Ui.TEXT, true).apply { gravity = Gravity.CENTER }
        clockDate = mkText("", 10.5f, Ui.MUTED).apply { gravity = Gravity.CENTER }
        val clock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
            background = rippleBg(8)
            setOnClickListener { showFlyout("clock", ClockPanel(this@MainActivity), 320) }
        }
        clock.addView(clockTime)
        clock.addView(clockDate)
        taskbar.addView(clock, LinearLayout.LayoutParams(WRAP, MATCH))

        // --- уведомления ---
        val bell = FrameLayout(this).apply {
            background = rippleBg(8)
            setOnClickListener { showFlyout("notif", NotifPanel(this@MainActivity), 360) }
        }
        bell.addView(TextView(this).apply { text = "🔔"; textSize = 16f; gravity = Gravity.CENTER }, FrameLayout.LayoutParams(MATCH, MATCH))
        bellBadge = TextView(this).apply {
            textSize = 9f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = roundRect(Ui.ACCENT, 8)
            visibility = View.GONE
        }
        bell.addView(bellBadge, FrameLayout.LayoutParams(dp(16), dp(16), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(6); rightMargin = dp(4)
        })
        taskbar.addView(bell, LinearLayout.LayoutParams(dp(42), MATCH))

        ui.addView(taskbar, FrameLayout.LayoutParams(MATCH, dp(48), Gravity.BOTTOM))
    }

    private fun View.setBottomMargin(px: Int) {
        val lp = layoutParams as FrameLayout.LayoutParams
        if (lp.bottomMargin != px) {
            lp.bottomMargin = px
            layoutParams = lp
        }
    }

    // ================================================================= применение настроек

    fun applyAll() {
        requestedOrientation = if (prefs.landscapeOnly)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        applyBars()

        val th = dp(prefs.taskbarHeight)
        val tlp = taskbar.layoutParams as FrameLayout.LayoutParams
        if (tlp.height != th) {
            tlp.height = th
            taskbar.layoutParams = tlp
        }
        taskbar.setBackgroundColor(Color.argb(prefs.taskbarAlpha, 16, 18, 22))
        startButton.layoutParams = LinearLayout.LayoutParams(th, MATCH)

        grid.setBottomMargin(th)
        windowHost.setBottomMargin(th)
        scrim.setBottomMargin(th)
        flyoutBox.setBottomMargin(th)
        grid.columnWidth = dp(prefs.iconSize) + dp(28)

        val dm = resources.displayMetrics
        val slp = startMenu.layoutParams as FrameLayout.LayoutParams
        slp.width = minOf(dp(340), (dm.widthPixels * 0.94f).toInt())
        slp.height = maxOf(dp(260), minOf(dp(440), dm.heightPixels - th - dp(48)))
        slp.leftMargin = dp(8)
        slp.bottomMargin = th + dp(8)
        startMenu.layoutParams = slp

        dimView.setBackgroundColor(Color.argb(prefs.dim * 255 / 100, 0, 0, 0))
        wallpaper.update(prefs)

        refreshDesktop()
        refreshTaskbar()
        updateTray()
        updateMini()
    }

    private fun reloadSettings() {
        (windowHost.find("settings")?.content as? SettingsView)?.reload()
    }

    // ================================================================= данные

    private fun loadApps() {
        Thread {
            val list = AppRepository.load(this)
            runOnUiThread {
                apps = list
                initDefaultPins()
                startMenu.refresh()
                refreshDesktop()
                refreshTaskbar()
            }
        }.start()
    }

    fun resolveKeys(keys: List<String>): List<AppEntry> =
        keys.mapNotNull { k -> apps.firstOrNull { it.key == k } }

    private fun initDefaultPins() {
        if (prefs.startPinsInit || apps.isEmpty()) return
        prefs.startPinsInit = true
        val intents = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
            Intent(Settings.ACTION_SETTINGS)
        )
        val keys = LinkedHashSet<String>()
        for (i in intents) {
            try {
                val ri = packageManager.queryIntentActivities(i, 0).firstOrNull() ?: continue
                val pkg = ri.activityInfo.packageName
                if (pkg == "android") continue
                apps.firstOrNull { it.pkg == pkg }?.let { keys.add(it.key) }
            } catch (e: Exception) { }
        }
        if (keys.size < 4) for (a in apps.take(8)) keys.add(a.key)
        prefs.startPins = keys.take(8)
    }

    private fun refreshDesktop() {
        desktopItems = resolveKeys(prefs.desktopPins)
        desktopAdapter.notifyDataSetChanged()
    }

    private fun refreshTaskbar() {
        if (!::pinnedRow.isInitialized) return
        pinnedRow.removeAllViews()
        val th = dp(prefs.taskbarHeight)
        for (app in resolveKeys(prefs.taskbarPins)) {
            val icon = ImageView(this).apply {
                setImageDrawable(app.iconCopy())
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(9), dp(9), dp(9), dp(9))
                background = rippleBg(8)
                setOnClickListener { openApp(app, false) }
                setOnLongClickListener { showAppMenu(it, app); true }
            }
            pinnedRow.addView(icon, LinearLayout.LayoutParams(th, MATCH))
        }
        for (w in windowHost.windows) {
            val active = windowHost.active === w
            val b = FrameLayout(this).apply {
                background = rippleBg(8, if (active) 0x26FFFFFF else Color.TRANSPARENT)
                addView(
                    TextView(this@MainActivity).apply { text = w.emoji; textSize = 18f; gravity = Gravity.CENTER },
                    FrameLayout.LayoutParams(MATCH, MATCH)
                )
                addView(
                    View(this@MainActivity).apply { background = roundRect(if (w.minimized) Ui.MUTED else Ui.ACCENT, 2) },
                    FrameLayout.LayoutParams(dp(14), dp(3), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(3) }
                )
                setOnClickListener { windowHost.taskbarToggle(w) }
                setOnLongClickListener {
                    val pm = PopupMenu(this@MainActivity, it)
                    pm.menu.add(0, 1, 0, "Закрыть окно")
                    pm.setOnMenuItemClickListener { w.close(); true }
                    pm.show()
                    true
                }
            }
            pinnedRow.addView(b, LinearLayout.LayoutParams(th, MATCH))
        }
    }

    private fun updateMini() {
        if (!::mini.isInitialized) return
        val on = prefs.showMiniPlayer && media.controller != null
        mini.visibility = if (on) View.VISIBLE else View.GONE
        if (!on) return
        val narrow = resources.configuration.screenWidthDp < 520
        val vis = if (narrow) View.GONE else View.VISIBLE
        miniTitle.visibility = vis
        miniPrev.visibility = vis
        miniNext.visibility = vis
        val t = media.title
        val a = media.artist
        miniTitle.text = if (a.isNotEmpty()) "$t — $a" else t
        val bmp = media.art
        if (bmp != null) miniArt.setImageBitmap(bmp) else miniArt.setImageDrawable(null)
        miniPlay.glyph = if (media.playing) Glyph.PAUSE else Glyph.PLAY
    }

    private fun updateTray() {
        if (!::clockTime.isInitialized) return
        val now = Date()
        clockTime.text = SimpleDateFormat(if (prefs.use24h) "HH:mm" else "h:mm a", Locale.getDefault()).format(now)
        clockDate.text = SimpleDateFormat("d.MM.yyyy", Locale.getDefault()).format(now)

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1

        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = try { cm.getNetworkCapabilities(cm.activeNetwork) } catch (e: Exception) { null }
        val net = when {
            caps == null -> 0
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) && !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> 2
            else -> 1
        }
        trayView.set(net, pct, charging)

        val n = NotifService.items.size
        bellBadge.visibility = if (n > 0) View.VISIBLE else View.GONE
        bellBadge.text = if (n > 9) "9+" else n.toString()
    }

    // ================================================================= запуск приложений и меню

    fun openApp(app: AppEntry, forceWindow: Boolean) {
        hideAll()
        prefs.addRecent(app.key)
        val bounds = if (forceWindow || prefs.windowed) freeformBounds() else null
        AppRepository.launch(this, app, bounds)
    }

    private fun freeformBounds(): Rect {
        val loc = IntArray(2)
        windowHost.getLocationOnScreen(loc)
        val hw = windowHost.hostW()
        val hh = windowHost.hostH()
        val w = (hw * 0.68f).toInt()
        val h = (hh * 0.80f).toInt()
        val step = dp(32) * (cascadeN++ % 5)
        val l = loc[0] + (hw - w) / 2 + step - dp(40)
        val t = loc[1] + dp(12) + step
        return Rect(l, t, l + w, t + h)
    }

    fun launchIntent(i: Intent) {
        hideAll()
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast("Недоступно на этом устройстве")
        }
    }

    private fun togglePin(app: AppEntry, kind: String) {
        val cur = when (kind) {
            "desktop" -> prefs.desktopPins
            "taskbar" -> prefs.taskbarPins
            else -> prefs.startPins
        }.toMutableList()
        val added = !cur.remove(app.key)
        if (added) cur.add(app.key)
        when (kind) {
            "desktop" -> prefs.desktopPins = cur
            "taskbar" -> prefs.taskbarPins = cur
            else -> prefs.startPins = cur
        }
        refreshDesktop()
        refreshTaskbar()
        startMenu.refresh()
        toast(if (added) "Добавлено" else "Убрано")
    }

    fun showAppMenu(anchor: View, app: AppEntry) {
        val onDesk = prefs.desktopPins.contains(app.key)
        val onBar = prefs.taskbarPins.contains(app.key)
        val onStart = prefs.startPins.contains(app.key)
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, "Открыть")
            menu.add(0, 2, 1, "Открыть в окне")
            menu.add(0, 3, 2, if (onDesk) "Убрать с рабочего стола" else "На рабочий стол")
            menu.add(0, 4, 3, if (onBar) "Открепить от панели задач" else "На панель задач")
            menu.add(0, 5, 4, if (onStart) "Открепить от «Пуск»" else "В меню «Пуск»")
            menu.add(0, 6, 5, "О приложении")
            menu.add(0, 7, 6, "Удалить")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> openApp(app, false)
                    2 -> openApp(app, true)
                    3 -> togglePin(app, "desktop")
                    4 -> togglePin(app, "taskbar")
                    5 -> togglePin(app, "start")
                    6 -> launchIntent(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.pkg, null)))
                    7 -> launchIntent(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.pkg)))
                }
                true
            }
            show()
        }
    }

    private fun showDesktopMenu(x: Float, y: Float) {
        menuAnchor.x = grid.left + x
        menuAnchor.y = grid.top + y
        PopupMenu(this, menuAnchor).apply {
            menu.add(0, 1, 0, "Обои и оформление")
            menu.add(0, 2, 1, "Параметры")
            menu.add(0, 3, 2, "Проводник")
            menu.add(0, 4, 3, "Обновить")
            menu.add(0, 5, 4, if (prefs.showLabels) "Скрыть подписи" else "Показать подписи")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> openSettings(0)
                    2 -> openSettings(1)
                    3 -> openExplorer()
                    4 -> loadApps()
                    5 -> { prefs.showLabels = !prefs.showLabels; refreshDesktop() }
                }
                true
            }
            show()
        }
    }

    // ================================================================= окна

    fun openSettings(page: Int = 0) {
        hideAll()
        val ex = windowHost.find("settings")
        if (ex != null) {
            (ex.content as? SettingsView)?.showPage(page)
            windowHost.focus(ex)
            return
        }
        windowHost.open(AppWindow(windowHost, "settings", "Параметры", "⚙", SettingsView(this, page), 600, 460))
    }

    fun openExplorer(path: File? = null) {
        hideAll()
        val ex = windowHost.find("explorer")
        if (ex != null) {
            windowHost.focus(ex)
            return
        }
        windowHost.open(AppWindow(windowHost, "explorer", "Проводник", "📁", ExplorerView(this, path), 660, 480))
    }

    fun openRun() {
        hideAll()
        val ex = windowHost.find("run")
        if (ex != null) {
            windowHost.focus(ex)
            return
        }
        val rv = RunView(this)
        val w = AppWindow(windowHost, "run", "Выполнить", "▶", rv, 360, 190)
        rv.onDone = { w.close() }
        windowHost.open(w)
    }

    fun runText(raw: String) {
        val t = raw.trim()
        if (t.isEmpty()) return
        val l = t.lowercase()
        val byPkg = apps.firstOrNull { it.pkg.lowercase() == l }
        when {
            l == "explorer" || l == "проводник" -> openExplorer()
            l == "settings" || l == "параметры" || l == "настройки" -> openSettings(0)
            byPkg != null -> openApp(byPkg, false)
            l.startsWith("http://") || l.startsWith("https://") || (l.contains(".") && !l.contains(" ")) -> {
                val u = if (l.startsWith("http")) t else "https://$t"
                launchIntent(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
            }
            else -> {
                val a = apps.firstOrNull { it.label.lowercase() == l } ?: apps.firstOrNull { it.label.lowercase().contains(l) }
                if (a != null) openApp(a, false) else toast("Не найдено: $t")
            }
        }
    }

    // ================================================================= Пуск и панели

    private fun toggleStart() {
        if (startMenu.visibility == View.VISIBLE) hideAll() else showStart()
    }

    private fun showStart() {
        hideFlyout()
        startMenu.animate().cancel()
        startMenu.onShow()
        scrim.visibility = View.VISIBLE
        startMenu.visibility = View.VISIBLE
        startMenu.alpha = 0f
        startMenu.translationY = dp(24).toFloat()
        startMenu.animate().alpha(1f).translationY(0f).setDuration(150).start()
        startMenu.focusSearch()
    }

    private fun hideStart() {
        if (startMenu.visibility != View.VISIBLE) return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(startMenu.windowToken, 0)
        startMenu.animate().cancel()
        startMenu.animate().alpha(0f).translationY(dp(24).toFloat()).setDuration(120)
            .withEndAction { startMenu.visibility = View.GONE }
            .start()
    }

    fun showFlyout(kind: String, panel: View, wDp: Int) {
        if (flyoutKind == kind) {
            hideFlyout()
            return
        }
        hideStart()
        flyoutBox.removeAllViews()
        panel.setPadding(dp(14), dp(14), dp(14), dp(14))
        panel.background = roundRect(Ui.PANEL, 14)
        panel.elevation = dp(12).toFloat()
        panel.isClickable = true
        val w = minOf(dp(wDp), (resources.displayMetrics.widthPixels * 0.94f).toInt())
        flyoutBox.addView(panel, FrameLayout.LayoutParams(w, WRAP, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = dp(8)
            bottomMargin = dp(8)
        })
        flyoutKind = kind
        flyoutBox.visibility = View.VISIBLE
        scrim.visibility = View.VISIBLE
        panel.alpha = 0f
        panel.translationY = dp(20).toFloat()
        panel.animate().alpha(1f).translationY(0f).setDuration(150).start()
    }

    fun hideFlyout() {
        if (flyoutKind.isEmpty()) return
        flyoutKind = ""
        val p = flyoutBox.getChildAt(0)
        if (p == null) {
            flyoutBox.visibility = View.GONE
            return
        }
        p.animate().alpha(0f).translationY(dp(20).toFloat()).setDuration(110).withEndAction {
            if (flyoutKind.isEmpty()) {
                flyoutBox.removeAllViews()
                flyoutBox.visibility = View.GONE
            }
        }.start()
    }

    fun hideAll() {
        hideStart()
        hideFlyout()
        scrim.visibility = View.GONE
    }

    fun hideFlyoutPublic() = hideAll()
    fun hideAllPublic() = hideAll()

    // ================================================================= команды (клавиши, Win)

    fun runCommand(cmd: String) {
        when {
            cmd == "start" -> toggleStart()
            cmd == "start_search" -> {
                showStart()
                startMenu.focusSearch()
            }
            cmd == "desktop" -> {
                hideAll()
                windowHost.minimizeAll()
            }
            cmd == "explorer" -> openExplorer()
            cmd == "settings" -> openSettings(0)
            cmd == "run" -> openRun()
            cmd == "quick" -> showFlyout("quick", QuickPanel(this), 340)
            cmd == "notifications" -> showFlyout("notif", NotifPanel(this), 360)
            cmd == "minimize_all" -> windowHost.minimizeAll()
            cmd == "win_max" -> windowHost.active?.maximize()
            cmd == "win_down" -> windowHost.active?.let {
                if (it.maximized || it.snapped) it.restoreBounds()
                else {
                    it.minimize(true)
                    windowHost.refreshActive()
                }
            }
            cmd == "win_left" -> {
                val w = windowHost.active
                if (w != null) w.snap(true) else Commands.run(this, "split")
            }
            cmd == "win_right" -> {
                val w = windowHost.active
                if (w != null) w.snap(false) else Commands.run(this, "split")
            }
            cmd == "close_window" -> windowHost.active?.close()
            cmd == "next_window" -> windowHost.cycle()
            cmd.startsWith("app_") -> {
                val n = cmd.removePrefix("app_").toIntOrNull() ?: return
                resolveKeys(prefs.taskbarPins).getOrNull(n - 1)?.let { openApp(it, false) }
            }
        }
    }

    // ================================================================= выбор обоев

    fun pickImage() {
        imagePicker.launch(arrayOf("image/*"))
    }

    fun pickVideo() {
        videoPicker.launch(arrayOf("video/*"))
    }

    // ================================================================= адаптер рабочего стола

    private inner class DesktopAdapter : BaseAdapter() {
        override fun getCount() = desktopItems.size
        override fun getItem(position: Int) = desktopItems[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val app = desktopItems[position]
            val size = dp(prefs.iconSize)
            val cell = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(6), dp(8), dp(6), dp(8))
                background = rippleBg(12)
                addView(ImageView(context))
                addView(TextView(context).apply {
                    setTextColor(Color.WHITE)
                    textSize = 11.5f
                    maxLines = 2
                    gravity = Gravity.CENTER
                    ellipsize = TextUtils.TruncateAt.END
                    setShadowLayer(4f, 0f, 1f, Color.BLACK)
                })
            }
            val img = cell.getChildAt(0) as ImageView
            img.layoutParams = LinearLayout.LayoutParams(size, size)
            img.setImageDrawable(app.iconCopy())
            val label = cell.getChildAt(1) as TextView
            label.text = app.label
            label.visibility = if (prefs.showLabels) View.VISIBLE else View.GONE
            return cell
        }
    }
}
