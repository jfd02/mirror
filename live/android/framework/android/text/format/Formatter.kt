// Translated from frameworks/base/core/java/android/text/format/Formatter.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright (C) 2006 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.text.format

import android.content.Context
import android.text.BidiFormatter
import android.text.TextUtils
import kotlin.math.abs

object Formatter {
    private val units = arrayOf("byte", "kilobyte", "megabyte", "gigabyte", "terabyte", "petabyte")

    fun formatFileSize(context: Context?, sizeBytes: Long): String = format(context, sizeBytes, shorter = false)

    fun formatShortFileSize(context: Context?, sizeBytes: Long): String = format(context, sizeBytes, shorter = true)

    private fun format(context: Context?, sizeBytes: Long, shorter: Boolean): String {
        if (context == null) return ""
        val locale = context.resources.configuration.locale
        var value = abs(sizeBytes.toFloat())
        var unit = 0
        while (value > 900 && unit < units.lastIndex) {
            value /= 1000
            unit++
        }
        val fractionDigits = when {
            unit == 0 || value >= 100 -> 0
            value < 1 -> 2
            shorter && value < 10 -> 1
            shorter -> 0
            else -> 2
        }
        if (sizeBytes < 0) value = -value
        val formatted = formatUnit(value.toDouble(), locale.toLanguageTag().ifEmpty { "und" }, units[unit], fractionDigits)
        return if (TextUtils.getLayoutDirectionFromLocale(locale) == 1) {
            BidiFormatter.getInstance(true).unicodeWrap(formatted)
        } else formatted
    }
}

// Divergence: use the browser's CLDR locale data for measure units.
private fun formatUnit(value: Double, locale: String, unit: String, fractionDigits: Int): String = js(
    """new Intl.NumberFormat(locale, {
        style: 'unit', unit, unitDisplay: 'short', useGrouping: false,
        minimumFractionDigits: fractionDigits, maximumFractionDigits: fractionDigits
    }).formatToParts(value).map(part =>
        unit === 'byte' && part.type === 'unit' && /^bytes?$/.test(part.value) ? 'B' : part.value
    ).join('')""",
)
