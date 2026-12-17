// Adapted from Bitwarden SDK 569e7756, bitwarden-vault's Kotlin bindings.
// Modified for Mirror on 2026-12-15. See LICENSE_GPL.txt.
// SPDX-License-Identifier: GPL-3.0-only
package com.bitwarden.vault

enum class CipherType(val value: UByte) {
    LOGIN(1u),
    SECURE_NOTE(2u),
    CARD(3u),
    IDENTITY(4u),
    SSH_KEY(5u),
    BANK_ACCOUNT(6u),
    DRIVERS_LICENSE(7u),
    PASSPORT(8u);

    companion object
}
