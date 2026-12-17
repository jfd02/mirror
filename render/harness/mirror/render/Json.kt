package mirror.render

/** Minimal JSON encoder for maps, lists, strings, numbers, booleans and null; avoids pulling a library into the app's test classpath. */
class Json private constructor(private val precise: Boolean) {
    companion object {
        /** Numbers rounded to three decimals: renders, indexes, the board. */
        fun encode(value: Any?): String = Json(false).encode(value)

        /** Numbers exact (shortest round-trip form): recorded text samples, which checks grade to 0.002 px. */
        fun encodePrecise(value: Any?): String = Json(true).encode(value)
    }

    private fun encode(value: Any?): String = StringBuilder().also { write(it, value) }.toString()

    private fun write(sb: StringBuilder, v: Any?) {
        when (v) {
            null -> sb.append("null")
            is String -> string(sb, v)
            is Boolean -> sb.append(v)
            is Float -> if (precise) exact(sb, v.toDouble(), v.toString()) else number(sb, v.toDouble())
            is Double -> if (precise) exact(sb, v, v.toString()) else number(sb, v)
            is Number -> sb.append(v.toLong())
            is Map<*, *> -> {
                sb.append('{')
                var first = true
                for ((k, item) in v) {
                    if (!first) sb.append(',')
                    first = false
                    string(sb, k.toString())
                    sb.append(':')
                    write(sb, item)
                }
                sb.append('}')
            }
            is Iterable<*> -> {
                sb.append('[')
                v.forEachIndexed { i, item -> if (i > 0) sb.append(','); write(sb, item) }
                sb.append(']')
            }
            is IntArray -> write(sb, v.toList())
            is FloatArray -> write(sb, v.toList())
            else -> string(sb, v.toString())
        }
    }

    private fun number(sb: StringBuilder, d: Double) {
        if (d.isNaN() || d.isInfinite()) sb.append("null")
        else if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append(d.toLong())
        else sb.append(String.format(java.util.Locale.US, "%.3f", d).trimEnd('0').trimEnd('.'))
    }

    private fun exact(sb: StringBuilder, d: Double, repr: String) {
        if (d.isNaN() || d.isInfinite()) sb.append("null")
        else if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append(d.toLong())
        else sb.append(repr)
    }

    private fun string(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) {
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(String.format("\\u%04x", c.code))
                else -> sb.append(c)
            }
        }
        sb.append('"')
    }
}
