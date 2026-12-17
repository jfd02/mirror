// Modified for Mirror’s WebAssembly runtime.
// Copyright 2021 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0

package androidx.compose.animation.graphics.res

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.animation.graphics.vector.AnimatedVectorTarget
import androidx.compose.animation.graphics.vector.Animator
import androidx.compose.animation.graphics.vector.AnimatorSet
import androidx.compose.animation.graphics.vector.Keyframe
import androidx.compose.animation.graphics.vector.ObjectAnimator
import androidx.compose.animation.graphics.vector.Ordering
import androidx.compose.animation.graphics.vector.PropertyValuesHolderColor
import androidx.compose.animation.graphics.vector.PropertyValuesHolderFloat
import androidx.compose.animation.graphics.vector.PropertyValuesHolderPath
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.addPathNodes
import mirror.live.AppResources
import mirror.live.parseColor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ResourceItem
import org.jetbrains.compose.resources.vectorResource
import kotlin.math.PI
import kotlin.math.cos

@Composable
fun AnimatedImageVector.Companion.animatedVectorResource(id: Int): AnimatedImageVector {
    val night = isSystemInDarkTheme()
    val resource = remember(id, night) {
        AppResources.lookup("animatedVector", id, "", night)?.jsonObject
            ?: error("No animated vector ${AppResources.name(id)}")
    }
    val drawable = remember(resource) {
        DrawableResource("animatedVector:$id:$night", setOf(ResourceItem(emptySet(), "res/${resource.string("path")}", -1, -1)))
    }
    val vector = vectorResource(drawable)
    return remember(resource, vector) {
        AnimatedImageVector(vector, resource.getValue("targets").jsonArray.map { item ->
            val target = item.jsonObject
            AnimatedVectorTarget(target.string("name"), parseAnimator(target.getValue("animator").jsonObject))
        })
    }
}

private fun parseAnimator(resource: JsonObject): Animator {
    val children = resource["set"]?.jsonArray
    if (children != null) {
        val ordering = when (resource.string("ordering")) {
            "sequentially", "1" -> Ordering.Sequentially
            else -> Ordering.Together
        }
        return AnimatorSet(children.map { parseAnimator(it.jsonObject) }, ordering)
    }
    val property = resource.string("propertyName")
    val from = resource.string("valueFrom")
    val to = resource.string("valueTo")
    val easing = when (resource.string("interpolator").substringAfterLast('/')) {
        "linear" -> LinearEasing
        "fast_out_slow_in" -> FastOutSlowInEasing
        "fast_out_linear_in" -> FastOutLinearInEasing
        "linear_out_slow_in" -> LinearOutSlowInEasing
        "" -> Easing { (cos((it + 1) * PI) / 2 + 0.5).toFloat() }
        else -> error("Unsupported vector interpolator: ${resource.string("interpolator")}")
    }
    fun <T> keyframes(parse: (String) -> T): List<Keyframe<T>> =
        listOf(Keyframe(0f, parse(from), easing), Keyframe(1f, parse(to), easing))
    val holder = when {
        property == "pathData" -> PropertyValuesHolderPath(property, keyframes(::addPathNodes))
        property == "fillColor" || property == "strokeColor" -> PropertyValuesHolderColor(property, keyframes(::parseColor))
        else -> PropertyValuesHolderFloat(property, keyframes(String::toFloat))
    }
    return ObjectAnimator(
        duration = resource.string("duration").toIntOrNull() ?: 300,
        startDelay = resource.string("startOffset").toIntOrNull() ?: 0,
        repeatCount = resource.string("repeatCount").let { if (it == "infinite") -1 else it.toIntOrNull() ?: 0 },
        repeatMode = if (resource.string("repeatMode") in setOf("reverse", "2")) RepeatMode.Reverse else RepeatMode.Restart,
        holders = listOf(holder),
    )
}

private fun JsonObject.string(key: String): String = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()
