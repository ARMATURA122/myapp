package com.example.mydesktop

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext
        .getSharedPreferences("desktop_prefs", Context.MODE_PRIVATE)

    // ---- Обои ----
    /** "default" — градиент, "image" — своё изображение, "color" — однотонный фон */
    var wallpaperMode: String
        get() = sp.getString("wp_mode", "default") ?: "default"
        set(v) = sp.edit().putString("wp_mode", v).apply()

    /** "fill" — заполнить, "fit" — вписать, "center" — по центру */
    var wallpaperScale: String
        get() = sp.getString("wp_scale", "fill") ?: "fill"
        set(v) = sp.edit().putString("wp_scale", v).apply()

    var wallpaperColor: Int
        get() = sp.getInt("wp_color", 0xFF1B2735.toInt())
        set(v) = sp.edit().putInt("wp_color", v).apply()

    /** Затемнение обоев, 0..80 % */
    var dim: Int
        get() = sp.getInt("dim", 15)
        set(v) = sp.edit().putInt("dim", v).apply()

    // ---- Рабочий стол ----
    var iconSize: Int
        get() = sp.getInt("icon_size", 64)
        set(v) = sp.edit().putInt("icon_size", v).apply()

    var showLabels: Boolean
        get() = sp.getBoolean("show_labels", true)
        set(v) = sp.edit().putBoolean("show_labels", v).apply()

    // ---- Панель задач ----
    var taskbarHeight: Int
        get() = sp.getInt("tb_height", 52)
        set(v) = sp.edit().putInt("tb_height", v).apply()

    /** Непрозрачность панели задач, 0..255 */
    var taskbarAlpha: Int
        get() = sp.getInt("tb_alpha", 220)
        set(v) = sp.edit().putInt("tb_alpha", v).apply()

    var use24h: Boolean
        get() = sp.getBoolean("use_24h", true)
        set(v) = sp.edit().putBoolean("use_24h", v).apply()

    // ---- Система ----
    var windowed: Boolean
        get() = sp.getBoolean("windowed", false)
        set(v) = sp.edit().putBoolean("windowed", v).apply()

    var landscapeOnly: Boolean
        get() = sp.getBoolean("landscape_only", false)
        set(v) = sp.edit().putBoolean("landscape_only", v).apply()

    var hideStatusBar: Boolean
        get() = sp.getBoolean("hide_status", true)
        set(v) = sp.edit().putBoolean("hide_status", v).apply()

    // ---- Закреплённые приложения (ключ = ComponentName.flattenToString) ----
    var desktopPins: List<String>
        get() = getList("desktop_pins")
        set(v) = setList("desktop_pins", v)

    var taskbarPins: List<String>
        get() = getList("taskbar_pins")
        set(v) = setList("taskbar_pins", v)

    private fun getList(key: String): List<String> =
        (sp.getString(key, "") ?: "").split("|").filter { it.isNotBlank() }

    private fun setList(key: String, list: List<String>) =
        sp.edit().putString(key, list.joinToString("|")).apply()
}
