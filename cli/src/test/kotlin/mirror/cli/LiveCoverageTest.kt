package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.io.path.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertContains

class LiveCoverageTest {
    @Test fun followsAQualifiedMemberThroughAnImportedCompanionOwner() {
        val dir = createTempDirectory(Path("build"), "member-coverage-").toAbsolutePath()
        val empty = JsonObject(emptyMap())
        val app = App(dir.toString(), "Example", dir, emptyList(), emptyList(), empty, empty, emptyMap(),
            null, empty, emptyList(), empty, emptyList())
        try {
            (dir / "Values.kt").writeText("""
                package shared
                import missing.Packager
                class Values {
                    companion object {
                        val ENCODED = Packager()
                    }
                }
            """.trimIndent())
            (dir / "Screen.kt").writeText("""
                package example
                import shared.Values as Catalog
                fun preview() = Catalog.ENCODED.name
                fun handler(): String = Catalog.ENCODED.name
            """.trimIndent())
            val pruned = Json.parseToJsonElement("""
                {"Values.kt":{"members":{"class Values › companion object Companion › val ENCODED":
                  "Values.kt:5 Unresolved reference 'Packager'."}},
                 "Screen.kt":{"decls":{"fun preview":"Screen.kt:3 Unresolved reference 'ENCODED'."}}}
            """.trimIndent()).obj
            val preview = Json.parseToJsonElement("""{"id":"p","file":"Screen.kt","line":3,"method":"preview"}""").obj
            val note = LiveCoverage.notes(app, pruned, listOf(preview)).getValue("p")
            assertContains(note, "class Values › companion object Companion › val ENCODED")
            assertContains(note, "Values.kt:5 Unresolved reference 'Packager'.")
            (dir / "render/shots").createDirectories()
            (dir / "render/shots/p.png").createFile()
            (dir / "render/index.json").writeText("""{"previews":[$preview]}""")
            (dir / "live").createDirectories()
            val stubbed = Json.parseToJsonElement("""
                {"Screen.kt":{"fun handler › body":"Screen.kt:4 Unresolved reference 'ENCODED'."}}
            """.trimIndent()).obj
            LiveCoverage.write(app, JsonObject(mapOf("pruned" to pruned, "stubbed" to stubbed)))
            val report = (dir / "live/coverage.json").readJson().obj
            val causes = listOf(report.obj("missing").obj("p"), report.arr("stubbed").single().obj)
            for (cause in causes) {
                assertEquals("missing.Packager", cause.str("root"))
                assertEquals("class Values › companion object Companion › val ENCODED", cause.arr("chain")[1].obj.str("entry"))
            }
            assertEquals(1, report.arr("groups").single().obj.int("stubbed"))
        } finally {
            dir.removeTree()
        }
    }

    @Test fun reportOnlyProviderFallbacksOutsideTheRenderIndex() {
        val registry = Json.parseToJsonElement("""
            {"ids":["known","unindexed","unindexed.1","plain","legacy"],"standalone":[
                {"id":"unindexed","previewIndex":0},
                {"id":"unindexed.1","previewIndex":0},
                {"id":"plain","previewIndex":null},
                {"id":"legacy"}
            ]}
        """).obj
        assertEquals(listOf("unindexed", "unindexed.1"), LiveCoverage.unindexedProviders(registry))
        assertEquals(emptyList(), LiveCoverage.unindexedProviders(Json.parseToJsonElement("{}").obj))
    }

    @Test fun followsTheOverloadCalledByThePreview() {
        val dir = createTempDirectory(Path("build"), "coverage-").toAbsolutePath()
        val empty = JsonObject(emptyMap())
        val app = App(dir.toString(), "Example", dir, emptyList(), emptyList(), empty, empty, emptyMap(),
            null, empty, emptyList(), empty, emptyList())
        try {
            (dir / "Screen.kt").writeText("""
                package example
                import android.webkit.WebView
                fun page(repository: String) = missingRepository()
                fun page(title: Int) = WebView(title)
                fun preview() = page(
                    title = 1,
                )
                fun infer() = Int.MAX_VALUE.listPage(
                    title = emptyList(),
                )
                fun Int.listPage(title: List<Int>) = WebView(title)
                class Theme(val color: Color)
                fun Theme(dark: Boolean = false, content: @Composable () -> Unit) = WebView(0)
                fun wrapped() {
                    Theme {
                    }
                }
            """.trimIndent())
            (dir / "render/shots").createDirectories()
            (dir / "render/shots/p.png").createFile()
            (dir / "render/shots/q.png").createFile()
            (dir / "render/index.json").writeText("""
                {"previews":[{"id":"p","file":"Screen.kt","line":5,"method":"preview"},
                             {"id":"q","file":"Screen.kt","line":8,"method":"infer"}]}
            """.trimIndent())
            (dir / "live").createDirectories()
            val registry = dir / "registry.json"
            registry.writeText("""
                {"ids":[],"pruned":{"Screen.kt":{"decls":{
                  "fun wrapped":"Screen.kt:15 Unresolved reference 'Theme'.",
                  "class Theme":"Screen.kt:12 Unresolved reference 'Color'.",
                  "fun Theme":"Screen.kt:13 Unresolved reference 'WebView'.",
                  "fun infer":"Screen.kt:9 Cannot infer type for type parameter 'T'.",
                  "fun Int.listPage":"Screen.kt:11 Unresolved reference 'WebView'.",
                  "fun preview":"Screen.kt:5 Unresolved reference 'page'.",
                  "fun page#0":"Screen.kt:3 Unresolved reference 'missingRepository'.",
                  "fun page#1":"Screen.kt:4 Unresolved reference 'WebView'."
                }}}}
            """.trimIndent())
            LiveCoverage.write(app, registry.readJson().obj)
            val named = Json.parseToJsonElement(registry.readText()
                .replace("5 Unresolved reference 'page'.", "6 No parameter with name 'title' found.")).obj
            val previews = (dir / "render/index.json").readJson().obj.arr("previews").map { it.obj }
            assertEquals("Screen.kt:6 No parameter with name 'title' found. ← Screen.kt:4 Unresolved reference 'WebView'.",
                LiveCoverage.notes(app, named.obj("pruned"), previews)["p"])
            val wrapped = Json.parseToJsonElement("""{"id":"r","file":"Screen.kt","line":14,"method":"wrapped"}""").obj
            assertEquals("Screen.kt:15 Unresolved reference 'Theme'. ← Screen.kt:13 Unresolved reference 'WebView'.",
                LiveCoverage.notes(app, named.obj("pruned"), listOf(wrapped))["r"])
            val report = (dir / "live/coverage.json").readJson().obj
            assertEquals("android.webkit.WebView", report.obj("missing").obj("p").str("root"))
            assertEquals("android.webkit.WebView", report.obj("missing").obj("q").str("root"))
        } finally {
            dir.removeTree()
        }
    }
}
