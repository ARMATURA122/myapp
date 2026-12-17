package com.apklab.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.CancellationException

sealed class Screen {
    object Home : Screen()
    object Working : Screen()
    class Result(val dir: File, val notes: List<String>) : Screen()
}

class MainActivity : ComponentActivity() {
    private val incoming = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF4FD1C5), onPrimary = Color(0xFF00201D),
                    background = Color(0xFF0E1116), surface = Color(0xFF151A21),
                    surfaceVariant = Color(0xFF1F2630), onSurfaceVariant = Color(0xFFC5CCD6)
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Root(incoming)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i?.action == Intent.ACTION_VIEW && i.data != null) incoming.value = i.data
    }
}

@Composable
fun Root(incoming: MutableState<Uri?>) {
    val ctx = LocalContext.current
    val prefs = remember { Prefs(ctx) }
    val scope = rememberCoroutineScope()

    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf("") }
    var pickedSize by remember { mutableStateOf(0L) }
    var optManifest by remember { mutableStateOf(prefs.optManifest) }
    var optSmali by remember { mutableStateOf(prefs.optSmali) }
    var useTree by remember { mutableStateOf(prefs.useTree) }
    var tree by remember { mutableStateOf(prefs.outTree) }
    var progress by remember { mutableStateOf(Progress("", 0, 0)) }
    var job by remember { mutableStateOf<Job?>(null) }
    var projects by remember { mutableStateOf<List<File>>(emptyList()) }
    var sizes by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var tick by remember { mutableStateOf(0) }
    var toDelete by remember { mutableStateOf<File?>(null) }
    var exportDir by remember { mutableStateOf<File?>(null) }
    var exporting by remember { mutableStateOf<Progress?>(null) }

    fun setPicked(uri: Uri) {
        pickedUri = uri
        pickedName = Decompiler.displayName(ctx, uri)
        pickedSize = Decompiler.fileSize(ctx, uri)
    }

    LaunchedEffect(tick) {
        val list = withContext(Dispatchers.IO) { Decompiler.projects(ctx) }
        projects = list
        sizes = withContext(Dispatchers.IO) { list.associate { it.name to Decompiler.dirSize(it) } }
    }
    LaunchedEffect(incoming.value) {
        val u = incoming.value
        if (u != null) {
            setPicked(u)
            screen = Screen.Home
            incoming.value = null
        }
    }

    val pickApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) setPicked(uri)
    }
    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (e: Exception) { }
            tree = uri.toString()
            prefs.outTree = tree
            useTree = true
            prefs.useTree = true
        }
    }
    val exportTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val dir = exportDir
        if (uri != null && dir != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (e: Exception) { }
            scope.launch {
                exporting = Progress("Копирование файлов", 0, 1)
                try {
                    withContext(Dispatchers.IO) {
                        SafWriter(ctx, uri).copyTree(dir, dir.name) { d, t -> exporting = Progress("Копирование файлов", d, t) }
                    }
                    Toast.makeText(ctx, "Готово: файлы сохранены", Toast.LENGTH_LONG).show()
                } catch (e: Throwable) {
                    Toast.makeText(ctx, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                }
                exporting = null
            }
        }
    }

    fun start() {
        val uri = pickedUri ?: return
        val treeUri = tree
        screen = Screen.Working
        progress = Progress("Копирование APK", 0, 0)
        job = scope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    val apk = Decompiler.copyInput(ctx, uri)
                    val r = Decompiler.run(
                        ctx, apk, Decompiler.safeName(pickedName), Options(optManifest, optSmali),
                        { isActive }, { progress = it })
                    val notes = ArrayList(r.notes)
                    if (useTree && treeUri != null) {
                        try {
                            progress = Progress("Копирование в выбранную папку", 0, 1)
                            SafWriter(ctx, Uri.parse(treeUri)).copyTree(r.dir, r.dir.name) { d, t ->
                                progress = Progress("Копирование в выбранную папку", d, t)
                            }
                        } catch (e: Throwable) {
                            notes.add("Копирование в папку: ${e.message}")
                        }
                    }
                    Outcome(r.dir, notes)
                }
                screen = Screen.Result(res.dir, res.notes)
            } catch (e: CancellationException) {
                screen = Screen.Home
            } catch (e: Throwable) {
                Toast.makeText(ctx, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
                screen = Screen.Home
            }
            tick++
        }
    }

    when (val s = screen) {
        is Screen.Home -> HomeScreen(
            pickedName = pickedName, pickedSize = pickedSize,
            optManifest = optManifest, optSmali = optSmali, useTree = useTree,
            treeName = tree?.let { DocumentFile.fromTreeUri(ctx, Uri.parse(it))?.name },
            projects = projects, sizes = sizes,
            onPick = { pickApk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) },
            onManifest = { optManifest = it; prefs.optManifest = it },
            onSmali = { optSmali = it; prefs.optSmali = it },
            onUseTree = { useTree = it; prefs.useTree = it },
            onPickTree = { pickTree.launch(null) },
            onStart = { start() },
            onOpen = { screen = Screen.Result(it, emptyList()) },
            onDelete = { toDelete = it }
        )
        is Screen.Working -> {
            BackHandler { job?.cancel() }
            WorkingScreen(progress) { job?.cancel() }
        }
        is Screen.Result -> ResultScreen(
            dir = s.dir, notes = s.notes,
            onClose = { screen = Screen.Home; tick++ },
            onExport = { exportDir = s.dir; exportTree.launch(null) }
        )
    }

    val del = toDelete
    if (del != null) {
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Удалить проект?") },
            text = { Text(del.name) },
            confirmButton = {
                TextButton(onClick = {
                    toDelete = null
                    scope.launch { withContext(Dispatchers.IO) { del.deleteRecursively() }; tick++ }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Отмена") } }
        )
    }
    val ex = exporting
    if (ex != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Сохранение в папку") },
            text = {
                Column {
                    Text("${ex.done} из ${ex.total} файлов")
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { if (ex.total > 0) ex.done.toFloat() / ex.total else 0f },
                        modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
fun HomeScreen(
    pickedName: String, pickedSize: Long,
    optManifest: Boolean, optSmali: Boolean, useTree: Boolean, treeName: String?,
    projects: List<File>, sizes: Map<String, Long>,
    onPick: () -> Unit, onManifest: (Boolean) -> Unit, onSmali: (Boolean) -> Unit,
    onUseTree: (Boolean) -> Unit, onPickTree: () -> Unit,
    onStart: () -> Unit, onOpen: (File) -> Unit, onDelete: (File) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("APK Lab", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = accent)
            Text("Распаковка, манифест и smali-код из APK", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(
                Modifier.fillMaxWidth().clickable { onPick() },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
            ) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📦", fontSize = 40.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (pickedName.isEmpty()) "Выбрать APK" else pickedName,
                        fontSize = 18.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (pickedName.isEmpty()) "или открой .apk через «Открыть с помощью»"
                        else Util.size(pickedSize) + " · нажми, чтобы выбрать другой",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
                    )
                }
            }
        }
        if (pickedName.isNotEmpty()) {
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Что сделать", fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = true, onCheckedChange = null, enabled = false)
                            Text("Распаковать все файлы (ресурсы, DEX, библиотеки)")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(optManifest, onManifest)
                            Text("Расшифровать AndroidManifest.xml")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(optSmali, onSmali)
                            Text("Дизассемблировать DEX в smali")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Куда сохранить", fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(!useTree, { onUseTree(false) })
                            Text("Папка приложения (быстро)")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(useTree, { if (treeName != null) onUseTree(true) else onPickTree() })
                            Text(if (treeName != null) "Своя папка: $treeName" else "Своя папка (не выбрана)")
                        }
                        TextButton(onClick = onPickTree) { Text("Выбрать папку…") }
                        Spacer(Modifier.height(4.dp))
                        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                            Text("Декомпилировать", fontSize = 16.sp)
                        }
                    }
                }
            }
        }
        if (projects.isNotEmpty()) {
            item { Text("Прошлые проекты", fontWeight = FontWeight.SemiBold, fontSize = 18.sp) }
            items(projects, key = { it.name }) { f ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                (sizes[f.name]?.let { Util.size(it) } ?: "…") + " · " +
                                        DateFormat.getDateTimeInstance().format(Date(f.lastModified())),
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onOpen(f) }) { Text("Открыть") }
                        TextButton(onClick = { onDelete(f) }) { Text("Удалить") }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkingScreen(p: Progress, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("⚙", fontSize = 44.sp)
        Spacer(Modifier.height(12.dp))
        Text(p.stage.ifEmpty { "Подготовка…" }, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(16.dp))
        if (p.total > 0) {
            LinearProgressIndicator(progress = { p.done.toFloat() / p.total }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Text("${p.done} из ${p.total}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Большие приложения обрабатываются несколько минут. Отмена сработает после текущего шага.",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onCancel) { Text("Отменить") }
    }
}
