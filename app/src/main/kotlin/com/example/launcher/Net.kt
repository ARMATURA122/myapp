package com.example.launcher

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object Net {
    private const val UA = "MyLauncher/0.2 (open-source)"

    private fun open(url: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", UA)
        return c
    }

    fun getString(url: String): String =
        open(url).inputStream.bufferedReader().use { it.readText() }

    fun getBytes(url: String): ByteArray = open(url).inputStream.use { it.readBytes() }

    fun fileSha1(f: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        f.inputStream().use { s ->
            val b = ByteArray(8192)
            while (true) {
                val n = s.read(b)
                if (n < 0) break
                md.update(b, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Скачивает файл; если он уже есть и хэш совпадает — пропускает (кэш). */
    fun download(url: String, dest: File, expectedSha1: String? = null) {
        if (dest.exists() && (expectedSha1.isNullOrEmpty() || fileSha1(dest).equals(expectedSha1, true))) return
        dest.parentFile?.mkdirs()
        val tmp = File(dest.path + ".part")
        open(url).inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        if (!expectedSha1.isNullOrEmpty() && !fileSha1(tmp).equals(expectedSha1, true)) {
            tmp.delete()
            throw IOException("Хэш не совпал: $url")
        }
        dest.delete()
        tmp.renameTo(dest)
    }

    fun <T> retry(times: Int = 3, block: () -> T): T {
        var last: Exception? = null
        repeat(times) {
            try { return block() } catch (e: Exception) { last = e }
        }
        throw last!!
    }
}
