package androidx.compose.runtime.livedata

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.LiveData

@Composable
fun <T> LiveData<T>.observeAsState(): State<T?> = observeAsState(null)

@Composable
fun <R, T : R> LiveData<T>.observeAsState(initial: R): State<R> =
    remember(this, initial) {
        derivedStateOf {
            @Suppress("UNCHECKED_CAST")
            if (isInitialized) value as T else initial
        }
    }
