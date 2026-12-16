package com.mintdesk.launcher

import android.content.Context

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("desk", Context.MODE_PRIVATE)

    var wallpaper: String?
        get() = p.getString("wp", null)
        set(v) = p.edit().putString("wp", v).apply()

    var accent: Int
        get() = p.getInt("accent", 0xFF87CF3E.toInt())
        set(v) = p.edit().putInt("accent", v).apply()

    var dark: Boolean
        get() = p.getBoolean("dark", true)
        set(v) = p.edit().putBoolean("dark", v).apply()

    val bg: Int get() = if (dark) 0xF2252525.toInt() else 0xF2F4F4F4.toInt()
    val bar2: Int get() = if (dark) 0xFF333333.toInt() else 0xFFDDDDDD.toInt()
    val fg: Int get() = if (dark) 0xFFEEEEEE.toInt() else 0xFF222222.toInt()
}
