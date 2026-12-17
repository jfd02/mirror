/*
 * Copyright (C) 2009 The Android Open Source Project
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

// Translated from frameworks/base/core/java/android/view/HapticFeedbackConstants.java (android-17.0.0_r2).
package android.view

object HapticFeedbackConstants {
    const val NO_HAPTICS = -1
    const val LONG_PRESS = 0
    const val VIRTUAL_KEY = 1
    const val KEYBOARD_TAP = 3
    const val CLOCK_TICK = 4
    const val CALENDAR_DATE = 5
    const val CONTEXT_CLICK = 6
    const val KEYBOARD_PRESS = KEYBOARD_TAP
    const val KEYBOARD_RELEASE = 7
    const val VIRTUAL_KEY_RELEASE = 8
    const val TEXT_HANDLE_MOVE = 9
    const val DRAG_CROSSING = 11
    const val GESTURE_START = 12
    const val GESTURE_END = 13
    const val EDGE_SQUEEZE = 14
    const val EDGE_RELEASE = 15
    const val CONFIRM = 16
    const val REJECT = 17
    const val SCROLL_TICK = 18
    const val SCROLL_ITEM_FOCUS = 19
    const val SCROLL_LIMIT = 20
    const val TOGGLE_ON = 21
    const val TOGGLE_OFF = 22
    const val GESTURE_THRESHOLD_ACTIVATE = 23
    const val GESTURE_THRESHOLD_DEACTIVATE = 24
    const val DRAG_START = 25
    const val SEGMENT_TICK = 26
    const val SEGMENT_FREQUENT_TICK = 27
    const val SAFE_MODE_ENABLED = 10001
    const val ASSISTANT_BUTTON = 10002
    const val LONG_PRESS_POWER_BUTTON = 10003
    const val BIOMETRIC_CONFIRM = 10004
    const val BIOMETRIC_REJECT = 10005
    const val FLAG_IGNORE_VIEW_SETTING = 0x0001
    const val FLAG_IGNORE_GLOBAL_SETTING = 0x0002
    const val PRIVATE_FLAG_APPLY_INPUT_METHOD_SETTINGS = 0x0001
}
