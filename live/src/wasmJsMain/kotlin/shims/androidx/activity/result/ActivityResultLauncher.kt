package androidx.activity.result

import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.app.ActivityOptionsCompat

class ActivityResult(val resultCode: Int, val data: Intent?)

abstract class ActivityResultLauncher<I> {
    abstract val contract: ActivityResultContract<I, *>
    fun launch(input: I) = launch(input, null)
    abstract fun launch(input: I, options: ActivityOptionsCompat?)
    abstract fun unregister()
}

fun ActivityResultLauncher<Unit>.launch() = launch(Unit)
