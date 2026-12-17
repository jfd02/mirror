package mirror.live

/** java.util.Formatter subset used by Android string resources: %[i$][flags][width][.prec](s|S|d|f|e|x|X|c|b|%|n). */
fun formatAndroid(format: String, args: Array<out Any?>): String {
    if (args.isEmpty() && !format.contains('%')) return format
    val out = StringBuilder()
    var next = 0
    var i = 0
    while (i < format.length) {
        val c = format[i]
        if (c != '%') { out.append(c); i++; continue }
        val m = SPEC.matchAt(format, i)
        if (m == null) { out.append(c); i++; continue }
        i += m.value.length
        val (index, flags, width, precision, conv) = m.destructured
        when (conv) {
            "%" -> { out.append('%'); continue }
            "n" -> { out.append('\n'); continue }
        }
        val arg = if (index.isNotEmpty()) args.getOrNull(index.toInt() - 1) else args.getOrNull(next++)
        var s = when (conv) {
            "d" -> (arg as? Number)?.toLong()?.let { if (',' in flags) grouped(it) else it.toString() } ?: arg.toString()
            "f" -> fixed((arg as? Number)?.toDouble() ?: 0.0, precision.ifEmpty { "6" }.toInt(), ',' in flags)
            "e" -> (arg as? Number)?.toDouble()?.let { exponent(it, precision.ifEmpty { "6" }.toInt()) } ?: arg.toString()
            "x", "X" -> ((arg as? Number)?.toLong()?.toString(16) ?: arg.toString()).let { if (conv == "X") it.uppercase() else it }
            "c" -> arg.toString().take(1)
            "b" -> (arg != null && arg != false).toString()
            else -> arg.toString().let { if (precision.isNotEmpty()) it.take(precision.toInt()) else it }
        }
        if (conv == "S") s = s.uppercase()
        if ('+' in flags && conv in "df" && !s.startsWith("-")) s = "+$s"
        val w = width.toIntOrNull() ?: 0
        if (s.length < w) s = if ('-' in flags) s.padEnd(w) else if ('0' in flags) s.padStart(w, '0') else s.padStart(w)
        out.append(s)
    }
    return out.toString()
}

private val SPEC = Regex("%(?:(\\d+)\\$)?([-#+ 0,(]*)(\\d+)?(?:\\.(\\d+))?([sSdfexXcbn%])")

private fun grouped(v: Long): String {
    val digits = kotlin.math.abs(v).toString().reversed().chunked(3).joinToString(",").reversed()
    return if (v < 0) "-$digits" else digits
}

private fun fixed(v: Double, precision: Int, group: Boolean): String {
    var scale = 1.0
    repeat(precision) { scale *= 10 }
    val rounded = kotlin.math.round(kotlin.math.abs(v) * scale).toLong()
    val whole = rounded / scale.toLong()
    val frac = (rounded % scale.toLong()).toString().padStart(precision, '0')
    val w = if (group) grouped(whole) else whole.toString()
    val sign = if (v < 0 && rounded != 0L) "-" else ""
    return if (precision == 0) "$sign$w" else "$sign$w.$frac"
}

private fun exponent(v: Double, precision: Int): String {
    if (v == 0.0) return fixed(0.0, precision, false) + "e+00"
    var e = 0
    var m = kotlin.math.abs(v)
    while (m >= 10) { m /= 10; e++ }
    while (m < 1) { m *= 10; e-- }
    val sign = if (v < 0) "-" else ""
    return "$sign${fixed(m, precision, false)}e${if (e < 0) "-" else "+"}${kotlin.math.abs(e).toString().padStart(2, '0')}"
}
