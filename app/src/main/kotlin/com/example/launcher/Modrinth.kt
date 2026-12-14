package com.example.launcher

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.zip.ZipFile

enum class ProjType(val api: String, val label: String, val dir: String) {
    MOD("mod", "Моды", "mods"),
    MODPACK("modpack", "Сборки", ""),
    SHADER("shader", "Шейдеры", "shaderpacks"),
    RESOURCE("resourcepack", "Ресурспаки", "resourcepacks")
}

data class Mod(
    val id: String, val title: String, val desc: String, val author: String,
    val downloads: Int, val icon: String?, val tags: List<String>
)

data class SearchResult(val mods: List<Mod>, val total: Int)

object Modrinth {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun usesLoader(t: ProjType) = t == ProjType.MOD || t == ProjType.MODPACK

    fun search(q: String, mc: String, loader: String, type: ProjType, offset: Int): SearchResult {
        val parts = arrayListOf("[\"project_type:${type.api}\"]", "[\"versions:$mc\"]")
        if (usesLoader(type)) parts.add("[\"categories:$loader\"]")
        val facets = "[" + parts.joinToString(",") + "]"
        val url = "https://api.modrinth.com/v2/search?query=${enc(q)}&limit=20&offset=$offset&facets=${enc(facets)}"
        val root = JSONObject(Net.getString(url))
        val hits = root.getJSONArray("hits")
        val mods = (0 until hits.length()).map {
            val o = hits.getJSONObject(it)
            val cats = o.optJSONArray("categories")
            val tags = if (cats == null) emptyList() else (0 until cats.length()).map { i -> cats.getString(i) }
            Mod(o.getString("project_id"), o.getString("title"), o.getString("description"),
                o.getString("author"), o.getInt("downloads"),
                o.optString("icon_url").ifEmpty { null }, tags)
        }
        return SearchResult(mods, root.optInt("total_hits", mods.size))
    }

    fun install(id: String, mc: String, loader: String, type: ProjType, root: File): String {
        var url = "https://api.modrinth.com/v2/project/$id/version?game_versions=${enc("[\"$mc\"]")}"
        if (usesLoader(type)) url += "&loaders=${enc("[\"$loader\"]")}"
        val vs = JSONArray(Net.getString(url))
        if (vs.length() == 0) {
            throw IllegalStateException("Нет версии под $mc" + if (usesLoader(type)) " / $loader" else "")
        }
        val files = vs.getJSONObject(0).getJSONArray("files")
        var f = files.getJSONObject(0)
        for (i in 0 until files.length()) {
            if (files.getJSONObject(i).optBoolean("primary")) f = files.getJSONObject(i)
        }
        val sha = f.optJSONObject("hashes")?.optString("sha1")
        val name = f.getString("filename")
        return if (type == ProjType.MODPACK) {
            val pack = File(root, "cache/$name")
            Net.download(f.getString("url"), pack, sha)
            installMrpack(pack, root)
        } else {
            Net.download(f.getString("url"), File(File(root, type.dir), name), sha)
            name
        }
    }

    /** Установка сборки .mrpack: файлы по ссылкам + папка overrides. */
    private fun installMrpack(pack: File, root: File): String {
        val rootPath = root.canonicalPath
        ZipFile(pack).use { z ->
            val entry = z.getEntry("modrinth.index.json") ?: throw IllegalStateException("Это не .mrpack")
            val idx = JSONObject(z.getInputStream(entry).bufferedReader().readText())
            val files = idx.getJSONArray("files")
            for (i in 0 until files.length()) {
                val f = files.getJSONObject(i)
                if (f.optJSONObject("env")?.optString("client") == "unsupported") continue
                val dest = File(root, f.getString("path"))
                if (!dest.canonicalPath.startsWith(rootPath)) continue
                val link = f.getJSONArray("downloads").getString(0)
                val sha = f.optJSONObject("hashes")?.optString("sha1")
                Net.retry { Net.download(link, dest, sha) }
            }
            val en = z.entries()
            while (en.hasMoreElements()) {
                val e = en.nextElement()
                if (e.isDirectory) continue
                for (prefix in listOf("overrides/", "client-overrides/")) {
                    if (!e.name.startsWith(prefix)) continue
                    val dest = File(root, e.name.removePrefix(prefix))
                    if (!dest.canonicalPath.startsWith(rootPath)) continue
                    dest.parentFile?.mkdirs()
                    z.getInputStream(e).use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
                }
            }
            return "сборка " + idx.optString("name")
        }
    }
}
