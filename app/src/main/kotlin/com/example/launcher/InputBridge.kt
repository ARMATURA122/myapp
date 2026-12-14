package com.example.launcher

import android.view.KeyEvent

/** Сюда ядро игры (GLFW-мост) подключится на этапе 2б. */
interface InputSink {
    fun key(glfw: Int, down: Boolean)
    fun text(codepoint: Int)
    fun mouseMove(dx: Float, dy: Float)
    fun mouseButton(button: Int, down: Boolean)
    fun scroll(dy: Float)
}

object Glfw {
    /** Android keycode -> GLFW keycode, -1 если клавиша не поддерживается. */
    fun fromAndroid(code: Int): Int {
        if (code in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) return 65 + (code - KeyEvent.KEYCODE_A)
        if (code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) return 48 + (code - KeyEvent.KEYCODE_0)
        if (code in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12) return 290 + (code - KeyEvent.KEYCODE_F1)
        return when (code) {
            KeyEvent.KEYCODE_SPACE -> 32
            KeyEvent.KEYCODE_APOSTROPHE -> 39
            KeyEvent.KEYCODE_COMMA -> 44
            KeyEvent.KEYCODE_MINUS -> 45
            KeyEvent.KEYCODE_PERIOD -> 46
            KeyEvent.KEYCODE_SLASH -> 47
            KeyEvent.KEYCODE_SEMICOLON -> 59
            KeyEvent.KEYCODE_EQUALS -> 61
            KeyEvent.KEYCODE_LEFT_BRACKET -> 91
            KeyEvent.KEYCODE_BACKSLASH -> 92
            KeyEvent.KEYCODE_RIGHT_BRACKET -> 93
            KeyEvent.KEYCODE_GRAVE -> 96
            KeyEvent.KEYCODE_ESCAPE -> 256
            KeyEvent.KEYCODE_ENTER -> 257
            KeyEvent.KEYCODE_TAB -> 258
            KeyEvent.KEYCODE_DEL -> 259
            KeyEvent.KEYCODE_INSERT -> 260
            KeyEvent.KEYCODE_FORWARD_DEL -> 261
            KeyEvent.KEYCODE_DPAD_RIGHT -> 262
            KeyEvent.KEYCODE_DPAD_LEFT -> 263
            KeyEvent.KEYCODE_DPAD_DOWN -> 264
            KeyEvent.KEYCODE_DPAD_UP -> 265
            KeyEvent.KEYCODE_PAGE_UP -> 266
            KeyEvent.KEYCODE_PAGE_DOWN -> 267
            KeyEvent.KEYCODE_MOVE_HOME -> 268
            KeyEvent.KEYCODE_MOVE_END -> 269
            KeyEvent.KEYCODE_CAPS_LOCK -> 280
            KeyEvent.KEYCODE_SHIFT_LEFT -> 340
            KeyEvent.KEYCODE_CTRL_LEFT -> 341
            KeyEvent.KEYCODE_ALT_LEFT -> 342
            KeyEvent.KEYCODE_SHIFT_RIGHT -> 344
            KeyEvent.KEYCODE_CTRL_RIGHT -> 345
            KeyEvent.KEYCODE_ALT_RIGHT -> 346
            else -> -1
        }
    }
}
