package com.example.mydesktop

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Служба специальных возможностей: ловит кнопку Win и сочетания клавиш в любых
 * приложениях, а также умеет блокировать экран, делать скриншот и открывать недавние.
 * Содержимое экрана не читается.
 */
class KeyService : AccessibilityService() {

    companion object {
        var instance: KeyService? = null

        fun global(ctx: Context, action: Int): Boolean {
            val s = instance
            if (s == null) {
                ctx.toast("Включите службу «Мой рабочий стол» в специальных возможностях")
                return false
            }
            return s.performGlobalAction(action)
        }
    }

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!Prefs(this).shortcutsOn) return false
        // Когда лаунчер на экране, клавиши обрабатывает сама Activity.
        if (MainActivity.foreground) return false
        return Shortcuts.handle(this, event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}

/** Разбор клавиатурных сочетаний (как в Windows). */
object Shortcuts {
    private var metaDown = false
    private var metaCombo = false
    private val consumed = HashSet<Int>()

    fun handle(ctx: Context, e: KeyEvent): Boolean {
        val code = e.keyCode
        val down = e.action == KeyEvent.ACTION_DOWN

        if (code == KeyEvent.KEYCODE_META_LEFT || code == KeyEvent.KEYCODE_META_RIGHT) {
            if (down) {
                if (e.repeatCount == 0) {
                    metaDown = true
                    metaCombo = false
                }
            } else {
                val alone = metaDown && !metaCombo
                metaDown = false
                if (alone) Commands.run(ctx, "start")
            }
            return true
        }

        if (!down) return consumed.remove(code)
        if (e.repeatCount > 0 && consumed.contains(code)) return true

        val meta = e.isMetaPressed || metaDown
        val alt = e.isAltPressed
        val ctrl = e.isCtrlPressed
        val shift = e.isShiftPressed

        val cmd: String? = when {
            meta && shift && code == KeyEvent.KEYCODE_S -> "screenshot"
            meta -> when (code) {
                KeyEvent.KEYCODE_D -> "desktop"
                KeyEvent.KEYCODE_E -> "explorer"
                KeyEvent.KEYCODE_I -> "settings"
                KeyEvent.KEYCODE_R -> "run"
                KeyEvent.KEYCODE_A -> "quick"
                KeyEvent.KEYCODE_N -> "notifications"
                KeyEvent.KEYCODE_L -> "lock"
                KeyEvent.KEYCODE_TAB -> "taskview"
                KeyEvent.KEYCODE_M -> "minimize_all"
                KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_Q -> "start_search"
                KeyEvent.KEYCODE_DPAD_UP -> "win_max"
                KeyEvent.KEYCODE_DPAD_DOWN -> "win_down"
                KeyEvent.KEYCODE_DPAD_LEFT -> "win_left"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "win_right"
                KeyEvent.KEYCODE_SYSRQ -> "screenshot"
                in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> "app_" + (code - KeyEvent.KEYCODE_1 + 1)
                else -> null
            }
            alt && code == KeyEvent.KEYCODE_F4 -> "close_window"
            alt && code == KeyEvent.KEYCODE_TAB -> "next_window"
            ctrl && shift && code == KeyEvent.KEYCODE_ESCAPE -> "taskview"
            code == KeyEvent.KEYCODE_SYSRQ -> "screenshot"
            else -> null
        }
        if (cmd == null) return false

        if (meta) metaCombo = true
        consumed.add(code)
        Commands.run(ctx, cmd)
        return true
    }
}

object Commands {
    const val ACTION = "com.example.mydesktop.CMD"

    fun run(ctx: Context, cmd: String) {
        // Команды, которые выполняет система через службу специальных возможностей
        when (cmd) {
            "lock" -> {
                if (Build.VERSION.SDK_INT >= 28) KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
                else ctx.toast("Блокировка поддерживается на Android 9+")
                return
            }
            "screenshot" -> {
                if (Build.VERSION.SDK_INT >= 28) KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
                else ctx.toast("Скриншот по клавише поддерживается на Android 9+")
                return
            }
            "taskview" -> {
                KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_RECENTS)
                return
            }
            "split" -> {
                KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                return
            }
        }

        val act = MainActivity.current
        if (act != null && MainActivity.foreground) {
            act.runCommand(cmd)
            return
        }
        if (cmd == "win_left" || cmd == "win_right") {
            // В чужом приложении Win+← / → включает разделённый экран
            KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            return
        }
        if (cmd == "desktop") {
            KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_HOME)
            return
        }
        val i = Intent(ctx, MainActivity::class.java)
            .setAction(ACTION)
            .putExtra("cmd", cmd)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
            KeyService.global(ctx, AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }
}
