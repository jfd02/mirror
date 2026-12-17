package mirror.cli

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class FeaturesTest {
    private fun preview(pkg: String, klass: String, path: String = "app") = buildJsonObject {
        put("id", "$pkg.$klass.preview")
        put("class", "$pkg.${klass}Kt")
        if (path.isNotEmpty()) put("file", "$path/src/main/kotlin/$klass.kt")
    }

    @Test fun orderedGlobsAndStableLinks() {
        val items = listOf(preview("demo.ui.home", "Home"), preview("demo.ui.settings", "Settings"))
        val config = linkedMapOf("demo.ui.h?me" to "A B", ":a*" to "A-B")
        val groups = Features.group(items, emptyList(), config)
        assertEquals(listOf("A B", "A-B"), groups.map { it.name })
        assertEquals(groups, Features.group(items.reversed(), emptyList(), config))
        assertNotEquals(groups[0].slug, groups[1].slug)
        assertEquals("demo.ui.home.Home.preview", groups.first().ids.single())
    }

    @Test fun modulesAndPackages() {
        val items = listOf(
            preview("demo.ui.vault.feature.item", "Item"),
            preview("demo.ui.auth.impl", "Login"),
            preview("demo.core.theme", "Colors", "core/theme"),
            preview("demo.ds", "Buttons", "core/designsystem"),
            preview("demo.feature.foryou", "ForYouView", "feature/foryou/impl"),
            preview("demo.feature.foryou.api", "ForYouCard", ""),
        )
        val groups = Features.group(items, listOf(":app", ":feature:foryou:api"))
        assertEquals(listOf("Design system", "Auth", "For You", "Vault"), groups.map { it.name })
        assertEquals(listOf(2, 1, 2, 1), groups.map { it.ids.size })
        assertEquals("for-you", groups[2].slug)
    }

    @Test fun oversizedGroupsSplitOnlyAtPackageBoundaries() {
        val items = List(301) { preview("demo.theme." + if (it < 150) "atomic" else "buttons", "Item$it", "theme") }
        val groups = Features.group(items, emptyList())
        assertEquals(listOf("Design system · Atomic", "Design system · Buttons"), groups.map { it.name })
        assertEquals(301, groups.flatMap { it.ids }.distinct().size)
        assertEquals(1, Features.group(items.take(300), emptyList()).size)
        assertEquals(1, Features.group(items, emptyList(), mapOf("*" to "Everything")).size)
    }

    @Test fun singleModuleUsesCommonPackageRoot() {
        val items = listOf(preview("app.demo.ui.home", "Home", "mobile"), preview("app.demo.ui.detail", "Detail", "mobile"))
        assertEquals(listOf("Detail", "Home"), Features.group(items, emptyList()).map { it.name })
        assertEquals(emptyList(), Features.group(emptyList(), emptyList()))
    }

    @Test fun multipleScanRootsDoNotBecomeFeatures() {
        val items = listOf(preview("org.demo.ui.home", "Home"), preview("com.sample.feature.detail", "Detail"))
        val groups = Features.group(items, listOf(":app"), roots = listOf("com.sample", "org.demo"))
        assertEquals(listOf("Detail", "Home"), groups.map { it.name })
    }
}
