package androidx.navigation3.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** The Android convenience overload uses JVM reflection. Keep its stack for the life of the composition. */
@Composable
fun rememberNavBackStack(vararg elements: NavKey): NavBackStack<NavKey> =
    remember(*elements) { NavBackStack(*elements) }
