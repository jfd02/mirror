// Adapted from Bitwarden SDK 569e7756, bitwarden-send's Kotlin bindings.
// Modified for Mirror on 2026-12-15. See LICENSE_GPL.txt.
// SPDX-License-Identifier: GPL-3.0-only
package com.bitwarden.send

enum class SendType(val value: UByte) {
    TEXT(0u),
    FILE(1u),
    ITEM(2u);

    companion object
}
