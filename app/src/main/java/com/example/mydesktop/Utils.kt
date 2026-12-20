package com.example.mydesktop

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

object Ui {
    val ACCENT = 0xFF4C8DFF.toInt()
    val PANEL = 0xF5202226.toInt()
    val SURFACE = 0xFF1B1D21.toInt()
    val TITLEBAR = 0xFF2B2E34.toInt()
    val TITLEBAR_INACTIVE = 0xFF222429.toInt()
    val TEXT = 0xFFFFFFFF.toInt()
    val MUTED = 0xFF9AA0A6.toInt()
    val FIELD = 0x26FFFFFF
    val SELECT = 0x334C8DFF
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
fun View.dp(v: Int): Int = context.dp(v)

fun Context.toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

fun Context.roundRect(color: Int, radiusDp: Int): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

/** Фон с эффектом нажатия и скруглёнными углами. */
fun Context.rippleBg(radiusDp: Int, base: Int = Color.TRANSPARENT, ripple: Int = 0x40FFFFFF): Drawable =
    RippleDrawable(
        ColorStateList.valueOf(ripple),
        if (base == Color.TRANSPARENT) null else roundRect(base, radiusDp),
        roundRect(Color.WHITE, radiusDp)
    )

fun Context.mkText(text: String, sizeSp: Float = 14f, color: Int = Ui.TEXT, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

fun Context.pill(text: String, onClick: () -> Unit): TextView =
    TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = rippleBg(8, Ui.FIELD)
        setOnClickListener { onClick() }
    }

fun SeekBar.onUserChange(cb: (Int) -> Unit) {
    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
            if (fromUser) cb(p)
        }
        override fun onStartTrackingTouch(s: SeekBar?) {}
        override fun onStopTrackingTouch(s: SeekBar?) {}
    })
}

fun Activity.promptText(title: String, initial: String, onOk: (String) -> Unit) {
    val input = EditText(this).apply {
        setText(initial)
        setSelectAllOnFocus(true)
        setTextColor(Color.WHITE)
        isSingleLine = true
    }
    val box = LinearLayout(this).apply {
        setPadding(dp(20), dp(8), dp(20), 0)
        addView(input, LinearLayout.LayoutParams(MATCH, WRAP))
    }
    AlertDialog.Builder(this).setTitle(title).setView(box)
        .setPositiveButton("OK") { _, _ -> onOk(input.text.toString().trim()) }
        .setNegativeButton("Отмена", null)
        .show()
}

/** Кнопка «Пуск»: четыре квадрата. */
class StartIconView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val total = minOf(width, height) * 0.34f
        val gap = total * 0.14f
        val q = (total - gap) / 2f
        val left = width / 2f - total / 2f
        val top = height / 2f - total / 2f
        val r = q * 0.18f
        paint.color = Ui.ACCENT
        for (row in 0..1) for (col in 0..1) {
            val x = left + col * (q + gap)
            val y = top + row * (q + gap)
            rect.set(x, y, x + q, y + q)
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}

enum class Glyph { MIN, MAX, RESTORE, CLOSE, PLAY, PAUSE, PREV, NEXT }

/** Рисованные значки: кнопки окна и медиаплеера. */
class GlyphView(context: Context, glyph: Glyph) : View(context) {
    var glyph: Glyph = glyph
        set(v) {
            field = v
            invalidate()
        }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val m = minOf(width, height).toFloat()
        p.color = Color.WHITE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = maxOf(1.5f, resources.displayMetrics.density * 1.2f)
        val s = m * 0.17f
        when (glyph) {
            Glyph.MIN -> {
                p.style = Paint.Style.STROKE
                c.drawLine(cx - s, cy, cx + s, cy, p)
            }
            Glyph.MAX -> {
                p.style = Paint.Style.STROKE
                c.drawRect(cx - s, cy - s, cx + s, cy + s, p)
            }
            Glyph.RESTORE -> {
                p.style = Paint.Style.STROKE
                val k = s * 0.4f
                c.drawRect(cx - s, cy - k, cx + k, cy + s, p)
                path.reset()
                path.moveTo(cx - k, cy - k)
                path.lineTo(cx - k, cy - s)
                path.lineTo(cx + s, cy - s)
                path.lineTo(cx + s, cy + k)
                path.lineTo(cx + k, cy + k)
                c.drawPath(path, p)
            }
            Glyph.CLOSE -> {
                p.style = Paint.Style.STROKE
                c.drawLine(cx - s, cy - s, cx + s, cy + s, p)
                c.drawLine(cx - s, cy + s, cx + s, cy - s, p)
            }
            Glyph.PLAY -> {
                p.style = Paint.Style.FILL
                val t = m * 0.26f
                path.reset()
                path.moveTo(cx - t * 0.6f, cy - t)
                path.lineTo(cx - t * 0.6f, cy + t)
                path.lineTo(cx + t, cy)
                path.close()
                c.drawPath(path, p)
            }
            Glyph.PAUSE -> {
                p.style = Paint.Style.FILL
                val t = m * 0.24f
                val w = t * 0.45f
                c.drawRect(cx - t * 0.8f, cy - t, cx - t * 0.8f + w, cy + t, p)
                c.drawRect(cx + t * 0.8f - w, cy - t, cx + t * 0.8f, cy + t, p)
            }
            Glyph.PREV -> {
                p.style = Paint.Style.FILL
                val t = m * 0.2f
                c.drawRect(cx - t, cy - t, cx - t * 0.6f, cy + t, p)
                path.reset()
                path.moveTo(cx + t, cy - t)
                path.lineTo(cx + t, cy + t)
                path.lineTo(cx - t * 0.4f, cy)
                path.close()
                c.drawPath(path, p)
            }
            Glyph.NEXT -> {
                p.style = Paint.Style.FILL
                val t = m * 0.2f
                c.drawRect(cx + t * 0.6f, cy - t, cx + t, cy + t, p)
                path.reset()
                path.moveTo(cx - t, cy - t)
                path.lineTo(cx - t, cy + t)
                path.lineTo(cx + t * 0.4f, cy)
                path.close()
                c.drawPath(path, p)
            }
        }
    }
}
