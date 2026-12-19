package com.example.mydesktop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.content.pm.ActivityInfo
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs

    private lateinit var root: FrameLayout
    private lateinit var wallpaperView: ImageView
    private lateinit var dimView: View
    private lateinit var grid: GridView
    private lateinit var emptyHint: TextView
    private lateinit var menuScrim: View
    private lateinit var startMenu: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var menuList: ListView
    private lateinit var taskbar: LinearLayout
    private lateinit var startButton: StartIconView
    private lateinit var pinnedRow: LinearLayout
    private lateinit var clockTime: TextView
    private lateinit var clockDate: TextView
    private lateinit var trayText: TextView

    private lateinit var desktopAdapter: DesktopAdapter
    private lateinit var menuAdapter: MenuAdapter

    private var apps: List<AppEntry> = emptyList()
    private var filtered: List<AppEntry> = emptyList()
    private var desktopItems: List<AppEntry> = emptyList()
    private var wallpaperSig = ""
    private val handler = Handler(Looper.getMainLooper())

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) WallpaperStore.importAsync(this, uri) { wallpaperSig = ""; applyWallpaper() }
    }

    private val ticker = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 5000)
        }
    }

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = loadApps()
    }

    // ------------------------------------------------------------------ lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        buildUi()
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = hideMenu()
        })
        loadApps()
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
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(pkgReceiver)
    }

    override fun onResume() {
        super.onResume()
        applySettings()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    /** Нажатие кнопки «Домой», когда лаунчер уже открыт. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        hideMenu()
    }

    // ------------------------------------------------------------------ UI

    private fun buildUi() {
        root = FrameLayout(this)

        wallpaperView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(wallpaperView, FrameLayout.LayoutParams(MATCH, MATCH))

        dimView = View(this)
        root.addView(dimView, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- Рабочий стол ---
        desktopAdapter = DesktopAdapter()
        grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            stretchMode = GridView.NO_STRETCH
            verticalSpacing = dp(6)
            horizontalSpacing = dp(6)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            clipToPadding = false
            selector = android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            adapter = desktopAdapter
            setOnItemClickListener { _, _, pos, _ -> open(desktopItems[pos], false) }
            setOnItemLongClickListener { _, view, pos, _ ->
                showAppMenu(view, desktopItems[pos]); true
            }
        }
        root.addView(grid, FrameLayout.LayoutParams(MATCH, MATCH))

        emptyHint = TextView(this).apply {
            text = "Рабочий стол пуст.\nОткройте «Пуск», зажмите приложение\nи выберите «На рабочий стол»."
            setTextColor(0xB3FFFFFF.toInt())
            textSize = 15f
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        root.addView(emptyHint, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- Подложка: клик вне меню «Пуск» закрывает его ---
        menuScrim = View(this).apply {
            visibility = View.GONE
            setOnClickListener { hideMenu() }
        }
        root.addView(menuScrim, FrameLayout.LayoutParams(MATCH, MATCH))

        // --- Меню «Пуск» ---
        buildStartMenu()

        // --- Панель задач ---
        buildTaskbar()
    }

    private fun buildStartMenu() {
        val dm = resources.displayMetrics
        val w = minOf(dp(380), (dm.widthPixels * 0.94f).toInt())
        val h = minOf(dp(540), (dm.heightPixels * 0.78f).toInt())

        startMenu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundRect(0xF21E2024.toInt(), 14)
            setPadding(dp(12), dp(12), dp(12), dp(8))
            visibility = View.GONE
            isClickable = true
            elevation = dp(8).toFloat()
        }

        searchBox = EditText(this).apply {
            hint = "Поиск приложений"
            setHintTextColor(0x88FFFFFF.toInt())
            setTextColor(Color.WHITE)
            textSize = 15f
            isSingleLine = true
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            background = roundRect(0x33FFFFFF, 10)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            doAfterTextChanged { filterMenu(it?.toString().orEmpty()) }
            setOnEditorActionListener { _, _, _ ->
                filtered.firstOrNull()?.let { open(it, false) }
                true
            }
        }
        startMenu.addView(searchBox, LinearLayout.LayoutParams(MATCH, WRAP))

        menuAdapter = MenuAdapter()
        menuList = ListView(this).apply {
            divider = null
            adapter = menuAdapter
            overScrollMode = View.OVER_SCROLL_NEVER
            setOnItemClickListener { _, _, pos, _ -> open(filtered[pos], false) }
            setOnItemLongClickListener { _, view, pos, _ ->
                showAppMenu(view, filtered[pos]); true
            }
        }
        startMenu.addView(menuList, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(8) })

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        bottom.addView(menuButton("Настройки") {
            hideMenu(); startActivity(Intent(this, SettingsActivity::class.java))
        })
        bottom.addView(menuButton("Обои") {
            hideMenu(); picker.launch(arrayOf("image/*"))
        })
        startMenu.addView(bottom, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })

        root.addView(startMenu, FrameLayout.LayoutParams(w, h, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = dp(8)
        })
    }

    private fun menuButton(text: String, onClick: () -> Unit) = TextView(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = 14f
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(10), dp(16), dp(10))
        background = rippleBg(8)
        setOnClickListener { onClick() }
    }

    private fun buildTaskbar() {
        taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), 0, dp(8), 0)
            isClickable = true
        }

        startButton = StartIconView(this).apply {
            background = rippleBg(8)
            setOnClickListener { toggleMenu() }
        }
        taskbar.addView(startButton, LinearLayout.LayoutParams(dp(52), MATCH))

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

        // Трей: сеть и батарея
        trayText = TextView(this).apply {
            setTextColor(0xCCFFFFFF.toInt())
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), 0)
            background = rippleBg(8)
            setOnClickListener { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        }
        taskbar.addView(trayText, LinearLayout.LayoutParams(WRAP, MATCH))

        // Часы
        val clock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), 0)
        }
        clockTime = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        clockDate = TextView(this).apply {
            setTextColor(0xCCFFFFFF.toInt()); textSize = 11f; gravity = Gravity.CENTER
        }
        clock.addView(clockTime)
        clock.addView(clockDate)
        taskbar.addView(clock, LinearLayout.LayoutParams(WRAP, MATCH))

        val gear = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_preferences)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = rippleBg(8)
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        taskbar.addView(gear, LinearLayout.LayoutParams(dp(44), MATCH))

        root.addView(taskbar, FrameLayout.LayoutParams(MATCH, dp(52), Gravity.BOTTOM))
    }

    // ------------------------------------------------------------------ settings -> UI

    private fun applySettings() {
        requestedOrientation = if (prefs.landscapeOnly)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (prefs.hideStatusBar) {
            controller.hide(WindowInsetsCompat.Type.statusBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars())
        }

        val th = dp(prefs.taskbarHeight)
        taskbar.layoutParams = (taskbar.layoutParams as FrameLayout.LayoutParams).apply { height = th }
        taskbar.setBackgroundColor(Color.argb(prefs.taskbarAlpha, 16, 18, 22))
        startButton.layoutParams = LinearLayout.LayoutParams(th, MATCH)

        grid.layoutParams = (grid.layoutParams as FrameLayout.LayoutParams).apply { bottomMargin = th }
        grid.columnWidth = dp(prefs.iconSize) + dp(32)
        emptyHint.layoutParams = (emptyHint.layoutParams as FrameLayout.LayoutParams).apply { bottomMargin = th }
        menuScrim.layoutParams = (menuScrim.layoutParams as FrameLayout.LayoutParams).apply { bottomMargin = th }
        startMenu.layoutParams = (startMenu.layoutParams as FrameLayout.LayoutParams).apply { bottomMargin = th + dp(8) }

        dimView.setBackgroundColor(Color.argb(prefs.dim * 255 / 100, 0, 0, 0))

        applyWallpaper()
        refreshDesktop()
        refreshTaskbar()
        updateClock()
    }

    private fun applyWallpaper() {
        val sig = listOf(
            prefs.wallpaperMode, prefs.wallpaperScale, prefs.wallpaperColor,
            WallpaperStore.version(this)
        ).joinToString(",")
        if (sig == wallpaperSig) return
        wallpaperSig = sig

        wallpaperView.scaleType = when (prefs.wallpaperScale) {
            "fit" -> ImageView.ScaleType.FIT_CENTER
            "center" -> ImageView.ScaleType.CENTER
            else -> ImageView.ScaleType.CENTER_CROP
        }

        val useImage = prefs.wallpaperMode == "image" && WallpaperStore.exists(this)
        when {
            useImage -> {
                wallpaperView.background = android.graphics.drawable.ColorDrawable(prefs.wallpaperColor)
                val dm = resources.displayMetrics
                Thread {
                    val bmp = WallpaperStore.load(this, dm.widthPixels, dm.heightPixels)
                    runOnUiThread { if (sig == wallpaperSig) wallpaperView.setImageBitmap(bmp) }
                }.start()
            }
            prefs.wallpaperMode == "color" -> {
                wallpaperView.setImageDrawable(null)
                wallpaperView.background = android.graphics.drawable.ColorDrawable(prefs.wallpaperColor)
            }
            else -> {
                wallpaperView.setImageDrawable(null)
                wallpaperView.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt())
                )
            }
        }
    }

    // ------------------------------------------------------------------ data

    private fun loadApps() {
        Thread {
            val list = AppRepository.load(this)
            runOnUiThread {
                apps = list
                filterMenu(searchBox.text?.toString().orEmpty())
                refreshDesktop()
                refreshTaskbar()
            }
        }.start()
    }

    private fun resolvePins(keys: List<String>): List<AppEntry> =
        keys.mapNotNull { k -> apps.firstOrNull { it.key == k } }

    private fun refreshDesktop() {
        desktopItems = resolvePins(prefs.desktopPins)
        desktopAdapter.notifyDataSetChanged()
        emptyHint.visibility = if (apps.isNotEmpty() && desktopItems.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun refreshTaskbar() {
        pinnedRow.removeAllViews()
        val th = dp(prefs.taskbarHeight)
        for (app in resolvePins(prefs.taskbarPins)) {
            val icon = ImageView(this).apply {
                setImageDrawable(app.iconCopy())
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = rippleBg(8)
                setOnClickListener { open(app, false) }
                setOnLongClickListener { showAppMenu(it, app); true }
            }
            pinnedRow.addView(icon, LinearLayout.LayoutParams(th, MATCH))
        }
    }

    private fun filterMenu(query: String) {
        val q = query.trim().lowercase()
        filtered = if (q.isEmpty()) apps
        else apps.filter { it.label.lowercase().contains(q) || it.pkg.lowercase().contains(q) }
        menuAdapter.notifyDataSetChanged()
    }

    // ------------------------------------------------------------------ actions

    private fun open(app: AppEntry, forceWindow: Boolean) {
        hideMenu()
        AppRepository.launch(this, app, forceWindow || prefs.windowed)
    }

    private fun togglePin(app: AppEntry, desktop: Boolean) {
        val list = (if (desktop) prefs.desktopPins else prefs.taskbarPins).toMutableList()
        val added = !list.remove(app.key)
        if (added) list.add(app.key)
        if (desktop) prefs.desktopPins = list else prefs.taskbarPins = list
        refreshDesktop()
        refreshTaskbar()
        Toast.makeText(this, if (added) "Добавлено" else "Убрано", Toast.LENGTH_SHORT).show()
    }

    private fun showAppMenu(anchor: View, app: AppEntry) {
        val onDesktop = prefs.desktopPins.contains(app.key)
        val onTaskbar = prefs.taskbarPins.contains(app.key)
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, "Открыть")
            menu.add(0, 2, 1, "Открыть в окне")
            menu.add(0, 3, 2, if (onDesktop) "Убрать с рабочего стола" else "На рабочий стол")
            menu.add(0, 4, 3, if (onTaskbar) "Открепить от панели задач" else "На панель задач")
            menu.add(0, 5, 4, "О приложении")
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> open(app, false)
                    2 -> open(app, true)
                    3 -> togglePin(app, true)
                    4 -> togglePin(app, false)
                    5 -> startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.pkg, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                true
            }
            show()
        }
    }

    private fun toggleMenu() {
        if (startMenu.visibility == View.VISIBLE) hideMenu() else showMenu()
    }

    private fun showMenu() {
        startMenu.animate().cancel()
        searchBox.setText("")
        menuList.setSelection(0)
        menuScrim.visibility = View.VISIBLE
        startMenu.visibility = View.VISIBLE
        startMenu.alpha = 0f
        startMenu.translationY = dp(24).toFloat()
        startMenu.animate().alpha(1f).translationY(0f).setDuration(140).start()
        searchBox.requestFocus() // с клавиатурой Superbook можно сразу печатать
    }

    private fun hideMenu() {
        if (startMenu.visibility != View.VISIBLE) return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchBox.windowToken, 0)
        startMenu.animate().cancel()
        menuScrim.visibility = View.GONE
        startMenu.animate().alpha(0f).translationY(dp(24).toFloat()).setDuration(120)
            .withEndAction { startMenu.visibility = View.GONE }
            .start()
    }

    // ------------------------------------------------------------------ clock & tray

    private fun updateClock() {
        val now = Date()
        val timePattern = if (prefs.use24h) "HH:mm" else "h:mm a"
        clockTime.text = SimpleDateFormat(timePattern, Locale.getDefault()).format(now)
        clockDate.text = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(now)

        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = b?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val battery = when {
            pct < 0 -> ""
            charging -> "$pct% (заряжается)"
            else -> "$pct%"
        }

        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val net = when {
            caps == null -> "Нет сети"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Моб. сеть"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Сеть"
        }
        trayText.text = "$net\n$battery"
    }

    // ------------------------------------------------------------------ adapters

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
                    textSize = 12f
                    maxLines = 2
                    gravity = Gravity.CENTER
                    ellipsize = android.text.TextUtils.TruncateAt.END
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

    private inner class MenuAdapter : BaseAdapter() {
        override fun getCount() = filtered.size
        override fun getItem(position: Int) = filtered[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val app = filtered[position]
            val row = (convertView as? LinearLayout) ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                background = rippleBg(8)
                addView(ImageView(context), LinearLayout.LayoutParams(dp(36), dp(36)))
                addView(TextView(context).apply {
                    setTextColor(Color.WHITE)
                    textSize = 15f
                    isSingleLine = true
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(12) })
            }
            (row.getChildAt(0) as ImageView).setImageDrawable(app.iconCopy())
            (row.getChildAt(1) as TextView).text = app.label
            return row
        }
    }
}
