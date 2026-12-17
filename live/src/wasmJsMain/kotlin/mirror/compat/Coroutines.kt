package mirror.compat

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

// No IO pool in the browser. Unconfined keeps "blocking" fake repositories synchronous, so runBlocking can finish.
val Dispatchers.IO: CoroutineDispatcher get() = Dispatchers.Unconfined
