// From Improv Wi-Fi SDK for Android 0.1.1. See NOTICE.
// SPDX-License-Identifier: Apache-2.0
package com.wifi.improv

enum class ErrorState(val value: UByte) {
    NO_ERROR(0.toUByte()),
    INVALID_RPC_PACKET(1.toUByte()),
    UNKNOWN_COMMAND(2.toUByte()),
    UNABLE_TO_CONNECT(3.toUByte()),
    NOT_AUTHORIZED(4.toUByte()),
    UNKNOWN(255.toUByte())
}