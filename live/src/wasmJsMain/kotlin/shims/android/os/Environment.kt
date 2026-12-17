package android.os

import java.io.File

/** Primary shared storage in the preview's in-memory filesystem. */
object Environment {
    const val DIRECTORY_MUSIC = "Music"
    const val DIRECTORY_PODCASTS = "Podcasts"
    const val DIRECTORY_RINGTONES = "Ringtones"
    const val DIRECTORY_ALARMS = "Alarms"
    const val DIRECTORY_NOTIFICATIONS = "Notifications"
    const val DIRECTORY_PICTURES = "Pictures"
    const val DIRECTORY_MOVIES = "Movies"
    const val DIRECTORY_DOWNLOADS = "Download"
    const val DIRECTORY_DCIM = "DCIM"
    const val DIRECTORY_DOCUMENTS = "Documents"
    const val DIRECTORY_SCREENSHOTS = "Screenshots"
    const val DIRECTORY_AUDIOBOOKS = "Audiobooks"
    const val DIRECTORY_RECORDINGS = "Recordings"
    const val DIRECTORY_ANDROID = "Android"

    const val MEDIA_UNKNOWN = "unknown"
    const val MEDIA_REMOVED = "removed"
    const val MEDIA_UNMOUNTED = "unmounted"
    const val MEDIA_CHECKING = "checking"
    const val MEDIA_NOFS = "nofs"
    const val MEDIA_MOUNTED = "mounted"
    const val MEDIA_MOUNTED_READ_ONLY = "mounted_ro"
    const val MEDIA_SHARED = "shared"
    const val MEDIA_BAD_REMOVAL = "bad_removal"
    const val MEDIA_UNMOUNTABLE = "unmountable"
    const val MEDIA_EJECTING = "ejecting"

    private val primary = File("/storage/emulated/0")

    fun getExternalStorageDirectory(): File = primary.apply { mkdirs() }

    fun getExternalStoragePublicDirectory(type: String): File =
        File(getExternalStorageDirectory(), type)

    fun getExternalStorageState(): String = MEDIA_MOUNTED

    fun getExternalStorageState(path: File): String {
        val canonical = path.canonicalPath
        return if (canonical == primary.path || canonical.startsWith(primary.path + "/")) MEDIA_MOUNTED else MEDIA_UNKNOWN
    }

    fun getStorageState(path: File): String = getExternalStorageState(path)
}
