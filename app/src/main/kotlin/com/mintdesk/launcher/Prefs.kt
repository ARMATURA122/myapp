package com.mintdesk.launcher

import android.content.Context

class Preset(val name: String, val accent: Int, val panel: Int, val dark: Boolean)

val PRESETS = listOf(
    Preset("Mint", 0xFF87CF3E.toInt(), 0x1E1E1E, true),
    Preset("Sakura", 0xFFFF8FB8.toInt(), 0x2A1A24, true),
    Preset("Ocean", 0xFF2DD4BF.toInt(), 0x0F2A2E, true),
    Preset("Purple", 0xFFB388FF.toInt(), 0x211A33, true),
    Preset("Sunset", 0xFFFF9E64.toInt(), 0x2B1D1A, true),
    Preset("Light", 0xFF3B82F6.toInt(), 0xF4F4F8, false)
)

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("desk", Context.MODE_PRIVATE)

    var wallpaper: String?
        get() = p.getString("wp", null)
        set(v) = p.edit().putString("wp", v).apply()

    var presetIdx: Int
        get() = p.getInt("preset", 0).coerceIn(0, PRESETS.size - 1)
        set(v) = p.edit().putInt("preset", v).apply()

    var alpha: Int
        get() = p.getInt("alpha", 205)
        set(v) = p.edit().putInt("alpha", v).apply()

    var radius: Int
        get() = p.getInt("radius", 16)
        set(v) = p.edit().putInt("radius", v).apply()

    var lightsLeft: Boolean
        get() = p.getBoolean("lightsLeft", true)
        set(v) = p.edit().putBoolean("lightsLeft", v).apply()

    var widgets: Boolean
        get() = p.getBoolean("widgets", true)
        set(v) = p.edit().putBoolean("widgets", v).apply()

    private fun getList(k: String, def: String): List<String> =
        p.getString(k, def)!!.split(",").filter { it.isNotBlank() }

    var dock: List<String>
        get() = getList("dock", "")
        set(v) { p.edit().putString("dock", v.joinToString(",")).apply() }

    var desk: List<String>
        get() = getList("desk", "builtin:media,builtin:monitor,builtin:settings")
        set(v) { p.edit().putString("desk", v.joinToString(",")).apply() }

    private val cur: Preset get() = PRESETS[presetIdx]
    val accent: Int get() = cur.accent
    val dark: Boolean get() = cur.dark
    val panel: Int get() = (alpha.coerceIn(60, 255) shl 24) or cur.panel
    val solid: Int get() = (0xFF shl 24) or cur.panel
    val winBg: Int get() = (0xE6 shl 24) or cur.panel
    val fg: Int get() = if (dark) 0xFFF2F2F2.toInt() else 0xFF1B1B1B.toInt()
    val hair: Int get() = if (dark) 0x40FFFFFF else 0x30000000
    val soft: Int get() = if (dark) 0x26FFFFFF else 0x14000000
}
