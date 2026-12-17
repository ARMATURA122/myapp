package com.apklab.app

import android.content.Context
import java.io.File

class Prefs(ctx: Context) {
    private val p = ctx.getSharedPreferences("apklab", Context.MODE_PRIVATE)

    var outTree: String?
        get() = p.getString("tree", null)
        set(v) = p.edit().putString("tree", v).apply()

    var useTree: Boolean
        get() = p.getBoolean("useTree", false)
        set(v) = p.edit().putBoolean("useTree", v).apply()

    var optManifest: Boolean
        get() = p.getBoolean("optManifest", true)
        set(v) = p.edit().putBoolean("optManifest", v).apply()

    var optSmali: Boolean
        get() = p.getBoolean("optSmali", true)
        set(v) = p.edit().putBoolean("optSmali", v).apply()
}

object Util {
    fun size(n: Long): String = when {
        n >= (1L shl 30) -> String.format("%.1f ГБ", n / 1073741824.0)
        n >= (1L shl 20) -> String.format("%.1f МБ", n / 1048576.0)
        n >= 1024 -> String.format("%.0f КБ", n / 1024.0)
        else -> "$n Б"
    }

    fun looksText(f: File): Boolean {
        val buf = ByteArray(4096)
        val n = f.inputStream().use { it.read(buf) }
        if (n <= 0) return true
        var bad = 0
        for (i in 0 until n) {
            val b = buf[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 9 || (b in 14..31)) bad++
        }
        return bad * 20 < n
    }

    fun hexDump(f: File): String {
        val buf = ByteArray(2048)
        val n = f.inputStream().use { it.read(buf) }
        if (n <= 0) return "(пустой файл)"
        val sb = StringBuilder()
        var off = 0
        while (off < n) {
            val end = minOf(off + 16, n)
            sb.append(String.format("%08x  ", off))
            for (i in off until off + 16) {
                if (i < end) sb.append(String.format("%02x ", buf[i].toInt() and 0xFF)) else sb.append("   ")
            }
            sb.append(" |")
            for (i in off until end) {
                val c = buf[i].toInt() and 0xFF
                sb.append(if (c in 32..126) c.toChar() else '.')
            }
            sb.append("|\n")
            off += 16
        }
        if (f.length() > n) sb.append("\n… показаны первые $n байт из ${f.length()}")
        return sb.toString()
    }
}
