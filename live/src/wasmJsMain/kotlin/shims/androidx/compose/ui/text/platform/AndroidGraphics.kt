@file:OptIn(org.jetbrains.skiko.InternalSkikoApi::class)
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package androidx.compose.ui.text.platform

import android.graphics.Path
import android.graphics.PathEffect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.natives.wasm.FrameworkPaths
import android.graphics.natives.wasm.at_graphics_ref
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asSkiaPath
import androidx.compose.ui.graphics.asSkiaPathEffect
import androidx.compose.ui.graphics.skiaShader
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.impl.RefCnt
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.reachabilityBarrier
import org.jetbrains.skia.impl.use
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.PathEffect as ComposePathEffect
import androidx.compose.ui.graphics.Shader as ComposeShader

internal fun Rect.toAndroidRectF(): RectF = RectF(left, top, right, bottom)

internal fun RectF.toComposeRect(): Rect = Rect(left, top, right, bottom)

internal fun ComposePath.asAndroidPath(): Path = Path().also {
    FrameworkPaths.replace(it.mNativePath, PathBuilder(asSkiaPath()).use { builder -> builder.detach() })
}

/** Copy the Android path so Compose owns a separate Skia snapshot. */
internal fun Path.asComposeSelectionPath(): ComposePath =
    PathBuilder(FrameworkPaths.path(mNativePath)).use { it.detach().asComposePath() }

internal fun ComposeShader.asAndroidShader(): Shader {
    val skia = skiaShader
    return object : Shader() {
        override fun createNativeInstance(nativeMatrix: Long, filterFromPaint: Boolean): Long =
            skia.retainForAndroid()
    }
}

internal fun ComposePathEffect.asAndroidPathEffect(): PathEffect = PathEffect().also {
    it.native_instance = asSkiaPathEffect().retainForAndroid()
}

// Both Skiko and the translated Android wrapper release their own native reference.
private fun RefCnt.retainForAndroid(): Long {
    val handle = getPtr(this)
    at_graphics_ref(handle)
    reachabilityBarrier(this)
    return handle.toUInt().toLong()
}
