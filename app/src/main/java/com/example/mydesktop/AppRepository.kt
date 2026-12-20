package com.example.mydesktop

import android.app.Activity
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.os.Build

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
     * Запуск приложения. Если передан bounds, система попробует открыть приложение
     * в окне такого размера. Это работает только при включённом режиме freeform.
     */
    fun launch(activity: Activity, app: AppEntry, bounds: Rect?) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            if (bounds != null && Build.VERSION.SDK_INT >= 24) {
                val opts = ActivityOptions.makeBasic().setLaunchBounds(bounds)
                activity.startActivity(intent, opts.toBundle())
            } else {
                activity.startActivity(intent)
            }
        } catch (e: Exception) {
            activity.toast("Не удалось открыть ${app.label}")
        }
    }
}
