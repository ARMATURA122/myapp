package com.armatura.mystats

import android.app.ActivityManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.*
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId

fun time(ms: Long) = "${ms / 3600000} ч ${ms / 60000 % 60} мин"
private fun gb(b: Long) = "%.1f ГБ".format(b / 1073741824.0)

fun deviceInfo(c: Context): List<Pair<String, String>> {
    val mem = ActivityManager.MemoryInfo()
    c.getSystemService(ActivityManager::class.java).getMemoryInfo(mem)
    val disk = StatFs(Environment.getDataDirectory().path)
    val bat = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val m = c.resources.displayMetrics
    val cpu = if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE
    return listOf(
        "Телефон" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Процессор" to "$cpu, ядер: ${Runtime.getRuntime().availableProcessors()}",
        "ОЗУ" to "свободно ${gb(mem.availMem)} из ${gb(mem.totalMem)}",
        "Память" to "свободно ${gb(disk.availableBytes)} из ${gb(disk.totalBytes)}",
        "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "Прошивка" to Build.DISPLAY,
        "Патч безопасности" to Build.VERSION.SECURITY_PATCH,
        "Ядро" to (System.getProperty("os.version") ?: "?"),
        "Экран" to "${m.widthPixels}×${m.heightPixels}",
        "Батарея" to "${bat?.getIntExtra("level", 0)}%, ${(bat?.getIntExtra("temperature", 0) ?: 0) / 10.0} °C",
        "Без перезагрузки" to time(SystemClock.elapsedRealtime())
    )
}

// время приложений на экране с начала суток
fun usage(c: Context): List<Pair<String, Long>> {
    val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val now = System.currentTimeMillis()
    val events = c.getSystemService(UsageStatsManager::class.java).queryEvents(start, now)
    val e = UsageEvents.Event()
    val open = mutableMapOf<String, Long>()
    val total = mutableMapOf<String, Long>()
    while (events.getNextEvent(e)) {
        if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) open[e.packageName] = e.timeStamp
        if (e.eventType == UsageEvents.Event.ACTIVITY_PAUSED) open.remove(e.packageName)?.let {
            total.merge(e.packageName, e.timeStamp - it, Long::plus)
        }
    }
    open.forEach { (p, t) -> total.merge(p, now - t, Long::plus) }
    val pm = c.packageManager
    return total.map { (p, t) ->
        val name = try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() } catch (x: Exception) { p }
        name to t
    }.sortedByDescending { it.second }
}

class StatsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val info = deviceInfo(context).toMap()
        val v = RemoteViews(context.packageName, R.layout.widget)
        v.setTextViewText(R.id.text, "Экран сегодня: ${time(usage(context).sumOf { it.second })}\n" +
            "Батарея: ${info["Батарея"]}\nОЗУ: ${info["ОЗУ"]}")
        manager.updateAppWidget(ids, v)
    }
}
