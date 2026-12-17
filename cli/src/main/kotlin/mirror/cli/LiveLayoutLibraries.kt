package mirror.cli

import java.nio.file.Path
import kotlin.io.path.*

internal object LiveLayoutLibraries {
    private const val maven = "https://repo.maven.apache.org/maven2"
    private const val gridPackage = "com.cheonjaeung.compose.grid"
    private const val scrollbarPackage = "io.github.amaanprobably.scrollbar"
    private const val chartyPackage = "com.himanshoe.charty"
    private val grid = LiveSourceArtifact("$maven/com/cheonjaeung/compose/grid/grid/2.9.0/grid-2.9.0-sources.jar",
        "29d7627c0ddaa7b34b827c38ebb1663e5e374f37e1521d6a940280f5eb5979b7", OUT / "_layout-libraries")
    private val scrollbar = LiveSourceArtifact("$maven/io/github/amaanprobably/compose-fast-scrollbar/0.3.0/compose-fast-scrollbar-0.3.0-sources.jar",
        "4b7b66c7bd5cff2bce54be5853e17e80b19222251294312d4dd635d32ae53fcd", OUT / "_layout-libraries")
    private val charty = LiveSourceArtifact("$maven/com/himanshoe/charty/2.1.0-beta03.4/charty-2.1.0-beta03.4-sources.jar",
        "2719a712f60ddf4edc6cc2362315c8c879b9d6f6f3458c440cfddbc25900cb73", OUT / "_layout-libraries")

    fun stage(dest: Path, imports: Set<String>): List<Path> {
        dest.removeTree()
        if (imports.any { it == gridPackage || it.startsWith("$gridPackage.") }) {
            grid.extract(dest, ::commonSource)
        }
        if (imports.any { it == chartyPackage || it.startsWith("$chartyPackage.") }) {
            charty.extract(dest, ::commonSource)
        }
        if (imports.any { it == scrollbarPackage || it.startsWith("$scrollbarPackage.") }) {
            scrollbar.extract(dest, ::commonSource)
            (dest / "Scrollbar.wasm.kt").writeText("""
                package io.github.amaanprobably.scrollbar

                import androidx.compose.runtime.Composable

                internal actual val currentPlatform: Platform = Platform.Android
                internal actual val platformDefaultVisibility: ScrollbarVisibility = ScrollbarVisibility.AutoHide

                // The browser has no Android system gesture exclusion API.
                @Composable
                internal actual fun rememberEdgeGestureGuard(): EdgeGestureGuard = NoEdgeGestureGuard
            """.trimIndent() + "\n")
        }
        return dest.walk().filter { it.extension == "kt" }.sorted().toList()
    }

    private fun commonSource(path: String): String? =
        path.takeIf { it.startsWith("commonMain/") && it.endsWith(".kt") }?.removePrefix("commonMain/")
}
