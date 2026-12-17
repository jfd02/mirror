// Translated from frameworks/base/core/java/android/text/style/LocaleSpan.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2012 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.graphics.Paint
import android.os.LocaleList
import android.text.TextPaint
import java.util.Locale

open class LocaleSpan(locales: LocaleList) : MetricAffectingSpan() {
    private val mLocales = locales

    constructor(
        locale: Locale?
    ) : this(if (locale == null) LocaleList.emptyLocaleList else LocaleList(locale))

    open val locale: Locale?
        get() = if (mLocales.isEmpty) null else mLocales.get(0)

    open val locales: LocaleList
        get() = mLocales

    override fun updateDrawState(ds: TextPaint) = apply(ds, mLocales)

    override fun updateMeasureState(paint: TextPaint) = apply(paint, mLocales)

    override fun toString(): String = "LocaleSpan{locales=$locales}"

    companion object {
        private fun apply(paint: Paint, locales: LocaleList) {
            paint.textLocales = locales
        }
    }
}
