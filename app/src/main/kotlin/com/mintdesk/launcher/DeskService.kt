package com.mintdesk.launcher

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/** Док MintDesk поверх любых приложений (через специальные возможности). */
class DeskService : AccessibilityService() {
    private lateinit var wm: WindowManager
    private lateinit var prefs: Prefs
    private var dock: DockView? = null
    private var menu: StartMenu? = null
    private var launched = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = Prefs(this)
        val d = DockView(this, prefs)
        dock = d
        d.startButton.setOnClickListener { toggleMenu() }
        fillDock()
        val lp = WindowManager.LayoutParams(
            WRAP, WRAP,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = dp(10)
        wm.addView(d, lp)
    }

    private fun fillDock() {
        val d = dock ?: return
        prefs = Prefs(this)
        d.items.removeAllViews()
        d.chip("◀", false) { performGlobalAction(GLOBAL_ACTION_BACK) }
        d.chip("●", false) { performGlobalAction(GLOBAL_ACTION_HOME) }
        d.chip("▣", false) { performGlobalAction(GLOBAL_ACTION_RECENTS) }
        val apps = Apps.load(this)
        val pinned = prefs.dock
        if (pinned.isNotEmpty()) d.separator()
        for (pkg in pinned) {
            val a = apps.firstOrNull { it.pkg == pkg } ?: continue
            d.icon(a.icon.copy(), { launchWindowed(a.pkg) })
        }
    }

    private fun launchWindowed(pkg: String) {
        Apps.launch(this, pkg, Apps.cascadeBounds(this, launched++))
    }

    private fun toggleMenu() {
        if (menu != null) { closeMenu(); return }
        val actions: List<Pair<String, () -> Unit>> = listOf(
            "Открыть MintDesk" to {
                closeMenu()
                startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        )
        val m = StartMenu(this, prefs, Apps.load(this), actions,
            onApp = { a -> closeMenu(); launchWindowed(a.pkg) },
            onLong = { a ->
                if (!prefs.dock.contains(a.pkg)) prefs.dock = prefs.dock + a.pkg
                fillDock()
                Toast.makeText(this, "«${a.label}» закреплено в доке", Toast.LENGTH_SHORT).show()
            })
        m.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) { closeMenu(); true } else false
        }
        val dm = resources.displayMetrics
        val lp = WindowManager.LayoutParams(
            minOf(dp(700), dm.widthPixels - dp(40)),
            minOf(dp(480), dm.heightPixels - dp(150)),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        lp.y = dp(86)
        menu = m
        wm.addView(m, lp)
    }

    private fun closeMenu() {
        menu?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        menu = null
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        // на самом рабочем столе MintDesk свой док, оверлей прячем
        val onDesk = e.className?.toString() == HomeActivity::class.java.name
        dock?.visibility = if (onDesk) View.GONE else View.VISIBLE
        if (!onDesk) fillDock()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        closeMenu()
        dock?.let { try { wm.removeView(it) } catch (e: Exception) { } }
        dock = null
        super.onDestroy()
    }
}
