package androidx.core.app

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import kotlin.time.Clock

object NotificationCompat {
    const val PRIORITY_MIN = -2
    const val PRIORITY_LOW = -1
    const val PRIORITY_DEFAULT = 0
    const val PRIORITY_HIGH = 1
    const val PRIORITY_MAX = 2
    const val VISIBILITY_PUBLIC = Notification.VISIBILITY_PUBLIC
    const val VISIBILITY_PRIVATE = Notification.VISIBILITY_PRIVATE
    const val VISIBILITY_SECRET = Notification.VISIBILITY_SECRET
    const val CATEGORY_SERVICE = "service"
    const val CATEGORY_PROGRESS = "progress"
    const val CATEGORY_TRANSPORT = "transport"
    const val EXTRA_TITLE = Notification.EXTRA_TITLE
    const val EXTRA_TEXT = Notification.EXTRA_TEXT

    class Builder(val context: Context, private var channelId: String? = null) {
        private var icon = 0
        private var largeIcon: Bitmap? = null
        private var flags = 0
        private var priority = 0
        private var color = 0
        private var visibility = VISIBILITY_PRIVATE
        private var category: String? = null
        private var contentIntent: PendingIntent? = null
        private var deleteIntent: PendingIntent? = null
        private var whenMillis = Clock.System.now().toEpochMilliseconds()
        private var showWhen = true
        private var extras = Bundle()
        private val actions = mutableListOf<Notification.Action>()

        fun setChannelId(channelId: String?) = apply { this.channelId = channelId }
        fun setSmallIcon(icon: Int) = apply { this.icon = icon }
        fun setLargeIcon(icon: Bitmap?) = apply { largeIcon = icon }
        fun setPriority(priority: Int) = apply { this.priority = priority }
        fun setColor(color: Int) = apply { this.color = color }
        fun setVisibility(visibility: Int) = apply { this.visibility = visibility }
        fun setCategory(category: String?) = apply { this.category = category }
        fun setContentIntent(intent: PendingIntent?) = apply { contentIntent = intent }
        fun setDeleteIntent(intent: PendingIntent?) = apply { deleteIntent = intent }
        fun setWhen(whenMillis: Long) = apply { this.whenMillis = whenMillis }
        fun setShowWhen(show: Boolean) = apply { showWhen = show }
        fun setContentTitle(title: CharSequence?) = text(Notification.EXTRA_TITLE, title)
        fun setContentText(text: CharSequence?) = text(Notification.EXTRA_TEXT, text)
        fun setSubText(text: CharSequence?) = text(Notification.EXTRA_SUB_TEXT, text)
        fun setOngoing(ongoing: Boolean) = flag(Notification.FLAG_ONGOING_EVENT, ongoing)
        fun setOnlyAlertOnce(onlyAlertOnce: Boolean) = flag(Notification.FLAG_ONLY_ALERT_ONCE, onlyAlertOnce)
        fun setAutoCancel(autoCancel: Boolean) = flag(Notification.FLAG_AUTO_CANCEL, autoCancel)
        fun setExtras(extras: Bundle?) = apply { this.extras = extras?.let(::Bundle) ?: Bundle() }
        fun addExtras(extras: Bundle?) = apply { if (extras != null) this.extras.putAll(extras) }

        fun setProgress(max: Int, progress: Int, indeterminate: Boolean) = apply {
            extras.putInt(Notification.EXTRA_PROGRESS, progress)
            extras.putInt(Notification.EXTRA_PROGRESS_MAX, max)
            extras.putBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, indeterminate)
        }

        fun addAction(icon: Int, title: CharSequence?, intent: PendingIntent?) = apply {
            actions += Notification.Action(icon, title?.take(5120), intent)
        }

        fun build(): Notification = Notification().also {
            it.extras = Bundle(extras).apply { putBoolean(Notification.EXTRA_SHOW_WHEN, showWhen) }
            it.flags = flags
            it.icon = icon
            it.largeIcon = largeIcon
            it.priority = priority
            it.color = color
            it.visibility = visibility
            it.category = category
            it.contentIntent = contentIntent
            it.deleteIntent = deleteIntent
            it.`when` = whenMillis
            it.channelId = channelId
            it.actions = actions.toTypedArray()
        }

        private fun text(key: String, value: CharSequence?) = apply { extras.putCharSequence(key, value?.take(5120)) }
        private fun flag(bit: Int, value: Boolean) = apply { flags = if (value) flags or bit else flags and bit.inv() }
    }
}
