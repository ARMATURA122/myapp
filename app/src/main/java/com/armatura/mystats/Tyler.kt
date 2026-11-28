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
    val messages = JSONArray()
    history.forEach { messages.put(JSONObject().put("role", it.first).put("content", it.second)) }
    val body = JSONObject().put("model", "claude-haiku-5-5").put("max_tokens", 1000)
        .put("system", "$PERSONA\nДанные телефона:\n$context").put("messages", messages)
    val c = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
    c.requestMethod = "POST"
    c.doOutput = true
    c.setRequestProperty("x-api-key", key)
    c.setRequestProperty("anthropic-version", "2023-06-01")
    c.setRequestProperty("content-type", "application/json")
    c.outputStream.use { it.write(body.toString().toByteArray()) }
    if (c.responseCode != 200) error("Ошибка ${c.responseCode}: " + c.errorStream?.bufferedReader()?.readText())
    val parts = JSONObject(c.inputStream.bufferedReader().readText()).getJSONArray("content")
    return (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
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
