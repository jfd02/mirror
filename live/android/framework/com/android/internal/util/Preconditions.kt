// Translated from frameworks/libs/modules-utils/java/com/android/internal/util/Preconditions.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2011 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package com.android.internal.util

class Preconditions private constructor() {
    companion object {
        fun checkArgument(expression: Boolean) {
            if (!expression) throw IllegalArgumentException()
        }

        fun checkArgument(expression: Boolean, message: Any?) {
            require(expression) { message.toString() }
        }

        fun checkArgumentInRange(value: Int, lower: Int, upper: Int, valueName: String): Int {
            require(value in lower..upper) { "$valueName is out of range of [$lower, $upper] (value: $value)" }
            return value
        }

        fun checkArgumentInRange(value: Long, lower: Long, upper: Long, valueName: String): Long {
            require(value in lower..upper) { "$valueName is out of range of [$lower, $upper] (value: $value)" }
            return value
        }

        fun checkArgumentInRange(value: Float, lower: Float, upper: Float, valueName: String): Float {
            require(!value.isNaN()) { "$valueName must not be NaN" }
            require(value in lower..upper) { "$valueName is out of range of [$lower, $upper] (value: $value)" }
            return value
        }

        fun checkArgumentNonnegative(value: Int, message: String? = null): Int {
            if (value < 0) throw IllegalArgumentException(message)
            return value
        }

        fun checkArgumentNonNegative(value: Int, valueName: String): Int =
            checkArgumentNonnegative(value, "$valueName must be non-negative")

        fun checkFlagsArgument(requestedFlags: Int, allowedFlags: Int): Int {
            require(requestedFlags and allowedFlags == requestedFlags) {
                "Requested flags 0x${requestedFlags.toString(16)}, but only 0x${allowedFlags.toString(16)} are allowed"
            }
            return requestedFlags
        }

        fun <T : Any> checkNotNull(reference: T?, message: Any? = null): T =
            reference ?: throw NullPointerException(message?.toString())

        fun <T : CharSequence> checkStringNotEmpty(value: T?, message: Any? = null): T {
            if (value.isNullOrEmpty()) throw IllegalArgumentException(message?.toString())
            return value
        }
    }
}
