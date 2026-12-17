// Based on frameworks/base/graphics/java/android/graphics/RuntimeShader.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2019 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
@file:OptIn(org.jetbrains.skiko.InternalSkikoApi::class)
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package android.graphics

import android.graphics.natives.MatrixNatives
import android.graphics.natives.wasm.at_graphics_ref
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader as SkiaShader
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.use

class RuntimeShader(program: String) : Shader() {
    internal val builder = RuntimeEffect.makeForShader(program).use(::RuntimeShaderBuilder)

    fun setFloatUniform(name: String, value: Float) = setFloatUniform(name, floatArrayOf(value))
    fun setFloatUniform(name: String, first: Float, second: Float) = setFloatUniform(name, floatArrayOf(first, second))
    fun setFloatUniform(name: String, first: Float, second: Float, third: Float) =
        setFloatUniform(name, floatArrayOf(first, second, third))
    fun setFloatUniform(name: String, first: Float, second: Float, third: Float, fourth: Float) =
        setFloatUniform(name, floatArrayOf(first, second, third, fourth))

    fun setFloatUniform(name: String, values: FloatArray) {
        builder.uniform(name, values)
        discardNativeInstance()
    }

    fun setInputShader(name: String, shader: Shader) {
        shader.asSkiaShader().use { builder.child(name, it) }
        discardNativeInstance()
    }

    override fun createNativeInstance(nativeMatrix: Long, filterFromPaint: Boolean): Long =
        builder.makeShader(nativeMatrix.takeIf { it != 0L }?.let(MatrixNatives::skiaMatrix)).use {
            val pointer = getPtr(it)
            at_graphics_ref(pointer)
            pointer.toUInt().toLong()
        }
}

/** The translated Android shader and Skiko each own a reference to the same SkShader. */
internal fun Shader.asSkiaShader(): SkiaShader {
    val pointer = nativeInstance.toInt()
    check(pointer != 0) { "Shader has no native instance" }
    at_graphics_ref(pointer)
    return SkiaShader(pointer)
}
