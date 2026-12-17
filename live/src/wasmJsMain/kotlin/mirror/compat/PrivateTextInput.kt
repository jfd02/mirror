package mirror.compat

import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import kotlin.js.JsAny

/** Requests the browser's own text-entry controls for the lifetime of the Compose input session. */
suspend fun PlatformTextInputSession.startInputWithoutPersonalizedLearning(
    request: PlatformTextInputMethodRequest,
): Nothing {
    val stop = observePrivateInput()
    try {
        startInputMethod(request)
    } finally {
        stopObservingPrivateInput(stop)
    }
}

private fun observePrivateInput(): JsAny = js("""(() => {
    const root = document.getElementById('root');
    const selector = '[contenteditable="true"][autocomplete="off"]';
    const privateInput = (element) => {
        if (!root?.contains(element) || !element.matches?.(selector)) return;
        element.setAttribute('autocorrect', 'off');
        element.setAttribute('autocomplete', 'off');
        element.setAttribute('spellcheck', 'false');
    };
    const focus = (event) => privateInput(event.target);
    const observer = new MutationObserver((records) => {
        for (const record of records) for (const node of record.addedNodes) {
            privateInput(node);
            node.querySelectorAll?.(selector).forEach(privateInput);
        }
    });
    if (root) observer.observe(root, { childList: true, subtree: true });
    root?.addEventListener('focusin', focus, true);
    return () => {
        observer.disconnect();
        root?.removeEventListener('focusin', focus, true);
    };
})()""")

private fun stopObservingPrivateInput(stop: JsAny): Unit = js("stop()")
