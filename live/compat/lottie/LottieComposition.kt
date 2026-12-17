package com.airbnb.lottie

import io.github.alexzhirkevich.compottie.LottieComposition as PlatformComposition

class LottieComposition internal constructor(internal val delegate: PlatformComposition) {
    val startFrame: Float get() = delegate.startFrame
    val endFrame: Float get() = delegate.endFrame
    val frameRate: Float get() = delegate.frameRate
    val duration: Float get() = delegate.duration.inWholeMilliseconds.toFloat()
    val durationFrames: Float get() = delegate.durationFrames
}

enum class RenderMode { AUTOMATIC, HARDWARE, SOFTWARE }
enum class AsyncUpdates { AUTOMATIC, ENABLED, DISABLED }
