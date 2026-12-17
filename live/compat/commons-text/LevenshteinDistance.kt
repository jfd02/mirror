package org.apache.commons.text.similarity

/** Levenshtein distance with unit insertion, deletion and substitution costs. */
class LevenshteinDistance {
    fun apply(left: CharSequence?, right: CharSequence?): Int {
        require(left != null && right != null) { "Levenshtein distance requires two character sequences" }
        val (text, pattern) = if (left.length >= right.length) left to right else right to left
        var previous = IntArray(pattern.length + 1) { it }
        var current = IntArray(pattern.length + 1)
        for (row in text.indices) {
            current[0] = row + 1
            for (column in pattern.indices) {
                val substitution = if (text[row] == pattern[column]) 0 else 1
                current[column + 1] = minOf(
                    previous[column + 1] + 1,
                    current[column] + 1,
                    previous[column] + substitution,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous.last()
    }

    companion object {
        private val default = LevenshteinDistance()
        fun getDefaultInstance(): LevenshteinDistance = default
    }
}
