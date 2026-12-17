package mirror.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import mirror.live.generated.composeStrings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.LocalResourceReader
import org.jetbrains.compose.resources.ResourceReader
import org.jetbrains.compose.resources.awaitPendingResourceStateLoads
import org.jetbrains.compose.resources.rememberResourceEnvironment
import org.jetbrains.compose.resources.stringResource

internal suspend fun loadComposeValues(): Map<String, ByteArray> = coroutineScope {
    val index = fetchText("res/compose-values.json") ?: return@coroutineScope emptyMap()
    Json.parseToJsonElement(index).jsonArray.map { value ->
        val path = value.jsonPrimitive.content
        async { fetchBytes(path)?.let { path to it } }
    }.awaitAll().filterNotNull().toMap()
}

@Composable
internal fun WithComposeValues(values: Map<String, ByteArray>, content: @Composable () -> Unit) {
    if (values.isEmpty()) {
        content()
        return
    }
    val delegate = LocalResourceReader.current
    val reader = remember(values, delegate) { PreviewResourceReader(values, delegate) }
    val strings = remember { composeStrings() }
    val environment = rememberResourceEnvironment()
    var ready by remember(environment) { mutableStateOf(false) }
    CompositionLocalProvider(LocalResourceReader provides reader) {
        if (ready || strings.isEmpty()) {
            content()
        } else {
            // JetBrains' string cache launches its own coroutine even when the reader has the bytes.
            strings.forEachIndexed { index, resource -> key(index, resource) { stringResource(resource) } }
            LaunchedEffect(environment) {
                awaitPendingResourceStateLoads()
                ready = true
            }
        }
    }
}

/** Strings used to construct preview state must be available on the first composition, as on Android. */
private class PreviewResourceReader(
    private val values: Map<String, ByteArray>,
    private val delegate: ResourceReader,
) : ResourceReader by delegate {
    override suspend fun read(path: String): ByteArray = values[path] ?: delegate.read(path)

    override suspend fun readPart(path: String, offset: Long, size: Long): ByteArray =
        values[path]?.copyOfRange(offset.toInt(), (offset + size).toInt()) ?: delegate.readPart(path, offset, size)
}
