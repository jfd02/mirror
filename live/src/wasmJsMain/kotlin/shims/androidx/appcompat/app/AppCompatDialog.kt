/*
 * Copyright (C) 2015 The Android Open Source Project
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

package androidx.appcompat.app

import android.content.Context
import android.content.DialogInterface
import androidx.activity.ComponentDialog

open class AppCompatDialog(context: Context, theme: Int = 0) : ComponentDialog(context, theme) {
    protected constructor(context: Context, cancelable: Boolean, cancelListener: DialogInterface.OnCancelListener?) : this(context) {
        setCancelable(cancelable)
        setOnCancelListener(cancelListener)
    }

    open fun supportRequestWindowFeature(featureId: Int): Boolean = requestWindowFeature(when (featureId) {
        AppCompatDelegate.FEATURE_SUPPORT_ACTION_BAR -> android.view.Window.FEATURE_ACTION_BAR
        AppCompatDelegate.FEATURE_SUPPORT_ACTION_BAR_OVERLAY -> android.view.Window.FEATURE_ACTION_BAR_OVERLAY
        else -> featureId
    })

    open fun getSupportActionBar(): ActionBar? = null
}
