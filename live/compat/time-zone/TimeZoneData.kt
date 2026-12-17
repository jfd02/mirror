package mirror.compat

import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsModule

@OptIn(ExperimentalWasmJsInterop::class)
@JsModule("@js-joda/timezone")
private external object TimeZoneData

// Referencing the module loads the IANA region rules into js-joda before preview composition.
internal fun loadTimeZoneData() {
    TimeZoneData
}
