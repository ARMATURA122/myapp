@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.launcher

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import java.util.UUID

data class Account(val nick: String) {
    val uuid: String get() = UUID.nameUUIDFromBytes("OfflinePlayer:$nick".toByteArray()).toString()
}

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    var accounts: List<String>
        get() = p.getString("accounts", "")!!.split("\n").filter { it.isNotBlank() }
        set(v) = p.edit().putString("accounts", v.joinToString("\n")).apply()
    var selected: String
        get() = p.getString("selected", "")!!
        set(v) = p.edit().putString("selected", v).apply()
    var ramMb: Int
        get() = p.getInt("ramMb", 2048)
        set(v) = p.edit().putInt("ramMb", v).apply()
    var java: Int
        get() = p.getInt("java", 17)
        set(v) = p.edit().putInt("java", v).apply()
    var renderer: String
        get() = p.getString("renderer", "GL4ES")!!
        set(v) = p.edit().putString("renderer", v).apply()
    var version: String
        get() = p.getString("version", "")!!
        set(v) = p.edit().putString("version", v).apply()
    var loader: String
        get() = p.getString("loader", "fabric")!!
        set(v) = p.edit().putString("loader", v).apply()
    var theme: Int
        get() = p.getInt("theme", 0)
        set(v) = p.edit().putInt("theme", v).apply()
    var accent: Int
        get() = p.getInt("accent", 0xFF7C4DFF.toInt())
        set(v) = p.edit().putInt("accent", v).apply()
    var jvmArgs: String
        get() = p.getString("jvmArgs", "-XX:+UseG1GC")!!
        set(v) = p.edit().putString("jvmArgs", v).apply()
}

fun ramInfo(ctx: Context): Triple<Long, Long, Long> {
    val am = ctx.getSystemService(ActivityManager::class.java)
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    val mb = 1024L * 1024L
    return Triple((mi.totalMem - mi.availMem) / mb, mi.availMem / mb, mi.totalMem / mb)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        setContent {
            var theme by remember { mutableStateOf(store.theme) }
            var accent by remember { mutableStateOf(store.accent) }
            val a = Color(accent)
            val onA = if (a.luminance() > 0.5f) Color.Black else Color.White
            val scheme = when (theme) {
                2 -> lightColorScheme(primary = a, onPrimary = onA)
                1 -> darkColorScheme(primary = a, onPrimary = onA, background = Color.Black, surface = Color.Black)
                else -> darkColorScheme(primary = a, onPrimary = onA)
            }
            MaterialTheme(colorScheme = scheme) {
                App(store, theme, accent, { theme = it; store.theme = it }, { accent = it; store.accent = it })
            }
        }
    }
}

@Composable
fun App(store: Store, theme: Int, accent: Int, onTheme: (Int) -> Unit, onAccent: (Int) -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var accounts by remember { mutableStateOf(store.accounts) }
    var selected by remember { mutableStateOf(store.selected) }
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val navItems = listOf("Игра" to Icons.Default.Home, "Моды" to Icons.Default.Search,
        "Аккаунты" to Icons.Default.Person, "Настройки" to Icons.Default.Settings)

    val content: @Composable (Modifier) -> Unit = { m ->
        Box(m.fillMaxSize().padding(16.dp)) {
            when (tab) {
                0 -> PlayScreen(store, selected)
                1 -> ModsScreen(store)
                2 -> AccountsScreen(accounts, selected,
                    onAdd = { n -> accounts = (accounts + n).distinct(); store.accounts = accounts
                        selected = n; store.selected = n },
                    onSelect = { selected = it; store.selected = it },
                    onDelete = { n -> accounts = accounts - n; store.accounts = accounts
                        if (selected == n) { selected = accounts.firstOrNull() ?: ""; store.selected = selected } })
                else -> SettingsScreen(store, theme, accent, onTheme, onAccent)
            }
        }
    }

    if (wide) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail {
                    navItems.forEachIndexed { i, (name, icon) ->
                        NavigationRailItem(selected = tab == i, onClick = { tab = i },
                            icon = { Icon(icon, name) }, label = { Text(name) })
                    }
                }
                content(Modifier.weight(1f))
            }
        }
    } else {
        Scaffold(bottomBar = {
            NavigationBar {
                navItems.forEachIndexed { i, (name, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, name) }, label = { Text(name) })
                }
            }
        }) { pad -> content(Modifier.padding(pad)) }
    }
}

fun gameDir(ctx: Context): File = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "game")

@Composable
fun PlayScreen(store: Store, selected: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var ram by remember { mutableStateOf(ramInfo(ctx)) }
    var versions by remember { mutableStateOf<List<VersionInfo>>(emptyList()) }
    var snapshots by remember { mutableStateOf(false) }
    var version by remember { mutableStateOf(store.version) }
    var menu by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var progress by remember { mutableStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { while (true) { ram = ramInfo(ctx); delay(1000) } }
    LaunchedEffect(Unit) {
        status = try {
            versions = withContext(Dispatchers.IO) { Minecraft.versions() }
            ""
        } catch (e: Exception) { "Нет сети: ${e.message}" }
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Аккаунт: ${if (selected.isEmpty()) "не выбран" else selected}",
            style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("RAM занято: ${ram.first} МБ")
                Text("RAM свободно: ${ram.second} МБ")
                Text("Всего: ${ram.third} МБ")
                Text("FPS: появится вместе с запуском игры")
            }
        }
        Box {
            OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (version.isEmpty()) "Выбрать версию" else "Версия: $version")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                versions.filter { snapshots || it.type == "release" }.forEach { v ->
                    DropdownMenuItem(text = { Text(v.id) }, onClick = {
                        version = v.id; store.version = v.id; menu = false
                    })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(snapshots, { snapshots = it })
            Text("Показывать снапшоты")
        }
        Button(
            onClick = {
                val v = versions.firstOrNull { it.id == version } ?: return@Button
                scope.launch {
                    busy = true; progress = 0f; status = "Загрузка..."
                    try {
                        val root = gameDir(ctx)
                        withContext(Dispatchers.IO) {
                            Minecraft.download(root, v) { d, t -> progress = d / t.toFloat() }
                        }
                        val acc = Account(selected.ifEmpty { "Player" })
                        command = Minecraft.buildCommand(root, v.id, acc.nick, acc.uuid,
                            store.ramMb, store.jvmArgs).joinToString(" ")
                        status = "Готово: ${v.id}"
                    } catch (e: Exception) { status = "Ошибка: ${e.message}" }
                    busy = false
                }
            },
            enabled = !busy && version.isNotEmpty(), modifier = Modifier.fillMaxWidth()
        ) { Text("Скачать версию") }
        if (busy) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        if (status.isNotEmpty()) Text(status)
        Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text("Играть (нужно ядро Pojav — этап 2б)")
        }
        if (command.isNotEmpty()) {
            Text("Команда запуска:", style = MaterialTheme.typography.labelLarge)
            SelectionContainer { Text(command, maxLines = 8, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun ModsScreen(store: Store) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ProjType.MOD) }
    var loader by remember { mutableStateOf(store.loader) }
    var mods by remember { mutableStateOf<List<Mod>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    val mc = store.version

    fun search() {
        if (mc.isEmpty()) { status = "Сначала выбери версию на вкладке «Игра»"; return }
        scope.launch {
            status = "Поиск..."
            status = try {
                mods = withContext(Dispatchers.IO) { Modrinth.search(query, mc, loader, type) }
                if (mods.isEmpty()) "Ничего не найдено" else ""
            } catch (e: Exception) { "Ошибка: ${e.message}" }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Modrinth для ${if (mc.isEmpty()) "—" else mc}", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjType.values().forEach {
                FilterChip(type == it, { type = it; mods = emptyList() }, label = { Text(it.label) })
            }
        }
        OutlinedTextField(query, { query = it }, label = { Text("Поиск") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        if (type == ProjType.MOD || type == ProjType.MODPACK) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("fabric", "forge", "neoforge", "quilt").forEach {
                    FilterChip(loader == it, { loader = it; store.loader = it }, label = { Text(it) })
                }
            }
        }
        Button(onClick = { search() }, modifier = Modifier.fillMaxWidth()) { Text("Найти") }
        if (status.isNotEmpty()) Text(status)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(mods) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(m.title, style = MaterialTheme.typography.titleSmall)
                        Text("${m.author} • ${m.downloads} загрузок", style = MaterialTheme.typography.labelSmall)
                        Text(m.desc, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            scope.launch {
                                status = "Установка ${m.title}..."
                                status = try {
                                    val name = withContext(Dispatchers.IO) {
                                        Modrinth.install(m.id, mc, loader, type, gameDir(ctx))
                                    }
                                    "Установлено: $name"
                                } catch (e: Exception) { "Ошибка: ${e.message}" }
                            }
                        }) { Text("Установить") }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountsScreen(accounts: List<String>, selected: String,
                   onAdd: (String) -> Unit, onSelect: (String) -> Unit, onDelete: (String) -> Unit) {
    var nick by remember { mutableStateOf("") }
    val valid = Regex("^[A-Za-z0-9_]{3,16}$").matches(nick)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(nick, { nick = it }, label = { Text("Ник (3–16 символов)") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { onAdd(nick); nick = "" }, enabled = valid) { Text("Добавить локальный аккаунт") }
        LazyColumn {
            items(accounts) { n ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = n == selected, onClick = { onSelect(n) })
                    Text(n, Modifier.weight(1f))
                    IconButton(onClick = { onDelete(n) }) { Icon(Icons.Default.Delete, "Удалить") }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(store: Store, theme: Int, accent: Int, onTheme: (Int) -> Unit, onAccent: (Int) -> Unit) {
    val ctx = LocalContext.current
    var ram by remember { mutableStateOf(store.ramMb.toFloat()) }
    var java by remember { mutableStateOf(store.java) }
    var renderer by remember { mutableStateOf(store.renderer) }
    var args by remember { mutableStateOf(store.jvmArgs) }
    val palette = listOf(0xFF7C4DFF, 0xFF00BFA5, 0xFFFF5252, 0xFFFFB300, 0xFF448AFF, 0xFF69F0AE).map { it.toInt() }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Оформление", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Тёмная", "AMOLED", "Светлая").forEachIndexed { i, n ->
                FilterChip(theme == i, { onTheme(i) }, label = { Text(n) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            palette.forEach { c ->
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                    .then(if (accent == c) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape) else Modifier)
                    .clickable { onAccent(c) })
            }
        }
        Text("Игра", style = MaterialTheme.typography.titleMedium)
        Text("Выделить RAM: ${ram.toInt()} МБ")
        Slider(ram, { ram = it; store.ramMb = it.toInt() }, valueRange = 512f..8192f, steps = 14)
        Text("Java")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8, 17, 21).forEach {
                FilterChip(java == it, { java = it; store.java = it }, label = { Text("Java $it") })
            }
        }
        Text("Рендерер")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("GL4ES", "ANGLE", "MobileGlues").forEach {
                FilterChip(renderer == it, { renderer = it; store.renderer = it }, label = { Text(it) })
            }
        }
        OutlinedTextField(args, { args = it; store.jvmArgs = it },
            label = { Text("JVM-аргументы") }, modifier = Modifier.fillMaxWidth())
        Text("Управление", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { ctx.startActivity(Intent(ctx, GameActivity::class.java)) },
            modifier = Modifier.fillMaxWidth()) { Text("Проверка клавиатуры и мыши") }
    }
}
