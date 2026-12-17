package android.os

object SystemClock {
    fun uptimeMillis(): Long = 100L + monotonicMillis().toLong()
}

// Robolectric's paused clock starts at 100 ms and advances with preview frames.
private fun monotonicMillis(): Double = js(
    "globalThis.__canvasSessionElapsedMillis ?? globalThis.__previewElapsedMillis?.() ?? performance.now()",
)
