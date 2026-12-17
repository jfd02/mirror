// Adapted from Bitwarden SDK 569e7756, bitwarden-generators' Kotlin bindings.
// Modified for Mirror on 2026-12-15. See LICENSE_GPL.txt.
// SPDX-License-Identifier: GPL-3.0-only
package com.bitwarden.generators

data class PassphraseGeneratorRequest(
    val numWords: UByte,
    val wordSeparator: String,
    val capitalize: Boolean,
    val includeNumber: Boolean,
) {
    companion object
}

data class PasswordGeneratorRequest(
    val lowercase: Boolean,
    val uppercase: Boolean,
    val numbers: Boolean,
    val special: Boolean,
    val length: UByte,
    val avoidAmbiguous: Boolean,
    val minLowercase: UByte?,
    val minUppercase: UByte?,
    val minNumber: UByte?,
    val minSpecial: UByte?,
    val customRequiredChars: String? = null,
    val customAllowedChars: String? = null,
    val maxConsecutive: UByte? = null,
) {
    companion object
}

sealed class AppendType {
    object Random : AppendType()
    data class WebsiteName(val website: String) : AppendType() {
        companion object
    }

    companion object
}

sealed class ForwarderServiceType {
    data class AddyIo(val apiToken: String, val domain: String, val baseUrl: String) : ForwarderServiceType() {
        companion object
    }
    data class DuckDuckGo(val token: String) : ForwarderServiceType() {
        companion object
    }
    data class Firefox(val apiToken: String) : ForwarderServiceType() {
        companion object
    }
    data class Fastmail(val apiToken: String) : ForwarderServiceType() {
        companion object
    }
    data class ForwardEmail(val apiToken: String, val domain: String) : ForwarderServiceType() {
        companion object
    }
    data class SimpleLogin(val apiKey: String, val baseUrl: String) : ForwarderServiceType() {
        companion object
    }

    companion object
}

sealed class UsernameGeneratorRequest {
    data class Word(val capitalize: Boolean, val includeNumber: Boolean) : UsernameGeneratorRequest() {
        companion object
    }
    data class Subaddress(val type: AppendType, val email: String) : UsernameGeneratorRequest() {
        companion object
    }
    data class Catchall(val type: AppendType, val domain: String) : UsernameGeneratorRequest() {
        companion object
    }
    data class Forwarded(val service: ForwarderServiceType, val website: String?) : UsernameGeneratorRequest() {
        companion object
    }

    companion object
}
