package android.content.pm

class ServiceInfo {
    companion object {
        const val FOREGROUND_SERVICE_TYPE_MANIFEST = -1
        const val FOREGROUND_SERVICE_TYPE_NONE = 0
        const val FOREGROUND_SERVICE_TYPE_DATA_SYNC = 1
        const val FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK = 1 shl 1
        const val FOREGROUND_SERVICE_TYPE_PHONE_CALL = 1 shl 2
        const val FOREGROUND_SERVICE_TYPE_LOCATION = 1 shl 3
        const val FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE = 1 shl 4
        const val FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION = 1 shl 5
        const val FOREGROUND_SERVICE_TYPE_CAMERA = 1 shl 6
        const val FOREGROUND_SERVICE_TYPE_MICROPHONE = 1 shl 7
        const val FOREGROUND_SERVICE_TYPE_HEALTH = 1 shl 8
        const val FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING = 1 shl 9
        const val FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED = 1 shl 10
        const val FOREGROUND_SERVICE_TYPE_SHORT_SERVICE = 1 shl 11
        const val FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING = 1 shl 13
        const val FOREGROUND_SERVICE_TYPE_SPECIAL_USE = 1 shl 30
    }
}
