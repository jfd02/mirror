package android.util

class DisplayMetrics {
    var density: Float = DENSITY
    var scaledDensity: Float = DENSITY
    var densityDpi: Int = 320
    var widthPixels: Int = 822
    var heightPixels: Int = 1782
    var xdpi: Float = 320f
    internal var fontScale: Float? = null

    companion object {
        const val DENSITY = 2f
        const val DENSITY_DEFAULT = 160
    }
}
