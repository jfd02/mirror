/*
 * Copyright 2023 The Android Open Source Project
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

// Adapted from AndroidX Core HapticFeedbackConstantsCompat.java.
package androidx.core.view

import android.os.Build
import android.view.HapticFeedbackConstants

object HapticFeedbackConstantsCompat {
    const val NO_HAPTICS = HapticFeedbackConstants.NO_HAPTICS
    const val LONG_PRESS = HapticFeedbackConstants.LONG_PRESS
    const val VIRTUAL_KEY = HapticFeedbackConstants.VIRTUAL_KEY
    const val KEYBOARD_TAP = HapticFeedbackConstants.KEYBOARD_TAP
    const val CLOCK_TICK = HapticFeedbackConstants.CLOCK_TICK
    const val CONTEXT_CLICK = HapticFeedbackConstants.CONTEXT_CLICK
    const val KEYBOARD_PRESS = HapticFeedbackConstants.KEYBOARD_PRESS
    const val KEYBOARD_RELEASE = HapticFeedbackConstants.KEYBOARD_RELEASE
    const val VIRTUAL_KEY_RELEASE = HapticFeedbackConstants.VIRTUAL_KEY_RELEASE
    const val TEXT_HANDLE_MOVE = HapticFeedbackConstants.TEXT_HANDLE_MOVE
    const val GESTURE_START = HapticFeedbackConstants.GESTURE_START
    const val GESTURE_END = HapticFeedbackConstants.GESTURE_END
    const val CONFIRM = HapticFeedbackConstants.CONFIRM
    const val REJECT = HapticFeedbackConstants.REJECT
    const val TOGGLE_ON = HapticFeedbackConstants.TOGGLE_ON
    const val TOGGLE_OFF = HapticFeedbackConstants.TOGGLE_OFF
    const val GESTURE_THRESHOLD_ACTIVATE = HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
    const val GESTURE_THRESHOLD_DEACTIVATE = HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
    const val DRAG_START = HapticFeedbackConstants.DRAG_START
    const val SEGMENT_TICK = HapticFeedbackConstants.SEGMENT_TICK
    const val SEGMENT_FREQUENT_TICK = HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    const val FLAG_IGNORE_VIEW_SETTING = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING

    internal fun getFeedbackConstantOrFallback(feedbackConstant: Int): Int {
        var feedback = feedbackConstant
        if (Build.VERSION.SDK_INT < 34) {
            feedback = when (feedback) {
                DRAG_START -> LONG_PRESS
                TOGGLE_ON, SEGMENT_TICK, GESTURE_THRESHOLD_ACTIVATE -> CONTEXT_CLICK
                TOGGLE_OFF, SEGMENT_FREQUENT_TICK, GESTURE_THRESHOLD_DEACTIVATE -> CLOCK_TICK
                else -> feedback
            }
        }
        if (Build.VERSION.SDK_INT < 30) {
            feedback = when (feedback) {
                REJECT -> LONG_PRESS
                CONFIRM, GESTURE_START -> VIRTUAL_KEY
                GESTURE_END -> CONTEXT_CLICK
                else -> feedback
            }
        }
        if (Build.VERSION.SDK_INT < 27) {
            feedback = when (feedback) {
                KEYBOARD_RELEASE, VIRTUAL_KEY_RELEASE, TEXT_HANDLE_MOVE -> NO_HAPTICS
                else -> feedback
            }
        }
        return feedback
    }
}
