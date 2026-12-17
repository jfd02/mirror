package mirror.render

import org.junit.runner.Runner
import org.junit.runner.manipulation.Filter
import org.junit.runner.manipulation.Filterable
import org.junit.runner.manipulation.Orderable
import org.junit.runner.manipulation.Orderer
import org.junit.runner.manipulation.Sorter
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener
import org.junit.runner.notification.RunNotifier
import org.robolectric.ParameterizedRobolectricTestRunner

/** Records failures reported by Robolectric even when it never enters the preview test method. */
class PreviewTestRunner(testClass: Class<*>) : Runner(), Filterable, Orderable {
    private val delegate = ParameterizedRobolectricTestRunner(testClass)

    override fun getDescription() = delegate.description
    override fun filter(filter: Filter) = delegate.filter(filter)
    override fun sort(sorter: Sorter) = delegate.sort(sorter)
    override fun order(orderer: Orderer) = delegate.order(orderer)

    override fun run(notifier: RunNotifier) {
        val entries = Catalog.entries.associateBy { it.id }
        val listener = object : RunListener() {
            override fun testFailure(failure: Failure) {
                val method = failure.description.methodName ?: return
                // Matches the parameter name from @Parameters(name = "{0}"), before any SDK suffix.
                val id = method.substringAfter("render[", "").substringBefore(']')
                val entry = entries[id] ?: return
                writePreviewError(entry, failure.exception)
            }
        }
        notifier.addListener(listener)
        try {
            delegate.run(notifier)
        } finally {
            notifier.removeListener(listener)
        }
    }
}
