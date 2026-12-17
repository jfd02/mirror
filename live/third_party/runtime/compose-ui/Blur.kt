// Translated from androidx.compose.ui:ui-android 1.13.1, commonMain/androidx/compose/ui/draw/Blur.kt.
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

package mirror.compat

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurScope
import androidx.compose.ui.draw.BlurScopeImpl
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur as composeBlur
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.blur.BlurRadiusShader
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.graphics.blur.BlurUniform
import androidx.compose.ui.graphics.blur.androidRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.updateLayerBlock
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import mirror.live.interactivePreview
import mirror.live.requestGpuPreview
import kotlin.math.roundToInt
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.IRect
import org.jetbrains.skia.ImageFilter

// CMP 1.13's block blur installs a zero-radius placeholder. Preserve the public scope and
// placement behavior while resolving the Android filter in its graphics layer.
fun Modifier.blur(block: BlurScope.() -> Unit): Modifier = this then AndroidBlurElement(block)

fun Modifier.blur(
    blurRadiusSpec: BlurRadiusSpec,
    edgeTreatment: BlurredEdgeTreatment = BlurredEdgeTreatment.Rectangle,
    alpha: Float = 1f,
): Modifier = blur {
    this.blurRadiusSpec = blurRadiusSpec
    this.edgeTreatment = edgeTreatment
    this.alpha = alpha
}

fun Modifier.blur(radius: Dp, edgeTreatment: BlurredEdgeTreatment = BlurredEdgeTreatment.Rectangle): Modifier =
    blur(radius, radius, edgeTreatment)

fun Modifier.blur(
    radiusX: Dp,
    radiusY: Dp,
    edgeTreatment: BlurredEdgeTreatment = BlurredEdgeTreatment.Rectangle,
): Modifier {
    val mask = edgeTreatment.shape
    if (!interactivePreview || mask == null || radiusX <= 0.dp || radiusY <= 0.dp) {
        return composeBlur(radiusX, radiusY, edgeTreatment)
    }
    // Android bounds the CLAMP input to the RenderNode. An unbounded filter
    // on a nested saveLayer can sample transparent padding instead as a
    // shared element changes size or moves between overlay and content.
    return graphicsLayer {
        clip = true
        shape = mask
        renderEffect = if (size.isEmpty()) null else ImageFilter.makeBlur(
            radiusX.toPx() * 0.57735f + 0.5f, radiusY.toPx() * 0.57735f + 0.5f,
            FilterTileMode.CLAMP, crop = IRect.makeWH(size.width.roundToInt(), size.height.roundToInt()),
        ).asComposeRenderEffect()
    }
}

private data class AndroidBlurElement(val block: BlurScope.() -> Unit) : ModifierNodeElement<AndroidBlurNode>() {
    override fun create() = AndroidBlurNode(block)

    override fun update(node: AndroidBlurNode) {
        node.block = block
        node.invalidateBlock()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "blur"
        properties["block"] = block
    }
}

private class AndroidBlurNode(var block: BlurScope.() -> Unit) : Modifier.Node(), LayoutModifierNode {
    override val shouldAutoInvalidate: Boolean get() = false

    private val scope = BlurScopeImpl()
    private data class EffectInputs(val spec: BlurRadiusSpec, val size: Size, val density: Float, val tile: TileMode)
    private var lastInputs: EffectInputs? = null
    private var lastEffect: RenderEffect? = null

    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        scope.size = size.toDpSize()
        scope.currentDensity = this
        scope.reset()
        scope.block()

        val mask = scope.edgeTreatment.shape
        val tile = if (mask == null) TileMode.Decal else TileMode.Clamp
        val inputs = EffectInputs(scope.blurRadiusSpec, size, density, tile)
        if (inputs != lastInputs || inputs.spec is BlurRadiusShader) {
            // A shader can capture mutable uniforms, even when its spec compares equal.
            lastEffect = inputs.spec.androidRenderEffect(size, this, tile)
            lastInputs = inputs
        }
        if (lastEffect != null && inputs.spec !is BlurUniform) requestGpuPreview()
        renderEffect = lastEffect
        alpha = scope.alpha
        clip = mask != null
        shape = mask ?: RectangleShape
    }

    fun invalidateBlock() = updateLayerBlock(layerBlock)

    override fun onDetach() {
        lastInputs = null
        lastEffect = null
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints) =
        measurable.measure(constraints).let { placeable ->
            layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0, layerBlock = layerBlock)
            }
        }
}
