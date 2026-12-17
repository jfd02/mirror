/*
 * Copyright (C) 2017 The Android Open Source Project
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
package androidx.media3.common

import android.os.Bundle
import androidx.media3.common.util.UnstableApi
import kotlin.math.roundToInt

class PlaybackParameters(val speed: Float, val pitch: Float = 1f) {
    init {
        require(speed > 0)
        require(pitch > 0)
    }

    private val scaledUsPerMs = (speed * 1000f).roundToInt()

    @UnstableApi
    fun getMediaTimeUsForPlayoutTimeMs(timeMs: Long): Long = timeMs * scaledUsPerMs

    fun withSpeed(speed: Float): PlaybackParameters = PlaybackParameters(speed, pitch)

    @UnstableApi
    fun withPitch(pitch: Float): PlaybackParameters = PlaybackParameters(speed, pitch)

    override fun equals(other: Any?): Boolean =
        other is PlaybackParameters && speed == other.speed && pitch == other.pitch

    override fun hashCode(): Int = (17 * 31 + speed.toRawBits()) * 31 + pitch.toRawBits()

    override fun toString(): String = "PlaybackParameters(speed=${formatFactor(speed)}, pitch=${formatFactor(pitch)})"

    @UnstableApi
    fun toBundle(): Bundle = Bundle().apply {
        putFloat("0", speed)
        putFloat("1", pitch)
    }

    companion object {
        val DEFAULT = PlaybackParameters(1f)

        @UnstableApi
        fun fromBundle(bundle: Bundle): PlaybackParameters =
            PlaybackParameters(bundle.getFloat("0", 1f), bundle.getFloat("1", 1f))
    }
}

private fun formatFactor(value: Float): String = js("""
    Number.isFinite(value) ? new Intl.NumberFormat('en-US', {
        useGrouping: false, minimumFractionDigits: 2, maximumFractionDigits: 2
    }).format(value) : 'Infinity'
""")
