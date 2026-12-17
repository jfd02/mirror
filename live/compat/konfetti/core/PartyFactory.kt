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
// From Konfetti 2.0.5.
package nl.dionsegijn.konfetti.core

import nl.dionsegijn.konfetti.core.emitter.EmitterConfig
import nl.dionsegijn.konfetti.core.models.Shape
import nl.dionsegijn.konfetti.core.models.Size

/**
 * Factory class to enable builder methods for Java implementations
 * See [Party] for documentation on the configuration settings
 */
class PartyFactory(val emitter: EmitterConfig) {
    private var party: Party = Party(emitter = emitter)

    fun angle(angle: Int): PartyFactory {
        party = party.copy(angle = angle)
        return this
    }

    fun spread(spread: Int): PartyFactory {
        party = party.copy(spread = spread)
        return this
    }

    fun setSpeed(speed: Float): PartyFactory {
        party = party.copy(speed = speed)
        return this
    }

    fun setSpeedBetween(
        minSpeed: Float,
        maxSpeed: Float,
    ): PartyFactory {
        party = party.copy(speed = minSpeed, maxSpeed = maxSpeed)
        return this
    }

    fun setDamping(damping: Float): PartyFactory {
        party = party.copy(damping = damping)
        return this
    }

    fun position(position: Position): PartyFactory {
        party = party.copy(position = position)
        return this
    }

    fun position(
        x: Float,
        y: Float,
    ): PartyFactory {
        party = party.copy(position = Position.Absolute(x, y))
        return this
    }

    fun position(
        minX: Float,
        minY: Float,
        maxX: Float,
        maxY: Float,
    ): PartyFactory {
        party =
            party.copy(
                position =
                    Position.Absolute(minX, minY)
                        .between(Position.Absolute(maxX, maxY)),
            )
        return this
    }

    fun position(
        x: Double,
        y: Double,
    ): PartyFactory {
        party = party.copy(position = Position.Relative(x, y))
        return this
    }

    fun position(
        minX: Double,
        minY: Double,
        maxX: Double,
        maxY: Double,
    ): PartyFactory {
        party =
            party.copy(
                position = Position.Relative(minX, minY).between(Position.Relative(maxX, maxY)),
            )
        return this
    }

    fun sizes(vararg sizes: Size): PartyFactory {
        party = party.copy(size = sizes.toList())
        return this
    }

    fun sizes(size: List<Size>): PartyFactory {
        party = party.copy(size = size)
        return this
    }

    fun colors(colors: List<Int>): PartyFactory {
        party = party.copy(colors = colors)
        return this
    }

    fun shapes(shapes: List<Shape>): PartyFactory {
        party = party.copy(shapes = shapes)
        return this
    }

    fun shapes(vararg shapes: Shape): PartyFactory {
        party = party.copy(shapes = shapes.toList())
        return this
    }

    fun timeToLive(timeToLive: Long): PartyFactory {
        party = party.copy(timeToLive = timeToLive)
        return this
    }

    fun fadeOutEnabled(fadeOutEnabled: Boolean): PartyFactory {
        party = party.copy(fadeOutEnabled = fadeOutEnabled)
        return this
    }

    fun delay(delay: Int): PartyFactory {
        party = party.copy(delay = delay)
        return this
    }

    fun rotation(rotation: Rotation): PartyFactory {
        party = party.copy(rotation = rotation)
        return this
    }

    fun build(): Party = party
}
