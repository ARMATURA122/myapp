@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.launcher

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

const val PAGE = 20
val GRASS = Color(0xFF5D8F3A)

class GameState(private val store: Store) {
    var versions by mutableStateOf<List<VersionInfo>>(emptyList())
    var version by mutableStateOf(store.version)
    var nick by mutableStateOf(store.selected)
    var status by mutableStateOf("")
    var progress by mutableStateOf(0f)
    var busy by mutableStateOf(false)
    var command by mutableStateOf("")
    fun select(id: String) { version = id; store.version = id }
}

suspend fun loadVersions(g: GameState) {
    g.status = try {
        g.versions = withContext(Dispatchers.IO) { Minecraft.versions() }
        ""
    } catch (e: Exception) { "Нет сети: ${e.message}" }
}

suspend fun prepareGame(ctx: Context, g: GameState, store: Store) {
    val v = g.versions.firstOrNull { it.id == g.version }
    if (v == null) { g.status = "Сначала выбери версию"; return }
    if (g.busy) return
    g.busy = true; g.progress = 0f; g.status = "Загрузка ${v.id}..."
    try {
        val root = gameDir(ctx)
        withContext(Dispatchers.IO) {
            Minecraft.download(root, v) { d, t -> g.progress = d / t.toFloat() }
        }
        val acc = Account(g.nick.ifEmpty { "Player" })
        g.command = Minecraft.buildCommand(root, v.id, acc.nick, acc.uuid, store.ramMb, store.jvmArgs).joinToString(" ")
        g.status = "Файлы ${v.id} готовы. Для запуска игры нужно ядро (этап 2б)."
    } catch (e: Exception) { g.status = "Ошибка: ${e.message}" }
    g.busy = false
}

fun fmt(n: Int): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
    n >= 1000 -> "%.1fK".format(n / 1000.0)
    else -> "$n"
}

// ---------- правая панель (как в FCL) ----------
@Composable
fun RightPanel(modifier: Modifier, g: GameState, onAccount: () -> Unit, onSettings: () -> Unit, onLaunch: () -> Unit) {
    val main = MaterialTheme.colorScheme.primary
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(8.dp)).background(main).clickable { onAccount() },
            contentAlignment = Alignment.Center
        ) {
            Text(g.nick.take(1).uppercase().ifEmpty { "?" },
                style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.height(8.dp))
        Text(if (g.nick.isEmpty()) "Нет аккаунта" else g.nick, style = MaterialTheme.typography.titleLarge, color = main)
        Text("Оффлайн аккаунт", style = MaterialTheme.typography.bodySmall, color = main)
        Spacer(Modifier.weight(1f))
        if (g.busy) LinearProgressIndicator(progress = { g.progress }, modifier = Modifier.fillMaxWidth())
        if (g.status.isNotEmpty()) Text(g.status, style = MaterialTheme.typography.bodySmall, maxLines = 4)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(GRASS))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(if (g.version.isEmpty()) "Версия не выбрана" else g.version,
                    style = MaterialTheme.typography.titleSmall, color = main)
                Text("Vanilla", style = MaterialTheme.typography.bodySmall, color = main)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Настройки", tint = main) }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onLaunch, enabled = !g.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Запустить")
        }
    }
}

// ---------- главная ----------
@Composable
fun HomeScreen(g: GameState, showLaunch: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { Store(ctx) }
    var ram by remember { mutableStateOf(ramInfo(ctx)) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { ram = ramInfo(ctx); delay(1000) } }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Аккаунт: ${if (g.nick.isEmpty()) "не выбран" else g.nick}", style = MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("RAM занято: ${ram.first} МБ")
                Text("RAM свободно: ${ram.second} МБ")
                Text("Всего: ${ram.third} МБ")
                Text("FPS: появится вместе с запуском игры")
            }
        }
        if (showLaunch) {
            Box {
                OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (g.version.isEmpty()) "Выбрать версию" else "Версия: ${g.version}")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    g.versions.filter { it.type == "release" }.forEach { v ->
                        DropdownMenuItem(text = { Text(v.id) }, onClick = { g.select(v.id); menu = false })
                    }
                }
            }
            Button(onClick = { scope.launch { prepareGame(ctx, g, store) } },
                enabled = !g.busy && g.version.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Запустить") }
        }
        if (g.busy) LinearProgressIndicator(progress = { g.progress }, modifier = Modifier.fillMaxWidth())
        if (g.status.isNotEmpty()) Text(g.status)
        if (g.command.isNotEmpty()) {
            Text("Команда запуска:", style = MaterialTheme.typography.labelLarge)
            SelectionContainer { Text(g.command, maxLines = 8, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

// ---------- загрузки: вкладки как в FCL ----------
@Composable
fun DownloadsScreen(store: Store, g: GameState, wide: Boolean) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Версии", "Модпаки", "Моды", "Ресурспаки", "Миры", "Шейдеры")
    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
            tabs.forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> VersionsTab(store, g)
            1 -> BrowseTab(store, ProjType.MODPACK, wide)
            2 -> BrowseTab(store, ProjType.MOD, wide)
            3 -> BrowseTab(store, ProjType.RESOURCE, wide)
            4 -> WorldsTab()
            else -> BrowseTab(store, ProjType.SHADER, wide)
        }
    }
}

@Composable
fun VersionsTab(store: Store, g: GameState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rel by remember { mutableStateOf(true) }
    var snap by remember { mutableStateOf(false) }
    var old by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    val list = g.versions.filter {
        (rel && it.type == "release") || (snap && it.type == "snapshot") ||
                (old && (it.type == "old_beta" || it.type == "old_alpha"))
    }.filter { q.isBlank() || it.id.contains(q, true) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(rel, { rel = it }); Text("Релиз")
            Checkbox(snap, { snap = it }); Text("Снапшот")
            Checkbox(old, { old = it }); Text("Старые бета/альфа")
        }
        OutlinedTextField(q, { q = it }, label = { Text("Поиск") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (g.busy) LinearProgressIndicator(progress = { g.progress }, modifier = Modifier.fillMaxWidth())
        if (g.versions.isEmpty() && g.status.isNotEmpty()) Text(g.status)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list, key = { it.id }) { v ->
                val sel = g.version == v.id
                Card(
                    Modifier.fillMaxWidth().clickable { g.select(v.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(GRASS))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(v.id, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(8.dp))
                                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
                                    Text(when (v.type) {
                                        "release" -> "Релиз"; "snapshot" -> "Снапшот"; else -> "Старая"
                                    }, Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text(v.time.take(10), style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = { g.select(v.id); scope.launch { prepareGame(ctx, g, store) } },
                            enabled = !g.busy
                        ) { Text("Скачать") }
                    }
                }
            }
        }
    }
}

@Composable
fun WorldsTab() {
    val ctx = LocalContext.current
    val worlds = File(gameDir(ctx), "saves").listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted() ?: emptyList()
    if (worlds.isEmpty()) {
        Text("Миров пока нет. Они появятся после первого запуска игры.")
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(worlds) { w -> Card(Modifier.fillMaxWidth()) { Text(w, Modifier.padding(14.dp)) } }
        }
    }
}

// ---------- моды / модпаки / ресурспаки / шейдеры ----------
@Composable
fun BrowseTab(store: Store, type: ProjType, wide: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var mc by remember { mutableStateOf(store.version) }
    var loader by remember { mutableStateOf(store.loader) }
    var page by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }
    var mods by remember { mutableStateOf<List<Mod>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    val pages = maxOf(1, (total + PAGE - 1) / PAGE)
    val scroll = rememberScrollState()

    fun search(p: Int) {
        if (mc.isBlank()) { status = "Укажи версию игры"; return }
        scope.launch {
            status = "Поиск..."
            status = try {
                val r = withContext(Dispatchers.IO) { Modrinth.search(query, mc, loader, type, p * PAGE) }
                mods = r.mods; total = r.total; page = p
                if (r.mods.isEmpty()) "Ничего не найдено" else ""
            } catch (e: Exception) { "Ошибка: ${e.message}" }
        }
    }

    val filters: @Composable (Modifier) -> Unit = { m ->
        Column(m.then(if (wide) Modifier.verticalScroll(scroll) else Modifier),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(query, { query = it }, label = { Text("Название") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(mc, { mc = it }, label = { Text("Версия игры") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (type == ProjType.MOD || type == ProjType.MODPACK) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("fabric", "forge", "neoforge", "quilt").forEach {
                        FilterChip(loader == it, { loader = it; store.loader = it }, label = { Text(it) })
                    }
                }
            }
            Text("Источник: Modrinth", style = MaterialTheme.typography.labelMedium)
            Button(onClick = { search(0) }, modifier = Modifier.fillMaxWidth()) { Text("Поиск") }
        }
    }

    val results: @Composable (Modifier) -> Unit = { m ->
        Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${page + 1} / $pages", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { if (page > 0) search(page - 1) }) { Text("Назад") }
                TextButton(onClick = { if (page + 1 < pages) search(page + 1) }) { Text("Вперёд") }
                TextButton(onClick = { search(0) }) { Text("Начало") }
                TextButton(onClick = { search(pages - 1) }) { Text("Конец") }
            }
            if (status.isNotEmpty()) Text(status)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(mods, key = { it.id }) { mod ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RemoteIcon(mod.icon, 56.dp)
                            Column(Modifier.weight(1f)) {
                                Text(mod.title, style = MaterialTheme.typography.titleSmall)
                                Text(mod.tags.take(3).joinToString(" · ") + "  |  Modrinth",
                                    style = MaterialTheme.typography.labelSmall)
                                Text("${fmt(mod.downloads)} загрузок · ${mod.author}",
                                    style = MaterialTheme.typography.labelSmall)
                                Text(mod.desc, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = {
                                    scope.launch {
                                        status = "Установка ${mod.title}..."
                                        status = try {
                                            val name = withContext(Dispatchers.IO) {
                                                Modrinth.install(mod.id, mc, loader, type, gameDir(ctx))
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
    }

    if (wide) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            filters(Modifier.weight(0.4f).fillMaxHeight())
            results(Modifier.weight(0.6f).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filters(Modifier.fillMaxWidth())
            results(Modifier.weight(1f).fillMaxWidth())
        }
    }
}

object IconCache { val map = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>() }

@Composable
fun RemoteIcon(url: String?, size: Dp) {
    var bmp by remember(url) { mutableStateOf<ImageBitmap?>(if (url == null) null else IconCache.map[url]) }
    LaunchedEffect(url) {
        if (url != null && bmp == null) {
            bmp = withContext(Dispatchers.IO) {
                try {
                    val b = Net.getBytes(url)
                    val o = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(b, 0, b.size, o)?.asImageBitmap()?.also { IconCache.map[url] = it }
                } catch (e: Exception) { null }
            }
        }
    }
    val m = Modifier.size(size).clip(RoundedCornerShape(8.dp))
    val img = bmp
    if (img != null) Image(img, null, m) else Box(m.background(MaterialTheme.colorScheme.surfaceVariant))
}
