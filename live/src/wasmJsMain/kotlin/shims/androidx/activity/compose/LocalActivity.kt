package androidx.activity.compose

import android.app.Activity
import androidx.compose.runtime.staticCompositionLocalOf

// The browser preview host has no Activity.
val LocalActivity = staticCompositionLocalOf<Activity?> { null }
