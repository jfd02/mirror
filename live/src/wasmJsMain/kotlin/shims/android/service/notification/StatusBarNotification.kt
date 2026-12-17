package android.service.notification

import android.app.Notification

class StatusBarNotification internal constructor(
    val packageName: String,
    val id: Int,
    val tag: String?,
    val notification: Notification,
    val postTime: Long,
)
