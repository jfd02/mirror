// Adapted from net.openid:appauth:0.11.1, AuthorizationException.java.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2015 The AppAuth for Android Authors. All Rights Reserved.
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

package net.openid.appauth

import android.content.Intent
import android.net.Uri
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

class AuthorizationException(
    val type: Int,
    val code: Int,
    val error: String?,
    val errorDescription: String?,
    val errorUri: Uri?,
    cause: Throwable? = null,
) : Exception(errorDescription, cause) {
    fun toJsonString(): String = buildJsonObject {
        put("type", type)
        put("code", code)
        error?.let { put("error", it) }
        errorDescription?.let { put("errorDescription", it) }
        errorUri?.let { put("errorUri", it.toString()) }
    }.toString()

    fun toIntent(): Intent = Intent().putExtra(EXTRA_EXCEPTION, toJsonString())

    override fun equals(other: Any?): Boolean =
        other is AuthorizationException && type == other.type && code == other.code

    override fun hashCode(): Int = 31 * type + code

    companion object {
        const val EXTRA_EXCEPTION = "net.openid.appauth.AuthorizationException"

        fun fromJson(text: String): AuthorizationException {
            val json = Json.parseToJsonElement(text).jsonObject
            return AuthorizationException(
                requireNotNull(json.optionalString("type")?.toIntOrNull()) { "Invalid type" },
                requireNotNull(json.optionalString("code")?.toIntOrNull()) { "Invalid code" },
                json.optionalString("error"),
                json.optionalString("errorDescription"),
                json.optionalString("errorUri")?.let(Uri::parse),
            )
        }

        fun fromIntent(intent: Intent): AuthorizationException? =
            decodeIntent(intent, EXTRA_EXCEPTION, "authorization exception", ::fromJson)
    }
}
