package mirror.cli

import java.nio.file.Path
import kotlin.io.path.*

/** Bind only a unique pair of nullable navigation locals declared by the same module.
 * Both renderers compile the wrapper in the caller, leaving the preview source alone. */
internal class NavigationHost {
    private val bindings = mutableMapOf<String, MutableList<String>>()

    fun scan(text: String, pkg: String, items: List<KotlinScan.Item>, excluded: Set<String> = emptySet()) {
        if ("SharedTransitionScope" !in text && "AnimatedVisibilityScope" !in text) return
        val lines = text.lines()
        for (item in items) {
            if (item.keyword != "val" || item.key in excluded) continue
            val body = lines.subList(item.declLine - 1, item.end).joinToString("\n")
            val scope = local.find(body)?.groupValues?.get(1) ?: continue
            if (items.none { it.kind == "import" && it.header.trimEnd(';') == "import androidx.compose.animation.$scope" }) continue
            val name = if (pkg.isEmpty()) item.name else "$pkg.${item.name}"
            bindings.getOrPut(scope) { mutableListOf() }.add(name)
        }
    }

    fun wrap(call: String): String? {
        val shared = bindings["SharedTransitionScope"]?.singleOrNull() ?: return null
        val visibility = bindings["AnimatedVisibilityScope"]?.singleOrNull() ?: return null
        return "androidx.compose.animation.SharedTransitionLayout { val host = this; " +
            "androidx.compose.animation.AnimatedVisibility(visible = true) { " +
            "androidx.compose.runtime.CompositionLocalProvider($shared provides host, $visibility provides this) { $call } } }"
    }

    // Keep the harness usable with Compose versions predating shared transitions.
    fun generate(dir: Path): Path? {
        val call = wrap("content()") ?: return null
        val source = """
            package mirror.render
            import androidx.compose.runtime.Composable

            @OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
            internal class ModuleNavigationHost : PreviewHost {
                @Composable override fun Render(content: @Composable () -> Unit) {
                    $call
                }
            }
        """.trimIndent()
        (dir.createDirectories() / "ModuleNavigationHost.kt").writeText(source)
        return dir
    }

    companion object {
        private val local = Regex("""^(?:(?:public|internal)\s+)?val\s+\w+\s*=\s*(?:staticC|c)ompositionLocalOf\s*<\s*(SharedTransitionScope|AnimatedVisibilityScope)\s*\?\s*>\s*\{\s*null\s*}""")
    }
}
