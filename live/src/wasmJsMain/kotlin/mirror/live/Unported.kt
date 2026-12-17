package mirror.live

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext

internal class UnportedCall(diagnostic: String) : IllegalStateException(diagnostic)

private class UnportedInteraction(diagnostic: String) : CancellationException(diagnostic)

private var interactionReport: ((String) -> Unit)? = null

fun unported(diagnostic: String): Nothing {
    interactionReport?.let { report ->
        report(diagnostic)
        // Compose callbacks can run in a gesture coroutine shared with the frame.
        throw UnportedInteraction(diagnostic)
    }
    throw UnportedCall(diagnostic)
}

internal fun <T> handleUnported(report: (String) -> Unit, fallback: T, action: () -> T): T {
    val previous = interactionReport
    interactionReport = report
    return try {
        action()
    } catch (_: UnportedInteraction) {
        fallback
    } finally {
        interactionReport = previous
    }
}

// Restore the frame's diagnostic handler when an interaction resumes after suspension.
internal class PreviewInteractionDispatcher(private val report: (String) -> Unit) : CoroutineDispatcher() {
    override fun dispatch(context: CoroutineContext, block: Runnable) {
        Dispatchers.Main.dispatch(context, Runnable { handleUnported(report, Unit, block::run) })
    }
}
