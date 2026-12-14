package com.example.launcher

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Choreographer
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/** Экран проверки ввода: показывает FPS и события клавиатуры/мыши. Позже здесь будет Surface игры. */
class GameActivity : Activity() {
    private lateinit var tv: TextView
    private val log = ArrayDeque<String>()
    private var frames = 0
    private var fps = 0
    private var last = 0L

    private val sink = object : InputSink {
        override fun key(glfw: Int, down: Boolean) = push("клавиша $glfw ${if (down) "вниз" else "вверх"}")
        override fun text(codepoint: Int) = push("символ ${String(Character.toChars(codepoint))}")
        override fun mouseMove(dx: Float, dy: Float) = push("мышь dx=${dx.toInt()} dy=${dy.toInt()}")
        override fun mouseButton(button: Int, down: Boolean) = push("кнопка мыши $button ${if (down) "вниз" else "вверх"}")
        override fun scroll(dy: Float) = push("колесо $dy")
    }

    private val frameCb = object : Choreographer.FrameCallback {
        override fun doFrame(t: Long) {
            frames++
            if (t - last >= 1_000_000_000L) { fps = frames; frames = 0; last = t; render() }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.BLACK)
            textSize = 14f
            setPadding(32, 32, 32, 32)
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { requestPointerCapture() }
            setOnCapturedPointerListener { _, e -> handleMotion(e); true }
        }
        setContentView(tv)
        tv.requestFocus()
        render()
    }

    override fun onResume() { super.onResume(); Choreographer.getInstance().postFrameCallback(frameCb) }
    override fun onPause() { super.onPause(); Choreographer.getInstance().removeFrameCallback(frameCb) }

    private fun push(s: String) {
        log.addLast(s)
        if (log.size > 14) log.removeFirst()
        render()
    }

    private fun render() {
        tv.text = "FPS: $fps\nТап по экрану — захват мыши. Назад — выход.\n\n" + log.joinToString("\n")
    }

    private fun handleMotion(e: MotionEvent) {
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_HOVER_MOVE -> sink.mouseMove(e.x, e.y)
            MotionEvent.ACTION_SCROLL -> sink.scroll(e.getAxisValue(MotionEvent.AXIS_VSCROLL))
            MotionEvent.ACTION_BUTTON_PRESS -> sink.mouseButton(btn(e.actionButton), true)
            MotionEvent.ACTION_BUTTON_RELEASE -> sink.mouseButton(btn(e.actionButton), false)
        }
    }

    private fun btn(b: Int) = when (b) {
        MotionEvent.BUTTON_PRIMARY -> 0
        MotionEvent.BUTTON_SECONDARY -> 1
        MotionEvent.BUTTON_TERTIARY -> 2
        else -> 0
    }

    override fun onGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_SCROLL) { handleMotion(e); return true }
        return super.onGenericMotionEvent(e)
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e)
        val g = Glfw.fromAndroid(e.keyCode)
        if (g < 0) return super.dispatchKeyEvent(e)
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (e.repeatCount == 0) sink.key(g, true)
            if (e.unicodeChar > 31) sink.text(e.unicodeChar)
        } else if (e.action == KeyEvent.ACTION_UP) {
            sink.key(g, false)
        }
        return true
    }
}
