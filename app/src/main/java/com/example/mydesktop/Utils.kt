package com.example.mydesktop

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.roundRect(color: Int, radiusDp: Int): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

/** Фон с эффектом нажатия (ripple) и скруглёнными углами. */
fun Context.rippleBg(radiusDp: Int, base: Int = Color.TRANSPARENT): Drawable =
    RippleDrawable(
        ColorStateList.valueOf(0x40FFFFFF),
        if (base == Color.TRANSPARENT) null else roundRect(base, radiusDp),
        roundRect(Color.WHITE, radiusDp)
    )

/** Кнопка «Пуск»: четыре квадрата, как в классических рабочих столах. */
class StartIconView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        val total = minOf(width, height) * 0.36f
        val gap = total * 0.14f
        val q = (total - gap) / 2f
        val left = width / 2f - total / 2f
        val top = height / 2f - total / 2f
        val r = q * 0.18f
        for (row in 0..1) for (col in 0..1) {
            val x = left + col * (q + gap)
            val y = top + row * (q + gap)
            rect.set(x, y, x + q, y + q)
            canvas.drawRoundRect(rect, r, r, paint)
        }
    }
}
