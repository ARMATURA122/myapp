package com.example.launcher

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

data class Mod(val id: String, val title: String, val desc: String, val author: String, val downloads: Int)

object Modrinth {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun search(q: String, mc: String, loader: String): List<Mod> {
        val facets = "[[\"project_type:mod\"],[\"versions:$mc\"],[\"categories:$loader\"]]"
        val url = "https://api.modrinth.com/v2/search?query=${enc(q)}&limit=20&facets=${enc(facets)}"
        val hits = JSONObject(Net.getString(url)).getJSONArray("hits")
        return (0 until hits.length()).map {
            val o = hits.getJSONObject(it)
            Mod(o.getString("project_id"), o.getString("title"), o.getString("description"),
                o.getString("author"), o.getInt("downloads"))
        }
    }

    fun install(id: String, mc: String, loader: String, modsDir: File): String {
        val url = "https://api.modrinth.com/v2/project/$id/version" +
                "?game_versions=${enc("[\"$mc\"]")}&loaders=${enc("[\"$loader\"]")}"
        val vs = JSONArray(Net.getString(url))
        if (vs.length() == 0) throw IllegalStateException("Нет версии мода под $mc / $loader")
        val files = vs.getJSONObject(0).getJSONArray("files")
        var f = files.getJSONObject(0)
        for (i in 0 until files.length()) {
            if (files.getJSONObject(i).optBoolean("primary")) f = files.getJSONObject(i)
        }
        val sha = f.optJSONObject("hashes")?.optString("sha1")
        Net.download(f.getString("url"), File(modsDir, f.getString("filename")), sha)
        return f.getString("filename")
    }
}
