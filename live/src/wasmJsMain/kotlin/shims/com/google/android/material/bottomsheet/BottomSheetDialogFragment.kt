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

package com.google.android.material.bottomsheet

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import androidx.appcompat.app.AppCompatDialog
import androidx.appcompat.app.AppCompatDialogFragment

/** Detached fragment factory for previews that subclass the Material sheet. */
open class BottomSheetDialogFragment(contentLayoutId: Int = 0) : AppCompatDialogFragment(contentLayoutId) {
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog = BottomSheetDialog(requireContext(), theme)
}

open class BottomSheetDialog(context: Context, theme: Int = 0) : AppCompatDialog(context, theme) {
    protected constructor(
        context: Context, cancelable: Boolean, cancelListener: DialogInterface.OnCancelListener?,
    ) : this(context) {
        setCancelable(cancelable)
        setOnCancelListener(cancelListener)
    }
}
