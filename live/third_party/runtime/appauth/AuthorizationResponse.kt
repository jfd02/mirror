// Adapted from net.openid:appauth:0.11.1, AuthorizationResponse.java.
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** AppAuth's authorization callback payload, with the original request preserved as JSON. */
class AuthorizationResponse private constructor(
    val request: JsonObject,
    val state: String?,
    val tokenType: String?,
    val authorizationCode: String?,
    val accessToken: String?,
    val accessTokenExpirationTime: Long?,
    val idToken: String?,
    val scope: String?,
    val additionalParameters: Map<String, String>,
    private val json: JsonObject,
) {
    fun jsonSerializeString(): String = json.toString()

    fun toIntent(): Intent = Intent().putExtra(EXTRA_RESPONSE, jsonSerializeString())

    companion object {
        const val EXTRA_RESPONSE = "net.openid.appauth.AuthorizationResponse"

        fun jsonDeserialize(text: String): AuthorizationResponse {
            val json = Json.parseToJsonElement(text).jsonObject
            val request = requireNotNull(json["request"]) { "Authorization request missing" }.jsonObject
            return AuthorizationResponse(
                request,
                json.optionalString("state"),
                json.optionalString("token_type"),
                json.optionalString("code"),
                json.optionalString("access_token"),
                json.optionalString("expires_at")?.let { value ->
                    requireNotNull(value.toLongOrNull()) { "Invalid expires_at" }
                },
                json.optionalString("id_token"),
                json.optionalString("scope"),
                json["additional_parameters"]?.jsonObject?.mapValues { (name, value) ->
                    requireNotNull((value as? JsonPrimitive)?.contentOrNull) { "Invalid parameter: $name" }
                }.orEmpty(),
                json,
            )
        }

        fun fromIntent(intent: Intent): AuthorizationResponse? =
            decodeIntent(intent, EXTRA_RESPONSE, "authorization response", ::jsonDeserialize)
    }
}

internal fun JsonObject.optionalString(key: String): String? = when (val value = this[key]) {
    null, JsonNull -> null
    is JsonPrimitive -> value.content
    else -> throw IllegalArgumentException("Invalid field: $key")
}

internal inline fun <T> decodeIntent(
    intent: Intent,
    key: String,
    payload: String,
    decode: (String) -> T,
): T? {
    if (!intent.hasExtra(key)) return null
    try {
        return decode(requireNotNull(intent.getStringExtra(key)))
    } catch (error: IllegalArgumentException) {
        throw IllegalArgumentException("Intent contains malformed $payload", error)
    }
}
