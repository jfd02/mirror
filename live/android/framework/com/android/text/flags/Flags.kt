// Based on frameworks/base/core/java/android/text/flags/flags.aconfig (android-17.0.0_r2).
// Based on frameworks/base/core/java/android/text/flags/24Q3.aconfig (android-17.0.0_r2).
// Values compiled into the reference runtime: Robolectric android-all-instrumented 17-robolectric-16653203-i7,
// com.android.text.flags.Flags (aconfig). Regenerate with `javap` on that jar if the reference changes.
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
package com.android.text.flags

object Flags {
    fun checkAttachStateInStartActionMode(): Boolean = false
    fun completeFontLoadInSystemServicesReady(): Boolean = true
    fun contextMenuHideUnavailableItems(): Boolean = true
    fun deprecateElegantTextHeightApi(): Boolean = true
    fun disableHandwritingInitiatorForIme(): Boolean = true
    fun fixDynamicLayoutBuilderRecycle(): Boolean = true
    fun fixLineHeightForLocale(): Boolean = true
    fun fixPaintResetInconsistency(): Boolean = true
    fun fixSelectionViaMouseDragInEditor(): Boolean = true
    fun fixShiftDrawingAmount(): Boolean = true
    fun handwritingCursorPosition(): Boolean = true
    fun handwritingEndOfLineTap(): Boolean = true
    fun handwritingGestureWithTransformation(): Boolean = false
    fun handwritingTrackDisabled(): Boolean = true
    fun handwritingUnsupportedMessage(): Boolean = true
    fun handwritingUnsupportedShowSoftInputFix(): Boolean = true
    fun insertFontFamily(): Boolean = true
    fun insertModeCrashUpdateLayoutSpan(): Boolean = true
    fun insertModeCrashWhenDelete(): Boolean = true
    fun insertModeHighlightRange(): Boolean = false
    fun insertModeNotUpdateSelection(): Boolean = false
    fun languageSpecificExtent(): Boolean = true
    fun lazyHyphenatorMmapInit(): Boolean = true
    fun letterSpacingJustification(): Boolean = true
    fun missingGetterApis(): Boolean = false
    fun newFontsFallbackXml(): Boolean = true
    fun noBreakNoHyphenationSpan(): Boolean = true
    fun perAppFontationSettings(): Boolean = false
    fun rustHyphenator(): Boolean = true
    fun splitShowPasswordsToTouchAndPhysical(): Boolean = true
    fun ttsSpanDuration(): Boolean = true
    fun typefaceCacheForVarSettings(): Boolean = false
    fun typefaceRedesignReadonly(): Boolean = true
    fun useBoundsForWidth(): Boolean = true
    fun useFontationByDefault(): Boolean = false
    fun useOptimizedBoottimeFontLoading(): Boolean = true
    fun verticalTextLayout(): Boolean = true
    fun wordStyleAuto(): Boolean = true
}
