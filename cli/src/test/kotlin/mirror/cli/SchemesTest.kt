package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.io.path.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class SchemesTest {
    @Test fun discoversAppsAndAssignsLibraryPreviewsByVariant() {
        val root = createTempDirectory(Path("build"), "scheme-model-").toAbsolutePath()
        val empty = JsonObject(emptyMap())
        val app = App("sample", "Sample", root, listOf(":app"), emptyList(), empty, empty, emptyMap(), null,
            empty, emptyList(), empty, emptyList(), discoverModules = true)
        try {
            fun manifest(name: String, feature: String): String {
                val file = root / "$name.xml"
                file.writeText("""
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                      <uses-feature android:name="$feature"/>
                    </manifest>
                """.trimIndent())
                return file.toString()
            }
            val model = Json.parseToJsonElement(json(mapOf(
                "modules" to mapOf(
                    ":handset" to mapOf("application" to true, "directory" to (root / "mobile-app").toString()),
                    ":wearable" to mapOf("application" to true),
                    ":television" to mapOf("application" to true),
                    ":dashboard" to mapOf("application" to true),
                    ":shared" to mapOf("library" to true, "previewLibrary" to true),
                    ":handset-ui" to mapOf("library" to true, "previewLibrary" to true),
                    ":data" to mapOf("library" to true, "previewLibrary" to false),
                    ":baseline-profile" to mapOf("test" to true),
                ),
                "applications" to mapOf(
                    ":handset" to mapOf("manifest" to manifest("handset", "android.hardware.camera"),
                        "libraries" to mapOf(":shared" to "debug", ":handset-ui" to "demoDebug", ":data" to "debug")),
                    ":wearable" to mapOf("manifest" to manifest("wearable", "android.hardware.type.watch"),
                        "libraries" to mapOf(":shared" to "watchDebug")),
                    ":television" to mapOf("manifest" to manifest("television", "android.software.leanback")),
                    ":dashboard" to mapOf("manifest" to manifest("dashboard", "android.hardware.type.automotive")),
                ),
            ))).obj
            val schemes = Schemes.select(app, model).associateBy { checkNotNull(it.scheme).module }
            assertEquals(mapOf(":handset" to "Phone", ":television" to "TV", ":wearable" to "Watch", ":dashboard" to "Car"),
                schemes.mapValues { checkNotNull(it.value.scheme).label })
            val handset = schemes.getValue(":handset")
            val watch = schemes.getValue(":wearable")
            assertEquals(listOf(":handset", ":handset-ui", ":shared"), handset.modules)
            assertEquals(listOf(":wearable", ":shared"), watch.modules)
            assertEquals("DemoDebug", handset.renderVariant(":handset-ui"))
            assertEquals("WatchDebug", watch.renderVariant(":shared"))
            assertEquals(root / "mobile-app", handset.moduleDir(":handset"))
            assertNotEquals(handset.renderDir, watch.renderDir)
            assertEquals(OUT / app.name, handset.out)
            assertEquals(":wearable", Schemes.select(app, model, previousPrimary = ":wearable").first().scheme?.module)

            val explicit = Schemes.select(app.copy(discoverModules = false,
                modules = listOf(":handset", ":baseline-profile", ":wearable")), model)
            assertEquals(listOf(":handset", ":wearable"), explicit.map { it.scheme?.module })
            assertEquals("/sample/", explicit[0].scheme?.path(app.name))
            assertEquals("/sample/~wearable/", explicit[1].scheme?.path(app.name))
            assertEquals("/sample/@topic%2Fnext/~wearable/", explicit[1].scheme?.path(app.name, "topic/next"))
            assertTrue(explicit[1].out.endsWith("sample/schemes/wearable"))
            val curated = app.copy(discoverModules = false, modules = listOf(":handset", ":wearable", ":handset-ui", ":shared"))
            assertEquals(listOf(listOf(":handset", ":handset-ui", ":shared"), listOf(":wearable", ":shared")),
                Schemes.select(curated, model).map { it.modules })
        } finally {
            root.removeTree()
        }
    }

    @Test fun duplicateDeviceLabelsUseTheModuleAndCuratedLibraryBoardsStayTogether() {
        val empty = JsonObject(emptyMap())
        val app = App("sample", "Sample", Path("build").toAbsolutePath(), listOf(":one", ":two"), emptyList(),
            empty, empty, emptyMap(), null, empty, emptyList(), empty, emptyList())
        val model = Json.parseToJsonElement("""
            {"modules":{":one":{"application":true},":two":{"application":true},":library":{"library":true}},
             "applications":{":one":{"label":"Phone"},":two":{"label":"Phone"}}}
        """.trimIndent()).obj
        assertEquals(listOf("one", "two"), Schemes.select(app, model).map { it.scheme?.label })
        val curated = app.copy(modules = listOf(":library"))
        assertEquals(listOf(curated), Schemes.select(curated, model))
    }
}
