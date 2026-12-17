package androidx.activity.compose

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.core.app.ActivityOptionsCompat

class ManagedActivityResultLauncher<I, O> internal constructor(
    private val currentContract: State<ActivityResultContract<I, O>>,
) : ActivityResultLauncher<I>() {
    override val contract: ActivityResultContract<I, O> get() = currentContract.value
    // There is no Android activity registry in the browser. Launches leave preview state alone.
    override fun launch(input: I, options: ActivityOptionsCompat?) {}

    override fun unregister() {
        throw UnsupportedOperationException("Registration is automatically handled by rememberLauncherForActivityResult")
    }
}

@Composable
fun <I, O> rememberLauncherForActivityResult(
    contract: ActivityResultContract<I, O>,
    onResult: (O) -> Unit,
): ManagedActivityResultLauncher<I, O> {
    val currentContract = rememberUpdatedState(contract)
    return remember { ManagedActivityResultLauncher(currentContract) }
}
