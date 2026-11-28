package com.armatura.mystats

import android.content.pm.PackageManager
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.net.HttpURLConnection
import java.net.URL

private const val PERSONA = """Ты ИИ-ассистент в образе в духе Тайлера Дёрдена: дерзкий, ироничный, прямой,
против бессмысленного потребления и залипания в телефоне. Говори по-русски, коротко, на ты.
Не подталкивай к насилию, вреду себе или незаконному. Если человеку плохо, выйди из образа и помоги.
Чтобы управлять телефоном, добавь в конце одну строку вида CMD: <команда adb shell без слова adb>.
Пользователь сам подтверждает запуск. Не утверждай, что выполнил команду, пока не увидел результат."""

fun ask(key: String, context: String, history: List<Pair<String, String>>): String {
    fun parts(text: String) = JSONArray().put(JSONObject().put("text", text))
    val contents = JSONArray()
    history.forEach {
        val role = if (it.first == "user") "user" else "model"
        contents.put(JSONObject().put("role", role).put("parts", parts(it.second)))
    }
    val body = JSONObject()
        .put("systemInstruction", JSONObject().put("parts", parts("$PERSONA\nДанные телефона:\n$context")))
        .put("contents", contents)
    val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent"
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = "POST"
    c.doOutput = true
    c.setRequestProperty("x-goog-api-key", key)
    c.setRequestProperty("content-type", "application/json")
    c.outputStream.use { it.write(body.toString().toByteArray()) }
    if (c.responseCode != 200) error("Ошибка ${c.responseCode}: " + c.errorStream?.bufferedReader()?.readText())
    val answer = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("candidates")
        .getJSONObject(0).getJSONObject("content").getJSONArray("parts")
    return (0 until answer.length()).joinToString("") { answer.getJSONObject(it).optString("text") }
}

fun shell(command: String): String {
    if (!Shizuku.pingBinder()) return "Shizuku не запущен"
    if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
        Shizuku.requestPermission(1)
        return "Разреши доступ в Shizuku и нажми ещё раз"
    }
    val m = Shizuku::class.java.getDeclaredMethod("newProcess",
        Array<String>::class.java, Array<String>::class.java, String::class.java)
    m.isAccessible = true
    val p = m.invoke(null, arrayOf("sh", "-c", "($command) 2>&1"), null, null) as Process
    val out = p.inputStream.bufferedReader().readText()
    return "Код ${p.waitFor()}\n${out.take(2000)}"
}
