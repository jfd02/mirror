package android.app

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

abstract class Service : ContextWrapper(Context()) {
    private var foregroundId = 0
    private var foregroundNotification: Notification? = null
    var foregroundServiceType: Int = ServiceInfo.FOREGROUND_SERVICE_TYPE_NONE
        private set

    open fun onCreate() {}
    open fun onDestroy() {}
    open fun onStart(intent: Intent?, startId: Int) {}
    abstract fun onBind(intent: Intent?): IBinder?
    open fun onUnbind(intent: Intent?): Boolean = false
    open fun onRebind(intent: Intent?) {}

    open fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        onStart(intent, startId)
        return START_STICKY
    }

    fun startForeground(id: Int, notification: Notification) =
        startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST)

    fun startForeground(id: Int, notification: Notification, foregroundServiceType: Int) {
        foregroundId = id
        foregroundNotification = notification
        notification.flags = notification.flags or Notification.FLAG_FOREGROUND_SERVICE
        this.foregroundServiceType = if (foregroundServiceType == ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_NONE
        } else foregroundServiceType
    }

    fun stopForeground(removeNotification: Boolean) =
        stopForeground(if (removeNotification) STOP_FOREGROUND_REMOVE else STOP_FOREGROUND_LEGACY)

    fun stopForeground(flags: Int) {
        foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_NONE
        if (flags and (STOP_FOREGROUND_REMOVE or STOP_FOREGROUND_DETACH) != 0) {
            foregroundId = 0
            foregroundNotification = null
        }
    }

    fun stopSelf() = stopSelf(-1)

    fun stopSelf(startId: Int) {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    companion object {
        const val START_CONTINUATION_MASK = 0xf
        const val START_STICKY_COMPATIBILITY = 0
        const val START_STICKY = 1
        const val START_NOT_STICKY = 2
        const val START_REDELIVER_INTENT = 3
        const val START_TASK_REMOVED_COMPLETE = 1000
        const val START_FLAG_REDELIVERY = 1
        const val START_FLAG_RETRY = 2
        const val STOP_FOREGROUND_LEGACY = 0
        const val STOP_FOREGROUND_REMOVE = 1
        const val STOP_FOREGROUND_DETACH = 2
    }
}
