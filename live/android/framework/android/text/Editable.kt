// Translated from frameworks/base/core/java/android/text/Editable.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text

interface Editable : CharSequence, GetChars, Spannable, Appendable {
    fun replace(st: Int, en: Int, source: CharSequence, start: Int, end: Int): Editable

    fun replace(st: Int, en: Int, text: CharSequence): Editable

    fun insert(`where`: Int, text: CharSequence, start: Int, end: Int): Editable

    fun insert(`where`: Int, text: CharSequence): Editable

    fun delete(st: Int, en: Int): Editable

    override fun append(text: CharSequence?): Editable

    override fun append(text: CharSequence?, start: Int, end: Int): Editable

    override fun append(text: Char): Editable

    fun clear()

    fun clearSpans()

    fun setFilters(filters: Array<InputFilter>)

    var filters: Array<InputFilter>

    open class Factory {
        open fun newEditable(source: CharSequence): Editable = SpannableStringBuilder(source)

        companion object {
            val instance: Factory = Factory()
        }
    }
}
