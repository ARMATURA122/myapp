package com.example.mydesktop

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Параметры в окне: вкладки сверху, содержимое ниже (удобно и на узком экране). */
class SettingsView(private val act: MainActivity, startPage: Int = 0) : LinearLayout(act) {
    private val names = listOf("Обои", "Рабочий стол", "Панель задач", "Окна", "Клавиши и мышь", "Разрешения", "Система", "О программе")
    private val tabRow = LinearLayout(act)
    private val scroll = ScrollView(act)
    private val page = LinearLayout(act)
    private var current = startPage
    private val prefs get() = act.prefs

    private val swatches = intArrayOf(
        0xFF1B2735.toInt(), 0xFF000000.toInt(), 0xFF263238.toInt(), 0xFF1A237E.toInt(),
        0xFF004D40.toInt(), 0xFF4A148C.toInt(), 0xFF880E4F.toInt(), 0xFFB71C1C.toInt(),
        0xFFE65100.toInt(), 0xFFF5F5F5.toInt()
    )

    init {
        orientation = VERTICAL
        setBackgroundColor(Ui.SURFACE)
        val tabs = HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(0xFF17181C.toInt())
            addView(tabRow)
        }
        tabRow.setPadding(dp(8), dp(6), dp(8), dp(6))
        addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP))
        page.orientation = VERTICAL
        page.setPadding(dp(16), dp(10), dp(16), dp(24))
        scroll.addView(page)
        addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
        showPage(startPage)
    }

    fun showPage(i: Int) {
        current = i.coerceIn(0, names.size - 1)
        tabRow.removeAllViews()
        names.forEachIndexed { idx, n ->
            tabRow.addView(
                act.mkText(n, 12.5f, if (idx == current) Color.WHITE else Ui.MUTED, idx == current).apply {
                    setPadding(dp(12), dp(7), dp(12), dp(7))
                    background = act.rippleBg(8, if (idx == current) Ui.ACCENT else Color.TRANSPARENT)
                    setOnClickListener { showPage(idx) }
                },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(4) }
            )
        }
        page.removeAllViews()
        scroll.scrollTo(0, 0)
        when (current) {
            0 -> wallpaperPage()
            1 -> desktopPage()
            2 -> taskbarPage()
            3 -> windowsPage()
            4 -> keysPage()
            5 -> permissionsPage()
            6 -> systemPage()
            else -> aboutPage()
        }
    }

    /** Перерисовать текущую страницу (например, обновить статус разрешений). */
    fun reload() {
        val sy = scroll.scrollY
        showPage(current)
        scroll.post { scroll.scrollTo(0, sy) }
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) reload()
    }

    // ------------------------------------------------------------ страницы

    private fun wallpaperPage() {
        section("Обои")
        note("Эти обои работают только внутри лаунчера. Обои телефона не используются и не меняются.")

        val box = FrameLayout(act).apply {
            background = act.roundRect(Ui.FIELD, 12)
            outlineProvider = ViewOutlineProvider.BACKGROUND
            clipToOutline = true
        }
        val mode = prefs.wallpaperMode
        when {
            mode == "image" && WallpaperStore.exists(act) -> {
                box.setBackgroundColor(prefs.wallpaperColor)
                box.addView(ImageView(act).apply {
                    scaleType = when (prefs.wallpaperScale) {
                        "fit" -> ImageView.ScaleType.FIT_CENTER
                        "center" -> ImageView.ScaleType.CENTER
                        else -> ImageView.ScaleType.CENTER_CROP
                    }
                    setImageBitmap(WallpaperStore.load(act, 700, 420))
                }, FrameLayout.LayoutParams(MATCH, MATCH))
            }
            mode == "anim" -> {
                val a = AnimatedBgView(act)
                a.style = prefs.animStyle
                box.addView(a, FrameLayout.LayoutParams(MATCH, MATCH))
                a.running = true
            }
            mode == "video" -> {
                box.setBackgroundColor(Color.BLACK)
                box.addView(act.mkText("🎞  Видео-обои выбраны", 14f).apply { gravity = Gravity.CENTER }, FrameLayout.LayoutParams(MATCH, MATCH))
            }
            mode == "color" -> box.setBackgroundColor(prefs.wallpaperColor)
            else -> box.background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt())
            )
        }
        page.addView(box, LinearLayout.LayoutParams(MATCH, dp(150)).apply { topMargin = dp(8) })

        val row = LinearLayout(act)
        row.addView(btn("Изображение…") { act.pickImage() })
        row.addView(btn("Видео…") { act.pickVideo() })
        row.addView(btn("Сбросить") {
            WallpaperStore.clear(act)
            prefs.wallpaperMode = "default"
            act.applyAll()
            reload()
        })
        val hs = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        page.addView(hs)

        label("Живые (анимированные) обои")
        val ids = listOf("aurora", "stars", "waves", "gradient")
        chips(listOf("Аврора", "Звёзды", "Волны", "Градиент"), if (mode == "anim") ids.indexOf(prefs.animStyle) else -1) {
            prefs.wallpaperMode = "anim"
            prefs.animStyle = ids[it]
            act.applyAll()
            reload()
        }
        note("Видео-обои воспроизводятся без звука по кругу и ставятся на паузу, когда лаунчер не на экране.")

        label("Как показывать изображение и видео")
        val scales = listOf("fill", "fit", "center")
        chips(listOf("Заполнить", "Вписать", "По центру"), scales.indexOf(prefs.wallpaperScale)) {
            prefs.wallpaperScale = scales[it]
            act.applyAll()
            reload()
        }

        label("Цвет фона")
        val sw = LinearLayout(act)
        for (c in swatches) {
            sw.addView(View(act).apply {
                background = act.roundRect(c, 20).also { it.setStroke(dp(2), 0x55FFFFFF) }
                setOnClickListener {
                    prefs.wallpaperColor = c
                    if (prefs.wallpaperMode != "image") prefs.wallpaperMode = "color"
                    act.applyAll()
                    reload()
                }
            }, LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(8) })
        }
        page.addView(HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(sw) })

        seek("Затемнение", 0, 80, prefs.dim, "%") { prefs.dim = it; act.applyAll() }
    }

    private fun desktopPage() {
        section("Рабочий стол")
        seek("Размер значков", 36, 96, prefs.iconSize, " dp") { prefs.iconSize = it; act.applyAll() }
        sw("Подписи под значками", null, prefs.showLabels) { prefs.showLabels = it; act.applyAll() }
        note("Чтобы добавить значок: откройте «Пуск», зажмите приложение и выберите «На рабочий стол».")
    }

    private fun taskbarPage() {
        section("Панель задач")
        seek("Высота", 40, 64, prefs.taskbarHeight, " dp") { prefs.taskbarHeight = it; act.applyAll() }
        seek("Непрозрачность", 0, 100, prefs.taskbarAlpha * 100 / 255, "%") {
            prefs.taskbarAlpha = it * 255 / 100
            act.applyAll()
        }
        sw("24-часовой формат времени", null, prefs.use24h) { prefs.use24h = it; act.applyAll() }
        sw("Мини-плеер на панели задач", "Нужен доступ к уведомлениям (вкладка «Система»).", prefs.showMiniPlayer) {
            prefs.showMiniPlayer = it
            act.applyAll()
        }
    }

    private fun gint(k: String): Int = try { Settings.Global.getInt(act.contentResolver, k) } catch (e: Exception) { 0 }

    private fun windowsPage() {
        section("Окна")
        note("Проводник, параметры, «Выполнить» и другие встроенные программы открываются в настоящих окнах: их можно двигать, менять размер, сворачивать и разворачивать.")

        label("Сторонние приложения")
        sw(
            "Открывать приложения в окне",
            "Окна для чужих приложений рисует сама система Android. Это работает только если на телефоне включён режим freeform. Иначе приложения открываются на весь экран. В меню значка есть пункт «Открыть в окне».",
            prefs.windowed
        ) { prefs.windowed = it }

        status("enable_freeform_support", gint("enable_freeform_support") == 1, null) {}
        status("force_resizable_activities", gint("force_resizable_activities") == 1, null) {}

        val granted = ContextCompat.checkSelfPermission(act, "android.permission.WRITE_SECURE_SETTINGS") ==
            PackageManager.PERMISSION_GRANTED
        status("Разрешение WRITE_SECURE_SETTINGS", granted, null) {}
        page.addView(btn("Включить режим окон") { enableFreeform() })

        label("Разделённый экран через специальные возможности")
        note("Служба специальных возможностей не может менять размер и положение чужих окон, у Android для этого нет такого API. Зато она умеет включать разделённый экран: два приложения рядом. Откройте приложение, нажмите кнопку ниже (или Win+← / Win+→), затем выберите второе приложение в лаунчере.")
        status("Служба специальных возможностей", a11yOn(), "Включить") {
            act.launchIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        page.addView(btn("Разделить экран") { Commands.run(act, "split") })

        label("Как выдать разрешение (один раз)")
        note("Разрешение отмечается на вкладке «Разрешения».\n1) Включите «Отладку по Wi-Fi» в параметрах разработчика.\n2) В Termux: pkg install android-tools\n3) adb pair ADDR:PORT (код из окна отладки), затем adb connect ADDR:PORT\n4) Выполните команду ниже и перезагрузите телефон.")
        val cmd = "adb shell pm grant " + act.packageName + " android.permission.WRITE_SECURE_SETTINGS"
        note(cmd)
        page.addView(btn("Скопировать команду") {
            val cm = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cmd", cmd))
            act.toast("Скопировано")
        })
        note("Также в параметрах разработчика можно вручную включить «Окна произвольной формы» и «Изменение размера в многооконном режиме». Некоторые прошивки не поддерживают freeform совсем.")
    }

    private fun enableFreeform() {
        if (ContextCompat.checkSelfPermission(act, "android.permission.WRITE_SECURE_SETTINGS") != PackageManager.PERMISSION_GRANTED) {
            act.toast("Сначала выдайте разрешение командой ниже")
            return
        }
        try {
            Settings.Global.putInt(act.contentResolver, "enable_freeform_support", 1)
            Settings.Global.putInt(act.contentResolver, "force_resizable_activities", 1)
            Settings.Global.putInt(act.contentResolver, "freeform_window_management", 1)
            act.toast("Готово. Перезагрузите телефон")
            reload()
        } catch (e: Exception) {
            act.toast("Не удалось: " + (e.message ?: ""))
        }
    }

    private fun keysPage() {
        section("Клавиши и мышь")
        sw("Горячие клавиши", "Работают, пока лаунчер на экране. Чтобы они работали и в других приложениях, включите службу специальных возможностей.", prefs.shortcutsOn) {
            prefs.shortcutsOn = it
        }
        status("Служба специальных возможностей", a11yOn(), "Включить") {
            act.launchIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        note("Служба нужна только для кнопки Win и сочетаний, блокировки и скриншота. Содержимое экрана она не читает.")

        label("Сочетания клавиш")
        note(
            "Win — меню «Пуск»\n" +
                "Win+D — рабочий стол\n" +
                "Win+E — проводник\n" +
                "Win+I — параметры\n" +
                "Win+R — выполнить\n" +
                "Win+S или Win+Q — поиск\n" +
                "Win+A — быстрые настройки\n" +
                "Win+N — уведомления\n" +
                "Win+L — блокировка (Android 9+)\n" +
                "Win+Tab, Ctrl+Shift+Esc — недавние приложения\n" +
                "Win+M — свернуть все окна\n" +
                "Win+↑ / ↓ — развернуть / свернуть окно\n" +
                "Win+← / → — прижать окно влево / вправо (в чужом приложении: разделить экран)\n" +
                "Win+1…9 — приложения на панели задач\n" +
                "Win+Shift+S, PrintScreen — скриншот (Android 9+)\n" +
                "Alt+F4 — закрыть окно\n" +
                "Alt+Tab — переключить окно\n" +
                "Esc — закрыть меню"
        )
        label("Мышь")
        note("Правая кнопка на рабочем столе или значке — контекстное меню.\nДвойной щелчок по заголовку окна — развернуть или восстановить.\nПеретаскивание окна к верхнему краю — развернуть, к боковому — прижать.")
    }

    private fun a11yOn(): Boolean {
        val s = Settings.Secure.getString(act.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.contains(act.packageName + "/")
    }

    private fun systemPage() {
        section("Экран")
        sw("Скрывать строку состояния", "Её можно вытянуть свайпом от верхнего края.", prefs.hideStatusBar) { prefs.hideStatusBar = it; act.applyAll() }
        sw("Скрывать панель навигации", "Свайп от нижнего или бокового края показывает её на секунду.", prefs.hideNav) { prefs.hideNav = it; act.applyAll() }
        sw("Только альбомная ориентация", null, prefs.landscapeOnly) { prefs.landscapeOnly = it; act.applyAll() }
        note("Лаунчер рисуется на весь экран, включая область вокруг выреза под камеру.")

        section("Уведомления")
        sw(
            "Убирать уведомления из шторки",
            "Сообщения не показываются поверх рабочего стола, а собираются в центре уведомлений (колокольчик на панели задач). Звонки, будильники и процессы не затрагиваются.",
            prefs.hideBanners
        ) { prefs.hideBanners = it }
        note("Доступ к уведомлениям выдаётся на вкладке «Разрешения».")

        section("Лаунчер")
        page.addView(btn("Сделать лаунчером по умолчанию") { act.launchIntent(Intent(Settings.ACTION_HOME_SETTINGS)) })
    }

    // ------------------------------------------------------------ разрешения

    private fun hasSecure(): Boolean =
        ContextCompat.checkSelfPermission(act, "android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    private fun isDefaultHome(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val ri = act.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        return ri?.activityInfo?.packageName == act.packageName
    }

    private fun batteryOk(): Boolean = try {
        (act.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(act.packageName)
    } catch (e: Exception) {
        false
    }

    private class Perm(val name: String, val why: String, val ok: Boolean, val action: String, val onClick: () -> Unit)

    private fun permissionsPage() {
        val pkgUri = android.net.Uri.parse("package:" + act.packageName)
        val files = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(act, android.Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED

        val list = listOf(
            Perm("Лаунчер по умолчанию", "Чтобы кнопка «Домой» открывала этот рабочий стол.", isDefaultHome(), "Выбрать") {
                act.launchIntent(Intent(Settings.ACTION_HOME_SETTINGS))
            },
            Perm("Доступ ко всем файлам", "Нужен проводнику.", files, "Выдать") {
                if (Build.VERSION.SDK_INT >= 30) {
                    act.launchIntent(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri))
                } else {
                    androidx.core.app.ActivityCompat.requestPermissions(
                        act,
                        arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE),
                        1
                    )
                }
            },
            Perm(
                "Доступ к уведомлениям", "Центр уведомлений и мини-плеер на панели задач.",
                NotificationManagerCompat.getEnabledListenerPackages(act).contains(act.packageName), "Включить"
            ) { act.launchIntent(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            Perm("Специальные возможности", "Кнопка Win и сочетания клавиш в любых приложениях, блокировка, скриншот, разделение экрана.", a11yOn(), "Включить") {
                act.launchIntent(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            Perm("Изменение системных настроек", "Яркость и автоповорот в быстрых настройках.", Settings.System.canWrite(act), "Выдать") {
                act.launchIntent(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkgUri))
            },
            Perm("Без ограничений батареи", "Чтобы Android не выключал службы уведомлений и клавиш.", batteryOk(), "Разрешить") {
                act.launchIntent(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri))
            },
            Perm("Режим окон (WRITE_SECURE_SETTINGS)", "Нужен только для включения freeform-окон. Выдаётся один раз через adb.", hasSecure(), "Как выдать") {
                showPage(3)
            }
        )

        section("Разрешения")
        val done = list.count { it.ok }
        note("Выдано: $done из ${list.size}. После возврата из настроек список обновится сам.")

        for (p in list) {
            val card = LinearLayout(act).apply {
                orientation = VERTICAL
                background = act.roundRect(Ui.FIELD, 10)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            card.addView(act.mkText((if (p.ok) "✅  " else "❌  ") + p.name, 13.5f, Ui.TEXT, true))
            card.addView(act.mkText(p.why, 12f, Ui.MUTED), LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(2) })
            if (!p.ok) {
                card.addView(act.pill(p.action, p.onClick), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(8) })
            }
            page.addView(card, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        }

        section("Если переключатель серый")
        note("На Android 13 и новее приложения, установленные не из магазина, не могут получить доступ к уведомлениям и специальным возможностям, пока не разрешены ограниченные настройки.\nОткройте «О приложении» ниже, нажмите ⋮ в правом верхнем углу и выберите «Разрешить ограниченные настройки». Потом повторите выдачу разрешения.")
        page.addView(btn("Открыть «О приложении»") {
            act.launchIntent(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri))
        })
    }

    private fun aboutPage() {
        section("О программе")
        note("Мой рабочий стол 2.0\nЛаунчер в стиле Windows для Android: окна, проводник с ZIP, меню «Пуск», центр уведомлений, мини-плеер, горячие клавиши, живые обои.")
    }

    // ------------------------------------------------------------ элементы

    private fun section(t: String) {
        page.addView(act.mkText(t, 16f, 0xFF7FB2FF.toInt(), true), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(14) })
    }

    private fun label(t: String) {
        page.addView(act.mkText(t, 13.5f), LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(16) })
    }

    private fun note(t: String) {
        page.addView(act.mkText(t, 12f, Ui.MUTED).apply { setTextIsSelectable(true) }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
    }

    private fun btn(t: String, onClick: () -> Unit): TextView {
        val b = act.pill(t, onClick)
        b.layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(10); rightMargin = dp(8) }
        return b
    }

    private fun sw(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
        val s = SwitchCompat(act).apply {
            text = title
            isChecked = checked
            textSize = 14f
            setTextColor(Color.WHITE)
            setOnCheckedChangeListener { _, c -> onChange(c) }
        }
        page.addView(s, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        if (desc != null) note(desc)
    }

    private fun status(name: String, ok: Boolean, action: String?, onClick: () -> Unit) {
        val row = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(act.mkText((if (ok) "✅  " else "❌  ") + name, 13f), LinearLayout.LayoutParams(0, WRAP, 1f))
        if (!ok && action != null) row.addView(act.pill(action, onClick))
        page.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
    }

    private fun chips(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
        val row = LinearLayout(act)
        items.forEachIndexed { i, s ->
            row.addView(
                act.mkText(s, 13f, Color.WHITE, i == selected).apply {
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    background = act.roundRect(if (i == selected) Ui.ACCENT else Ui.FIELD, 16)
                    setOnClickListener { onSelect(i) }
                },
                LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) }
            )
        }
        page.addView(HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false; addView(row) },
            LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
    }

    private fun seek(title: String, min: Int, max: Int, value: Int, unit: String, onChange: (Int) -> Unit) {
        val tv = act.mkText("$title: $value$unit", 13.5f)
        page.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(16) })
        val sb = SeekBar(act).apply {
            this.max = max - min
            progress = value - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    tv.text = "$title: ${p + min}$unit"
                    if (fromUser) onChange(p + min)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        page.addView(sb, LinearLayout.LayoutParams(MATCH, WRAP))
    }
}

/** Окно «Выполнить» (Win+R). */
class RunView(private val act: MainActivity) : LinearLayout(act) {
    var onDone: (() -> Unit)? = null
    private val input = EditText(act)

    init {
        orientation = VERTICAL
        setBackgroundColor(Ui.SURFACE)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        addView(act.mkText("Введите название приложения, адрес сайта или команду (explorer, settings):", 12.5f, Ui.MUTED))
        input.setTextColor(Color.WHITE)
        input.textSize = 14f
        input.isSingleLine = true
        input.hint = "Например: Chrome или example.com"
        input.setHintTextColor(0x66FFFFFF)
        input.imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
        input.setOnEditorActionListener { _, _, _ -> go(); true }
        addView(input, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        val row = LinearLayout(act).apply { gravity = Gravity.END }
        row.addView(act.pill("Отмена") { onDone?.invoke() })
        row.addView(act.pill("OK") { go() }, LinearLayout.LayoutParams(WRAP, WRAP).apply { leftMargin = dp(8) })
        addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        post { input.requestFocus() }
    }

    private fun go() {
        val t = input.text.toString()
        onDone?.invoke()
        act.runText(t)
    }
}
