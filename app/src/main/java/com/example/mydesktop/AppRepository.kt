package com.example.mydesktop

import android.app.Activity
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.Toast

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val icon: Drawable
) {
    val key: String get() = component.flattenToString()
    val pkg: String get() = component.packageName

    /** Отдельная копия иконки: одну Drawable нельзя безопасно делить между View. */
    fun iconCopy(): Drawable = icon.constantState?.newDrawable()?.mutate() ?: icon
}

object AppRepository {
    private var cascade = 0

    fun load(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(query, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map {
                AppEntry(
                    label = it.loadLabel(pm).toString(),
                    component = ComponentName(it.activityInfo.packageName, it.activityInfo.name),
                    icon = it.loadIcon(pm)
                )
            }
            .sortedBy { it.label.lowercase() }
    }

    /**
     * Запуск приложения. В оконном режиме просим систему открыть его в окне
     * заданного размера. Это сработает только если на устройстве включён freeform
     * (Параметры разработчика → «Окна произвольной формы»). Иначе приложение
     * откроется как обычно, на весь экран.
     */
    fun launch(activity: Activity, app: AppEntry, windowed: Boolean) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            if (windowed && Build.VERSION.SDK_INT >= 24) {
                val dm = activity.resources.displayMetrics
                val w = (dm.widthPixels * 0.62f).toInt()
                val h = (dm.heightPixels * 0.70f).toInt()
                val step = activity.dp(36) * (cascade % 5)
                cascade++
                val left = (dm.widthPixels - w) / 2 - activity.dp(72) + step
                val top = activity.dp(24) + step
                val opts = ActivityOptions.makeBasic().setLaunchBounds(Rect(left, top, left + w, top + h))
                activity.startActivity(intent, opts.toBundle())
            } else {
                activity.startActivity(intent)
            }
        } catch (e: Exception) {
            Toast.makeText(activity, "Не удалось открыть ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }
}
