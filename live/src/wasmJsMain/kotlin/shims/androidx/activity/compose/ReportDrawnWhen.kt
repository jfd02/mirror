package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first

@Composable
fun ReportDrawnWhen(predicate: () -> Boolean) {
    val current = rememberUpdatedState(predicate)
    LaunchedEffect(Unit) {
        snapshotFlow { current.value() }.first { it }
        withFrameNanos { reportDrawn() }
    }
}

private fun reportDrawn(): Unit = js("""
    { if (!performance.getEntriesByName('android:fully-drawn').length) performance.mark('android:fully-drawn'); }
""")
