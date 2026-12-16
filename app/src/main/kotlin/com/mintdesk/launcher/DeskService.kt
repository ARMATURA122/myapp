package com.mintdesk.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView

/** Панель задач MintDesk поверх любых приложений (через специальные возможности). */
class DeskService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private lateinit var prefs: Prefs
    private var bar: TaskbarBar? = null
    private var menu: StartMenu? = null
    private var launched = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = Prefs(this)
        val b = TaskbarBar(this, prefs)
        bar = b

        fun nav(sym: String, action: Int) {
            val t = TextView(this)
            t.text = sym
            t.textSize = 18f
            t.setTextColor(prefs.fg)
            t.gravity = Gravity.CENTER
            t.setPadding(dp(16), 0, dp(16), 0)
            t.setOnClickListener { performGlobalAction(action) }
            b.middle.addView(t, LinearLayout.LayoutParams(WRAP, MATCH))
        }
        nav("◀", GLOBAL_ACTION_BACK)
        nav("●", GLOBAL_ACTION_HOME)
        nav("▣", GLOBAL_ACTION_RECENTS)
        b.startButton.setOnClickListener { toggleMenu() }

        val lp = WindowManager.LayoutParams(
            MATCH, dp(48),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM
        wm.addView(b, lp)
    }

    private fun toggleMenu() {
        if (menu != null) { closeMenu(); return }
        val side: List<Pair<String, () -> Unit>> = listOf(
            "Открыть MintDesk" to {
                closeMenu()
                startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        )
        val m = StartMenu(this, prefs, Apps.load(this), side) { a ->
            closeMenu()
            Apps.launch(this, a.pkg, Apps.cascadeBounds(this, launched++))
        }
        m.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) { closeMenu(); true } else false
        }
        val lp = WindowManager.LayoutParams(
            dp(520), dp(420),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.START
        lp.x = dp(6)
        lp.y = dp(54)
        menu = m
        wm.addView(m, lp)
    }

    private fun closeMenu() {
        menu?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        menu = null
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // на самом рабочем столе MintDesk своя панель, оверлей прячем
        val onDesk = e.className?.toString() == HomeActivity::class.java.name
        bar?.visibility = if (onDesk) View.GONE else View.VISIBLE
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        closeMenu()
        bar?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        bar = null
        super.onDestroy()
    }
}
