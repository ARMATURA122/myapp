package com.apklab.app

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Расшифровка бинарного AndroidManifest.xml (AXML) в обычный XML. */
object Axml {
    private val UNITS = arrayOf("px", "dip", "sp", "pt", "in", "mm")
    private val MULTS = doubleArrayOf(0.00390625, 3.0517578125E-5, 1.1920928955078125E-7, 4.656612873077393E-10)

    fun decode(data: ByteArray): String {
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        if (data.size < 8 || (bb.getShort(0).toInt() and 0xFFFF) != 0x0003) {
            throw IllegalArgumentException("Это не бинарный XML")
        }
        var strings: List<String> = emptyList()
        val nsPrefix = HashMap<Int, Int>()
        val pending = ArrayList<Pair<Int, Int>>()
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        var depth = 0
        var lastStart = false

        fun s(i: Int): String = if (i >= 0 && i < strings.size) strings[i] else ""
        fun q(ns: Int, name: Int): String {
            val n = s(name)
            val p = nsPrefix[ns]
            return if (ns >= 0 && p != null && s(p).isNotEmpty()) s(p) + ":" + n else n
        }

        var pos = bb.getShort(2).toInt() and 0xFFFF
        while (pos + 8 <= data.size) {
            val type = bb.getShort(pos).toInt() and 0xFFFF
            val size = bb.getInt(pos + 4)
            if (size < 8) break
            when (type) {
                0x0001 -> strings = readStrings(bb, pos)
                0x0100 -> {
                    val prefix = bb.getInt(pos + 16)
                    val uri = bb.getInt(pos + 20)
                    nsPrefix[uri] = prefix
                    pending.add(Pair(prefix, uri))
                }
                0x0102 -> {
                    val b = pos + 16
                    val ns = bb.getInt(b)
                    val name = bb.getInt(b + 4)
                    val attrStart = bb.getShort(b + 8).toInt() and 0xFFFF
                    val attrSize = bb.getShort(b + 10).toInt() and 0xFFFF
                    val attrCount = bb.getShort(b + 12).toInt() and 0xFFFF
                    sb.append("    ".repeat(depth)).append('<').append(q(ns, name))
                    for ((prefix, uri) in pending) {
                        sb.append(" xmlns:").append(s(prefix)).append("=\"").append(esc(s(uri))).append('"')
                    }
                    pending.clear()
                    for (i in 0 until attrCount) {
                        val off = b + attrStart + i * attrSize
                        val ans = bb.getInt(off)
                        val aname = bb.getInt(off + 4)
                        val raw = bb.getInt(off + 8)
                        val dtype = bb.get(off + 15).toInt() and 0xFF
                        val adata = bb.getInt(off + 16)
                        var an = q(ans, aname)
                        if (an.isEmpty()) an = "attr_$aname"
                        sb.append(' ').append(an).append("=\"")
                            .append(esc(value(raw, dtype, adata, ::s))).append('"')
                    }
                    sb.append(">\n")
                    depth++
                    lastStart = true
                }
                0x0103 -> {
                    val ns = bb.getInt(pos + 16)
                    val name = bb.getInt(pos + 20)
                    depth = maxOf(depth - 1, 0)
                    if (lastStart) {
                        sb.setLength(sb.length - 2)
                        sb.append("/>\n")
                    } else {
                        sb.append("    ".repeat(depth)).append("</").append(q(ns, name)).append(">\n")
                    }
                    lastStart = false
                }
            }
            pos += size
        }
        return sb.toString()
    }

    private fun esc(v: String): String =
        v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun hex(v: Int) = String.format("%08x", v)

    private fun value(raw: Int, type: Int, data: Int, s: (Int) -> String): String = when (type) {
        0x03 -> if (raw >= 0) s(raw) else s(data)
        0x10 -> data.toString()
        0x11 -> "0x" + Integer.toHexString(data)
        0x12 -> if (data != 0) "true" else "false"
        0x01 -> "@0x" + hex(data)
        0x02 -> "?0x" + hex(data)
        0x04 -> java.lang.Float.intBitsToFloat(data).toString()
        0x05 -> {
            val v = (data and 0xFFFFFF00.toInt()) * MULTS[(data shr 4) and 3]
            String.format("%.2f", v) + UNITS[(data and 0xF).coerceAtMost(UNITS.size - 1)]
        }
        0x06 -> String.format("%.2f", (data and 0xFFFFFF00.toInt()) * MULTS[(data shr 4) and 3] * 100) + "%"
        else -> if (raw >= 0) s(raw) else "0x" + Integer.toHexString(data)
    }

    private fun readStrings(bb: ByteBuffer, pos: Int): List<String> {
        val count = bb.getInt(pos + 8)
        val flags = bb.getInt(pos + 16)
        val stringsStart = bb.getInt(pos + 20)
        val headerSize = bb.getShort(pos + 2).toInt() and 0xFFFF
        val utf8 = (flags and 0x100) != 0
        val table = pos + headerSize
        val out = ArrayList<String>(count)
        for (i in 0 until count) {
            var p = pos + stringsStart + bb.getInt(table + i * 4)
            if (utf8) {
                var u16 = bb.get(p).toInt() and 0xFF
                p++
                if ((u16 and 0x80) != 0) {
                    u16 = ((u16 and 0x7F) shl 8) or (bb.get(p).toInt() and 0xFF)
                    p++
                }
                var blen = bb.get(p).toInt() and 0xFF
                p++
                if ((blen and 0x80) != 0) {
                    blen = ((blen and 0x7F) shl 8) or (bb.get(p).toInt() and 0xFF)
                    p++
                }
                val bytes = ByteArray(blen)
                for (k in 0 until blen) bytes[k] = bb.get(p + k)
                out.add(String(bytes, Charsets.UTF_8))
            } else {
                var len = bb.getShort(p).toInt() and 0xFFFF
                p += 2
                if ((len and 0x8000) != 0) {
                    len = ((len and 0x7FFF) shl 16) or (bb.getShort(p).toInt() and 0xFFFF)
                    p += 2
                }
                val sb = StringBuilder()
                for (k in 0 until len) sb.append(bb.getShort(p + k * 2).toInt().toChar())
                out.add(sb.toString())
            }
        }
        return out
    }
}
