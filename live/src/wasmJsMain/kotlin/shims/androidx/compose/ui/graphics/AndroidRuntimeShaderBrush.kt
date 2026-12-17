package androidx.compose.ui.graphics

import android.graphics.RuntimeShader
import android.graphics.asSkiaShader

fun ShaderBrush(shader: RuntimeShader): ShaderBrush = ShaderBrush(shader.asSkiaShader().asComposeShader())
