package com.armatura.aura

import android.Manifest
import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.webkit.WebView
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import java.io.File
import java.net.URL

data class Track(val title: String, val sub: String, val uri: String, val remote: Boolean)

class MainActivity : Activity() {
    lateinit var p: SharedPreferences
    lateinit var root: FrameLayout
    lateinit var page: FrameLayout
    lateinit var mini: LinearLayout
    lateinit var full: LinearLayout
    lateinit var miniTitle: TextView; lateinit var miniPlay: IconView
    lateinit var fTitle: TextView; lateinit var fSub: TextView; lateinit var fPlay: IconView
    lateinit var fShuf: IconView; lateinit var fRep: IconView; lateinit var seek: SeekBar
    var ctl: MediaController? = null
    val h = Handler(Looper.getMainLooper())
    val accents = intArrayOf(0xFFA866F5.toInt(), 0xFFE95420.toInt(), 0xFF3DAEE9.toInt(), 0xFF2ECC71.toInt(), 0xFFFF4D8D.toInt(), 0xFFFFC83D.toInt())
    val fonts = arrayOf("sans-serif", "serif", "monospace", "casual", "sans-serif-condensed")
    val bgs = arrayOf(intArrayOf(0xFF3A0000.toInt(), 0xFF000000.toInt()), intArrayOf(0xFF0B1020.toInt(), 0xFF2B1B4D.toInt()), intArrayOf(0xFF001B2E.toInt(), 0xFF000000.toInt()), intArrayOf(0xFF222222.toInt(), 0xFF000000.toInt()), intArrayOf(0xFF2E0B3A.toInt(), 0xFF0B0B2B.toInt()))
    var libList: List<Track> = emptyList()

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun acc() = accents[p.getInt("a", 0) % accents.size]
    fun rad() = dp(p.getInt("r", 22))
    fun glass(r: Int = rad()): GradientDrawable {
        val a = p.getInt("g", 30) * 255 / 100
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.argb(a + 20, 255, 255, 255), Color.argb(a / 2, 255, 255, 255))).apply { cornerRadius = r.toFloat(); setStroke(dp(1), 0x55FFFFFF) }
    }
    fun tv(t: String, sz: Float = 15f, col: Int = Color.WHITE) = TextView(this).apply {
        text = t; textSize = sz; setTextColor(col); typeface = Typeface.create(fonts[p.getInt("f", 0) % fonts.size], Typeface.NORMAL)
    }
    fun pill(t: String, f: () -> Unit) = tv(t, 14f).apply { gravity = Gravity.CENTER; setPadding(dp(14), dp(10), dp(14), dp(10)); background = glass(dp(14)); setOnClickListener { f() } }
    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = getSharedPreferences("aura", 0)
        window.statusBarColor = 0; window.navigationBarColor = 0
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        root = FrameLayout(this)
        root.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, bgs[p.getInt("b", 0) % bgs.size])
        p.getString("bgimg", null)?.let { u ->
            try { contentResolver.openInputStream(Uri.parse(u))?.use { s ->
                root.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(BitmapFactory.decodeStream(s, null, BitmapFactory.Options().apply { inSampleSize = 2 })) }, -1, -1)
                root.addView(View(this).apply { setBackgroundColor(0x88000000.toInt()) }, -1, -1) } } catch (e: Exception) {}
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(44), dp(16), dp(16)) }
        page = FrameLayout(this)
        col.addView(page, LinearLayout.LayoutParams(-1, 0, 1f))
        mini = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; background = glass(); setPadding(dp(16), dp(10), dp(12), dp(10)); visibility = View.GONE; setOnClickListener { full.visibility = View.VISIBLE } }
        miniTitle = tv("", 15f).apply { maxLines = 1 }
        miniPlay = IconView(this, 4).apply { setOnClickListener { toggle() } }
        mini.addView(miniTitle, LinearLayout.LayoutParams(0, -2, 1f)); mini.addView(miniPlay, dp(34), dp(34))
        col.addView(mini, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        val nav = LinearLayout(this).apply { background = glass(dp(28)); setPadding(dp(8), dp(10), dp(8), dp(10)) }
        val names = arrayOf("Библиотека", "Ссылки", "Сервисы", "Настройки")
        for (i in 0..3) nav.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setOnClickListener { showTab(i) }
            addView(IconView(this@MainActivity, if (i == 0) 0 else if (i == 1) 1 else if (i == 2) 2 else 3, if (p.getInt("tab", 0) == i) acc() else Color.WHITE), dp(26), dp(26))
            addView(tv(names[i], 11f, if (p.getInt("tab", 0) == i) acc() else Color.WHITE))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(nav, -1, -2)
        root.addView(col, -1, -1)
        buildFull(); root.addView(full, -1, -1)
        val snow = p.getInt("snow", 60)
        if (p.getBoolean("snowOn", true)) root.addView(SnowView(this, snow), -1, -1)
        setContentView(root)
        showTab(p.getInt("tab", 0))
        requestPermissions(arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.POST_NOTIFICATIONS), 1)
        val fut = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlayerService::class.java))).buildAsync()
        fut.addListener({
            ctl = fut.get()
            ctl!!.addListener(object : Player.Listener { override fun onEvents(pl: Player, e: Player.Events) { ui() } })
            ui()
        }, mainExecutor)
        tick(); handle(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); handle(i) }
    fun handle(i: Intent?) { if (i?.action == Intent.ACTION_SEND) i.getStringExtra(Intent.EXTRA_TEXT)?.let { addLink(it.trim()); showTab(1) } }
    override fun onRequestPermissionsResult(rc: Int, a: Array<out String>, g: IntArray) { showTab(p.getInt("tab", 0)) }
    override fun onBackPressed() { if (full.visibility == View.VISIBLE) full.visibility = View.GONE else moveTaskToBack(true) }
    override fun onDestroy() { h.removeCallbacksAndMessages(null); ctl?.release(); super.onDestroy() }

    fun toggle() { ctl?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun tick() {
        ctl?.let { c -> if (full.visibility == View.VISIBLE && c.duration > 0) { seek.max = c.duration.toInt(); seek.progress = c.currentPosition.toInt() } }
        h.postDelayed({ tick() }, 500)
    }
    fun ui() {
        val c = ctl ?: return
        val md = c.mediaMetadata
        val t = md.title?.toString() ?: ""
        mini.visibility = if (c.mediaItemCount > 0) View.VISIBLE else View.GONE
        miniTitle.text = t; fTitle.text = t; fSub.text = md.artist?.toString() ?: ""
        miniPlay.kind = if (c.isPlaying) 5 else 4; fPlay.kind = miniPlay.kind
        fShuf.color = if (c.shuffleModeEnabled) acc() else Color.WHITE
        fRep.color = if (c.repeatMode != Player.REPEAT_MODE_OFF) acc() else Color.WHITE
        miniPlay.invalidate(); fPlay.invalidate(); fShuf.invalidate(); fRep.invalidate()
    }

    fun buildFull() {
        full = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(28), dp(56), dp(28), dp(32)); setBackgroundColor(0xEE000000.toInt()); visibility = View.GONE; isClickable = true }
        full.addView(pill("Свернуть") { full.visibility = View.GONE })
        val art = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(acc(), 0xFF000000.toInt())).apply { cornerRadius = rad().toFloat(); setStroke(dp(1), 0x66FFFFFF) } }
        full.addView(art, LinearLayout.LayoutParams(dp(280), dp(280)).apply { topMargin = dp(28) })
        fTitle = tv("", 22f).apply { maxLines = 2; gravity = Gravity.CENTER }
        fSub = tv("", 15f, 0xAAFFFFFF.toInt())
        full.addView(fTitle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(24) }); full.addView(fSub)
        seek = SeekBar(this).apply { setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) { if (u) ctl?.seekTo(v.toLong()) }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {} }) }
        full.addView(seek, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(20) })
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; background = glass(dp(36)); setPadding(dp(12), dp(14), dp(12), dp(14)) }
        fShuf = IconView(this, 8).apply { setOnClickListener { ctl?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } } }
        fRep = IconView(this, 9).apply { setOnClickListener { ctl?.let { it.repeatMode = if (it.repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF } } }
        fPlay = IconView(this, 4, acc()).apply { setOnClickListener { toggle() } }
        fun cell(v: View, s: Int) = row.addView(v, LinearLayout.LayoutParams(dp(s), dp(s)).apply { setMargins(dp(10), 0, dp(10), 0) })
        cell(fShuf, 28); cell(IconView(this, 7).apply { setOnClickListener { ctl?.seekToPrevious() } }, 34); cell(fPlay, 56)
        cell(IconView(this, 6).apply { setOnClickListener { ctl?.seekToNext() } }, 34); cell(fRep, 28)
        full.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
    }

    // ---------- tabs ----------
    fun showTab(i: Int) {
        p.edit().putInt("tab", i).apply()
        page.removeAllViews()
        page.addView(when (i) { 0 -> libraryPage(); 1 -> linksPage(); 2 -> webPage(); else -> settingsPage() }, -1, -1)
    }

    fun play(list: List<Track>, idx: Int) {
        val c = ctl ?: return
        c.setMediaItems(list.map { MediaItem.Builder().setUri(it.uri).setMediaId(it.uri).setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.sub).build()).build() }, idx, 0L)
        c.prepare(); c.play()
    }

    fun rows(box: LinearLayout, list: List<Track>) {
        box.removeAllViews()
        list.take(250).forEachIndexed { i, t ->
            val r = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(8)); setOnClickListener { play(list, i) } }
            r.addView(tv(t.title.take(1).uppercase(), 18f, acc()).apply { gravity = Gravity.CENTER; background = glass(dp(14)) }, dp(48), dp(48))
            val m = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, dp(8), 0) }
            m.addView(tv(t.title, 15f).apply { maxLines = 1 }); m.addView(tv(t.sub, 12f, 0x99FFFFFF.toInt()).apply { maxLines = 1 })
            r.addView(m, LinearLayout.LayoutParams(0, -2, 1f))
            if (t.remote) r.addView(IconView(this, 10, acc()).apply { setOnClickListener { download(t) } }, dp(26), dp(26))
            box.addView(r)
        }
    }

    fun libraryPage(): View {
        val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        v.addView(tv("Библиотека", 28f))
        val q = EditText(this).apply { hint = "Поиск"; setHintTextColor(0x88FFFFFF.toInt()); setTextColor(Color.WHITE); background = glass(dp(16)); setPadding(dp(14), dp(10), dp(14), dp(10)); isSingleLine = true }
        v.addView(q, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10); bottomMargin = dp(8) })
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        v.addView(ScrollView(this).apply { addView(box) }, -1, -1)
        libList = loadLocal(); rows(box, libList)
        q.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { rows(box, libList.filter { it.title.contains(s.toString(), true) || it.sub.contains(s.toString(), true) }) }
        })
        return v
    }

    fun loadLocal(): List<Track> {
        val out = ArrayList<Track>()
        getExternalFilesDir("music")?.listFiles()?.forEach { out.add(Track(it.nameWithoutExtension, "Офлайн", Uri.fromFile(it).toString(), false)) }
        try {
            contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST), MediaStore.Audio.Media.IS_MUSIC + "!=0", null, MediaStore.Audio.Media.TITLE + " ASC")?.use { c ->
                while (c.moveToNext()) out.add(Track(c.getString(1) ?: "?", c.getString(2) ?: "", ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(0)).toString(), false))
            }
        } catch (e: Exception) {}
        return out
    }

    fun savedLinks(): List<Track> = (p.getString("links", "") ?: "").split("\n").filter { it.contains("\t") }.map { val s = it.split("\t"); Track(s[0], "Ссылка", s[1], true) }
    fun addLink(u: String) {
        if (!u.startsWith("http")) { toast("Нужна ссылка http(s)"); return }
        Thread {
            val urls = ArrayList<String>()
            try {
                val low = u.substringBefore('?').lowercase()
                if (low.endsWith(".m3u") || low.endsWith(".m3u8") || low.endsWith(".pls")) URL(u).readText().lines().map { it.trim().substringAfter("File1=", it.trim()) }.filter { it.startsWith("http") }.forEach { urls.add(it) } else urls.add(u)
            } catch (e: Exception) { urls.add(u) }
            val old = p.getString("links", "") ?: ""
            val add = urls.joinToString("") { (Uri.parse(it).lastPathSegment ?: it).replace("\t", " ").replace("\n", " ") + "\t" + it + "\n" }
            p.edit().putString("links", old + add).apply()
            runOnUiThread { toast("Добавлено: ${urls.size}"); if (p.getInt("tab", 0) == 1) showTab(1) }
        }.start()
    }

    fun linksPage(): View {
        val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        v.addView(tv("Ссылки", 28f))
        v.addView(tv("Прямая ссылка на аудио или плейлист m3u. Можно поделиться ссылкой из другого приложения прямо в Aura.", 12f, 0x99FFFFFF.toInt()))
        val e = EditText(this).apply { hint = "https://..."; setHintTextColor(0x88FFFFFF.toInt()); setTextColor(Color.WHITE); background = glass(dp(16)); setPadding(dp(14), dp(10), dp(14), dp(10)); isSingleLine = true }
        v.addView(e, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        v.addView(pill("Добавить") { addLink(e.text.toString().trim()); e.setText("") }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8); bottomMargin = dp(8) })
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        v.addView(ScrollView(this).apply { addView(box) }, -1, -1)
        rows(box, savedLinks())
        return v
    }

    fun download(t: Track) {
        toast("Скачиваю: ${t.title}")
        Thread {
            try {
                val ext = t.uri.substringBefore('?').substringAfterLast('.', "mp3").let { if (it.length in 2..4) it else "mp3" }
                val f = File(getExternalFilesDir("music"), t.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "_").take(60) + "." + ext)
                URL(t.uri).openStream().use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                runOnUiThread { toast("Готово, трек в библиотеке (офлайн)") }
            } catch (e: Exception) { runOnUiThread { toast("Не удалось скачать") } }
        }.start()
    }

    fun webPage(): View {
        val v = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        v.addView(tv("Сервисы", 28f))
        val w = WebView(this).apply { settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = false; loadUrl("https://open.spotify.com") }
        val r = LinearLayout(this)
        for ((n, u) in listOf("Spotify" to "https://open.spotify.com", "SoundCloud" to "https://soundcloud.com", "YT Music" to "https://music.youtube.com"))
            r.addView(pill(n) { w.loadUrl(u) }, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), dp(8), dp(3), dp(8)) })
        v.addView(r); v.addView(w, -1, -1)
        return v
    }

    fun settingsPage(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(tv("Настройки", 28f))
        fun sec(t: String) = box.addView(tv(t, 13f, acc()).apply { setPadding(0, dp(16), 0, dp(6)) })
        fun act(t: String, f: () -> Unit) = box.addView(pill(t) { f(); recreate() }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        fun sb(t: String, k: String, min: Int, max: Int, d: Int) {
            box.addView(tv(t, 13f, 0xBBFFFFFF.toInt()))
            box.addView(SeekBar(this).apply { this.max = max - min; progress = p.getInt(k, d) - min
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) {}
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) { p.edit().putInt(k, progress + min).apply(); recreate() } }) })
        }
        sec("ВНЕШНИЙ ВИД")
        act("Цвет акцента") { p.edit().putInt("a", p.getInt("a", 0) + 1).apply() }
        act("Шрифт") { p.edit().putInt("f", p.getInt("f", 0) + 1).apply() }
        act("Фон: следующий градиент") { p.edit().putInt("b", p.getInt("b", 0) + 1).remove("bgimg").apply() }
        box.addView(pill("Фон: своя картинка") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) }, 7) }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
        sb("Прозрачность стекла", "g", 5, 80, 30); sb("Скругление", "r", 6, 40, 22)
        sec("СНЕГ")
        act(if (p.getBoolean("snowOn", true)) "Снег: включён" else "Снег: выключен") { p.edit().putBoolean("snowOn", !p.getBoolean("snowOn", true)).apply() }
        sb("Количество снежинок", "snow", 10, 200, 60)
        sec("ЭКВАЛАЙЗЕР")
        val eq = PlayerService.eq
        if (eq == null) box.addView(tv("Запусти любой трек, и эквалайзер появится здесь.", 13f, 0x99FFFFFF.toInt())) else {
            val lo = eq.bandLevelRange[0].toInt()
            for (b in 0 until eq.numberOfBands) {
                box.addView(tv("${eq.getCenterFreq(b.toShort()) / 1000} Гц", 12f, 0xBBFFFFFF.toInt()))
                box.addView(SeekBar(this).apply { max = eq.bandLevelRange[1] - lo; progress = eq.getBandLevel(b.toShort()) - lo
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) { if (u) eq.setBandLevel(b.toShort(), (v + lo).toShort()) }
                        override fun onStartTrackingTouch(s: SeekBar?) {}
                        override fun onStopTrackingTouch(s: SeekBar?) {} }) })
            }
        }
        return ScrollView(this).apply { addView(box) }
    }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        val u = d?.data
        if (rc == 7 && res == RESULT_OK && u != null) {
            contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            p.edit().putString("bgimg", u.toString()).apply(); recreate()
        }
    }
}
