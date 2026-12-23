package com.armatura.aura

import android.content.Context
import android.graphics.*
import android.view.View

class IconView(c: Context, var kind: Int, var color: Int = Color.WHITE) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private fun path(vararg v: Float, close: Boolean = false): Path = Path().apply {
        moveTo(v[0], v[1]); var i = 2; while (i < v.size) { lineTo(v[i], v[i + 1]); i += 2 }; if (close) close()
    }
    override fun onDraw(c: Canvas) {
        c.scale(width / 24f, height / 24f); p.color = color; p.style = Paint.Style.STROKE
        fun fill(pa: Path) { p.style = Paint.Style.FILL; c.drawPath(pa, p); p.style = Paint.Style.STROKE }
        when (kind) {
            0 -> { c.drawRoundRect(3f, 6f, 21f, 19f, 3f, 3f, p); c.drawLine(3f, 10f, 21f, 10f, p) }
            1 -> { c.save(); c.rotate(-45f, 12f, 12f); c.drawRoundRect(1f, 9f, 13f, 15f, 3f, 3f, p); c.drawRoundRect(11f, 9f, 23f, 15f, 3f, 3f, p); c.restore() }
            2 -> { c.drawCircle(12f, 12f, 9f, p); c.drawOval(7f, 3f, 17f, 21f, p); c.drawLine(3f, 12f, 21f, 12f, p) }
            3 -> { c.drawCircle(12f, 12f, 3f, p); c.drawCircle(12f, 12f, 7f, p); for (i in 0 until 8) { c.save(); c.rotate(i * 45f, 12f, 12f); c.drawLine(12f, 2.5f, 12f, 5f, p); c.restore() } }
            4 -> fill(path(7f, 4f, 20f, 12f, 7f, 20f, close = true))
            5 -> { p.style = Paint.Style.FILL; c.drawRoundRect(5f, 4f, 10f, 20f, 1.5f, 1.5f, p); c.drawRoundRect(14f, 4f, 19f, 20f, 1.5f, 1.5f, p); p.style = Paint.Style.STROKE }
            6 -> { fill(path(5f, 5f, 16f, 12f, 5f, 19f, close = true)); c.drawLine(19f, 5f, 19f, 19f, p) }
            7 -> { fill(path(19f, 5f, 8f, 12f, 19f, 19f, close = true)); c.drawLine(5f, 5f, 5f, 19f, p) }
            8 -> { c.drawPath(path(3f, 7f, 8f, 7f, 16f, 17f, 21f, 17f), p); c.drawPath(path(3f, 17f, 8f, 17f, 16f, 7f, 21f, 7f), p); c.drawPath(path(18f, 4f, 21f, 7f, 18f, 10f), p); c.drawPath(path(18f, 14f, 21f, 17f, 18f, 20f), p) }
            9 -> { c.drawRoundRect(4f, 6f, 20f, 18f, 5f, 5f, p); fill(path(16f, 2.5f, 21f, 6f, 16f, 9.5f, close = true)) }
            10 -> { c.drawLine(12f, 4f, 12f, 15f, p); c.drawPath(path(7f, 10f, 12f, 15f, 17f, 10f), p); c.drawLine(5f, 20f, 19f, 20f, p) }
            11 -> { c.drawLine(12f, 5f, 12f, 19f, p); c.drawLine(5f, 12f, 19f, 12f, p) }
        }
    }
}

class SnowView(c: Context, n: Int) : View(c) {
    private val r = java.util.Random()
    private val x = FloatArray(n) { r.nextFloat() }
    private val y = FloatArray(n) { r.nextFloat() }
    private val s = FloatArray(n) { 0.0012f + r.nextFloat() * 0.003f }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    override fun onDraw(c: Canvas) {
        for (i in x.indices) {
            y[i] += s[i]; x[i] += Math.sin((y[i] * 18 + i).toDouble()).toFloat() * 0.0007f
            if (y[i] > 1f) { y[i] = 0f; x[i] = r.nextFloat() }
            paint.alpha = 110 + (i % 4) * 35
            c.drawCircle(x[i] * width, y[i] * height, 2f + (i % 4) * 1.6f, paint)
        }
        postInvalidateOnAnimation()
    }
}
