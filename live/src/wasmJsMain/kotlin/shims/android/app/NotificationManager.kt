package android.app

import android.content.Context
import android.service.notification.StatusBarNotification
import kotlin.time.Clock

class NotificationManager internal constructor(private val context: Context) {
    private val entries = linkedMapOf<Pair<String?, Int>, StatusBarNotification>()
    private val channels = linkedMapOf<String, NotificationChannel>()

    fun notify(id: Int, notification: Notification) = notify(null, id, notification)

    fun notify(tag: String?, id: Int, notification: Notification) {
        entries[tag to id] = StatusBarNotification(context.packageName, id, tag, notification,
            Clock.System.now().toEpochMilliseconds())
    }

    fun cancel(id: Int) = cancel(null, id)

    fun cancel(tag: String?, id: Int) {
        entries.remove(tag to id)
    }

    fun cancelAll() = entries.clear()

    val activeNotifications: Array<StatusBarNotification> get() = entries.values.toTypedArray()
    fun getActiveNotifications(): Array<StatusBarNotification> = activeNotifications

    fun areNotificationsEnabled(): Boolean = true

    fun createNotificationChannel(channel: NotificationChannel) {
        channels[channel.id]?.updateMetadata(channel) ?: run { channels[channel.id] = channel.copy() }
    }

    fun createNotificationChannels(channels: List<NotificationChannel>) = channels.forEach(::createNotificationChannel)
    fun getNotificationChannel(channelId: String): NotificationChannel? = channels[channelId]?.copy()
    fun deleteNotificationChannel(channelId: String) {
        channels.remove(channelId)
    }

    val notificationChannels: List<NotificationChannel> get() = channels.values.map(NotificationChannel::copy)

    companion object {
        const val IMPORTANCE_UNSPECIFIED = -1000
        const val IMPORTANCE_NONE = 0
        const val IMPORTANCE_MIN = 1
        const val IMPORTANCE_LOW = 2
        const val IMPORTANCE_DEFAULT = 3
        const val IMPORTANCE_HIGH = 4
        const val IMPORTANCE_MAX = 5
    }
}

class NotificationChannel(val id: String, var name: CharSequence?, var importance: Int) {
    var description: String? = null

    internal fun updateMetadata(other: NotificationChannel) {
        name = other.name
        description = other.description
        importance = minOf(importance, other.importance)
    }

    internal fun copy(): NotificationChannel = NotificationChannel(id, name, importance).also { it.description = description }
}
