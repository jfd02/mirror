// Adapted from frameworks/base/core/java/android/text/util/Linkify.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright (C) 2007 The Android Open Source Project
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

package android.text.util

import android.text.Spannable
import android.text.Spanned
import android.text.style.URLSpan

object Linkify {
    const val WEB_URLS = 0x01
    const val EMAIL_ADDRESSES = 0x02
    const val PHONE_NUMBERS = 0x04

    // Divergence: match Unicode domain labels and use browser-side phone syntax in place of
    // Android's IANA domain table and regional libphonenumber validation.
    private const val LABEL = """[\p{L}\p{N}](?:[\p{L}\p{N}-]{0,61}[\p{L}\p{N}])?"""
    private const val DOMAIN = """(?:$LABEL\.)+(?:[\p{L}]{2,63}|xn--[a-z0-9-]{2,59})"""
    private val web = Regex(
        """(?<![\p{L}\p{N}@.])(?:(?:https?|rtsp|ftp)://)?$DOMAIN(?::[0-9]{1,5})?(?:[/#?][^\s<>"']*)?(?![\p{L}\p{N}-])""",
        RegexOption.IGNORE_CASE,
    )
    private val email = Regex(
        """(?<![\p{L}\p{N}.%+-])[\p{L}\p{N}.%_+\-]{1,64}@$DOMAIN(?![\p{L}\p{N}-])""",
        RegexOption.IGNORE_CASE,
    )
    private val phone = Regex("""(?<![\p{L}\p{N}])\+?(?:\([0-9]{2,4}\)|[0-9])[0-9 .()-]*[0-9](?![\p{L}\p{N}])""")
    private val scheme = Regex("""^(https?|rtsp|ftp)://""", RegexOption.IGNORE_CASE)

    private data class Link(val start: Int, val end: Int, val url: String)

    fun addLinks(text: Spannable, mask: Int): Boolean {
        if (mask == 0) return false
        for (span in text.getSpans(0, text.length, URLSpan::class)) text.removeSpan(span)

        val links = mutableListOf<Link>()
        fun gather(pattern: Regex, url: (String) -> String?) {
            for (match in pattern.findAll(text)) {
                val value = match.value.trimEnd('.', ',', ';', ':', '!', '?')
                val normalized = url(value) ?: continue
                links += Link(match.range.first, match.range.first + value.length, normalized)
            }
        }
        if (mask and WEB_URLS != 0) gather(web) { value ->
            val prefix = scheme.find(value)?.value
            if (prefix == null) "http://$value" else prefix.lowercase() + value.drop(prefix.length)
        }
        if (mask and EMAIL_ADDRESSES != 0) gather(email) { "mailto:$it" }
        if (mask and PHONE_NUMBERS != 0) gather(phone) { value ->
            val digits = value.filter { it in '0'..'9' }
            if (digits.length !in 7..15 || '.' in value && ' ' !in value) null
            else "tel:" + if (value.startsWith('+')) "+$digits" else digits
        }

        links.sortWith(compareBy<Link> { it.start }.thenByDescending { it.end })
        var index = 0
        while (index + 1 < links.size) {
            val first = links[index]
            val second = links[index + 1]
            when {
                first.end <= second.start -> index++
                second.end <= first.end || first.end - first.start >= second.end - second.start ->
                    links.removeAt(index + 1)
                else -> links.removeAt(index)
            }
        }
        for (link in links) {
            text.setSpan(URLSpan(link.url), link.start, link.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return links.isNotEmpty()
    }
}
