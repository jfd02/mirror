/*
 * Copyright 2018 The Android Open Source Project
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

package androidx.core.view

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent

object ViewGroupCompat {
    const val LAYOUT_MODE_CLIP_BOUNDS = ViewGroup.LAYOUT_MODE_CLIP_BOUNDS
    const val LAYOUT_MODE_OPTICAL_BOUNDS = ViewGroup.LAYOUT_MODE_OPTICAL_BOUNDS

    fun onRequestSendAccessibilityEvent(group: ViewGroup, child: View, event: AccessibilityEvent): Boolean =
        group.onRequestSendAccessibilityEvent(child, event)

    fun setMotionEventSplittingEnabled(group: ViewGroup, split: Boolean) {
        group.isMotionEventSplittingEnabled = split
    }

    fun getLayoutMode(group: ViewGroup): Int = group.layoutMode

    fun setLayoutMode(group: ViewGroup, mode: Int) {
        group.layoutMode = mode
    }

    fun setTransitionGroup(group: ViewGroup, isTransitionGroup: Boolean) {
        group.setTransitionGroup(isTransitionGroup)
    }

    fun isTransitionGroup(group: ViewGroup): Boolean = group.isTransitionGroup

    fun getNestedScrollAxes(group: ViewGroup): Int = group.getNestedScrollAxes()

    // The preview host already supplies insets without a platform child dispatch tree.
    @Suppress("UNUSED_PARAMETER")
    fun installCompatInsetsDispatch(root: View) {}
}
