package com.apklab.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import org.jf.baksmali.Baksmali
import org.jf.baksmali.BaksmaliOptions
import org.jf.dexlib2.DexFileFactory
import org.jf.dexlib2.Opcodes
import java.io.File
import java.io.IOException
import java.util.concurrent.CancellationException
import java.util.zip.ZipFile

class Progress(val stage: String, val done: Int, val total: Int)
class Options(val manifest: Boolean, val smali: Boolean)
class Outcome(val dir: File, val notes: List<String>)

object Decompiler {
    fun projectsDir(ctx: Context): File {
        val d = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "projects")
        d.mkdirs()
        return d
    }

    fun projects(ctx: Context): List<File> =
        (projectsDir(ctx).listFiles() ?: emptyArray()).filter { it.isDirectory }.sortedByDescending { it.lastModified() }

    fun dirSize(d: File): Long = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun displayName(ctx: Context, uri: Uri): String {
        var name = "app.apk"
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) name = c.getString(i) ?: name
            }
        } catch (e: Exception) { }
        return name
    }

    fun fileSize(ctx: Context, uri: Uri): Long {
        var size = 0L
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.SIZE)
                if (i >= 0 && c.moveToFirst()) size = c.getLong(i)
            }
        } catch (e: Exception) { }
        return size
    }

    fun safeName(s: String): String =
        s.removeSuffix(".apk").replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "app" }

    fun copyInput(ctx: Context, uri: Uri): File {
        val f = File(ctx.cacheDir, "input.apk")
        val ins = ctx.contentResolver.openInputStream(uri) ?: throw IOException("Не удалось открыть файл")
        ins.use { i -> f.outputStream().use { o -> i.copyTo(o, 64 * 1024) } }
        return f
    }

    private fun opcodes(): Opcodes = try {
        Opcodes.forApi(34)
    } catch (e: Throwable) {
        Opcodes.getDefault()
    }

    fun run(
        ctx: Context, apk: File, name: String, opt: Options,
        alive: () -> Boolean, report: (Progress) -> Unit
    ): Outcome {
        val notes = ArrayList<String>()
        val root = projectsDir(ctx)
        var out = File(root, name)
        var n = 1
        while (out.exists()) { out = File(root, "${name}_$n"); n++ }
        out.mkdirs()
        val base = out.canonicalPath + File.separator

        // 1. распаковка
        ZipFile(apk).use { z ->
            val total = z.size()
            var i = 0
            val en = z.entries()
            while (en.hasMoreElements()) {
                if (!alive()) throw CancellationException()
                val e = en.nextElement()
                val dest = File(out, e.name)
                if (!dest.canonicalPath.startsWith(base)) {
                    notes.add("Пропущен небезопасный путь: ${e.name}")
                    continue
                }
                if (e.isDirectory) {
                    dest.mkdirs()
                } else {
                    dest.parentFile?.mkdirs()
                    z.getInputStream(e).use { ins -> dest.outputStream().use { o -> ins.copyTo(o, 64 * 1024) } }
                }
                i++
                if (i % 25 == 0 || i == total) report(Progress("Распаковка файлов", i, total))
            }
        }

        // 2. манифест
        if (opt.manifest) {
            val m = File(out, "AndroidManifest.xml")
            if (m.exists()) {
                try {
                    val xml = Axml.decode(m.readBytes())
                    val bak = File(out, "_original/AndroidManifest.xml")
                    bak.parentFile?.mkdirs()
                    m.copyTo(bak, true)
                    m.writeText(xml)
                    report(Progress("Манифест расшифрован", 1, 1))
                } catch (e: Exception) {
                    notes.add("Манифест: ${e.message}")
                }
            }
        }

        // 3. DEX -> smali
        if (opt.smali) {
            val re = Regex("classes\\d*\\.dex")
            val dexes = (out.listFiles() ?: emptyArray()).filter { it.isFile && re.matches(it.name) }.sortedBy { it.name }
            val jobs = minOf(4, Runtime.getRuntime().availableProcessors())
            for ((idx, f) in dexes.withIndex()) {
                if (!alive()) throw CancellationException()
                report(Progress("Дизассемблирование ${f.name} (${idx + 1} из ${dexes.size})", idx, dexes.size))
                val dirName = if (f.name == "classes.dex") "smali" else "smali_" + f.name.removeSuffix(".dex")
                try {
                    val dex = DexFileFactory.loadDexFile(f, opcodes())
                    Baksmali.disassembleDexFile(dex, File(out, dirName), jobs, BaksmaliOptions())
                } catch (e: Throwable) {
                    notes.add("${f.name}: ${e.javaClass.simpleName}: ${e.message}")
                }
            }
            report(Progress("Готово", dexes.size, dexes.size))
        }
        return Outcome(out, notes)
    }

    /** Имена классов из всех classes*.dex проекта. */
    fun listClasses(dir: File): List<String> {
        val re = Regex("classes\\d*\\.dex")
        val out = HashSet<String>()
        for (f in (dir.listFiles() ?: emptyArray()).filter { it.isFile && re.matches(it.name) }) {
            try {
                val dex = DexFileFactory.loadDexFile(f, opcodes())
                for (c in dex.classes) {
                    out.add(c.type.removePrefix("L").removeSuffix(";").replace('/', '.'))
                }
            } catch (e: Throwable) { }
        }
        return out.sorted()
    }

    fun findSmali(dir: File, className: String): File? {
        val rel = className.replace('.', '/') + ".smali"
        return (dir.listFiles() ?: emptyArray())
            .filter { it.isDirectory && it.name.startsWith("smali") }
            .map { File(it, rel) }
            .firstOrNull { it.exists() }
    }
}

/** Копирование готового проекта в папку, выбранную через системный выбор (SAF). */
class SafWriter(private val ctx: Context, tree: Uri) {
    private val root: DocumentFile = DocumentFile.fromTreeUri(ctx, tree) ?: throw IOException("Папка недоступна")
    private val dirs = HashMap<String, DocumentFile>()

    private fun dir(rel: String): DocumentFile {
        if (rel.isEmpty()) return root
        dirs[rel]?.let { return it }
        val parent = dir(rel.substringBeforeLast('/', ""))
        val name = rel.substringAfterLast('/')
        val d = parent.createDirectory(name) ?: throw IOException("Не удалось создать папку $rel")
        dirs[rel] = d
        return d
    }

    fun copyTree(src: File, name: String, onProgress: (Int, Int) -> Unit) {
        var dest = name
        if (root.findFile(dest) != null) dest = name + "_" + System.currentTimeMillis() / 1000
        dir(dest)
        val files = src.walkTopDown().filter { it.isFile }.toList()
        for ((i, f) in files.withIndex()) {
            val rel = f.relativeTo(src).path
            val parentRel = dest + (if (rel.contains('/')) "/" + rel.substringBeforeLast('/') else "")
            val parent = dir(parentRel)
            val target = parent.createFile("application/octet-stream", f.name)
                ?: throw IOException("Не удалось создать ${f.name}")
            val os = ctx.contentResolver.openOutputStream(target.uri) ?: throw IOException("Не удалось записать ${f.name}")
            os.use { o -> f.inputStream().use { it.copyTo(o, 64 * 1024) } }
            if (i % 20 == 0 || i == files.size - 1) onProgress(i + 1, files.size)
        }
    }
}
