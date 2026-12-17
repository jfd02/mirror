/*
 * ISC License
 *
 * Copyright (c) 2017 Dion Segijn
 *
 * Permission to use, copy, modify, and/or distribute this software for any
 * purpose with or without fee is hereby granted, provided that the above
 * copyright notice and this permission notice appear in all copies.
 *
 * THE SOFTWARE IS PROVIDED "AS IS" AND THE AUTHOR DISCLAIMS ALL WARRANTIES
 * WITH REGARD TO THIS SOFTWARE INCLUDING ALL IMPLIED WARRANTIES OF
 * MERCHANTABILITY AND FITNESS. IN NO EVENT SHALL THE AUTHOR BE LIABLE FOR
 * ANY SPECIAL, DIRECT, INDIRECT, OR CONSEQUENTIAL DAMAGES OR ANY DAMAGES
 * WHATSOEVER RESULTING FROM LOSS OF USE, DATA OR PROFITS, WHETHER IN AN
 * ACTION OF CONTRACT, NEGLIGENCE OR OTHER TORTIOUS ACTION, ARISING OUT OF
 * OR IN CONNECTION WITH THE USE OR PERFORMANCE OF THIS SOFTWARE.
 */
// Adapted from Konfetti Compose 2.0.5.
package nl.dionsegijn.konfetti.compose

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import nl.dionsegijn.konfetti.core.Particle
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.PartySystem
import nl.dionsegijn.konfetti.core.models.CoreRectImpl
import nl.dionsegijn.konfetti.core.models.Shape

interface OnParticleSystemUpdateListener {
    fun onParticleSystemStarted(system: PartySystem, activeSystems: Int) {}
    fun onParticleSystemEnded(system: PartySystem, activeSystems: Int) {}
}

@Composable
fun KonfettiView(
    modifier: Modifier = Modifier,
    parties: List<Party>,
    updateListener: OnParticleSystemUpdateListener? = null,
) {
    var particles by remember { mutableStateOf(emptyList<Particle>()) }
    var area by remember { mutableStateOf(CoreRectImpl()) }
    val density = LocalDensity.current.density
    LaunchedEffect(Unit) {
        val systems = parties.map { PartySystem(party = it, pixelDensity = density) }.toMutableList()
        var start = -1L
        var previous = -1L
        while (systems.isNotEmpty()) {
            withInfiniteAnimationFrameMillis { frame ->
                if (start < 0) start = frame
                val delta = if (previous < 0) 0f else (frame - previous) / 1000f
                previous = frame
                particles = buildList {
                    val iterator = systems.iterator()
                    while (iterator.hasNext()) {
                        val system = iterator.next()
                        if (frame - start < system.party.delay) continue
                        addAll(system.render(delta, area))
                        if (system.isDoneEmitting()) {
                            iterator.remove()
                            updateListener?.onParticleSystemEnded(system, systems.size)
                        }
                    }
                }
            }
        }
    }
    Canvas(modifier.onGloballyPositioned {
        area = CoreRectImpl(0f, 0f, it.size.width.toFloat(), it.size.height.toFloat())
    }) {
        particles.forEach { p ->
            val position = Offset(p.x, p.y)
            val center = position + Offset(p.width / 2, p.height / 2)
            withTransform({
                rotate(p.rotation, center)
                scale(p.scaleX, 1f, Offset(center.x, p.y))
            }) {
                when (val shape = p.shape) {
                    Shape.Circle -> drawCircle(Color(p.color), p.width / 2, center)
                    Shape.Square -> drawRect(Color(p.color), position, Size(p.width, p.height))
                    is Shape.Rectangle -> drawRect(Color(p.color), position, Size(p.width, p.width * shape.heightRatio))
                    is Shape.DrawableShape -> Unit
                }
            }
        }
    }
}
