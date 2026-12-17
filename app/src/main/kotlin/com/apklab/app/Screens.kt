package com.apklab.app

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ViewTarget(val file: File, val line: Int)
class Hit(val file: File, val line: Int, val text: String)

private val IMG_EXT = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
private val TEXT_EXT = setOf(
    "smali", "xml", "txt", "json", "properties", "java", "kt", "html", "js", "css",
    "yml", "yaml", "cfg", "ini", "md", "mf", "version", "pro", "proto"
)

@Composable
fun ResultScreen(dir: File, notes: List<String>, onClose: () -> Unit, onExport: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var current by remember { mutableStateOf(dir) }
    var viewing by remember { mutableStateOf<ViewTarget?>(null) }

    BackHandler {
        when {
            viewing != null -> viewing = null
            tab == 0 && current != dir -> current = current.parentFile ?: dir
            else -> onClose()
        }
    }

    val v = viewing
    if (v != null) {
        FileViewer(v) { viewing = null }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, "Назад") }
            Text(dir.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 18.sp, maxLines = 1)
            TextButton(onClick = onExport) { Text("Сохранить в папку") }
        }
        TabRow(selectedTabIndex = tab) {
            listOf("Файлы", "Манифест", "Классы", "Поиск").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }
        when (tab) {
            0 -> FilesTab(dir, current, notes, { current = it }, { viewing = ViewTarget(it, 0) })
            1 -> ManifestTab(dir) { viewing = ViewTarget(it, 0) }
            2 -> ClassesTab(dir) { viewing = ViewTarget(it, 0) }
            else -> SearchTab(dir) { f, line -> viewing = ViewTarget(f, line) }
        }
    }
}

private fun emoji(f: File): String {
    if (f.isDirectory) return "📁"
    return when (f.extension.lowercase()) {
        "png", "jpg", "jpeg", "webp", "gif" -> "🖼"
        "smali" -> "🧩"
        "xml" -> "📄"
        "dex" -> "⚙"
        "so" -> "🧱"
        else -> "📃"
    }
}

@Composable
fun FilesTab(root: File, current: File, notes: List<String>, onDir: (File) -> Unit, onFile: (File) -> Unit) {
    val entries = remember(current) {
        (current.listFiles() ?: emptyArray()).sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }
    Column(Modifier.fillMaxSize()) {
        Text(
            "/" + current.relativeTo(root).path,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontFamily = FontFamily.Monospace, fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary
        )
        LazyColumn(Modifier.fillMaxSize()) {
            if (notes.isNotEmpty() && current == root) {
                item {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Предупреждения", fontWeight = FontWeight.SemiBold)
                            for (n in notes) Text(n, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            items(entries, key = { it.path }) { f ->
                Row(
                    Modifier.fillMaxWidth().clickable { if (f.isDirectory) onDir(f) else onFile(f) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(emoji(f), fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, maxLines = 1)
                        Text(
                            if (f.isDirectory) "${f.list()?.size ?: 0} элементов" else Util.size(f.length()),
                            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ManifestTab(dir: File, onOpen: (File) -> Unit) {
    val mf = File(dir, "AndroidManifest.xml")
    var info by remember { mutableStateOf<ManifestInfo?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(dir) {
        info = withContext(Dispatchers.IO) { if (mf.exists()) ManifestParser.parse(mf.readText()) else null }
        loaded = true
    }
    val m = info
    when {
        !loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        m == null -> Column(Modifier.padding(16.dp)) {
            Text("Манифест не расшифрован или отсутствует.")
            Text("Включи пункт «Расшифровать AndroidManifest.xml» при декомпиляции.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        else -> LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(m.pkg, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary)
                        Text("Версия: ${m.versionName} (${m.versionCode})")
                        Text("minSdk: ${m.minSdk.ifEmpty { "—" }}   targetSdk: ${m.targetSdk.ifEmpty { "—" }}")
                        TextButton(onClick = { onOpen(mf) }) { Text("Открыть полный XML") }
                    }
                }
            }
            for ((title, list) in listOf(
                "Разрешения" to m.permissions, "Activity" to m.activities, "Services" to m.services,
                "Receivers" to m.receivers, "Providers" to m.providers
            )) {
                if (list.isNotEmpty()) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("$title (${list.size})", fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                for (x in list) Text(
                                    x.removePrefix("android.permission."), fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ClassesTab(dir: File, onOpen: (File) -> Unit) {
    val ctx = LocalContext.current
    var classes by remember { mutableStateOf<List<String>?>(null) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(dir) { classes = withContext(Dispatchers.IO) { Decompiler.listClasses(dir) } }
    val all = classes
    if (all == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val shown = remember(all, q) { if (q.isBlank()) all else all.filter { it.contains(q, true) } }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            q, { q = it }, label = { Text("Поиск по классам") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        )
        Text(
            "Классов: ${shown.size} из ${all.size}",
            Modifier.padding(horizontal = 16.dp), fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(shown, key = { it }) { c ->
                Text(
                    c,
                    Modifier.fillMaxWidth().clickable {
                        val f = Decompiler.findSmali(dir, c)
                        if (f != null) onOpen(f)
                        else Toast.makeText(ctx, "smali-файл не найден (включено ли дизассемблирование?)", Toast.LENGTH_SHORT).show()
                    }.padding(horizontal = 16.dp, vertical = 8.dp),
                    fontFamily = FontFamily.Monospace, fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun SearchTab(dir: File, onOpen: (File, Int) -> Unit) {
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Hit>>(emptyList()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var searched by remember { mutableStateOf(false) }

    fun run() {
        if (q.isBlank()) return
        job?.cancel()
        results = emptyList()
        running = true
        searched = true
        val query = q
        job = scope.launch(Dispatchers.IO) {
            val acc = ArrayList<Hit>()
            for (f in dir.walkTopDown()) {
                if (!isActive || acc.size >= 300) break
                if (!f.isFile || f.length() > 2_000_000 || f.extension.lowercase() !in TEXT_EXT) continue
                try {
                    var n = 0
                    f.useLines { seq ->
                        for (line in seq) {
                            n++
                            if (line.contains(query, true)) {
                                acc.add(Hit(f, n, line.trim().take(160)))
                                if (acc.size >= 300) break
                            }
                        }
                    }
                } catch (e: Exception) { }
            }
            results = acc.toList()
            running = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                q, { q = it }, label = { Text("Искать по всем файлам") }, singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { run() }) { Text("Найти") }
        }
        if (running) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!running && searched) {
            Text(
                if (results.isEmpty()) "Ничего не найдено" else "Найдено: ${results.size}" + (if (results.size >= 300) " (первые 300)" else ""),
                Modifier.padding(horizontal = 16.dp), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(results) { h ->
                Column(Modifier.fillMaxWidth().clickable { onOpen(h.file, h.line) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        h.file.relativeTo(dir).path + ":" + h.line, fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary, maxLines = 1
                    )
                    Text(h.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 2)
                }
            }
        }
    }
}

private fun loadBitmap(f: File): ImageBitmap? = try {
    val o = BitmapFactory.Options()
    o.inJustDecodeBounds = true
    BitmapFactory.decodeFile(f.path, o)
    var s = 1
    while (maxOf(o.outWidth, o.outHeight) / s > 2048) s *= 2
    val o2 = BitmapFactory.Options()
    o2.inSampleSize = s
    BitmapFactory.decodeFile(f.path, o2)?.asImageBitmap()
} catch (e: Exception) {
    null
}

@Composable
fun FileViewer(t: ViewTarget, onBack: () -> Unit) {
    val f = t.file
    val scope = rememberCoroutineScope()
    var lines by remember(f) { mutableStateOf<List<String>?>(null) }
    var image by remember(f) { mutableStateOf<ImageBitmap?>(null) }
    var hex by remember(f) { mutableStateOf<String?>(null) }
    var q by remember { mutableStateOf("") }
    var hitPos by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()
    val hscroll = rememberScrollState()

    LaunchedEffect(f) {
        withContext(Dispatchers.IO) {
            if (f.extension.lowercase() in IMG_EXT) {
                image = loadBitmap(f)
            } else if (Util.looksText(f)) {
                lines = f.useLines { it.take(20000).toList() }
            } else {
                hex = Util.hexDump(f)
            }
        }
    }
    LaunchedEffect(lines) {
        val l = lines
        if (l != null && t.line > 0) listState.scrollToItem((t.line - 1).coerceIn(0, maxOf(l.size - 1, 0)))
    }

    val l = lines
    val hits = remember(l, q) {
        if (l == null || q.isBlank()) emptyList() else l.indices.filter { l[it].contains(q, true) }
    }
    val hitSet = remember(hits) { hits.toHashSet() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Назад") }
            Column(Modifier.weight(1f)) {
                Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(Util.size(f.length()), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (l != null) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    q, { q = it; hitPos = 0 }, label = { Text("Найти в файле") }, singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = {
                    if (hits.isNotEmpty()) {
                        hitPos = (hitPos + 1) % hits.size
                        scope.launch { listState.animateScrollToItem(hits[hitPos]) }
                    }
                }) { Text(if (hits.isEmpty()) "0" else "${hitPos + 1}/${hits.size} ▼") }
            }
            if (l.size >= 20000) {
                Text("Показаны первые 20000 строк", Modifier.padding(horizontal = 16.dp), fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                itemsIndexed(l) { i, line ->
                    Text(
                        (i + 1).toString().padStart(5) + "  " + line,
                        Modifier.fillMaxWidth()
                            .background(if (i in hitSet) Color(0x554FD1C5) else Color.Transparent)
                            .horizontalScroll(hscroll)
                            .padding(horizontal = 8.dp),
                        fontFamily = FontFamily.Monospace, fontSize = 12.sp, softWrap = false
                    )
                }
            }
        } else if (image != null) {
            Image(
                bitmap = image!!, contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit
            )
        } else if (hex != null) {
            Text(
                hex!!, Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(hscroll).padding(12.dp),
                fontFamily = FontFamily.Monospace, fontSize = 11.sp, softWrap = false
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
}
