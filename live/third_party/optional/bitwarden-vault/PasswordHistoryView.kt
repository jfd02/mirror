// Adapted from Bitwarden SDK 569e7756, bitwarden-vault's Kotlin bindings.
// Modified for Mirror on 2026-12-15. See LICENSE_GPL.txt.
// SPDX-License-Identifier: GPL-3.0-only
package com.bitwarden.vault

import java.time.Instant

/** The data exposed by the Bitwarden SDK's PasswordHistoryView binding. */
data class PasswordHistoryView(val password: String, val lastUsedDate: Instant) {
    companion object
}
