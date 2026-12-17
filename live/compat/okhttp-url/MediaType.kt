/*
 * Copyright (C) 2013 Square, Inc.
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

// Adapted from OkHttp 4.12.0.
package okhttp3

import java.nio.charset.Charset

class MediaType private constructor(
    private val mediaType: String,
    val type: String,
    val subtype: String,
    private val parameterNamesAndValues: List<String>,
) {
    fun type(): String = type
    fun subtype(): String = subtype

    fun charset(defaultValue: Charset? = null): Charset? {
        val name = parameter("charset") ?: return defaultValue
        return try {
            Charset.forName(name)
        } catch (_: IllegalArgumentException) {
            defaultValue
        }
    }

    fun parameter(name: String): String? {
        for (index in parameterNamesAndValues.indices step 2) {
            if (parameterNamesAndValues[index].equals(name, ignoreCase = true)) {
                return parameterNamesAndValues[index + 1]
            }
        }
        return null
    }

    override fun toString(): String = mediaType
    override fun equals(other: Any?): Boolean = other is MediaType && other.mediaType == mediaType
    override fun hashCode(): Int = mediaType.hashCode()

    companion object {
        private const val TOKEN = "([a-zA-Z0-9-!#$%&'*+.^_`{|}~]+)"
        private const val QUOTED = "\"([^\"]*)\""
        private val TYPE_SUBTYPE = Regex("$TOKEN/$TOKEN")
        // java.util.regex.Pattern uses ASCII whitespace for \s by default.
        private val PARAMETER = Regex(""";[ \t\n\u000b\f\r]*(?:$TOKEN=(?:$TOKEN|$QUOTED))?""")

        fun String.toMediaType(): MediaType {
            val typeSubtype = requireNotNull(TYPE_SUBTYPE.matchAt(this, 0)) { "No subtype found for: \"$this\"" }
            val type = typeSubtype.groupValues[1].lowercase()
            val subtype = typeSubtype.groupValues[2].lowercase()
            val parameters = mutableListOf<String>()
            var offset = typeSubtype.range.last + 1
            while (offset < length) {
                val parameter = requireNotNull(PARAMETER.matchAt(this, offset)) {
                    "Parameter is not formatted correctly: \"${substring(offset)}\" for: \"$this\""
                }
                offset = parameter.range.last + 1
                val name = parameter.groups[1]?.value ?: continue
                val token = parameter.groups[2]?.value
                val value = when {
                    token == null -> parameter.groupValues[3]
                    token.length > 2 && token.startsWith("'") && token.endsWith("'") -> token.substring(1, token.lastIndex)
                    else -> token
                }
                parameters += name
                parameters += value
            }
            return MediaType(this, type, subtype, parameters)
        }

        fun String.toMediaTypeOrNull(): MediaType? = try {
            toMediaType()
        } catch (_: IllegalArgumentException) {
            null
        }

        fun get(mediaType: String): MediaType = mediaType.toMediaType()
        fun parse(mediaType: String): MediaType? = mediaType.toMediaTypeOrNull()
    }
}
