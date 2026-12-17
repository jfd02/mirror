@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
@file:OptIn(org.jetbrains.skiko.InternalSkikoApi::class)

package mirror.compat

import android.graphics.MaskFilter
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.natives.wasm.org_jetbrains_skia_Paint__1nGetMaskFilter
import android.graphics.natives.wasm.org_jetbrains_skia_Paint__1nSetMaskFilter
import androidx.compose.ui.graphics.Paint as ComposePaint
import androidx.compose.ui.graphics.skiaPaint
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.reachabilityBarrier

// Both Android NativePaint references and asFrameworkPaint() use this backing SkPaint on Wasm.
fun ComposePaint.asAndroidFrameworkPaint(): FrameworkPaint = FrameworkPaint(skiaPaint)

class FrameworkPaint internal constructor(internal val paint: Paint) {
    var isAntiAlias: Boolean
        get() = paint.isAntiAlias
        set(value) { paint.isAntiAlias = value }

    var color: Int
        get() = paint.color
        set(value) { paint.color = value }

    var xfermode: PorterDuffXfermode?
        get() = PorterDuff.Mode.entries.firstOrNull { it.nativeInt == paint.blendMode.ordinal }?.let(::PorterDuffXfermode)
        set(value) {
            paint.blendMode = BlendMode.entries[value?.porterDuffMode ?: PorterDuffXfermode.DEFAULT]
        }

    var maskFilter: MaskFilter?
        get() {
            val handle = org_jetbrains_skia_Paint__1nGetMaskFilter(getPtr(paint))
            reachabilityBarrier(paint)
            return if (handle == 0) null else MaskFilter().apply { native_instance = handle.toUInt().toLong() }
        }
        set(value) {
            org_jetbrains_skia_Paint__1nSetMaskFilter(getPtr(paint), value?.native_instance?.toInt() ?: 0)
            reachabilityBarrier(value)
            reachabilityBarrier(paint)
        }
}

fun Canvas.drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, rx: Float, ry: Float, paint: FrameworkPaint) {
    drawRRect(RRect.makeLTRB(left, top, right, bottom, rx, ry), paint.paint)
}

fun Canvas.drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: FrameworkPaint) {
    drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, paint)
}
