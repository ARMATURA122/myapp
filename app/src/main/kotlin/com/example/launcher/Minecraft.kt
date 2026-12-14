package com.example.launcher

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

data class VersionInfo(val id: String, val type: String, val url: String, val time: String)

object Minecraft {
    fun versions(): List<VersionInfo> {
        val j = JSONObject(Net.getString("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
        val a = j.getJSONArray("versions")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            VersionInfo(o.getString("id"), o.getString("type"), o.getString("url"), o.optString("releaseTime"))
        }
    }

    private fun allowed(lib: JSONObject): Boolean {
        val rules = lib.optJSONArray("rules") ?: return true
        var ok = false
        for (i in 0 until rules.length()) {
            val r = rules.getJSONObject(i)
            val os = r.optJSONObject("os")
            if (os == null || os.optString("name") == "linux") ok = r.getString("action") == "allow"
        }
        return ok
    }

    private fun artifacts(j: JSONObject): List<JSONObject> {
        val libs: JSONArray = j.optJSONArray("libraries") ?: return emptyList()
        val out = ArrayList<JSONObject>()
        for (i in 0 until libs.length()) {
            val lib = libs.getJSONObject(i)
            if (!allowed(lib)) continue
            val art = lib.optJSONObject("downloads")?.optJSONObject("artifact") ?: continue
            out.add(art)
        }
        return out
    }

    /** Качает клиент, библиотеки и ассеты параллельно с проверкой SHA-1. */
    fun download(root: File, v: VersionInfo, onProgress: (Int, Int) -> Unit) {
        val vdir = File(root, "versions/${v.id}")
        val vjson = File(vdir, "${v.id}.json")
        Net.retry { Net.download(v.url, vjson) }
        val j = JSONObject(vjson.readText())

        val tasks = ArrayList<Triple<String, File, String?>>()
        val client = j.getJSONObject("downloads").getJSONObject("client")
        tasks.add(Triple(client.getString("url"), File(vdir, "${v.id}.jar"), client.getString("sha1")))
        for (a in artifacts(j)) {
            tasks.add(Triple(a.getString("url"), File(root, "libraries/${a.getString("path")}"), a.getString("sha1")))
        }

        val ai = j.getJSONObject("assetIndex")
        val idx = File(root, "assets/indexes/${ai.getString("id")}.json")
        Net.retry { Net.download(ai.getString("url"), idx, ai.getString("sha1")) }
        val objs = JSONObject(idx.readText()).getJSONObject("objects")
        for (k in objs.keys()) {
            val h = objs.getJSONObject(k).getString("hash")
            val p = h.substring(0, 2) + "/" + h
            tasks.add(Triple("https://resources.download.minecraft.net/$p", File(root, "assets/objects/$p"), h))
        }

        val done = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(8)
        try {
            val futures = tasks.map { t ->
                pool.submit(Runnable {
                    Net.retry { Net.download(t.first, t.second, t.third) }
                    onProgress(done.incrementAndGet(), tasks.size)
                })
            }
            futures.forEach { it.get() }
        } finally {
            pool.shutdownNow()
        }
    }

    /** Собирает команду запуска. Сам запуск JVM делает ядро (Pojav) — этап 2б. */
    fun buildCommand(root: File, id: String, nick: String, uuid: String, ramMb: Int, extraJvm: String): List<String> {
        val j = JSONObject(File(root, "versions/$id/$id.json").readText())
        val cp = artifacts(j).map { File(root, "libraries/${it.getString("path")}").path } +
                File(root, "versions/$id/$id.jar").path
        val vars = mapOf(
            "auth_player_name" to nick, "version_name" to id,
            "game_directory" to root.path, "assets_root" to File(root, "assets").path,
            "assets_index_name" to j.getJSONObject("assetIndex").getString("id"),
            "auth_uuid" to uuid, "auth_access_token" to "0", "user_type" to "legacy",
            "version_type" to j.optString("type", "release"), "user_properties" to "{}",
            "clientid" to "", "auth_xuid" to ""
        )
        val re = Regex("""\$\{(\w+)\}""")
        fun sub(s: String) = re.replace(s) { vars[it.groupValues[1]] ?: "" }

        val game = ArrayList<String>()
        val args = j.optJSONObject("arguments")
        if (args != null) {
            val arr = args.getJSONArray("game")
            for (i in 0 until arr.length()) {
                val e = arr.get(i)
                if (e is String) game.add(sub(e))
            }
        } else {
            game.addAll(j.optString("minecraftArguments").split(" ").filter { it.isNotBlank() }.map { sub(it) })
        }

        val cmd = ArrayList<String>()
        cmd.add("java")
        cmd.add("-Xmx${ramMb}M")
        cmd.add("-Xms${ramMb / 2}M")
        cmd.addAll(extraJvm.split(" ").filter { it.isNotBlank() })
        cmd.add("-cp")
        cmd.add(cp.joinToString(":"))
        cmd.add(j.getString("mainClass"))
        cmd.addAll(game)
        return cmd
    }
}
