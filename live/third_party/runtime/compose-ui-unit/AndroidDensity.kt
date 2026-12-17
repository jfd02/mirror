// Adapted from androidx.compose.ui:ui-unit-android, FontScaleConverterFactory and FontScaleConverterTable.
// Copyright 2023 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package mirror.live

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.sign

/** Android 14+ scales large fonts non-linearly; ported from androidx.compose.ui.unit.fontscaling (Apache 2.0). */
class AndroidDensity(
    override val density: Float,
    override val fontScale: Float,
    internal val softWrap: Boolean = true,
    internal val includeFontPadding: Boolean = false,
) : Density {
    private val converter = FontScaleTables.forScale(fontScale)

    override fun TextUnit.toDp(): Dp {
        val c = converter ?: return Dp(value * fontScale)
        return Dp(c.spToDp(value))
    }

    override fun Dp.toSp(): TextUnit {
        val c = converter ?: return (value / fontScale).sp
        return c.dpToSp(value).sp
    }
}

private class FontScaleTable(val fromSp: FloatArray, val toDp: FloatArray) {
    fun spToDp(sp: Float) = interpolate(sp, fromSp, toDp)
    fun dpToSp(dp: Float) = interpolate(dp, toDp, fromSp)

    private fun interpolate(source: Float, from: FloatArray, to: FloatArray): Float {
        val v = abs(source)
        val s = sign(source)
        val exact = from.indexOfFirst { it == v }
        if (exact >= 0) return s * to[exact]
        val lower = from.indexOfLast { it < v }
        if (lower >= from.size - 1) {
            val startSp = from.last()
            return if (startSp == 0f) 0f else source * (to.last() / startSp)
        }
        val (startSp, endSp, startDp, endDp) = if (lower == -1) {
            listOf(0f, from[0], 0f, to[0])
        } else {
            listOf(from[lower], from[lower + 1], to[lower], to[lower + 1])
        }
        return s * lerp(startDp, endDp, ((v - startSp) / (endSp - startSp)).coerceIn(0f, 1f))
    }
}

private object FontScaleTables {
    private val sizes = floatArrayOf(8f, 10f, 12f, 14f, 18f, 20f, 24f, 30f, 100f)
    private val tables = listOf(
        1.15f to floatArrayOf(9.2f, 11.5f, 13.8f, 16.4f, 19.8f, 21.8f, 25.2f, 30f, 100f),
        1.3f to floatArrayOf(10.4f, 13f, 15.6f, 18.8f, 21.6f, 23.6f, 26.4f, 30f, 100f),
        1.5f to floatArrayOf(12f, 15f, 18f, 22f, 24f, 26f, 28f, 30f, 100f),
        1.8f to floatArrayOf(14.4f, 18f, 21.6f, 24.4f, 27.6f, 30.8f, 32.8f, 34.8f, 100f),
        2f to floatArrayOf(16f, 20f, 24f, 26f, 30f, 34f, 36f, 38f, 100f),
    ).map { (scale, dp) -> scale to FontScaleTable(sizes, dp) }

    fun forScale(fontScale: Float): FontScaleTable? {
        if (fontScale < 1.03f) return null
        val key = (fontScale * 100).toInt()
        tables.firstOrNull { (s, _) -> (s * 100).toInt() == key }?.let { return it.second }
        val higher = tables.indexOfFirst { (s, _) -> (s * 100).toInt() > key }
        if (higher < 0) return FontScaleTable(floatArrayOf(1f), floatArrayOf(fontScale))
        val (startScale, startTable) = if (higher == 0) 1f to FontScaleTable(sizes, sizes) else tables[higher - 1]
        val (endScale, endTable) = tables[higher]
        val t = ((fontScale - startScale) / (endScale - startScale)).coerceIn(0f, 1f)
        return FontScaleTable(sizes, FloatArray(sizes.size) { lerp(startTable.spToDp(sizes[it]), endTable.spToDp(sizes[it]), t) })
    }
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
