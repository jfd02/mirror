package mirror.compat

import android.graphics.natives.wasm.withAndroidCanvas
import androidx.compose.ui.graphics.AndroidPaint
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.nativeCanvas

/** Dispatch the Android paint overload on the same canvas, including its current transform and clip. */
fun Canvas.drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: AndroidPaint) {
    withAndroidCanvas(nativeCanvas) { it.drawRect(left, top, right, bottom, paint.frameworkPaint) }
}
