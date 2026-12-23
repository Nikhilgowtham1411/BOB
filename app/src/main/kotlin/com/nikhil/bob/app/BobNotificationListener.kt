package com.nikhil.bob.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

/**
 * Optional notification bridge. Notification text is processed locally and never forwarded
 * to the optional Gemini client. The listener only sees notifications exposed by Android.
 */
class BobNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = sequenceOf(
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
        ).filterNotNull().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        if (title.isBlank() && text.isBlank()) return

        // No raw message body in logs or external requests. Only create a local inbox item.
        val item = IncomingNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            appLabel = applicationInfo.loadLabel(packageManager).toString(),
            title = title.take(160),
            text = text.take(1200),
            postedAt = sbn.postTime,
            actions = sbn.notification.actions.orEmpty().mapNotNull { action ->
                val remote = action.remoteInputs.orEmpty()
                if (remote.isEmpty()) null else NotificationReplyCapability(
                    label = action.title?.toString().orEmpty().take(80),
                    pendingIntent = action.actionIntent,
                    remoteInputKeys = remote.map { it.resultKey },
                    freeForm = remote.any { it.allowFreeFormInput },
                )
            },
        )
        NotificationInboxRepository.get(this).upsert(item)
        BobOverlayService.instance?.refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) {
            NotificationInboxRepository.get(this).remove(sbn.key)
            BobOverlayService.instance?.refreshNotifications()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeNotifications.orEmpty().forEach { onNotificationPosted(it) }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationInboxRepository.clear()
    }

    override fun onDestroy() {
        NotificationInboxRepository.clear()
        super.onDestroy()
    }

}

/** A reply action extracted from a notification. The PendingIntent remains local/in-memory. */
data class NotificationReplyCapability(
    val label: String,
    val pendingIntent: PendingIntent,
    val remoteInputKeys: List<String>,
    val freeForm: Boolean,
)

data class IncomingNotification(
    val key: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postedAt: Long,
    val actions: List<NotificationReplyCapability>,
)

/** In-memory notification index; it is cleared when listener disconnects. */
class NotificationInboxRepository private constructor() {
    private val entries = linkedMapOf<String, IncomingNotification>()
    @Synchronized fun upsert(item: IncomingNotification) { entries[item.key] = item }
    @Synchronized fun remove(key: String) { entries.remove(key) }
    @Synchronized fun all(): List<IncomingNotification> = entries.values.sortedByDescending { it.postedAt }
    @Synchronized fun find(key: String) = entries[key]

    companion object {
        @Volatile private var instance: NotificationInboxRepository? = null
        fun get(context: android.content.Context): NotificationInboxRepository =
            instance ?: synchronized(this) { instance ?: NotificationInboxRepository().also { instance = it } }
        @Synchronized fun clear() { instance?.entries?.clear(); instance = null }
    }
}

/** Small local notification so the user can open BOB when a notification arrives while busy. */
object BobNotificationNudge {
    private const val CHANNEL = "bob-notifications"
    fun show(context: android.content.Context, sender: String, message: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "BOB notifications", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("BOB · $sender")
            .setContentText(message.take(120))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(sender.hashCode(), notification)
    }
}
