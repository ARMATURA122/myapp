package com.example.mydesktop

import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var preview: ImageView
    private lateinit var column: LinearLayout

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) WallpaperStore.importAsync(this, uri) { refreshPreview() }
    }

    private val swatches = intArrayOf(
        0xFF1B2735.toInt(), 0xFF000000.toInt(), 0xFF263238.toInt(), 0xFF1A237E.toInt(),
        0xFF004D40.toInt(), 0xFF4A148C.toInt(), 0xFF880E4F.toInt(), 0xFFB71C1C.toInt(),
        0xFFE65100.toInt(), 0xFFF5F5F5.toInt()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)

        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(48))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(0xFF15171A.toInt())
            addView(column)
        }
        setContentView(scroll)

        text("Настройки рабочего стола", 22f, Color.WHITE, bold = true)

        buildWallpaperSection()
        buildDesktopSection()
        buildTaskbarSection()
        buildSystemSection()
    }

    // ------------------------------------------------------------------ sections

    private fun buildWallpaperSection() {
        section("Обои")
        text(
            "Эти обои действуют только внутри лаунчера. Обои телефона не используются и не меняются.",
            13f, 0xFF9AA0A6.toInt()
        )

        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
        }
        column.addView(preview, LinearLayout.LayoutParams(MATCH, dp(180)).apply { topMargin = dp(8) })

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        buttons.addView(button("Выбрать изображение") { picker.launch(arrayOf("image/*")) })
        buttons.addView(button("Сбросить") {
            WallpaperStore.clear(this)
            prefs.wallpaperMode = "default"
            refreshPreview()
        })
        column.addView(buttons)

        label("Как показывать изображение")
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val options = listOf("fill" to "Заполнить экран (с обрезкой)", "fit" to "Вписать целиком", "center" to "По центру")
        for ((value, title) in options) {
            val rb = RadioButton(this).apply {
                text = title
                setTextColor(Color.WHITE)
                id = View.generateViewId()
                isChecked = prefs.wallpaperScale == value
                setOnClickListener { prefs.wallpaperScale = value; refreshPreview() }
            }
            group.addView(rb)
        }
        column.addView(group)

        label("Цвет фона (однотонный фон и поля в режиме «Вписать»)")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val sw = HorizontalScrollWrap()
        for (c in swatches) {
            val v = View(this).apply {
                background = roundRect(c, 20).also { it.setStroke(dp(2), 0x55FFFFFF) }
                setOnClickListener {
                    prefs.wallpaperColor = c
                    if (prefs.wallpaperMode != "image") prefs.wallpaperMode = "color"
                    refreshPreview()
                }
            }
            row.addView(v, LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(10) })
        }
        sw.addView(row)
        column.addView(sw)

        seek("Затемнение обоев", 0, 80, prefs.dim, "%") { prefs.dim = it }

        refreshPreview()
    }

    private fun buildDesktopSection() {
        section("Рабочий стол")
        seek("Размер значков", 40, 96, prefs.iconSize, " dp") { prefs.iconSize = it }
        switchRow("Подписи под значками", null, prefs.showLabels) { prefs.showLabels = it }
    }

    private fun buildTaskbarSection() {
        section("Панель задач")
        seek("Высота панели", 40, 72, prefs.taskbarHeight, " dp") { prefs.taskbarHeight = it }
        seek("Непрозрачность панели", 0, 100, prefs.taskbarAlpha * 100 / 255, "%") {
            prefs.taskbarAlpha = it * 255 / 100
        }
        switchRow("24-часовой формат времени", null, prefs.use24h) { prefs.use24h = it }
    }

    private fun buildSystemSection() {
        section("Система")
        switchRow(
            "Открывать приложения в окне",
            "Работает только если на устройстве включены окна произвольной формы " +
                "(Параметры разработчика → «Окна произвольной формы»). Иначе приложения откроются на весь экран. " +
                "Отдельно открыть в окне можно через долгое нажатие на значок.",
            prefs.windowed
        ) { prefs.windowed = it }
        switchRow("Только альбомная ориентация", null, prefs.landscapeOnly) { prefs.landscapeOnly = it }
        switchRow("Скрывать строку состояния", "Её можно вытянуть свайпом сверху.", prefs.hideStatusBar) {
            prefs.hideStatusBar = it
        }
        column.addView(button("Сделать лаунчером по умолчанию") {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        })
    }

    // ------------------------------------------------------------------ preview

    private fun refreshPreview() {
        when {
            prefs.wallpaperMode == "image" && WallpaperStore.exists(this) -> {
                preview.background = roundRect(prefs.wallpaperColor, 12)
                preview.scaleType = when (prefs.wallpaperScale) {
                    "fit" -> ImageView.ScaleType.FIT_CENTER
                    "center" -> ImageView.ScaleType.CENTER
                    else -> ImageView.ScaleType.CENTER_CROP
                }
                preview.setImageBitmap(WallpaperStore.load(this, 800, 480))
            }
            prefs.wallpaperMode == "color" -> {
                preview.setImageDrawable(null)
                preview.background = roundRect(prefs.wallpaperColor, 12)
            }
            else -> {
                preview.setImageDrawable(null)
                preview.background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF0F2027.toInt(), 0xFF203A43.toInt(), 0xFF2C5364.toInt())
                )
            }
        }
    }

    // ------------------------------------------------------------------ view helpers

    private fun HorizontalScrollWrap() = android.widget.HorizontalScrollView(this).apply {
        isHorizontalScrollBarEnabled = false
    }

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val tv = TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        column.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(4) })
        return tv
    }

    private fun section(title: String) {
        val tv = text(title, 17f, 0xFF7FB2FF.toInt(), bold = true)
        (tv.layoutParams as LinearLayout.LayoutParams).topMargin = dp(28)
    }

    private fun label(s: String) {
        val tv = text(s, 14f, Color.WHITE)
        (tv.layoutParams as LinearLayout.LayoutParams).topMargin = dp(16)
    }

    private fun button(title: String, onClick: () -> Unit) = TextView(this).apply {
        text = title
        setTextColor(Color.WHITE)
        textSize = 14f
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(12), dp(16), dp(12))
        background = rippleBg(10, 0xFF2B6CFF.toInt())
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply {
            topMargin = dp(12); rightMargin = dp(10)
        }
    }

    private fun switchRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
        val sw = SwitchCompat(this).apply {
            text = title
            isChecked = checked
            textSize = 15f
            setTextColor(Color.WHITE)
            setOnCheckedChangeListener { _, c -> onChange(c) }
        }
        column.addView(sw, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        if (desc != null) text(desc, 12f, 0xFF9AA0A6.toInt())
    }

    private fun seek(
        title: String, min: Int, max: Int, value: Int, unit: String, onChange: (Int) -> Unit
    ) {
        val tv = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f }
        fun update(v: Int) { tv.text = "$title: $v$unit" }
        update(value)
        column.addView(tv, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(16) })

        val sb = SeekBar(this).apply {
            this.max = max - min
            progress = value - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = p + min
                    update(v)
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        column.addView(sb, LinearLayout.LayoutParams(MATCH, WRAP))
    }
}
