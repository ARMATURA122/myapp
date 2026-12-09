package com.armatura.deskos

import android.app.*
import android.content.*
import android.content.pm.ResolveInfo
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.widget.*

class MainActivity : Activity() {
    lateinit var p: SharedPreferences
    lateinit var root: FrameLayout
    lateinit var bg: ImageView
    lateinit var bar: LinearLayout
    var menu: LinearLayout? = null
    var apps = listOf<ResolveInfo>()
    var cnt = 0
    val accents = intArrayOf(0xFFE95420.toInt(), 0xFF3DAEE9.toInt(), 0xFF8E6CEF.toInt(), 0xFF2ECC71.toInt())

    fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    fun accent() = accents[p.getInt("a", 0) % accents.size]
    fun round(c: Int, r: Int) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    fun label(r: ResolveInfo) = r.loadLabel(packageManager).toString()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        p = getSharedPreferences("s", 0)
        root = FrameLayout(this)
        bg = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        root.addView(bg, -1, -1)
        setContentView(root)
        loadBg()

        val clock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END; setPadding(dp(20), dp(40), dp(20), 0) }
        clock.addView(TextClock(this).apply { format24Hour = "HH:mm"; format12Hour = "HH:mm"; textSize = 64f; setTextColor(Color.WHITE); setShadowLayer(8f, 0f, 2f, Color.BLACK) })
        clock.addView(TextClock(this).apply { format24Hour = "EEEE, d MMMM"; format12Hour = "EEEE, d MMMM"; textSize = 16f; setTextColor(Color.WHITE); setShadowLayer(8f, 0f, 2f, Color.BLACK) })
        root.addView(clock, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))

        bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = round(0xDD1E1E24.toInt(), 18); setPadding(dp(10), 0, dp(10), 0) }
        root.addView(bar, FrameLayout.LayoutParams(-1, dp(60), Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })
        apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != packageName }.sortedBy { label(it).lowercase() }
        fillBar()
    }

    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        window.insetsController?.let { it.hide(WindowInsets.Type.systemBars()); it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }
    }

    override fun onBackPressed() { if (menu != null) toggleMenu() }

    fun fillBar() {
        bar.removeAllViews()
        bar.addView(TextView(this).apply { text = "◆"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); background = round(accent(), 12); setOnClickListener { toggleMenu() } }, dp(44), dp(44))
        for (pk in p.getStringSet("pins", setOf())!!) {
            val ri = apps.firstOrNull { it.activityInfo.packageName == pk } ?: continue
            bar.addView(ImageView(this).apply { setImageDrawable(ri.loadIcon(packageManager)); setPadding(dp(6), dp(6), dp(6), dp(6)); setOnClickListener { open(ri) } }, dp(46), dp(46))
        }
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        bar.addView(TextClock(this).apply { format24Hour = "HH:mm"; format12Hour = "HH:mm"; setTextColor(Color.WHITE); textSize = 15f; setPadding(dp(8), 0, dp(8), 0) })
        bar.addView(TextView(this).apply { text = "⚙"; textSize = 24f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setOnClickListener { settings() } }, dp(44), dp(44))
    }

    fun open(ri: ResolveInfo) {
        val i = packageManager.getLaunchIntentForPackage(ri.activityInfo.packageName) ?: return
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val dm = resources.displayMetrics
        val w = dm.widthPixels * p.getInt("w", 85) / 100
        val h = dm.heightPixels * p.getInt("h", 65) / 100
        val off = (cnt++ % 6) * dp(36)
        val l = minOf(dp(12) + off, dm.widthPixels - w)
        val t = dp(60) + off
        val o = ActivityOptions.makeBasic().setLaunchBounds(Rect(l, t, l + w, t + h))
        try { ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType).invoke(o, 5) } catch (e: Throwable) {}
        try { startActivity(i, o.toBundle()) } catch (e: Exception) { startActivity(i) }
    }

    fun toggleMenu() {
        menu?.let { root.removeView(it); menu = null; return }
        val m = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = round(0xF01E1E24.toInt(), 16); setPadding(dp(12), dp(12), dp(12), dp(12)) }
        val q = EditText(this).apply { hint = "Search"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); background = round(0x33FFFFFF, 10); setPadding(dp(12), dp(8), dp(12), dp(8)); isSingleLine = true }
        val g = GridView(this).apply { numColumns = 4; verticalSpacing = dp(8) }
        fun fill(s: String) {
            val l = apps.filter { label(it).contains(s, true) }
            g.adapter = object : BaseAdapter() {
                override fun getCount() = l.size
                override fun getItem(i: Int) = l[i]
                override fun getItemId(i: Int) = i.toLong()
                override fun getView(i: Int, v: View?, par: ViewGroup?): View {
                    val c = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
                    c.addView(ImageView(this@MainActivity).apply { setImageDrawable(l[i].loadIcon(packageManager)) }, dp(48), dp(48))
                    c.addView(TextView(this@MainActivity).apply { text = label(l[i]); setTextColor(Color.WHITE); textSize = 11f; maxLines = 1; gravity = Gravity.CENTER })
                    return c
                }
            }
            g.setOnItemClickListener { _, _, i, _ -> open(l[i]); toggleMenu() }
            g.setOnItemLongClickListener { _, _, i, _ ->
                val s2 = p.getStringSet("pins", setOf())!!.toMutableSet()
                val pk = l[i].activityInfo.packageName
                if (!s2.add(pk)) s2.remove(pk)
                p.edit().putStringSet("pins", s2).apply(); fillBar(); Toast.makeText(this, "Taskbar: " + label(l[i]), Toast.LENGTH_SHORT).show(); true
            }
        }
        q.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { fill(s.toString()) }
        })
        fill("")
        m.addView(q, -1, -2); m.addView(g, -1, -1)
        root.addView(m, FrameLayout.LayoutParams(resources.displayMetrics.widthPixels - dp(24), resources.displayMetrics.heightPixels * 60 / 100, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(84) })
        menu = m
    }

    fun settings() {
        val l = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), dp(10)) }
        fun bar(t: String, k: String, d: Int) {
            l.addView(TextView(this).apply { text = t })
            l.addView(SeekBar(this).apply { min = 30; max = 100; progress = p.getInt(k, d)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, v: Int, u: Boolean) { p.edit().putInt(k, v).apply() }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) {} }) })
        }
        fun btn(t: String, f: () -> Unit) = l.addView(Button(this).apply { text = t; setOnClickListener { f() } })
        bar("Window width %", "w", 85); bar("Window height %", "h", 65)
        btn("Accent color") { p.edit().putInt("a", p.getInt("a", 0) + 1).apply(); fillBar() }
        btn("Wallpaper from gallery") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type = "image/*"; addCategory(Intent.CATEGORY_OPENABLE) }, 1) }
        btn("Live wallpaper (built-in)") {
            p.edit().remove("bg").apply(); loadBg()
            startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, LiveWallpaper::class.java)))
        }
        btn("Reset wallpaper") { p.edit().remove("bg").apply(); loadBg() }
        btn("Enable freeform windows (Developer options)") { try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (e: Exception) {} }
        AlertDialog.Builder(this).setTitle("DeskOS Settings").setView(ScrollView(this).apply { addView(l) }).setPositiveButton("OK", null).show()
    }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        val u = d?.data
        if (rc == 1 && res == RESULT_OK && u != null) {
            contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            p.edit().putString("bg", u.toString()).apply(); loadBg()
        }
    }

    fun loadBg() {
        val u = p.getString("bg", null)
        if (u == null) { bg.setImageDrawable(null); return }
        try { contentResolver.openInputStream(Uri.parse(u))?.use { bg.setImageBitmap(BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })) } } catch (e: Exception) {}
    }
}
