// Translated from frameworks/base/graphics/java/android/graphics/RenderEffect.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.graphics.Shader.TileMode
import android.graphics.natives.RenderEffectNatives
import org.jetbrains.skia.Bitmap as SkBitmap
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.reachabilityBarrier
import org.jetbrains.skiko.InternalSkikoApi

class RenderEffect {
    private val mNativeRenderEffect: Long

    private constructor(nativeRenderEffect: Long) {
        mNativeRenderEffect = nativeRenderEffect
        NativeAllocationRegistry.register(this, mNativeRenderEffect, nativeGetFinalizer())
    }

    val nativeInstance: Long
        get() = mNativeRenderEffect

    companion object {
        // Compose owns its filter. The Android wrapper needs its own reference.
        @OptIn(InternalSkikoApi::class)
        internal fun fromSkia(filter: org.jetbrains.skia.ImageFilter): RenderEffect {
            val ptr = getPtr(filter)
            android.graphics.natives.wasm.at_graphics_ref(ptr)
            reachabilityBarrier(filter)
            return RenderEffect(ptr.toLong())
        }

        private fun nativeCreateOffsetEffect(
            offsetX: Float,
            offsetY: Float,
            nativeInput: Long,
        ): Long = RenderEffectNatives.nativeCreateOffsetEffect(offsetX, offsetY, nativeInput)

        private fun nativeCreateBlurEffect(
            radiusX: Float,
            radiusY: Float,
            nativeInput: Long,
            edgeTreatment: Int,
        ): Long =
            RenderEffectNatives.nativeCreateBlurEffect(radiusX, radiusY, nativeInput, edgeTreatment)

        private fun nativeCreateBitmapEffect(
            bitmapHandle: Long,
            srcLeft: Float,
            srcTop: Float,
            srcRight: Float,
            srcBottom: Float,
            dstLeft: Float,
            dstTop: Float,
            dstRight: Float,
            dstBottom: Float,
        ): Long =
            RenderEffectNatives.nativeCreateBitmapEffect(
                bitmapHandle,
                srcLeft,
                srcTop,
                srcRight,
                srcBottom,
                dstLeft,
                dstTop,
                dstRight,
                dstBottom,
            )

        private fun nativeCreateColorFilterEffect(colorFilter: Long, nativeInput: Long): Long =
            RenderEffectNatives.nativeCreateColorFilterEffect(colorFilter, nativeInput)

        private fun nativeCreateBlendModeEffect(dst: Long, src: Long, blendmode: Int): Long =
            RenderEffectNatives.nativeCreateBlendModeEffect(dst, src, blendmode)

        private fun nativeCreateChainEffect(outer: Long, inner: Long): Long =
            RenderEffectNatives.nativeCreateChainEffect(outer, inner)

        private fun nativeCreateShaderEffect(shader: Long): Long =
            RenderEffectNatives.nativeCreateShaderEffect(shader)

        private fun nativeCreateRuntimeShaderEffect(
            shaderBuilder: Long,
            inputShaderName: String,
        ): Long =
            RenderEffectNatives.nativeCreateRuntimeShaderEffect(shaderBuilder, inputShaderName)

        private fun nativeGetFinalizer(): Long = RenderEffectNatives.nativeGetFinalizer()

        fun createOffsetEffect(offsetX: Float, offsetY: Float): RenderEffect =
            RenderEffect(nativeCreateOffsetEffect(offsetX, offsetY, 0L))

        fun createOffsetEffect(offsetX: Float, offsetY: Float, input: RenderEffect): RenderEffect {
            return RenderEffect(nativeCreateOffsetEffect(offsetX, offsetY, input.nativeInstance))
        }

        fun createBlurEffect(
            radiusX: Float,
            radiusY: Float,
            inputEffect: RenderEffect?,
            edgeTreatment: TileMode,
        ): RenderEffect {
            val nativeInputEffect = inputEffect?.nativeInstance ?: 0L
            return RenderEffect(
                nativeCreateBlurEffect(radiusX, radiusY, nativeInputEffect, edgeTreatment.nativeInt)
            )
        }

        fun createBlurEffect(
            radiusX: Float,
            radiusY: Float,
            edgeTreatment: TileMode,
        ): RenderEffect {
            return RenderEffect(
                nativeCreateBlurEffect(radiusX, radiusY, 0, edgeTreatment.nativeInt)
            )
        }

        fun createColorFilterEffect(
            colorFilter: ColorFilter,
            renderEffect: RenderEffect,
        ): RenderEffect {
            return RenderEffect(
                nativeCreateColorFilterEffect(
                    colorFilter.nativeInstance,
                    renderEffect.nativeInstance,
                )
            )
        }

        fun createColorFilterEffect(colorFilter: ColorFilter): RenderEffect {
            return RenderEffect(nativeCreateColorFilterEffect(colorFilter.nativeInstance, 0))
        }

        fun createBlendModeEffect(
            dst: RenderEffect,
            src: RenderEffect,
            blendMode: BlendMode,
        ): RenderEffect {
            return RenderEffect(
                nativeCreateBlendModeEffect(
                    dst.nativeInstance,
                    src.nativeInstance,
                    blendMode.xfermode.porterDuffMode,
                )
            )
        }

        fun createChainEffect(outer: RenderEffect, inner: RenderEffect): RenderEffect {
            return RenderEffect(nativeCreateChainEffect(outer.nativeInstance, inner.nativeInstance))
        }

        // Divergence: the browser uses Skiko's bitmap and runtime shader handles.
        @OptIn(InternalSkikoApi::class)
        fun createBitmapEffect(bitmap: SkBitmap, src: Rect?, dst: Rect): RenderEffect {
            val source = src ?: Rect(0, 0, bitmap.width, bitmap.height)
            return try {
                RenderEffect(nativeCreateBitmapEffect(
                    getPtr(bitmap).toLong(), source.left.toFloat(), source.top.toFloat(),
                    source.right.toFloat(), source.bottom.toFloat(), dst.left.toFloat(), dst.top.toFloat(),
                    dst.right.toFloat(), dst.bottom.toFloat(),
                ))
            } finally {
                reachabilityBarrier(bitmap)
            }
        }

        fun createBitmapEffect(bitmap: SkBitmap): RenderEffect =
            createBitmapEffect(bitmap, null, Rect(0, 0, bitmap.width, bitmap.height))

        fun createBitmapEffect(bitmap: Bitmap, src: Rect?, dst: Rect): RenderEffect =
            createBitmapEffect(bitmap.skiaBitmap, src, dst)

        fun createBitmapEffect(bitmap: Bitmap): RenderEffect = createBitmapEffect(bitmap.skiaBitmap)

        @OptIn(InternalSkikoApi::class)
        fun createRuntimeShaderEffect(shader: RuntimeShaderBuilder, inputShaderName: String): RenderEffect =
            try {
                RenderEffect(nativeCreateRuntimeShaderEffect(getPtr(shader).toLong(), inputShaderName))
            } finally {
                reachabilityBarrier(shader)
            }

        fun createRuntimeShaderEffect(shader: RuntimeShader, inputShaderName: String): RenderEffect =
            createRuntimeShaderEffect(shader.builder, inputShaderName)

        fun createShaderEffect(shader: Shader): RenderEffect =
            RenderEffect(nativeCreateShaderEffect(shader.nativeInstance))
    }
}
