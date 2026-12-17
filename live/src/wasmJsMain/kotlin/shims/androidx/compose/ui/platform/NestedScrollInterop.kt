package androidx.compose.ui.platform

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection

/** Compose handles nested scroll within its own tree. The browser host has no Android View parent to consume it. */
@Composable
fun rememberNestedScrollInteropConnection(hostView: View = LocalView.current): NestedScrollConnection =
    remember(hostView) { object : NestedScrollConnection {} }
