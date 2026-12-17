@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import android.graphics.Insets
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.animation.Interpolator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.toWindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.input.ImeOptions
import androidx.compose.ui.unit.IntSize
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

/** One per interactive composition. Leave the web input session alive even when Back hides the IME. */
internal class PreviewIme(private val window: Window, private val host: View, val inWindow: () -> Boolean) :
    PlatformTextInputInterceptor, SoftwareKeyboardController, PlatformWindowInsets {
    private val views get() = listOfNotNull(window.decorView, window.contentView, window.installedView, host).distinct()
    private var touched = false
    private var shown by mutableStateOf(false)
    var request by mutableStateOf<PlatformTextInputMethodRequest?>(null)
        private set
    var options by mutableStateOf(ImeOptions.Default)
        private set
    var frame by mutableStateOf(IntSize.Zero)
    var bottom by mutableIntStateOf(0)
        private set
    private var source by mutableIntStateOf(0)
    private var target by mutableIntStateOf(0)

    override val ime = PlatformInsets(getBottom = { bottom })
    // Skiko's Popup positions against systemBars, unlike Dialog which
    // also reads ime. Limit popup placement to the visible display frame.
    override val systemBars = PlatformInsets(getBottom = { if (inWindow()) bottom else 0 })
    private val consumedBars = object : PlatformWindowInsets {
        override val ime get() = this@PreviewIme.ime
        override fun excluding(safeInsets: Boolean, ime: Boolean) = if (ime) EmptyInsets else this
    }
    val animationSource = PlatformInsets(getBottom = { source }).toWindowInsets()
    val animationTarget = PlatformInsets(getBottom = { target }).toWindowInsets()
    override fun excluding(safeInsets: Boolean, ime: Boolean): PlatformWindowInsets =
        if (ime) EmptyInsets else if (safeInsets) consumedBars else this

    override suspend fun interceptStartInputMethod(
        request: PlatformTextInputMethodRequest,
        nextHandler: PlatformTextInputSession,
    ): Nothing {
        this.request = request
        options = request.imeOptions
        show()
        try {
            nextHandler.startInputMethod(request)
        } finally {
            this.request = null
            hide()
        }
    }

    override fun show() { shown = touched && request != null }
    override fun hide() { shown = false }

    fun dismiss(): Boolean {
        if (!shown) return false
        hide()
        // Small inline components can accept text without a software keyboard.
        return bottom != 0 || target != 0
    }

    // Dialog and popup presses never travel through the activity's modifier.
    fun press(point: Offset) {
        touched = true
        if (!shown && request?.textFieldRectInRoot?.invoke()?.contains(point) == true) show()
    }

    // Dev freezes the frame clock. Finish the inset change before collecting layout bounds.
    fun dismissForInspection(): Boolean {
        if (!shown && bottom == 0 && target == 0) return false
        hide()
        source = 0
        target = 0
        bottom = 0
        window.currentInsets = WindowInsets(0)
        views.forEach { it.requestApplyInsets() }
        return true
    }

    // Hover-prewarmed frames and auto-focus on initial composition must not open a keyboard.
    val input = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) {
                    press(event.changes.first().position)
                }
            }
        }
    }.onPreviewKeyEvent {
        touched = true
        it.isBackPress && dismiss()
    }

    @Composable
    fun Animate(height: Int) {
        val end = if (shown) height else 0
        LaunchedEffect(end) {
            source = bottom
            target = end
            if (source == end) return@LaunchedEffect

            // InsetsController.ANIMATION_DURATION_SYNC_IME_MS and SYNC_IME_INTERPOLATOR.
            val curve = CubicBezierEasing(.2f, 0f, 0f, 1f)
            val animation = WindowInsetsAnimationCompat(WindowInsets.Type.ime(), Interpolator(curve::transform), 285)
            val bounds = WindowInsetsAnimationCompat.BoundsCompat(
                Insets.of(0, 0, 0, minOf(source, end)), Insets.of(0, 0, 0, maxOf(source, end)),
            )
            val callbacks = buildList {
                for (view in views) {
                    val callback = view.insetsAnimationCallback ?: continue
                    add(callback)
                    if (callback.dispatchMode == WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_STOP) break
                }
            }
            callbacks.forEach { it.onPrepare(animation) }
            // Android dispatches the end layout before onStart. Progress carries the intermediate insets.
            val finalInsets = WindowInsetsCompat.toWindowInsetsCompat(WindowInsets(end))
            views.forEach { it.dispatchApplyWindowInsets(WindowInsets(end)) }
            views.fold(finalInsets) { insets, view -> view.insetsListener?.onApplyWindowInsets(view, insets) ?: insets }
            try {
                val start = withFrameNanos { it }
                callbacks.fold(bounds) { current, callback -> callback.onStart(animation, current) }
                var now = start
                while (target == end) {
                    animation.fraction = ((now - start) / (animation.durationMillis * 1e6f)).coerceIn(0f, 1f)
                    bottom = source + ((end - source) * animation.interpolatedFraction).roundToInt()
                    window.currentInsets = WindowInsets(bottom)
                    views.forEach { it.viewTreeObserver.dispatchGlobalLayout() }
                    val insets = WindowInsetsCompat.toWindowInsetsCompat(window.currentInsets)
                    callbacks.fold(insets) { current, callback -> callback.onProgress(current, mutableListOf(animation)) }
                    if (animation.fraction == 1f) break
                    now = withFrameNanos { it }
                }
            } finally {
                callbacks.forEach { it.onEnd(animation) }
                source = bottom
            }
        }
    }
}

private object EmptyInsets : PlatformWindowInsets
