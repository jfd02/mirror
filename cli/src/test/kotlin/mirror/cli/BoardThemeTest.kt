package mirror.cli

import kotlinx.serialization.json.*
import kotlin.test.Test
import kotlin.test.assertEquals

class BoardThemeTest {
    private fun preview(id: String, dark: Boolean = false, parameter: Int = 0, scale: Double = 1.0,
                        device: String = "", locale: String = "") = buildJsonObject {
        put("id", id)
        put("class", "demo.FormsKt")
        put("method", "Sample")
        put("night", dark)
        put("uiMode", if (dark) 32 else 16)
        put("name", if (dark) "Night" else "Day")
        put("previewIndex", parameter)
        put("fontScale", scale)
        put("locale", locale)
        put("device", device)
        putJsonArray("size") { add(if (dark) 82 else 64); add(if (dark) 33 else 44) }
    }

    @Test fun mergeOnlyThemesAndReserveBothExtents() {
        val items = listOf(preview("a"), preview("b", true), preview("c", scale = 2.0),
            preview("d", parameter = 1), preview("e", device = "Tablet"), preview("f", locale = "fr"))
        val frames = Board.buildTiles(items.reversed())
        assertEquals(5, frames.size)
        assertEquals(Board.buildTiles(items).map { it.variants }, frames.map { it.variants })
        Board.layout(frames, emptySet())
        val pair = frames.single { it.variants.size == 2 }
        assertEquals(mapOf("light" to "a", "dark" to "b"), pair.variants)
        assertEquals(82.0, pair.fields["w"])
        assertEquals(44.0, pair.fields["h"])
    }

    @Test fun parenthesesAroundAThemeAreNotAVariant() {
        fun drawer(id: String, night: Boolean, name: String) = JsonObject(
            preview(id, night) + ("name" to JsonPrimitive(name)))
        val frames = Board.buildTiles(listOf(drawer("a", false, "Drawer contents"),
            drawer("b", true, "Drawer contents (dark)"), drawer("c", true, "Drawer contents (tablet)")))
        assertEquals(2, frames.size)
        assertEquals(mapOf("light" to "a", "dark" to "b"), frames.single { it.variants.size == 2 }.variants)
    }

    @Test fun anUndefinedUiModeTypePairsWithNormal() {
        fun mode(id: String, dark: Boolean, uiMode: Int, name: String) = JsonObject(preview(id, dark) +
            mapOf("uiMode" to JsonPrimitive(uiMode), "name" to JsonPrimitive(name), "previewIndex" to JsonNull))
        val frames = Board.buildTiles(listOf(mode("a", false, 0, "Light"), mode("b", true, 33, "Dark"),
            mode("c", true, 0x24, "Dark")))
        assertEquals(listOf(mapOf("light" to "a", "dark" to "b"), mapOf("dark" to "c")), frames.map { it.variants })
    }

    @Test fun duplicateAnnotationsPairByOccurrence() {
        val frames = Board.buildTiles(listOf(preview("a"), preview("b"), preview("c", true), preview("d", true)))
        assertEquals(listOf(listOf("a","c"),listOf("b","d")), frames.map { it.variants.values.toList() })
    }
}
