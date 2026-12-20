package com.example.mydesktop

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.MimeTypeMap
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Проводник: навигация, копирование, перемещение, удаление, переименование, ZIP-архиватор. */
class ExplorerView(private val act: MainActivity, start: File? = null) : LinearLayout(act) {
    private var cwd: File = start ?: Environment.getExternalStorageDirectory()
    private val backStack = ArrayList<File>()
    private var all: List<File> = emptyList()
    private var shown: List<File> = emptyList()
    private val selected = LinkedHashSet<File>()
    private var clip: List<File> = emptyList()
    private var clipCut = false
    private var showHidden = false
    private var sortMode = 0   // 0 имя, 1 размер, 2 дата

    private val pathView = act.mkText("", 12.5f)
    private val search = EditText(act)
    private val list = ListView(act)
    private val status = act.mkText("", 11f, Ui.MUTED)
    private val sidebar = LinearLayout(act)
    private val bodyBox = FrameLayout(act)
    private val permBox = LinearLayout(act)
    private val content = LinearLayout(act)
    private val adapter = FileAdapter()
    private val buttons = LinkedHashMap<String, TextView>()
    private val dateFmt = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())

    init {
        orientation = VERTICAL
        setBackgroundColor(Ui.SURFACE)
        buildUi()
        refresh()
    }

    // ------------------------------------------------------------ интерфейс

    private fun buildUi() {
        // верхняя строка
        val nav = LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(2))
        }
        nav.addView(navBtn("←") { goBack() })
        nav.addView(navBtn("↑") { goUp() })
        nav.addView(navBtn("↻") { refresh() })
        pathView.isSingleLine = true
        pathView.ellipsize = TextUtils.TruncateAt.START
        pathView.gravity = Gravity.CENTER_VERTICAL
        pathView.setPadding(dp(12), 0, dp(12), 0)
        pathView.background = act.roundRect(Ui.FIELD, 8)
        pathView.setOnClickListener {
            act.promptText("Перейти в папку", cwd.path) { p ->
                val f = File(p)
                if (f.isDirectory) go(f, true) else act.toast("Папка не найдена")
            }
        }
        nav.addView(pathView, LinearLayout.LayoutParams(0, dp(34), 1f).apply { leftMargin = dp(4); rightMargin = dp(4) })
        search.hint = "Поиск"
        search.setHintTextColor(0x88FFFFFF.toInt())
        search.setTextColor(android.graphics.Color.WHITE)
        search.textSize = 12.5f
        search.isSingleLine = true
        search.background = act.roundRect(Ui.FIELD, 8)
        search.setPadding(dp(10), 0, dp(10), 0)
        search.doAfterTextChanged { applyFilter() }
        nav.addView(search, LinearLayout.LayoutParams(dp(110), dp(34)))
        addView(nav, LinearLayout.LayoutParams(MATCH, WRAP))

        // панель команд
        val bar = HorizontalScrollView(act).apply { isHorizontalScrollBarEnabled = false }
        val barRow = LinearLayout(act).apply { setPadding(dp(6), dp(2), dp(6), dp(4)) }
        fun cmd(id: String, label: String, action: () -> Unit) {
            val b = act.mkText(label, 12f).apply {
                setPadding(dp(10), dp(7), dp(10), dp(7))
                background = act.rippleBg(8, Ui.FIELD)
                setOnClickListener { action() }
            }
            buttons[id] = b
            barRow.addView(b, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(4) })
        }
        cmd("new", "➕ Папка") { newFolder() }
        cmd("copy", "Копировать") { setClip(false) }
        cmd("cut", "Вырезать") { setClip(true) }
        cmd("paste", "Вставить") { paste() }
        cmd("del", "Удалить") { deleteSelected() }
        cmd("ren", "Переименовать") { renameSelected() }
        cmd("zip", "🗜 В ZIP") { zipSelected() }
        cmd("unzip", "Распаковать") { unzipSelected() }
        cmd("all", "Выделить всё") { selected.clear(); selected.addAll(shown); changed() }
        cmd("hid", "Скрытые") { showHidden = !showHidden; refresh() }
        cmd("sort", "Сортировка") {
            sortMode = (sortMode + 1) % 3
            act.toast(listOf("По имени", "По размеру", "По дате")[sortMode])
            applyFilter()
        }
        bar.addView(barRow)
        addView(bar, LinearLayout.LayoutParams(MATCH, WRAP))

        // боковая панель + список
        content.orientation = HORIZONTAL
        sidebar.orientation = VERTICAL
        sidebar.setBackgroundColor(0xFF17181C.toInt())
        sidebar.setPadding(dp(4), dp(6), dp(4), dp(6))
        val sideScroll = ScrollView(act).apply {
            isVerticalScrollBarEnabled = false
            addView(sidebar)
        }
        content.addView(sideScroll, LinearLayout.LayoutParams(dp(128), MATCH))
        buildSidebar()

        list.divider = null
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ -> onTap(shown[pos]) }
        list.setOnItemLongClickListener { _, v, pos, _ -> onLong(shown[pos], v); true }
        list.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_DOWN && (ev.buttonState and MotionEvent.BUTTON_SECONDARY) != 0) {
                val pos = list.pointToPosition(ev.x.toInt(), ev.y.toInt())
                if (pos >= 0 && pos < shown.size) {
                    val v = list.getChildAt(pos - list.firstVisiblePosition)
                    if (v != null) onLong(shown[pos], v)
                }
                true
            } else false
        }
        content.addView(list, LinearLayout.LayoutParams(0, MATCH, 1f))

        // экран запроса доступа
        permBox.orientation = VERTICAL
        permBox.gravity = Gravity.CENTER
        permBox.setPadding(dp(24), dp(24), dp(24), dp(24))
        permBox.addView(act.mkText("Для работы проводника нужен доступ к файлам.", 14f).apply { gravity = Gravity.CENTER })
        permBox.addView(
            act.pill("Разрешить доступ") { requestAccess() },
            LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(14) }
        )
        permBox.visibility = View.GONE

        bodyBox.addView(content, ViewGroup.LayoutParams(MATCH, MATCH))
        bodyBox.addView(permBox, ViewGroup.LayoutParams(MATCH, MATCH))
        addView(bodyBox, LinearLayout.LayoutParams(MATCH, 0, 1f))

        status.setPadding(dp(10), dp(4), dp(10), dp(4))
        status.setBackgroundColor(0xFF17181C.toInt())
        addView(status, LinearLayout.LayoutParams(MATCH, WRAP))
    }

    private fun navBtn(t: String, onClick: () -> Unit): TextView =
        act.mkText(t, 16f).apply {
            gravity = Gravity.CENTER
            background = act.rippleBg(8)
            setOnClickListener { onClick() }
        }.also { it.layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)) }

    private fun buildSidebar() {
        sidebar.removeAllViews()
        val root = Environment.getExternalStorageDirectory()
        fun item(label: String, dir: File?) {
            if (dir == null || !dir.exists()) return
            sidebar.addView(
                act.mkText(label, 12.5f).apply {
                    setPadding(dp(10), dp(8), dp(8), dp(8))
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    background = act.rippleBg(8)
                    setOnClickListener { go(dir, true) }
                }
            )
        }
        item("📱 Память телефона", root)
        item("⬇ Загрузки", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS))
        item("📷 Камера", File(root, "DCIM"))
        item("🖼 Изображения", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES))
        item("🎵 Музыка", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC))
        item("🎬 Видео", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES))
        item("📄 Документы", Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS))
        try {
            val dirs = act.getExternalFilesDirs(null)
            for (i in 1 until dirs.size) {
                val d = dirs[i] ?: continue
                val idx = d.path.indexOf("/Android/")
                if (idx > 0) item("💾 SD-карта", File(d.path.substring(0, idx)))
            }
        } catch (e: Exception) { }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        (sidebar.parent as? View)?.visibility = if (w < dp(520)) View.GONE else View.VISIBLE
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus) refresh()
    }

    // ------------------------------------------------------------ доступ

    private fun hasAccess(): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(act, android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                act.launchIntent(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + act.packageName)))
            } catch (e: Exception) {
                act.launchIntent(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            ActivityCompat.requestPermissions(
                act,
                arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE),
                1
            )
        }
    }

    // ------------------------------------------------------------ навигация

    private fun go(dir: File, push: Boolean) {
        if (push && dir != cwd) backStack.add(cwd)
        cwd = dir
        selected.clear()
        search.setText("")
        refresh()
    }

    private fun goBack() {
        if (backStack.isEmpty()) return
        val d = backStack.removeAt(backStack.size - 1)
        go(d, false)
    }

    private fun goUp() {
        val p = cwd.parentFile ?: return
        if (p.canRead()) go(p, true)
    }

    fun refresh() {
        val ok = hasAccess()
        permBox.visibility = if (ok) View.GONE else View.VISIBLE
        content.visibility = if (ok) View.VISIBLE else View.GONE
        pathView.text = cwd.path
        if (!ok) {
            status.text = ""
            return
        }
        val files = cwd.listFiles()?.toList() ?: emptyList()
        all = if (showHidden) files else files.filter { !it.name.startsWith(".") }
        applyFilter()
    }

    private fun applyFilter() {
        val q = search.text?.toString().orEmpty().trim().lowercase()
        var l = if (q.isEmpty()) all else all.filter { it.name.lowercase().contains(q) }
        val cmp: Comparator<File> = when (sortMode) {
            1 -> compareBy<File>({ !it.isDirectory }, { -it.length() }, { it.name.lowercase() })
            2 -> compareBy<File>({ !it.isDirectory }, { -it.lastModified() }, { it.name.lowercase() })
            else -> compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })
        }
        l = l.sortedWith(cmp)
        shown = l
        selected.retainAll(shown.toSet())
        adapter.notifyDataSetChanged()
        changed()
    }

    private fun changed() {
        adapter.notifyDataSetChanged()
        val sel = selected.size
        status.text = "Элементов: ${shown.size}" +
            (if (sel > 0) "   •   Выделено: $sel" else "") +
            (if (clip.isNotEmpty()) "   •   В буфере: ${clip.size}${if (clipCut) " (вырезано)" else ""}" else "")
        fun enable(id: String, on: Boolean) { buttons[id]?.alpha = if (on) 1f else 0.4f }
        enable("copy", sel > 0)
        enable("cut", sel > 0)
        enable("paste", clip.isNotEmpty())
        enable("del", sel > 0)
        enable("ren", sel == 1)
        enable("zip", sel > 0)
        enable("unzip", sel == 1 && isZip(selected.first()))
    }

    // ------------------------------------------------------------ действия

    private fun onTap(f: File) {
        if (selected.isNotEmpty()) {
            if (!selected.remove(f)) selected.add(f)
            changed()
            return
        }
        open(f)
    }

    private fun onLong(f: File, anchor: View) {
        if (!selected.contains(f)) {
            selected.clear()
            selected.add(f)
            changed()
        }
        val pm = PopupMenu(act, anchor)
        pm.menu.add(0, 1, 0, "Открыть")
        pm.menu.add(0, 2, 1, "Копировать")
        pm.menu.add(0, 3, 2, "Вырезать")
        pm.menu.add(0, 4, 3, "Удалить")
        pm.menu.add(0, 5, 4, "Переименовать")
        pm.menu.add(0, 6, 5, "Добавить в ZIP")
        if (isZip(f)) pm.menu.add(0, 7, 6, "Распаковать")
        pm.menu.add(0, 8, 7, "Свойства")
        if (f.isFile) pm.menu.add(0, 9, 8, "Поделиться")
        pm.setOnMenuItemClickListener { m ->
            when (m.itemId) {
                1 -> open(f)
                2 -> setClip(false)
                3 -> setClip(true)
                4 -> deleteSelected()
                5 -> renameSelected()
                6 -> zipSelected()
                7 -> unzipSelected()
                8 -> properties(f)
                9 -> share(f)
            }
            true
        }
        pm.show()
    }

    private fun open(f: File) {
        if (f.isDirectory) {
            go(f, true)
            return
        }
        if (isZip(f)) {
            val pm = PopupMenu(act, list)
            pm.menu.add(0, 1, 0, "Распаковать здесь")
            pm.menu.add(0, 2, 1, "Распаковать в папку «${f.nameWithoutExtension}»")
            pm.menu.add(0, 3, 2, "Открыть другим приложением")
            pm.setOnMenuItemClickListener { m ->
                when (m.itemId) {
                    1 -> unzip(f, cwd)
                    2 -> unzip(f, File(cwd, f.nameWithoutExtension))
                    3 -> openExternal(f)
                }
                true
            }
            pm.show()
            return
        }
        openExternal(f)
    }

    private fun mime(f: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"

    private fun uriFor(f: File): Uri = FileProvider.getUriForFile(act, act.packageName + ".files", f)

    private fun openExternal(f: File) {
        try {
            val i = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uriFor(f), mime(f))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            act.startActivity(i)
        } catch (e: Exception) {
            act.toast("Нет приложения для этого файла")
        }
    }

    private fun share(f: File) {
        try {
            val i = Intent(Intent.ACTION_SEND)
                .setType(mime(f))
                .putExtra(Intent.EXTRA_STREAM, uriFor(f))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            act.startActivity(Intent.createChooser(i, "Поделиться").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            act.toast("Не удалось поделиться")
        }
    }

    private fun properties(f: File) {
        val size = if (f.isDirectory) sizeOf(f) else f.length()
        val msg = "Имя: ${f.name}\nПуть: ${f.parent}\nТип: ${if (f.isDirectory) "Папка" else mime(f)}\n" +
            "Размер: ${fmtSize(size)}\nИзменён: ${dateFmt.format(Date(f.lastModified()))}"
        AlertDialog.Builder(act).setTitle("Свойства").setMessage(msg).setPositiveButton("OK", null).show()
    }

    private fun sizeOf(f: File): Long =
        if (f.isDirectory) (f.listFiles()?.sumOf { sizeOf(it) } ?: 0L) else f.length()

    private fun setClip(cut: Boolean) {
        if (selected.isEmpty()) return
        clip = selected.toList()
        clipCut = cut
        act.toast(if (cut) "Вырезано: ${clip.size}" else "Скопировано: ${clip.size}")
        changed()
    }

    private fun newFolder() {
        act.promptText("Новая папка", "Новая папка") { name ->
            if (name.isEmpty()) return@promptText
            val d = File(cwd, name)
            if (d.exists()) act.toast("Уже существует")
            else if (!d.mkdirs()) act.toast("Не удалось создать папку")
            refresh()
        }
    }

    private fun renameSelected() {
        val f = selected.singleOrNull() ?: return
        act.promptText("Переименовать", f.name) { name ->
            if (name.isEmpty() || name == f.name) return@promptText
            val t = File(f.parentFile, name)
            if (t.exists()) act.toast("Такое имя уже есть")
            else if (!f.renameTo(t)) act.toast("Не удалось переименовать")
            selected.clear()
            refresh()
        }
    }

    private fun deleteSelected() {
        if (selected.isEmpty()) return
        val items = selected.toList()
        AlertDialog.Builder(act)
            .setTitle("Удалить?")
            .setMessage("Элементов: ${items.size}. Это действие нельзя отменить.")
            .setPositiveButton("Удалить") { _, _ ->
                runBg("Удаление…") {
                    for (f in items) if (!f.deleteRecursively()) return@runBg "Не удалось удалить: ${f.name}"
                    null
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun paste() {
        if (clip.isEmpty()) return
        val items = clip
        val cut = clipCut
        val target = cwd
        runBg(if (cut) "Перемещение…" else "Копирование…") {
            for (src in items) {
                if (target.path == src.path || target.path.startsWith(src.path + "/")) {
                    return@runBg "Нельзя вставить папку саму в себя"
                }
                val dst = unique(target, src.name)
                if (cut) {
                    if (!src.renameTo(dst)) {
                        copyRec(src, dst)
                        src.deleteRecursively()
                    }
                } else {
                    copyRec(src, dst)
                }
            }
            if (cut) { clip = emptyList() }
            null
        }
    }

    private fun zipSelected() {
        if (selected.isEmpty()) return
        val items = selected.toList()
        val base = if (items.size == 1) items[0].nameWithoutExtension.ifEmpty { items[0].name } else "Архив"
        val out = unique(cwd, "$base.zip")
        runBg("Создание архива…") {
            zipTo(items, out)
            null
        }
    }

    private fun unzipSelected() {
        val f = selected.singleOrNull() ?: return
        if (!isZip(f)) return
        unzip(f, File(cwd, f.nameWithoutExtension))
    }

    private fun unzip(zip: File, dest: File) {
        runBg("Распаковка…") {
            unzipTo(zip, dest)
            null
        }
    }

    private fun runBg(msg: String, work: () -> String?) {
        status.text = msg
        Thread {
            val err = try {
                work()
            } catch (e: Exception) {
                e.message ?: "Ошибка"
            }
            act.runOnUiThread {
                if (err != null) act.toast(err)
                selected.clear()
                refresh()
            }
        }.start()
    }

    // ------------------------------------------------------------ файловые операции

    private fun unique(dir: File, name: String): File {
        var f = File(dir, name)
        if (!f.exists()) return f
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (f.exists()) {
            f = File(dir, "$stem ($i)$ext")
            i++
        }
        return f
    }

    private fun copyRec(src: File, dst: File) {
        if (src.isDirectory) {
            dst.mkdirs()
            src.listFiles()?.forEach { copyRec(it, File(dst, it.name)) }
        } else {
            src.copyTo(dst, overwrite = false)
        }
    }

    private fun zipTo(files: List<File>, out: File) {
        ZipOutputStream(BufferedOutputStream(FileOutputStream(out))).use { zos ->
            fun add(f: File, base: String) {
                if (f.canonicalPath == out.canonicalPath) return
                val name = base + f.name
                if (f.isDirectory) {
                    zos.putNextEntry(ZipEntry("$name/"))
                    zos.closeEntry()
                    f.listFiles()?.forEach { add(it, "$name/") }
                } else {
                    zos.putNextEntry(ZipEntry(name))
                    FileInputStream(f).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            for (f in files) add(f, "")
        }
    }

    private fun unzipTo(zip: File, dest: File) {
        dest.mkdirs()
        val destPath = dest.canonicalPath
        ZipInputStream(BufferedInputStream(FileInputStream(zip))).use { zis ->
            var e: ZipEntry? = zis.nextEntry
            while (e != null) {
                val out = File(dest, e.name)
                val cp = out.canonicalPath
                if (cp != destPath && !cp.startsWith(destPath + File.separator)) {
                    throw SecurityException("Небезопасный путь в архиве")
                }
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { zis.copyTo(it) }
                }
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
    }

    private fun isZip(f: File) = f.isFile && f.extension.lowercase() == "zip"

    private fun fmtSize(b: Long): String = when {
        b < 1024 -> "$b Б"
        b < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f КБ", b / 1024.0)
        b < 1024L * 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f МБ", b / 1048576.0)
        else -> String.format(Locale.getDefault(), "%.2f ГБ", b / 1073741824.0)
    }

    private fun iconFor(f: File): String {
        if (f.isDirectory) return "📁"
        return when (f.extension.lowercase()) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> "🖼"
            "mp3", "m4a", "flac", "wav", "ogg", "aac", "opus" -> "🎵"
            "mp4", "mkv", "avi", "mov", "webm", "3gp" -> "🎬"
            "zip", "rar", "7z", "tar", "gz" -> "🗜"
            "apk" -> "📦"
            "txt", "log", "md" -> "📝"
            else -> "📄"
        }
    }

    // ------------------------------------------------------------ адаптер

    private inner class FileAdapter : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val f = shown[position]
            val row = (convertView as? LinearLayout) ?: LinearLayout(act).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(6), dp(10), dp(6))
                addView(TextView(act).apply { textSize = 22f; gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(36), WRAP))
                val col = LinearLayout(act).apply { orientation = VERTICAL }
                col.addView(act.mkText("", 13.5f).apply { isSingleLine = true; ellipsize = TextUtils.TruncateAt.MIDDLE })
                col.addView(act.mkText("", 11f, Ui.MUTED).apply { isSingleLine = true })
                addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            }
            (row.getChildAt(0) as TextView).text = iconFor(f)
            val col = row.getChildAt(1) as LinearLayout
            (col.getChildAt(0) as TextView).text = f.name
            val date = dateFmt.format(Date(f.lastModified()))
            (col.getChildAt(1) as TextView).text = if (f.isDirectory) date else fmtSize(f.length()) + "  •  " + date
            row.setBackgroundColor(if (selected.contains(f)) Ui.SELECT else android.graphics.Color.TRANSPARENT)
            return row
        }
    }
}
