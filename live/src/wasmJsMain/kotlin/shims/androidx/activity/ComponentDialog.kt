/*
 * Copyright 2021 The Android Open Source Project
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

package androidx.activity

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.Runnable

open class ComponentDialog(context: Context, themeResId: Int = 0) : Dialog(context, themeResId),
    OnBackPressedDispatcherOwner {
    private var registry: LifecycleRegistry? = null
    private val lifecycleRegistry: LifecycleRegistry
        get() = registry ?: LifecycleRegistry.createUnsafe(this).also { registry = it }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val onBackPressedDispatcher = OnBackPressedDispatcher(Runnable { super.onBackPressed() })

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onStart() {
        super.onStart()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        registry = null
        super.onStop()
    }

    override fun onBackPressed() = onBackPressedDispatcher.onBackPressed()
}
