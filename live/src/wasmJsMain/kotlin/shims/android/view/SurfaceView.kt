package android.view

import android.content.Context
import android.graphics.RectF

/** No native surface is created in a browser, so surfaceCreated is never dispatched. */
open class SurfaceView(context: Context) : View(context) {
    val holder = object : SurfaceHolder {
        override fun addCallback(callback: SurfaceHolder.Callback) {}
    }
    fun setBlurRegions(regions: List<BlurRegion>) {}
}

interface SurfaceHolder {
    fun addCallback(callback: Callback)
    interface Callback {
        fun surfaceCreated(holder: SurfaceHolder)
        fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int)
        fun surfaceDestroyed(holder: SurfaceHolder)
    }
}

open class BlurRegion {
    var alpha = 1f
    var blurRadius = 0f
}

class RoundedRectBlurRegion : BlurRegion() {
    var bounds = RectF()
    fun setCornerRadii(radius: Float) {}
    fun setCornerRadii(radii: FloatArray) {}
}
