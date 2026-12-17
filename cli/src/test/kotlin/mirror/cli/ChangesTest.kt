package mirror.cli

import kotlinx.serialization.json.Json
import kotlin.io.path.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChangesTest {
    @Test fun dependencyClosureIncludesAliasesAndTransitiveCallers() {
        val source = mapOf(
            "leaf" to "fun caption() = 1",
            "wrapper" to "import sample.caption as label\nfun wrapper() = label()",
            "preview" to "@Sample(\"preview\")\nfun example() = wrapper()",
            "other" to "fun separate() = 2",
        )
        val names = source.mapValues { Changes.code(it.value).names }
        assertEquals(setOf("leaf", "wrapper", "preview"), Changes.reachable(source, setOf("leaf"), names))
    }

    @Test fun detectsAnEqualLengthEditWithTheOriginalTimestamp() {
        val root = createTempDirectory("source-inputs-")
        try {
            val file = root / "content"
            file.writeText("old")
            val time = file.getLastModifiedTime()
            val before = Changes.inputs(root)
            val metadata = Changes.metadata(root, before.keys)
            file.writeText("new")
            file.setLastModifiedTime(time)
            assertEquals(setOf("content"), Changes.between(before, Changes.inputs(root)))
            assertEquals(metadata, Changes.metadata(root, before.keys))
        } finally {
            root.removeTree()
        }
    }

    @Test fun aFileWithAnAffectedHelperKeepsItsUnrelatedPreview() {
        val original = mapOf("helpers.kt" to "fun caption() = 1\nfun independent() = 2",
            "caller.kt" to "fun affected() = caption()\nfun separate() = independent()")
        val edited = original + ("helpers.kt" to "fun caption() = 3\nfun independent() = 2")
        val affected = Changes.previewReach(edited, setOf("helpers.kt"), original.mapValues { Changes.code(it.value) },
            edited.mapValues { Changes.code(it.value) }, emptySet())!!
        assertEquals(setOf("caption", "affected"), affected.flatMap { it.names }.toSet())
    }

    @Test fun stringValueEditsKeepStructure() {
        val before = Changes.strings("""<resources><string name="greeting">Say hello</string></resources>""")!!
        val after = Changes.strings("""<resources><string name="greeting">Say goodbye</string></resources>""")!!
        assertEquals(before.structure, after.structure)
        assertEquals(setOf("greeting"), Changes.between(before.values, after.values))
    }

    @Test fun selectionIncludesNewProviderIndicesAndExcludesOverlappingNames() {
        val filter = Update.filter(setOf("sample.ProbeKt.frame")).toRegex()
        assertTrue(filter.matches("sample.ProbeKt.frame.25"))
        assertFalse(filter.matches("sample.ProbeKt.frameExtra.25"))
    }

    @Test fun treeComparisonPreservesEdgesAcrossRenumberedSlotTables() {
        val first = Json.parseToJsonElement("""{"composables":[{"name":"left"},{"name":"right"},{"name":"child","parent":1}],"semantics":[{"text":"label","owner":2}]}""").obj
        val reordered = Json.parseToJsonElement("""{"composables":[{"name":"right"},{"name":"child","parent":0},{"name":"left"}],"semantics":[{"text":"label","owner":1}]}""").obj
        val changed = Json.parseToJsonElement("""{"composables":[{"name":"right"},{"name":"child","parent":0},{"name":"left"}],"semantics":[{"text":"label","owner":2}]}""").obj
        assertEquals(emptyList(), Update.treeDifferences(first, reordered, samePixels = true))
        assertEquals(listOf("semantics"), Update.treeDifferences(first, changed, samePixels = true))
    }

    @Test fun dialogComparisonKeepsSiblingDrawOrderWhenWindowsAreRenumbered() {
        fun dialog(first: Int, second: Int) = Json.parseToJsonElement("""{
            "dialog":true,"composables":[{"name":"parent"},{"name":"first","parent":0,"order":$first},
            {"name":"second","parent":0,"order":$second}]}
        """).obj
        assertEquals(emptyList(), Update.treeDifferences(dialog(2, 5), dialog(12, 15), samePixels = true))
        assertEquals(listOf("sibling draw order"), Update.treeDifferences(dialog(2, 5), dialog(15, 12), samePixels = true))
    }
}
