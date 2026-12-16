package com.mintdesk.launcher

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.widget.Toast

data class AppInfo(val label: String, val pkg: String, val icon: Drawable)

object Apps {
    fun load(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm)) }
            .filter { it.pkg != ctx.packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    /** Запуск приложения в оконной рамке (если Android разрешает freeform), иначе на весь экран. */
    fun launch(ctx: Context, pkg: String, bounds: Rect?) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            val opts = ActivityOptions.makeBasic()
            if (bounds != null) opts.setLaunchBounds(bounds)
            ctx.startActivity(intent, opts.toBundle())
        } catch (e: Exception) {
            Toast.makeText(ctx, "Не удалось открыть: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun cascadeBounds(ctx: Context, n: Int): Rect {
        val dm = ctx.resources.displayMetrics
        val w = (dm.widthPixels * 0.6).toInt()
        val h = (dm.heightPixels * 0.7).toInt()
        val l = ctx.dp(60) + (n % 6) * ctx.dp(32)
        val t = ctx.dp(30) + (n % 6) * ctx.dp(32)
        return Rect(l, t, l + w, t + h)
    }
}
