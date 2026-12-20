package com.example.mydesktop

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("desktop_prefs", Context.MODE_PRIVATE)

    // ---- Обои ----
    /** default, image, color, video, anim */
    var wallpaperMode: String
        get() = sp.getString("wp_mode", "default") ?: "default"
        set(v) = sp.edit().putString("wp_mode", v).apply()

    /** fill, fit, center */
    var wallpaperScale: String
        get() = sp.getString("wp_scale", "fill") ?: "fill"
        set(v) = sp.edit().putString("wp_scale", v).apply()

    var wallpaperColor: Int
        get() = sp.getInt("wp_color", 0xFF1B2735.toInt())
        set(v) = sp.edit().putInt("wp_color", v).apply()

    /** aurora, stars, waves, gradient */
    var animStyle: String
        get() = sp.getString("anim_style", "aurora") ?: "aurora"
        set(v) = sp.edit().putString("anim_style", v).apply()

    var dim: Int
        get() = sp.getInt("dim", 10)
        set(v) = sp.edit().putInt("dim", v).apply()

    // ---- Рабочий стол ----
    var iconSize: Int
        get() = sp.getInt("icon_size", 56)
        set(v) = sp.edit().putInt("icon_size", v).apply()

    var showLabels: Boolean
        get() = sp.getBoolean("show_labels", true)
        set(v) = sp.edit().putBoolean("show_labels", v).apply()

    // ---- Панель задач ----
    var taskbarHeight: Int
        get() = sp.getInt("tb_height", 48)
        set(v) = sp.edit().putInt("tb_height", v).apply()

    var taskbarAlpha: Int
        get() = sp.getInt("tb_alpha", 225)
        set(v) = sp.edit().putInt("tb_alpha", v).apply()

    var use24h: Boolean
        get() = sp.getBoolean("use_24h", true)
        set(v) = sp.edit().putBoolean("use_24h", v).apply()

    var showMiniPlayer: Boolean
        get() = sp.getBoolean("mini_player", true)
        set(v) = sp.edit().putBoolean("mini_player", v).apply()

    // ---- Система ----
    /** Запускать сторонние приложения в окнах (нужен freeform) */
    var windowed: Boolean
        get() = sp.getBoolean("windowed", false)
        set(v) = sp.edit().putBoolean("windowed", v).apply()

    var landscapeOnly: Boolean
        get() = sp.getBoolean("landscape_only", false)
        set(v) = sp.edit().putBoolean("landscape_only", v).apply()

    var hideStatusBar: Boolean
        get() = sp.getBoolean("hide_status", true)
        set(v) = sp.edit().putBoolean("hide_status", v).apply()

    var hideNav: Boolean
        get() = sp.getBoolean("hide_nav", true)
        set(v) = sp.edit().putBoolean("hide_nav", v).apply()

    var shortcutsOn: Boolean
        get() = sp.getBoolean("shortcuts_on", true)
        set(v) = sp.edit().putBoolean("shortcuts_on", v).apply()

    /** Забирать уведомления в центр уведомлений и убирать их из шторки */
    var hideBanners: Boolean
        get() = sp.getBoolean("hide_banners", true)
        set(v) = sp.edit().putBoolean("hide_banners", v).apply()

    // ---- Закрепления ----
    var desktopPins: List<String>
        get() = getList("desktop_pins")
        set(v) = setList("desktop_pins", v)

    var taskbarPins: List<String>
        get() = getList("taskbar_pins")
        set(v) = setList("taskbar_pins", v)

    var startPins: List<String>
        get() = getList("start_pins")
        set(v) = setList("start_pins", v)

    var startPinsInit: Boolean
        get() = sp.getBoolean("start_pins_init", false)
        set(v) = sp.edit().putBoolean("start_pins_init", v).apply()

    var recents: List<String>
        get() = getList("recents")
        set(v) = setList("recents", v)

    fun addRecent(key: String) {
        val l = recents.toMutableList()
        l.remove(key)
        l.add(0, key)
        recents = l.take(8)
    }

    private fun getList(key: String): List<String> =
        (sp.getString(key, "") ?: "").split("|").filter { it.isNotBlank() }

    private fun setList(key: String, list: List<String>) =
        sp.edit().putString(key, list.joinToString("|")).apply()
}
