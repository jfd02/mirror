package androidx.core.app

import android.app.Notification
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build

object ServiceCompat {
    const val START_STICKY = Service.START_STICKY
    const val STOP_FOREGROUND_REMOVE = Service.STOP_FOREGROUND_REMOVE
    const val STOP_FOREGROUND_DETACH = Service.STOP_FOREGROUND_DETACH

    fun startForeground(service: Service, id: Int, notification: Notification, foregroundServiceType: Int) {
        if (Build.VERSION.SDK_INT < 29) {
            service.startForeground(id, notification)
        } else {
            val allowedTypes = if (Build.VERSION.SDK_INT >= 34) 0x40000fff else 0xff
            val type = if (foregroundServiceType == ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST) foregroundServiceType
                else foregroundServiceType and allowedTypes
            service.startForeground(id, notification, type)
        }
    }

    fun stopForeground(service: Service, flags: Int) {
        if (Build.VERSION.SDK_INT >= 24) service.stopForeground(flags)
        else service.stopForeground(flags and STOP_FOREGROUND_REMOVE != 0)
    }
}
