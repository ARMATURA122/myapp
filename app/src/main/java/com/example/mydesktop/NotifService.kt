package com.example.mydesktop

import android.app.Notification
import android.app.PendingIntent
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

class NotifItem(
    val key: String,
    val pkg: String,
    val appName: String,
    val title: String,
    val text: String,
    val time: Long,
    val icon: Drawable?,
    val intent: PendingIntent?
)

/**
 * Забирает уведомления в собственный центр уведомлений.
 * Если включено «скрывать из шторки», оригинал убирается из системной шторки,
 * но копия остаётся в центре уведомлений лаунчера.
 */
class NotifService : NotificationListenerService() {

    companion object {
        var instance: NotifService? = null
        var connected = false
        val items = ArrayList<NotifItem>()
        val listeners = CopyOnWriteArrayList<() -> Unit>()
        private val cancelledByUs = HashSet<String>()
        private val SKIP_CATEGORIES = setOf(
            Notification.CATEGORY_CALL, Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_PROGRESS, Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_ALARM
        )

        fun notifyChanged() {
            for (l in listeners) l()
        }

        fun dismiss(item: NotifItem) {
            items.remove(item)
            try { instance?.cancelNotification(item.key) } catch (e: Exception) { }
            notifyChanged()
        }

        fun clearAll() {
            val copy = ArrayList(items)
            items.clear()
            for (i in copy) {
                try { instance?.cancelNotification(i.key) } catch (e: Exception) { }
            }
            notifyChanged()
        }
    }

    override fun onListenerConnected() {
        instance = this
        connected = true
        try {
            activeNotifications?.forEach { add(it, false) }
        } catch (e: Exception) { }
        notifyChanged()
    }

    override fun onListenerDisconnected() {
        connected = false
        instance = null
        notifyChanged()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (add(sbn, Prefs(this).hideBanners)) notifyChanged()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val k = sbn.key
        if (cancelledByUs.remove(k)) return
        if (items.removeAll { it.key == k }) notifyChanged()
    }

    private fun add(sbn: StatusBarNotification, cancel: Boolean): Boolean {
        val n = sbn.notification ?: return false
        if (sbn.packageName == packageName) return false
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        if (!sbn.isClearable || sbn.isOngoing) return false
        val cat = n.category
        if (cat != null && cat in SKIP_CATEGORIES) return false

        val extras = n.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras?.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        if (title.isEmpty() && text.isEmpty()) return false

        val pm = packageManager
        var name = sbn.packageName
        var icon: Drawable? = null
        try {
            name = pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
            icon = pm.getApplicationIcon(sbn.packageName)
        } catch (e: Exception) { }

        items.removeAll { it.key == sbn.key }
        items.add(0, NotifItem(sbn.key, sbn.packageName, name, title, text, sbn.postTime, icon, n.contentIntent))
        while (items.size > 100) items.removeAt(items.size - 1)

        if (cancel) {
            cancelledByUs.add(sbn.key)
            try { cancelNotification(sbn.key) } catch (e: Exception) { cancelledByUs.remove(sbn.key) }
        }
        return true
    }
}
