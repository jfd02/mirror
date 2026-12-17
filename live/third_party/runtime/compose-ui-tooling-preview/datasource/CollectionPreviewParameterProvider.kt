// Adapted from AndroidX Compose UI Tooling Preview for Wasm.
// Copyright 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package androidx.compose.ui.tooling.preview.datasource

import androidx.compose.ui.tooling.preview.PreviewParameterProvider

open class CollectionPreviewParameterProvider<T>(
    private val collection: Collection<T>,
) : PreviewParameterProvider<T> {
    override val values: Sequence<T> get() = collection.asSequence()
    override val count: Int get() = collection.size
}
