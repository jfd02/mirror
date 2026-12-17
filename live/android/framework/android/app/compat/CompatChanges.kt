// Based on frameworks/base/core/java/android/app/compat/CompatChanges.java (android-17.0.0_r2).
// Divergence: stands in for frameworks/base/core/java/android/app/compat/CompatChanges.java, which asks the
// platform compat service. Here a change is on when the app's target SDK reaches the SDK named by its
// @EnabledSince (or @EnabledAfter + 1) annotation, which is the service's default decision.
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.app.compat

object CompatChanges {
    /** The previewed app's targetSdkVersion. The live host sets it before the first composition. */
    var targetSdkVersion: Int = 37

    fun isChangeEnabled(changeId: Long, enabledSince: Int): Boolean = targetSdkVersion >= enabledSince
}
