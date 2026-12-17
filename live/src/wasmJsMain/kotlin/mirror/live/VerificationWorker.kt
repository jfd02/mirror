package mirror.live

import mirror.live.generated.Registry
import kotlinx.browser.document
import kotlinx.coroutines.CoroutineScope
import org.w3c.dom.HTMLElement
import java.util.Locale

/** The verifier calls this only for the default raster capture, one fresh scene at a time. */
internal fun startVerificationWorker(root: HTMLElement, scope: CoroutineScope, firstId: String, clockMs: Int, markersOnly: Boolean) {
    fun capture(id: String) {
        val entry = Registry.entries.getValue(id)
        val spec = entry.spec
        val body = checkNotNull(document.body)
        body.removeAttribute("data-ready")
        body.removeAttribute("data-bounds")
        body.removeAttribute("data-placeholders")
        val status = document.createElement("div")
        status.id = "status"
        status.textContent = "Loading live preview…"
        root.textContent = ""
        root.appendChild(status)
        setVerificationLocation(id, clockMs)
        Locale.setDefault(spec.androidLocale())
        useAndroidTextRasterization(null, false, true, spec.fontScale)
        previewModule = entry.module
        val screen = Screen(spec.screenWidthDp, spec.screenHeightDp)
        liveScreen.value = screen
        sizeRoot(root, spec, screen)
        rasterizePreview(root, scope, entry, screen, spec.night, inspection = true, clockMs, markersOnly, ::markReady)
    }
    registerVerificationCapture(::capture)
    capture(firstId)
}

private fun registerVerificationCapture(capture: (String) -> Unit): Unit = js("""{
    window.__canvasVerifyPreview = (id) => { capture(id); return 'started'; };
}""")

private fun setVerificationLocation(id: String, clockMs: Int): Unit = js("""{
    history.replaceState(null, '', '?id=' + encodeURIComponent(id) + '&clock=' + clockMs);
}""")
