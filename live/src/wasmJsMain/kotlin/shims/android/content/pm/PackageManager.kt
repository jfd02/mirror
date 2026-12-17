package android.content.pm

import android.content.Context

class PackageInfo {
    var packageName: String? = null
    var applicationInfo: ApplicationInfo? = null
}

class PackageManager internal constructor(private val context: Context) {
    fun getPackageInfo(packageName: String, flags: Int): PackageInfo {
        val info = when (packageName) {
            context.packageName -> context.applicationInfo
            "android" -> ApplicationInfo(packageName)
            else -> throw NameNotFoundException(packageName)
        }
        return PackageInfo().apply {
            this.packageName = packageName
            applicationInfo = info
        }
    }

    class NameNotFoundException(message: String? = null) : android.util.AndroidException(message)

    companion object {
        const val PERMISSION_GRANTED = 0
        const val PERMISSION_DENIED = -1
    }
}
