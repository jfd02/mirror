package androidx.compose.ui.platform

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.compositionLocalWithComputedDefaultOf
import androidx.compose.runtime.staticCompositionLocalOf

/** Provided by the live host with the preview's locale and night mode. */
val LocalContext = staticCompositionLocalOf { Context() }

// Android tracks configuration reads. Recompose only consumers on a window resize.
val LocalConfiguration = compositionLocalOf { Configuration() }

val LocalView = compositionLocalWithComputedDefaultOf {
    LocalContext.currentValue.hostView(LocalInspectionMode.currentValue)
}

val LocalResources = compositionLocalWithComputedDefaultOf {
    LocalContext.currentValue.resources.withConfiguration(LocalConfiguration.currentValue)
}
