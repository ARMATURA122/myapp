package com.armatura.phonedoctor

import android.app.*
import android.app.admin.DevicePolicyManager
import android.bluetooth.BluetoothAdapter
import android.content.*
import android.content.pm.ApplicationInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.*
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.*

class MainActivity : Activity() {
    lateinit var out: TextView
    var report = ""

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 60, 24, 24) }
        val row = LinearLayout(this)
        fun btn(t: String, f: () -> Unit) = row.addView(Button(this).apply { text = t; setOnClickListener { f() } }, LinearLayout.LayoutParams(0, -2, 1f))
        btn("Сканировать") { go() }
        btn("Копировать") { (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("r", report)); Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show() }
        btn("Отправить") { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report), "Отчёт")) }
        out = TextView(this).apply { textSize = 14f; setTextIsSelectable(true); text = "Нажми «Сканировать»" }
        root.addView(row); root.addView(ScrollView(this).apply { addView(out) })
        setContentView(root)
    }

    fun go() {
        out.text = "Сканирую..."
        Thread {
            val r = try { scan() } catch (e: Throwable) { "Ошибка: $e" }
            report = r
            runOnUiThread { out.text = r }
        }.start()
    }

    @Suppress("DEPRECATION")
    fun scan(): String {
        val w = ArrayList<String>(); val sb = StringBuilder()
        fun h(t: String) { sb.append("\n== $t ==\n") }
        fun l(t: String) { sb.append("• $t\n") }
        val pm = packageManager; val cr = contentResolver

        h("Система")
        l("Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}")
        val hrs = SystemClock.elapsedRealtime() / 3600000
        l("Без перезагрузки: $hrs ч")
        val bi = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))!!
        val lvl = bi.getIntExtra("level", 0) * 100 / bi.getIntExtra("scale", 100)
        val tmp = bi.getIntExtra("temperature", 0) / 10.0
        val hl = bi.getIntExtra("health", 2)
        val psm = (getSystemService(POWER_SERVICE) as PowerManager).isPowerSaveMode
        l("Батарея $lvl%, $tmp°C, здоровье=${if (hl == 2) "норма" else "код $hl"}, экономия=${if (psm) "ВКЛ" else "выкл"}")
        if (lvl < 20) w.add("Низкий заряд ($lvl%): система режет сеть и фоновые приложения.")
        if (psm) w.add("Включена экономия батареи: может отключать Wi-Fi/Bluetooth и фон.")
        if (tmp > 40) w.add("Батарея горячая ($tmp°C): перегрев вызывает сбои радио.")
        if (hl != 2) w.add("Состояние батареи не «норма» (код $hl).")
        val mi = ActivityManager.MemoryInfo(); (getSystemService(ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        l("RAM свободно ${mi.availMem / 1048576} из ${mi.totalMem / 1048576} МБ")
        if (mi.lowMemory || mi.availMem * 100 / mi.totalMem < 12) w.add("Мало свободной памяти: система закрывает приложения и показывает окна про закрытие.")
        val sf = StatFs(Environment.getDataDirectory().path)
        val fp = sf.availableBytes * 100 / sf.totalBytes
        l("Хранилище свободно $fp%")
        if (fp < 10) w.add("Мало места ($fp%): телефон тормозит и глючит.")
        if (hrs > 24 * 14) w.add("Телефон не перезагружали больше 2 недель.")

        h("Связь")
        val air = Settings.Global.getInt(cr, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        l("Режим полёта: ${if (air) "ВКЛ" else "выкл"}")
        l("Wi-Fi: ${(applicationContext.getSystemService(WIFI_SERVICE) as WifiManager).isWifiEnabled}")
        l("Bluetooth: ${BluetoothAdapter.getDefaultAdapter()?.isEnabled}")
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val vpn = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        l("VPN: ${if (vpn) "ВКЛ" else "нет"}")
        if (vpn) w.add("Активен VPN: проверь, не он ли рвёт сеть.")

        h("Звонки и звук")
        val au = getSystemService(AUDIO_SERVICE) as AudioManager
        val vv = au.getStreamVolume(AudioManager.STREAM_VOICE_CALL); val vm = au.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
        l("Громкость разговора $vv/$vm, микрофон ${if (au.isMicrophoneMute) "ВЫКЛ" else "вкл"}, громкая связь=${au.isSpeakerphoneOn}")
        if (vv <= 1) w.add("Громкость разговорного динамика почти на нуле: поставь выше во время звонка.")
        if (au.isMicrophoneMute) w.add("Микрофон заглушён системой.")
        for (d in au.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            val n = when (d.type) { 3 -> "проводная гарнитура"; 4 -> "проводные наушники"; 7 -> "Bluetooth SCO"; 8 -> "Bluetooth A2DP"; 22 -> "USB-гарнитура"; 26 -> "BLE-гарнитура"; else -> null }
            if (n != null) { l("Аудиовыход: $n (${d.productName})"); w.add("Подключено аудио-устройство «$n»: звонок может идти на него, а не в динамик.") }
        }
        val dnd = (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).currentInterruptionFilter
        l("Не беспокоить: ${if (dnd <= 1) "выкл" else "ВКЛ (режим $dnd)"}")
        if (dnd > 1) w.add("Включён «Не беспокоить»: звонки могут не звонить или глушиться.")
        val dial = (getSystemService(TELECOM_SERVICE) as TelecomManager).defaultDialerPackage
        l("Приложение звонков: $dial")

        h("Опасные настройки")
        if (Settings.Global.getInt(cr, "development_settings_enabled", 0) == 1) l("Режим разработчика включён")
        if (Settings.Global.getInt(cr, "always_finish_activities", 0) == 1) w.add("В настройках разработчика включено «Не сохранять действия»: приложения вылетают и перезапускаются.")
        val acc = Settings.Secure.getString(cr, "enabled_accessibility_services")
        if (!acc.isNullOrEmpty()) { l("Спецвозможности: $acc"); w.add("Включены службы спецвозможностей — они могут вмешиваться в окна, звонки и сеть. Проверь список выше.") }
        val nl = Settings.Secure.getString(cr, "enabled_notification_listeners")
        if (!nl.isNullOrEmpty()) l("Читают уведомления: $nl")
        val adm = (getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager).activeAdmins?.map { it.packageName }
        if (!adm.isNullOrEmpty()) { l("Администраторы устройства: $adm"); w.add("Есть администраторы устройства: $adm") }

        h("Приложения")
        val ao = getSystemService(AppOpsManager::class.java)
        val now = System.currentTimeMillis()
        val ov = ArrayList<String>(); val radio = ArrayList<String>(); val call = ArrayList<String>(); val bat = ArrayList<String>(); val rec = ArrayList<String>()
        for (p in pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            val ai = p.applicationInfo ?: continue
            if (ai.flags and ApplicationInfo.FLAG_SYSTEM != 0 || p.packageName == packageName) continue
            val n = pm.getApplicationLabel(ai).toString(); val perms = p.requestedPermissions?.toSet() ?: emptySet()
            if ("android.permission.SYSTEM_ALERT_WINDOW" in perms && ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, ai.uid, p.packageName) == AppOpsManager.MODE_ALLOWED) ov.add(n)
            if ("android.permission.CHANGE_WIFI_STATE" in perms || "android.permission.BLUETOOTH_ADMIN" in perms) radio.add(n)
            if ("android.permission.PROCESS_OUTGOING_CALLS" in perms || "android.permission.ANSWER_PHONE_CALLS" in perms) call.add(n)
            if ((getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(p.packageName)) bat.add(n)
            if (now - p.lastUpdateTime < 14L * 86400000) rec.add(n)
        }
        if (ov.isNotEmpty()) { l("Рисуют ПОВЕРХ окон: $ov"); w.add("Приложения с наложением поверх окон (главные подозреваемые в странных окнах): $ov") }
        if (radio.isNotEmpty()) { l("Могут менять Wi-Fi/Bluetooth: $radio"); w.add("Сторонние приложения, которые могут выключать Wi-Fi/Bluetooth: $radio") }
        if (call.isNotEmpty()) { l("Лезут в звонки: $call"); w.add("Сторонние приложения с доступом к управлению звонками: $call") }
        if (bat.isNotEmpty()) l("Без ограничений батареи: $bat")
        if (rec.isNotEmpty()) { l("Установлены/обновлены за 14 дней: $rec"); w.add("Недавно появились/обновились: $rec. Если проблемы начались тогда же, проверь их первыми.") }

        h("Глубокая диагностика (Termux)")
        l("pkg install android-tools, затем adb pair/connect по Wi-Fi (Отладка по Wi-Fi в настройках разработчика)")
        l("adb logcat -b events -d | grep -i -E \"wifi|bluetooth|am_kill\"")
        l("adb shell dumpsys wifi | head -80")
        l("adb shell dumpsys bluetooth_manager | head -80")
        l("adb shell dumpsys audio | head -80")
        l("adb shell dumpsys activity processes | grep -i -E \"kill|anr\"")

        val head = StringBuilder("== ВЫВОД ==\n")
        if (w.isEmpty()) head.append("Явных причин не найдено, нужна глубокая диагностика через Termux (внизу).\n") else w.forEachIndexed { i, s -> head.append("${i + 1}. $s\n") }
        return head.toString() + sb
    }
}
