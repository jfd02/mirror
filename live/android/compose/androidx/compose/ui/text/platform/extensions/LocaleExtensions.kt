// Copied from ui-text-android 1.13.1: androidMain/androidx/compose/ui/text/platform/extensions/LocaleExtensions.android.kt.
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2020 The Android Open Source Project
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

package androidx.compose.ui.text.platform.extensions

import android.text.style.LocaleSpan
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.platform.AndroidTextPaint
import android.os.LocaleList as AndroidLocaleList

// Divergence: convert CMP's web locale list through full language tags. The Android locale
// list preserves script and region subtags that the Java Locale shim may omit.
internal object LocaleListHelperMethods {
    fun localeSpan(localeList: LocaleList): Any =
        LocaleSpan(AndroidLocaleList.forLanguageTags(localeList.languageTags()))

    fun setTextLocales(textPaint: AndroidTextPaint, localeList: LocaleList) {
        val tags = localeList.languageTags()
        if (textPaint.textLocales.toLanguageTags() != tags) {
            textPaint.textLocales = AndroidLocaleList.forLanguageTags(tags)
        }
    }

    private fun LocaleList.languageTags(): String = joinToString(",") { it.toLanguageTag() }
}
