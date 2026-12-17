package mirror.render

import java.util.function.UnaryOperator
import kotlin.random.Random

private val defaultRandomClass = Random.Default.javaClass
private val previewRandomField by lazy { defaultRandomClass.getField("mirrorPreviewRandom") }
private val appPackages = System.getProperty("canvas.appPackages").orEmpty().split(',')
    .map(String::trim).filter(String::isNotEmpty).map { "$it." }
private val callers = StackWalker.getInstance()

/** Each worker captures one preview at a time. Compose and its providers can run on a different thread. */
internal fun <T> withPreviewRandom(capture: () -> T): T = synchronized(defaultRandomClass) {
    val previous = previewRandomField.get(null)
    val stream = Random(PREVIEW_RANDOM_SEED)
    val seeded = object : Random() {
        // XorWow advances through nextBits. Serialize access if app work also runs off the UI thread.
        override fun nextBits(bitCount: Int): Int = synchronized(stream) { stream.nextBits(bitCount) }
    }
    val delegate = UnaryOperator<Random> { fallback ->
        val fromApp = callers.walk { stack ->
            stack.anyMatch { frame -> appPackages.any(frame.className::startsWith) }
        }
        if (fromApp) seeded else fallback
    }
    previewRandomField.set(null, delegate)
    try {
        capture()
    } finally {
        previewRandomField.set(null, previous)
    }
}
