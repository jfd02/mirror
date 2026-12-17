// Translated from frameworks/base/libs/hwui/jni/RenderEffect.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package android.graphics.natives

import android.graphics.natives.wasm.*
import libcore.util.NativeAllocationRegistry
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.use
import org.jetbrains.skiko.InternalSkikoApi

@OptIn(InternalSkikoApi::class)
object RenderEffectNatives {
    fun nativeCreateOffsetEffect(offsetX: Float, offsetY: Float, nativeInput: Long): Long =
        withFilter(nativeInput) { save(ImageFilter.makeOffset(offsetX, offsetY, it, null)) }

    fun nativeCreateBlurEffect(radiusX: Float, radiusY: Float, nativeInput: Long, edgeTreatment: Int): Long =
        withFilter(nativeInput) {
            save(ImageFilter.makeBlur(sigma(radiusX), sigma(radiusY), FilterTileMode.entries[edgeTreatment], it, null))
        }

    fun nativeCreateBitmapEffect(
        bitmapHandle: Long,
        srcLeft: Float,
        srcTop: Float,
        srcRight: Float,
        srcBottom: Float,
        dstLeft: Float,
        dstTop: Float,
        dstRight: Float,
        dstBottom: Float,
    ): Long = FrameworkCanvas.bitmapImage(bitmapHandle).use { image ->
        save(ImageFilter.makeImage(image, Rect(srcLeft, srcTop, srcRight, srcBottom),
            Rect(dstLeft, dstTop, dstRight, dstBottom), SamplingMode.LINEAR))
    }

    fun nativeCreateColorFilterEffect(colorFilter: Long, nativeInput: Long): Long =
        withFilter(nativeInput) { input ->
            if (colorFilter == 0L) {
                at_graphics_ref(nativeInput.toInt())
                nativeInput
            } else {
                at_graphics_ref(colorFilter.toInt())
                ColorFilter(colorFilter.toInt()).use { save(ImageFilter.makeColorFilter(it, input, null)) }
            }
        }

    fun nativeCreateBlendModeEffect(dst: Long, src: Long, blendmode: Int): Long =
        withFilter(dst) { background ->
            withFilter(src) { foreground -> save(ImageFilter.makeBlend(BlendMode.entries[blendmode], background, foreground, null)) }
        }

    fun nativeCreateChainEffect(outer: Long, inner: Long): Long =
        withFilter(outer) { first -> withFilter(inner) { second -> save(ImageFilter.makeCompose(first, second)) } }

    fun nativeCreateShaderEffect(shader: Long): Long {
        if (shader == 0L) return 0L
        at_graphics_ref(shader.toInt())
        return Shader(shader.toInt()).use { save(ImageFilter.makeShader(it, crop = null)) }
    }

    fun nativeCreateRuntimeShaderEffect(shaderBuilder: Long, inputShaderName: String): Long =
        NativeMemory().use { memory ->
            at_runtime_shader_effect(shaderBuilder.toInt(), memory.utf8(inputShaderName)).toLong().also {
                require(it != 0L) { "Unable to find a shader uniform named '$inputShaderName'" }
            }
        }

    fun nativeGetFinalizer(): Long = NativeAllocationRegistry.refCountedFinalizer

    private fun sigma(radius: Float): Float = if (radius > 0f) 0.57735f * radius + 0.5f else 0f

    private fun save(filter: ImageFilter): Long = filter.use {
        getPtr(it).toLong().also { handle -> at_graphics_ref(handle.toInt()) }
    }

    internal inline fun <T> withFilter(handle: Long, block: (ImageFilter?) -> T): T {
        if (handle == 0L) return block(null)
        at_graphics_ref(handle.toInt())
        return ImageFilter(handle.toInt()).use(block)
    }
}
