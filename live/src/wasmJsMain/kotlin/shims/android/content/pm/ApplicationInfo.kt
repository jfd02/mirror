package android.content.pm

class ApplicationInfo(val processName: String) {
    var flags: Int = 0

    companion object {
        const val FLAG_DEBUGGABLE = 1 shl 1
        const val FLAG_SUPPORTS_RTL = 1 shl 22
    }
}
