// Copied from ui-text-android 1.13.1: androidMain/androidx/compose/ui/text/android/TextLayout.android.kt.
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2018 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package androidx.compose.ui.text.android

import android.text.Layout

internal fun Layout.isLineEllipsized(lineIndex: Int) = this.getEllipsisCount(lineIndex) > 0
