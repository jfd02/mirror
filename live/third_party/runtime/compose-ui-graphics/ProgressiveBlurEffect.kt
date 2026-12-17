// Translated from androidx.compose.ui:ui-graphics-android 1.13.1, ProgressiveBlurEffectV33.android.kt.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package androidx.compose.ui.graphics.blur

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.skiaShader
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader
import org.jetbrains.skia.impl.use

internal fun BlurRadiusSpec.androidRenderEffect(size: Size, density: Density, edgeTreatment: TileMode): RenderEffect? =
    AndroidBlur(size, density, edgeTreatment == TileMode.Decal).effect(this)?.asComposeRenderEffect()

private object BlurPrograms {
    val horizontal by lazy { RuntimeEffect.makeForShader(BlurShaders.progressiveLinearBlurSkSl(isVerticalBlur = false)) }
    val vertical by lazy { RuntimeEffect.makeForShader(BlurShaders.progressiveLinearBlurSkSl(isVerticalBlur = true)) }
    val maskedHorizontal by lazy { RuntimeEffect.makeForShader(BlurShaders.maskedBlurSkSl(isVertical = false)) }
    val maskedVertical by lazy { RuntimeEffect.makeForShader(BlurShaders.maskedBlurSkSl(isVertical = true)) }
    val linearMask by lazy { RuntimeEffect.makeForShader(BlurShaders.multiLinearMaskSkSl()) }
    val radialMask by lazy { RuntimeEffect.makeForShader(BlurShaders.multiRadialMaskSkSl()) }
}

private class AndroidBlur(private val size: Size, private val density: Density, private val isDecal: Boolean) {
    private fun Dp.px(): Float = with(density) { toPx() }
    private fun DpOffset.offset(): Offset = Offset(x.px(), y.px())

    fun effect(spec: BlurRadiusSpec): ImageFilter? = when (spec) {
        is BlurUniform -> uniform(spec.radius.px())
        is BlurVerticalGradient -> fastLinear(spec.start.px(), spec.end.px(), Offset(0f, size.height))
        is BlurHorizontalGradient -> fastLinear(spec.start.px(), spec.end.px(), Offset(size.width, 0f))
        is BlurVerticalStops -> linearMask(Offset.Zero, Offset(0f, size.height), spec.stops)
        is BlurHorizontalStops -> linearMask(Offset.Zero, Offset(size.width, 0f), spec.stops)
        is BlurLinearGradient -> linearMask(spec.start.offset(), spec.end.offset(), stops(spec.startRadius, spec.endRadius))
        is BlurLinearStops -> linearMask(spec.start.offset(), spec.end.offset(), spec.stops)
        is BlurRadialGradient -> radialMask(spec.resolveBlurCenter(size, density),
            spec.resolveFallOffRadius(size, density), stops(spec.startRadius, spec.endRadius))
        is BlurRadialStops -> radialMask(spec.resolveBlurCenter(size, density),
            spec.resolveFallOffRadius(size, density), spec.stops)
        is BlurRadiusShader -> {
            val radius = spec.maxRadius.px()
            if (radius <= 0f) null else masked(radius, spec.shaderBlock(density, size).skiaShader)
        }
    }

    // hwui RenderEffect.cpp calls Blur::convertRadiusToSigma for a uniform blur.
    private fun uniform(radius: Float): ImageFilter? {
        if (radius <= 0f) return null
        val sigma = 0.57735f * radius + 0.5f
        return ImageFilter.makeBlur(sigma, sigma, if (isDecal) FilterTileMode.DECAL else FilterTileMode.CLAMP, null, null)
    }

    private fun fastLinear(startRadius: Float, endRadius: Float, end: Offset): ImageFilter? {
        val maxRadius = maxOf(startRadius, endRadius)
        if (maxRadius <= 0f) return null
        return chain(maxRadius, BlurPrograms.horizontal, BlurPrograms.vertical) {
            uniform(BlurShaders.UniformStartIntensity, startRadius / maxRadius)
            uniform(BlurShaders.UniformEndIntensity, endRadius / maxRadius)
            uniform(BlurShaders.UniformStartPoint, 0f, 0f)
            uniform(BlurShaders.UniformEndPoint, end.x, end.y)
        }
    }

    private fun linearMask(start: Offset, end: Offset, stops: List<BlurStop>): ImageFilter? =
        maskEffect(stops, BlurPrograms.linearMask) {
            uniform(BlurShaders.UniformStartPoint, start.x, start.y)
            uniform(BlurShaders.UniformEndPoint, end.x, end.y)
        }

    private fun radialMask(center: Offset, radius: Float, stops: List<BlurStop>): ImageFilter? =
        maskEffect(stops, BlurPrograms.radialMask) {
            uniform(BlurShaders.UniformCenter, center.x, center.y)
            uniform(BlurShaders.UniformRadius, radius)
        }

    private fun maskEffect(
        stops: List<BlurStop>,
        program: RuntimeEffect,
        setGeometry: RuntimeShaderBuilder.() -> Unit,
    ): ImageFilter? {
        val radii = stops.map { it.radius.px() }
        val maxRadius = radii.max()
        if (maxRadius <= 0f) return null
        // Pad to the fixed uniform array size with the last stop at position 1.
        val positions = FloatArray(BlurStop.MaxStops) { stops.getOrNull(it)?.fraction ?: 1f }
        val intensities = FloatArray(BlurStop.MaxStops) { (radii.getOrNull(it) ?: radii.last()) / maxRadius }
        return RuntimeShaderBuilder(program).use { builder ->
            builder.setGeometry()
            builder.uniform(BlurShaders.UniformIntensities, intensities)
            builder.uniform(BlurShaders.UniformPositions, positions)
            builder.makeShader().use { masked(maxRadius, it) }
        }
    }

    private fun masked(radius: Float, mask: Shader): ImageFilter =
        chain(radius, BlurPrograms.maskedHorizontal, BlurPrograms.maskedVertical) {
            child(BlurShaders.UniformMask, mask)
        }

    private fun chain(
        radius: Float,
        horizontal: RuntimeEffect,
        vertical: RuntimeEffect,
        configure: RuntimeShaderBuilder.() -> Unit,
    ): ImageFilter =
        createPass(radius, horizontal, configure).use { horizontalEffect ->
            createPass(radius, vertical, configure).use { verticalEffect ->
                ImageFilter.makeCompose(verticalEffect, horizontalEffect)
            }
        }

    private fun createPass(
        radius: Float,
        program: RuntimeEffect,
        configure: RuntimeShaderBuilder.() -> Unit,
    ): ImageFilter = RuntimeShaderBuilder(program).use { builder ->
        builder.uniform(BlurShaders.UniformBlurRadius, minOf(radius, BlurShaders.MaxBlurRadiusPx))
        builder.uniform(BlurShaders.UniformCrop, 0f, 0f, size.width, size.height)
        builder.uniform(BlurShaders.UniformUnbounded, if (isDecal) 1f else 0f)
        builder.configure()
        ImageFilter.makeRuntimeShader(builder, BlurShaders.UniformContent, null)
    }

    private fun stops(start: Dp, end: Dp) = listOf(BlurStop(0f, start), BlurStop(1f, end))
}
