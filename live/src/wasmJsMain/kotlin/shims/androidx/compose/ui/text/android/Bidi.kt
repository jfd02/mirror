package androidx.compose.ui.text.android

import android.text.AndroidBidi
import android.text.Layout
import java.lang.Character
import org.jetbrains.skia.icu.CharDirection

/** Wasm replacement for the java.text.Bidi operations used by LayoutHelper. */
internal class Bidi private constructor(
    private val text: CharArray,
    private val levels: ByteArray,
    private val baseLevel: Byte,
) {
    constructor(text: CharArray, start: Int, length: Int, direction: Int) : this(
        text.copyOfRange(start, start + length),
        ByteArray(length),
        if (direction == Layout.DIR_REQUEST_RTL) 1 else 0,
    ) {
        AndroidBidi.bidi(direction, this.text, levels)
    }

    private var runStarts: IntArray? = null
    private val starts: IntArray
        get() = runStarts ?: buildList {
            if (levels.isNotEmpty()) add(0)
            for (offset in 1 until levels.size) {
                if (levels[offset] != levels[offset - 1]) add(offset)
            }
        }.toIntArray().also { runStarts = it }

    val runCount: Int get() = starts.size

    fun getRunStart(run: Int): Int = starts[run]

    fun getRunLimit(run: Int): Int = starts.getOrElse(run + 1) { levels.size }

    fun getRunLevel(run: Int): Int = levels[starts[run]].toInt()

    fun createLineBidi(start: Int, end: Int): Bidi {
        val line = text.copyOfRange(start, end)
        val lineLevels = levels.copyOfRange(start, end)
        // UAX #9 L1 resets trailing whitespace and segment separators to the paragraph level.
        var resetTrailing = true
        for (offset in line.lastIndex downTo 0) {
            when (CharDirection.of(line[offset].code)) {
                CharDirection.SEGMENT_SEPARATOR, CharDirection.BLOCK_SEPARATOR -> {
                    lineLevels[offset] = baseLevel
                    resetTrailing = true
                }
                CharDirection.WHITE_SPACE_NEUTRAL,
                CharDirection.LEFT_TO_RIGHT_ISOLATE, CharDirection.RIGHT_TO_LEFT_ISOLATE,
                CharDirection.FIRST_STRONG_ISOLATE, CharDirection.POP_DIRECTIONAL_ISOLATE,
                CharDirection.BOUNDARY_NEUTRAL -> if (resetTrailing) lineLevels[offset] = baseLevel
                else -> resetTrailing = false
            }
        }
        return Bidi(line, lineLevels, baseLevel)
    }

    companion object {
        const val DIRECTION_LEFT_TO_RIGHT = Layout.DIR_REQUEST_LTR
        const val DIRECTION_RIGHT_TO_LEFT = Layout.DIR_REQUEST_RTL

        fun requiresBidi(text: CharArray, start: Int, end: Int): Boolean {
            var index = start
            while (index < end) {
                val codePoint = Character.codePointAt(text, index, end)
                if (codePoint >= 0x0590) {
                    when (CharDirection.of(codePoint)) {
                        CharDirection.RIGHT_TO_LEFT, CharDirection.RIGHT_TO_LEFT_ARABIC,
                        CharDirection.ARABIC_NUMBER, CharDirection.RIGHT_TO_LEFT_EMBEDDING,
                        CharDirection.RIGHT_TO_LEFT_OVERRIDE, CharDirection.LEFT_TO_RIGHT_EMBEDDING,
                        CharDirection.LEFT_TO_RIGHT_OVERRIDE, CharDirection.LEFT_TO_RIGHT_ISOLATE,
                        CharDirection.RIGHT_TO_LEFT_ISOLATE, CharDirection.FIRST_STRONG_ISOLATE -> return true
                    }
                }
                index += Character.charCount(codePoint)
            }
            return false
        }

        fun <T> reorderVisually(levels: ByteArray, runs: Array<T>) {
            val lowestOdd = levels.filter { it.toInt() and 1 != 0 }.minOrNull()?.toInt() ?: return
            val highest = levels.max().toInt()
            // UAX #9 L2 reverses contiguous runs at or above each embedding level.
            for (level in highest downTo lowestOdd) {
                var start = 0
                while (start < levels.size) {
                    if (levels[start] < level) {
                        start++
                        continue
                    }
                    var end = start + 1
                    while (end < levels.size && levels[end] >= level) end++
                    levels.reverse(start, end)
                    runs.reverse(start, end)
                    start = end
                }
            }
        }
    }
}
