package mirror.cli

import kotlinx.serialization.json.*
import kotlin.test.Test
import kotlin.test.assertEquals

class BoardStubsTest {
    private fun preview(id: String, method: String, file: String = "app/src/demo/Paywall.kt") = buildJsonObject {
        put("id", id)
        put("method", method)
        put("file", file)
    }

    @Test fun onlyAStubbedPreviewFunctionKeepsItsFrameStatic() {
        val stubbed = buildJsonObject {
            putJsonObject("app/src/demo/Paywall.kt") {
                put("fun PaywallPreview › fun PaywallPreview()@40", "Paywall.kt:42 Unresolved reference 'Offer'.")
                put("fun Paywall › fun Paywall(Modifier)@12", "Paywall.kt:20 Unresolved reference 'Chart'.")
            }
        }
        val previews = listOf(
            preview("demo.PaywallKt.PaywallPreview", "PaywallPreview"),
            preview("demo.PaywallKt.PaywallPreview.1", "PaywallPreview"),
            // Its body calls the stubbed Paywall, which draws a placeholder inside a live frame.
            preview("demo.PaywallKt.PaywallScreenPreview", "PaywallScreenPreview"),
            preview("demo.OtherKt.PaywallPreview", "PaywallPreview", "app/src/demo/Other.kt"),
        )
        assertEquals(
            mapOf("demo.PaywallKt.PaywallPreview" to "Paywall.kt:42 Unresolved reference 'Offer'.",
                "demo.PaywallKt.PaywallPreview.1" to "Paywall.kt:42 Unresolved reference 'Offer'."),
            Board.wholePreviewStubs(previews, stubbed))
        assertEquals(emptyMap(), Board.wholePreviewStubs(previews, null))
    }
}
