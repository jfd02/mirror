package android.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle

class Notification {
    var extras = Bundle()
    var flags = 0
    var icon = 0
    var priority = 0
    var color = 0
    var visibility = VISIBILITY_PRIVATE
    var category: String? = null
    var contentIntent: PendingIntent? = null
    var deleteIntent: PendingIntent? = null
    var actions: Array<Action> = emptyArray()
    internal var largeIcon: Bitmap? = null
    var `when` = 0L
    var channelId: String? = null
        internal set

    class Action(val icon: Int, val title: CharSequence?, val actionIntent: PendingIntent?)

    companion object {
        const val EXTRA_TITLE = "android.title"
        const val EXTRA_TEXT = "android.text"
        const val EXTRA_SUB_TEXT = "android.subText"
        const val EXTRA_SHOW_WHEN = "android.showWhen"
        const val EXTRA_PROGRESS = "android.progress"
        const val EXTRA_PROGRESS_MAX = "android.progressMax"
        const val EXTRA_PROGRESS_INDETERMINATE = "android.progressIndeterminate"
        const val FLAG_ONGOING_EVENT = 0x2
        const val FLAG_ONLY_ALERT_ONCE = 0x8
        const val FLAG_AUTO_CANCEL = 0x10
        const val FLAG_FOREGROUND_SERVICE = 0x40
        const val VISIBILITY_SECRET = -1
        const val VISIBILITY_PRIVATE = 0
        const val VISIBILITY_PUBLIC = 1
    }
}

class PendingIntent private constructor(internal val intent: Intent) {
    companion object {
        const val FLAG_ONE_SHOT = 1 shl 30
        const val FLAG_NO_CREATE = 1 shl 29
        const val FLAG_CANCEL_CURRENT = 1 shl 28
        const val FLAG_UPDATE_CURRENT = 1 shl 27
        const val FLAG_IMMUTABLE = 1 shl 26
        const val FLAG_MUTABLE = 1 shl 25

        fun getActivity(context: Context, requestCode: Int, intent: Intent, flags: Int): PendingIntent = PendingIntent(Intent(intent))
        fun getBroadcast(context: Context, requestCode: Int, intent: Intent, flags: Int): PendingIntent = PendingIntent(Intent(intent))
        fun getService(context: Context, requestCode: Int, intent: Intent, flags: Int): PendingIntent = PendingIntent(Intent(intent))
    }
}
