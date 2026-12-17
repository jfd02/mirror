package androidx.compose.ui.input.pointer

import android.view.MotionEvent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

class RequestDisallowInterceptTouchEvent : (Boolean) -> Unit {
    internal var disallow = false
    override fun invoke(disallowIntercept: Boolean) {
        disallow = disallowIntercept
    }
}

/**
 * Compose Android's interop dispatch for one pointer. A claimed stream receives
 * down/up in Initial. A parent can intercept movement before Final unless the
 * Android handler requests early dispatch. Losing the stream delivers CANCEL.
 */
fun Modifier.pointerInteropFilter(
    requestDisallowInterceptTouchEvent: RequestDisallowInterceptTouchEvent? = null,
    onTouchEvent: (MotionEvent) -> Boolean,
): Modifier = composed {
    val handler = rememberUpdatedState(onTouchEvent)
    pointerInput(requestDisallowInterceptTouchEvent) {
        awaitEachGesture {
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            var last = down
            fun dispatch(action: Int) = handler.value(
                MotionEvent(action, last.position.x, last.position.y, down.uptimeMillis, last.uptimeMillis),
            )
            var claimed = false
            try {
                if (!dispatch(MotionEvent.ACTION_DOWN)) return@awaitEachGesture
                claimed = true
                down.consume()
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.size != 1) break
                    last = event.changes.singleOrNull { it.id == down.id } ?: break
                    if (last.pressed && requestDisallowInterceptTouchEvent?.disallow != true) {
                        awaitPointerEvent(PointerEventPass.Final)
                    }
                    if (last.isConsumed) break
                    claimed = last.pressed
                    dispatch(if (claimed) MotionEvent.ACTION_MOVE else MotionEvent.ACTION_UP)
                    last.consume()
                    if (!claimed) break
                }
            } finally {
                if (claimed) dispatch(MotionEvent.ACTION_CANCEL)
                requestDisallowInterceptTouchEvent?.invoke(false)
            }
        }
    }
}
