package mirror.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt

private val KeyboardType.numeric get() = this == KeyboardType.Number || this == KeyboardType.NumberPassword ||
    this == KeyboardType.Phone || this == KeyboardType.Decimal

// LatinIME ResourceUtils.getDefaultKeyboardHeight and res/values{,-land,-sw600dp,-sw600dp-land}/config.xml.
// The negative minimum fractions in portrait are relative to width. All calculations are in device px.
private fun IntSize.keyHeight(density: Float): Int {
    val tablet = minOf(width, height) >= 600 * density
    val landscape = width > height
    val preferred = if (tablet) (if (landscape) 283.5f else 302.4f) else (if (landscape) 176f else 205.6f)
    val minimum = if (landscape) height * (if (tablet) .40f else .45f) else width * (if (tablet) .35f else .618f)
    return maxOf(minOf(preferred * density, height * .46f), minimum).toInt()
}

@Composable
internal fun BoxScope.PreviewKeyboard(ime: PreviewIme, spec: PreviewSpec, screen: Screen, dark: Boolean) {
    val scale = LocalDensity.current.density
    // An editable menu anchor can open a popup on the same tap that starts
    // input. Observe the scene layers, including those attached after the tap.
    val layered = ime.inWindow()
    val size = if (layered) LocalWindowInfo.current.containerSize else ime.frame
    val width = size.width / scale
    val height = size.height / scale
    val window = layered || spec.showSystemUi || spec.device.isNotEmpty() ||
        (width.roundToInt() >= screen.widthDp && height.roundToInt() >= screen.heightDp) ||
        (minOf(width, height) >= 320 && maxOf(width, height) >= 480)
    val type = ime.options.keyboardType
    val strip = when {
        type.numeric || type == KeyboardType.Password || type == KeyboardType.Email || type == KeyboardType.Uri -> 0
        minOf(width, height) >= 600 -> 44
        width > height -> 36
        else -> 40
    }
    val full = if (window && width >= 240 && height >= 240)
        size.keyHeight(scale) + (strip * scale).roundToInt() else 0
    ime.Animate(full)
    if (full == 0 || ime.bottom == 0) return

    // A non-focusable window above a dialog keeps the field's input session
    // alive. Only the visible keys participate in layer hit testing.
    CompositionLocalProvider(LocalDensity provides Density(scale), LocalLayoutDirection provides LayoutDirection.Ltr) {
        @Composable fun keys(modifier: Modifier) {
            Column(modifier.fillMaxWidth().height((full / scale).dp)
                .background(if (dark) Color(0xff263238) else Color(0xffeceff1))
                .pointerInput(Unit) { detectTapGestures {} }) {
                KeyboardRows(ime, strip, dark)
            }
        }
        if (layered) {
            Popup(popupPositionProvider = KeyboardPosition,
                properties = PopupProperties(usePlatformInsets = false)) {
                Box(Modifier.height((ime.bottom / scale).dp).clipToBounds().wrapContentHeight(Alignment.Top, unbounded = true)) {
                    keys(Modifier)
                }
            }
        } else {
            Box(Modifier.matchParentSize().clipToBounds()) {
                keys(Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, full - ime.bottom) })
            }
        }
    }
}

private object KeyboardPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
    ) = IntOffset(0, windowSize.height - popupContentSize.height)
}

private fun ImeOptions.autoShift(value: TextFieldValue): Boolean {
    val before = value.text.take(value.selection.min)
    return when (capitalization) {
        KeyboardCapitalization.Characters -> true
        KeyboardCapitalization.Words -> before.isEmpty() || before.last().isWhitespace()
        KeyboardCapitalization.Sentences -> before.isBlank() || before.endsWith('\n') ||
            (before.last().isWhitespace() && before.trimEnd().last() in ".!?")
        else -> false
    }
}

@Composable
private fun ColumnScope.KeyboardRows(ime: PreviewIme, strip: Int, dark: Boolean) {
    val request = ime.request
    val options = ime.options
    val type = options.keyboardType
    val value = request?.value?.invoke() ?: TextFieldValue()
    var symbols by remember(request) { mutableStateOf(false) }
    var shift by remember(request, value) { mutableStateOf<Boolean?>(null) }
    val upper = shift ?: (!symbols && options.autoShift(value))
    val action = when (options.imeAction) {
        ImeAction.Default -> if (options.singleLine) ImeAction.Done else ImeAction.None
        else -> options.imeAction
    }
    val ink = if (dark) Color(0xccffffff) else Color(0xff37474f)
    val accent = if (dark) Color(0xff80cbc4) else Color(0xff4db6ac)
    fun edit(command: EditCommand) {
        request?.onEditCommand?.invoke(listOf(command))
        shift = null
    }
    fun commit(text: String) = edit(CommitTextCommand(text, 1))

    @Composable fun RowScope.letter(text: String, weight: Float = 1f, hint: String = "") {
        Key(text, ink, weight, hint) { commit(text) }
    }
    @Composable fun RowScope.delete(weight: Float) {
        Key("Delete", ink, weight) { edit(BackspaceCommand()) }
    }
    @Composable fun RowScope.enter(weight: Float) {
        Key(if (action == ImeAction.None) "Return" else action.toString(), ink, weight, accent = accent) {
            if (action == ImeAction.None) commit("\n") else request?.onImeAction?.invoke(action)
        }
    }
    // LatinIME rows_number_normal, rows_number_password and rows_phone.
    if (type.numeric) {
        val phone = type == KeyboardType.Phone
        val pin = type == KeyboardType.NumberPassword
        repeat(4) { row ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                if (pin) Spacer(Modifier.weight(.375f))
                if (row < 3) {
                    repeat(3) { letter((row * 3 + it + 1).toString()) }
                    if (!pin) when (row) {
                        0 -> letter(if (phone) "+" else "-", .75f)
                        1 -> letter(if (phone) "*" else ",", .75f)
                        else -> delete(.75f)
                    }
                } else if (pin) {
                    delete(1f)
                    letter("0")
                    enter(1f)
                } else {
                    letter(if (phone) "#" else ".")
                    letter("0")
                    letter(" ")
                    enter(.75f)
                }
                if (pin) Spacer(Modifier.weight(.375f))
            }
        }
        return
    }
    if (strip > 0) {
        Row(Modifier.fillMaxWidth().height(strip.dp).background(ink.copy(alpha = .035f))) {
            for (punctuation in listOf("!", "?", ",", ":", "'", "-")) {
                Key(punctuation, ink.copy(alpha = .7f), 1f) { commit(punctuation) }
            }
        }
    }
    val rows = when {
        !symbols -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        !upper -> listOf("1234567890", "@#$%&-+()", "*\"':;!?")
        else -> listOf("~`|•√π÷×{}", "£¢€¥^°=[]", "_\\<>/?!")
    }
    rows.forEachIndexed { row, letters ->
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (row == 1) Spacer(Modifier.weight(.5f))
            if (row == 2) Key(if (symbols) "=\\<" else "Shift", if (upper) accent else ink, 1.5f) {
                shift = !upper
            }
            letters.forEachIndexed { i, c ->
                val hint = if (!symbols && row == 0) ((i + 1) % 10).toString() else ""
                letter(if (!symbols && upper) c.uppercase() else c.toString(), hint = hint)
            }
            if (row == 1) Spacer(Modifier.weight(.5f))
            if (row == 2) delete(1.5f)
        }
    }
    Row(Modifier.fillMaxWidth().weight(1f)) {
        Key(if (symbols) "ABC" else "?123", ink, 1.5f) { symbols = !symbols; shift = null }
        letter(when (type) {
            KeyboardType.Email -> "@"
            KeyboardType.Uri -> "/"
            else -> ","
        })
        letter(" ", 4.75f)
        letter(".")
        enter(1.75f)
    }
}

@Composable
private fun RowScope.Key(
    label: String, ink: Color, weight: Float, hint: String = "", accent: Color? = null, tap: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(tap)
    val fill = if (pressed) ink.copy(alpha = .15f) else Color.Transparent
    Box(Modifier.weight(weight).fillMaxHeight().background(fill).pointerInput(Unit) {
        detectTapGestures(onPress = {
            pressed = true
            try { tryAwaitRelease() } finally { pressed = false }
        }, onTap = { click() })
    }, contentAlignment = Alignment.Center) {
        if (hint.isNotEmpty()) BasicText(hint, Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 4.dp),
            style = TextStyle(color = ink.copy(alpha = .65f), fontSize = 11.sp))
        when {
            accent != null -> Box(Modifier.size(44.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                Symbol(label, Color(0xff263238))
            }
            label == "Delete" || label == "Shift" -> Symbol(label, ink)
            label == " " -> Box(Modifier.fillMaxWidth(.93f).fillMaxHeight(.66f)
                .background(ink.copy(alpha = .09f), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                BasicText("English (US)", style = TextStyle(color = ink.copy(alpha = .65f), fontSize = 13.sp))
            }
            else -> BasicText(label, style = TextStyle(color = ink, fontSize = if (label.length == 1) 23.sp else 15.sp))
        }
    }
}

// Draw functional keys as paths so they don't depend on an app's icon or fallback fonts.
@Composable
private fun Symbol(label: String, ink: Color) {
    Canvas(Modifier.size(24.dp)) {
        val unit = size.minDimension / 24f
        fun line(vararg xy: Int) {
            val path = Path()
            path.moveTo(xy[0]*unit, xy[1]*unit)
            for (i in 2 until xy.size step 2) path.lineTo(xy[i]*unit, xy[i+1]*unit)
            drawPath(path, ink, style = Stroke(2 * unit))
        }
        when (label) {
            "Shift" -> line(4,13, 12,4, 20,13, 16,13, 16,20, 8,20, 8,13, 4,13)
            "Delete" -> {
                line(2,12, 8,5, 22,5, 22,19, 8,19, 2,12)
                line(12,9, 18,15)
                line(12,15, 18,9)
            }
            "Search" -> {
                drawCircle(ink, 6*unit, Offset(10*unit,10*unit), style = Stroke(2*unit))
                line(14,14, 21,21)
            }
            "Send" -> line(3,4, 21,12, 3,20, 3,4, 3,12, 14,12)
            "Previous" -> { line(5,5, 5,19); line(17,5, 10,12, 17,19) }
            "Next" -> { line(19,5, 19,19); line(7,5, 14,12, 7,19) }
            "Go" -> { line(3,12, 21,12); line(13,4, 21,12, 13,20) }
            "Return" -> { line(20,5, 20,14, 4,14); line(10,8, 4,14, 10,20) }
            else -> line(3,12, 9,18, 21,6)
        }
    }
}
