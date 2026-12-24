package com.aliucord.coreplugins

import android.app.Activity
import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.*
import android.os.Build
import android.os.PowerManager
import android.view.ViewGroup
import android.widget.ImageView
import com.aliucord.Constants
import com.aliucord.entities.CorePlugin
import com.aliucord.patcher.after
import java.io.File
import java.util.Collections
import java.util.WeakHashMap

internal class LiveWallpaper : CorePlugin(Manifest("LiveWallpaper")) {
    private val views = Collections.newSetFromMap(WeakHashMap<ImageView, Boolean>())
    private val tagName = "ac_live_wallpaper"

    init {
        manifest.description = "Animated wallpaper from Aliucord/wallpaper.gif (or .webp, .png, .jpg)"
    }

    override fun start(context: Context) {
        patcher.after<Activity>("onResume") {
            try {
                attach(this)
            } catch (e: Throwable) {
                logger.error("Failed to show wallpaper", e)
            }
        }
    }

    private fun attach(activity: Activity) {
        val root = activity.window.decorView as ViewGroup
        root.findViewWithTag<ImageView>(tagName)?.let { root.removeView(it) }

        val file = listOf("gif", "webp", "png", "jpg")
            .map { File(Constants.BASE_PATH, "wallpaper.$it") }
            .firstOrNull { it.isFile } ?: return

        val view = ImageView(activity).apply {
            tag = tagName
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0.15f // 0.05 = barely visible, 0.3 = bright
            isClickable = false
            isFocusable = false
        }

        if (Build.VERSION.SDK_INT >= 28) {
            val drawable = ImageDecoder.decodeDrawable(ImageDecoder.createSource(file))
            view.setImageDrawable(drawable)
            val power = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (drawable is AnimatedImageDrawable && !power.isPowerSaveMode) drawable.start()
        } else {
            view.setImageURI(android.net.Uri.fromFile(file))
        }

        root.addView(view, ViewGroup.LayoutParams(-1, -1))
        views.add(view)
    }

    override fun stop(context: Context) {
        patcher.unpatchAll()
        views.forEach { (it.parent as? ViewGroup)?.removeView(it) }
        views.clear()
    }
}
