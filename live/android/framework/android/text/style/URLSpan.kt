// Adapted from frameworks/base/core/java/android/text/style/URLSpan.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright (C) 2006 The Android Open Source Project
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

package android.text.style

import android.content.Intent
import android.net.Uri
import android.text.TextPaint
import android.view.View

abstract class ClickableSpan : CharacterStyle(), UpdateAppearance {
    abstract fun onClick(widget: View)

    override fun updateDrawState(ds: TextPaint) {
        ds.color = ds.linkColor
        ds.isUnderlineText = true
    }
}

open class URLSpan(val url: String) : ClickableSpan() {
    override fun onClick(widget: View) {
        widget.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}
