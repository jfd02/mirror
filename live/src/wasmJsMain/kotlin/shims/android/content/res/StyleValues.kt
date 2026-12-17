package android.content.res

import android.util.TypedValue
import androidx.compose.ui.graphics.toArgb
import mirror.live.parseColor

internal fun typedValue(type: Int, data: Int = 0, text: CharSequence? = null) = TypedValue().apply {
    this.type = type
    this.data = data
    string = text
}

private val dimension = Regex("""([+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?)\s*(px|dp|dip|sp|pt|in|mm)""")

internal fun parseDimension(raw: String): Int? {
    val match = dimension.matchEntire(raw) ?: return null
    val number = match.groupValues[1].toFloatOrNull()?.takeIf { it.isFinite() && it >= -8_388_608 && it < 8_388_608 }
        ?: return null
    val unit = when (match.groupValues[2]) {
        "px" -> TypedValue.COMPLEX_UNIT_PX
        "dp", "dip" -> TypedValue.COMPLEX_UNIT_DIP
        "sp" -> TypedValue.COMPLEX_UNIT_SP
        "pt" -> TypedValue.COMPLEX_UNIT_PT
        "in" -> TypedValue.COMPLEX_UNIT_IN
        else -> TypedValue.COMPLEX_UNIT_MM
    }
    return TypedValue.dimensionData(number, unit)
}

internal fun literalStyleValue(raw: String): TypedValue {
    if (raw == "@empty") return typedValue(TypedValue.TYPE_NULL, TypedValue.DATA_NULL_EMPTY)
    if (raw == "@null") return typedValue(TypedValue.TYPE_REFERENCE)
    if (raw.startsWith('@')) return TypedValue()
    if (raw.startsWith('"') && raw.endsWith('"')) return typedValue(TypedValue.TYPE_STRING, text = raw.removeSurrounding("\""))
    if (raw == "true" || raw == "false") {
        return typedValue(TypedValue.TYPE_INT_BOOLEAN, if (raw == "true") -1 else 0)
    }
    if (raw.startsWith('#')) {
        val type = when (raw.length) {
            4 -> TypedValue.TYPE_INT_COLOR_RGB4
            5 -> TypedValue.TYPE_INT_COLOR_ARGB4
            7 -> TypedValue.TYPE_INT_COLOR_RGB8
            9 -> TypedValue.TYPE_INT_COLOR_ARGB8
            else -> null
        }
        if (type != null && raw.drop(1).all { it.digitToIntOrNull(16) != null }) return typedValue(type, parseColor(raw).toArgb())
    }
    parseDimension(raw)?.let { return typedValue(TypedValue.TYPE_DIMENSION, it) }
    raw.toIntOrNull()?.let { return typedValue(TypedValue.TYPE_INT_DEC, it) }
    if (raw.startsWith("0x", ignoreCase = true)) raw.drop(2).toUIntOrNull(16)?.let {
        return typedValue(TypedValue.TYPE_INT_HEX, it.toInt())
    }
    raw.toFloatOrNull()?.takeIf { it.isFinite() }?.let { return typedValue(TypedValue.TYPE_FLOAT, it.toBits()) }
    return typedValue(TypedValue.TYPE_STRING, text = raw.replace("\\n", "\n"))
}

internal fun TypedValue.asStyledText(): CharSequence? = when (type) {
    TypedValue.TYPE_NULL -> null
    TypedValue.TYPE_STRING -> string
    TypedValue.TYPE_REFERENCE -> "@$data"
    TypedValue.TYPE_ATTRIBUTE -> "?$data"
    TypedValue.TYPE_INT_BOOLEAN -> (data != 0).toString()
    TypedValue.TYPE_INT_HEX -> "0x" + data.toUInt().toString(16)
    in TypedValue.TYPE_INT_COLOR_ARGB8..TypedValue.TYPE_INT_COLOR_RGB4 -> "#" + data.toUInt().toString(16)
    TypedValue.TYPE_DIMENSION -> TypedValue.complexToFloat(data).toString() + listOf("px", "dip", "sp", "pt", "in", "mm")[data and 15]
    TypedValue.TYPE_FLOAT -> float.toString()
    else -> data.toString()
}
