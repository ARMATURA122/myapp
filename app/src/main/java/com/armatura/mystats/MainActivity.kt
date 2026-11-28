package com.armatura.mystats

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private var resumes by mutableIntStateOf(0)
    override fun onResume() {
        super.onResume()
        resumes++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("s", MODE_PRIVATE)
        setContent {
            var tab by remember { mutableIntStateOf(0) }
            var key by remember { mutableStateOf(prefs.getString("gemini", "")!!) }
            var input by remember { mutableStateOf("") }
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf("") }
            val chat = remember { mutableStateListOf<Pair<String, String>>() }
            val info = remember(resumes, tab) { deviceInfo(this) }
            val apps = remember(resumes, tab) { usage(this) }

            fun send(text: String) {
                chat.add("user" to text)
                busy = true
                error = ""
                val history = chat.toList()
                val data = info.joinToString("\n") { "${it.first}: ${it.second}" } +
                    "\nСегодня: " + apps.take(8).joinToString { "${it.first} ${time(it.second)}" }
                thread {
                    val result = runCatching { ask(key, data, history) }
                    runOnUiThread {
                        result.onSuccess { chat.add("assistant" to it) }
                            .onFailure { chat.removeAt(chat.lastIndex); error = it.message ?: "Нет сети" }
                        busy = false
                    }
                }
            }

            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding()) {
                        TabRow(tab) {
                            listOf("Телефон", "Время", "Тайлер").forEachIndexed { i, n ->
                                Tab(tab == i, { tab = i }, text = { Text(n) })
                            }
                        }
                        key(tab) {
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (tab == 0) {
                                    info.forEach { Text(it.first, style = MaterialTheme.typography.labelMedium); Text(it.second) }
                                    Button(onClick = {
                                        AppWidgetManager.getInstance(this@MainActivity).requestPinAppWidget(
                                            ComponentName(this@MainActivity, StatsWidget::class.java), null, null)
                                    }) { Text("Добавить виджет") }
                                }
                                if (tab == 1) {
                                    Text("Сегодня: " + time(apps.sumOf { it.second }),
                                        style = MaterialTheme.typography.headlineSmall)
                                    Button(onClick = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                                        Text("Дать доступ к статистике")
                                    }
                                    apps.forEach { Text("${it.first}: ${time(it.second)}") }
                                }
                                if (tab == 2) {
                                    OutlinedTextField(key, { key = it; prefs.edit().putString("gemini", it).apply() },
                                        label = { Text("API-ключ Gemini") },
                                        visualTransformation = PasswordVisualTransformation())
                                    chat.forEach { Text((if (it.first == "user") "Ты: " else "Тайлер: ") + it.second) }
                                    val last = chat.lastOrNull()
                                    val cmd = if (last?.first == "assistant")
                                        last.second.lines().lastOrNull { it.startsWith("CMD:") }?.removePrefix("CMD:")?.trim()
                                    else null
                                    if (cmd != null && !busy) Button(onClick = {
                                        busy = true
                                        thread {
                                            val out = runCatching { shell(cmd) }.getOrElse { it.toString() }
                                            runOnUiThread { send("Результат команды:\n$out") }
                                        }
                                    }) { Text("Выполнить: $cmd") }
                                    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                                    OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(),
                                        label = { Text("Сообщение") })
                                    Button(onClick = { send(input); input = "" },
                                        enabled = !busy && input.isNotBlank() && key.isNotBlank()) {
                                        Text(if (busy) "Думает…" else "Отправить")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
