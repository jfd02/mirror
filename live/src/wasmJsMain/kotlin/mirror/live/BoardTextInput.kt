@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.toComposeEvent
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.text.input.CommitTextCommand
import androidx.compose.ui.text.input.EditCommand
import androidx.compose.ui.text.input.FinishComposingTextCommand
import androidx.compose.ui.text.input.SetComposingRegionCommand
import androidx.compose.ui.text.input.SetSelectionCommand
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.KeyboardEvent

/** Native edits are synchronous. Only painting and the mirror of app-side
 * changes (including the preview keyboard) wait for Compose snapshots. */
internal class BoardTextInput(
    private val id: String,
    private val container: HTMLElement,
    private val bounds: (Rect) -> Rect,
    private val invalidate: () -> Unit,
    private val onKeyEvent: (KeyEvent) -> Boolean,
) : PlatformContext by PlatformContext.Empty() {
    private var refresh: (() -> Unit)? = null

    // An on-screen key can edit Compose between two hardware keystrokes.
    // Publish its selection before returning control to the browser.
    fun afterRelease() { refresh?.invoke() }

    override suspend fun startInputMethod(request: PlatformTextInputMethodRequest): Nothing = coroutineScope {
        val options = request.imeOptions
        val editor = connectEditor(id, container, options.keyboardType.toString(), options.imeAction.toString(),
            options.singleLine, { start, end, text, anchor, caret, composingStart, composingEnd ->
                val commands = buildList<EditCommand> {
                    if (request.value().composition != null) add(FinishComposingTextCommand())
                    if (start != end || text.isNotEmpty()) {
                        add(SetSelectionCommand(start, end))
                        add(CommitTextCommand(text, 1))
                    }
                    add(SetSelectionCommand(anchor, caret))
                    if (composingStart < composingEnd) add(SetComposingRegionCommand(composingStart, composingEnd))
                }
                request.onEditCommand(commands)
                invalidate()
            }, { event -> onKeyEvent(boardKeyEvent(event)).also { invalidate() } })
        val sync = {
            val value = request.value()
            editor.update(value.text, value.selection.start, value.selection.end)
        }
        refresh = sync
        try {
            sync()
            launch {
                snapshotFlow { request.value() }.collect {
                    editor.update(it.text, it.selection.start, it.selection.end)
                }
            }
            launch {
                snapshotFlow { request.focusedRectInRoot() }.filterNotNull().collect { rect ->
                    // An auto-focused field first reports Rect.Zero while the
                    // preview session is still constructing its scene.
                    if (rect == Rect.Zero) return@collect
                    val r = bounds(rect)
                    editor.position(r.left, r.top, r.width, r.height)
                }
            }
            awaitCancellation()
        } finally {
            if (refresh === sync) refresh = null
            editor.close()
        }
    }
}

private external interface BoardEditor : JsAny {
    fun update(text: String, anchor: Int, caret: Int)
    fun position(x: Float, y: Float, width: Float, height: Float)
    fun close()
}

private fun connectEditor(
    id: String, root: HTMLElement, type: String, action: String, single: Boolean,
    edit: (Int, Int, String, Int, Int, Int, Int) -> Unit, key: (JsAny) -> Boolean,
): BoardEditor = js("window.parent.openFrameEditor(window, id, root, type, action, single, edit, key)")

// Events forwarded from the parent window have its KeyboardEvent prototype.
// Accept JsAny at both Wasm boundaries, then use the original event as the
// KeyboardEventInit dictionary in the receiving window. The parent still
// owns preventDefault and the backing IME field uses its native event.
private fun localKeyEvent(event: JsAny): KeyboardEvent =
    js("event instanceof KeyboardEvent ? event : new KeyboardEvent(event.type, event)")

internal fun boardKeyEvent(event: JsAny): KeyEvent = localKeyEvent(event).toComposeEvent()
