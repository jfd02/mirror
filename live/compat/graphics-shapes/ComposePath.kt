package androidx.compose.ui.graphics

import android.graphics.natives.wasm.FrameworkPaths
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.impl.use

fun android.graphics.Path.asComposePath(): Path =
    PathBuilder(FrameworkPaths.path(mNativePath)).use { it.detach() }.asComposePath()
