package mirror.cli

import kotlinx.serialization.json.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import java.nio.file.Files
import kotlin.io.path.*

class BoardDevicesTest {
    private fun preview(id: String, width: Int = -1) = buildJsonObject {
        put("id",id)
        put("method","Demo")
        put("class","demo.CardKt")
        put("widthDp",width)
        put("qualifiers","en-rUS-w411dp-h891dp-notnight-xhdpi")
        putJsonArray("size") { add(83); add(42) }
    }

    @Test fun layoutLeavesDeclarationsIntactAndFallsBackPerFrame() {
        val out = Files.createTempDirectory("device-layout")
        try {
            (out / "devices").createDirectory()
            val tiles = Board.buildTiles(listOf(preview("a"),preview("b",83)))
            val live = setOf("a")
            Board.layout(tiles,live)
            val original = json(tiles.map { it.fields })
            val records = Json.parseToJsonElement("""{"tablet":{"a":{"w":1280,"h":42},"~a":{"w":1280,"h":55}}}""").obj
            fun layouts() = Json.parseToJsonElement(json(BoardDevices.layouts(out,"cards",tiles,live,records,emptyMap()))).obj
            val result = layouts()
            val tablet = result.obj("tablet").arr("tiles")
            assertEquals(1280.0,tablet.first().arr[2].double)
            assertEquals(55.0,tablet.first().arr[3].double)
            assertEquals(83.0,tablet.last().arr[2].double)
            assertTrue(tablet.last().arr[0].double > tablet.first().arr[0].double + 1280)
            assertEquals(result,layouts())
            assertEquals(original,json(tiles.map { it.fields }))
        } finally { out.removeTree() }
    }

    @Test fun fontAndLocaleReserveScreenUnlessExplicit() {
        val tiles = Board.buildTiles(listOf(preview("a"),preview("b",83)))
        val layouts = Json.parseToJsonElement(json(BoardDevices.liveLayouts(tiles,setOf("a","b")))).obj
        assertEquals(411.0,layouts.obj("declared").arr("tiles")[0].arr[2].double)
        assertEquals(673.0,layouts.obj("foldable").arr("tiles")[0].arr[2].double)
        assertEquals(83.0,layouts.obj("tablet").arr("tiles")[1].arr[2].double)
        assertTrue(BoardDevices.matches(preview("c"),411,891))
    }

    @Test fun offerEachTranslatedLocaleOnceAcrossResourceTypes() {
        val live = Files.createTempDirectory("device-locales")
        try {
            assertEquals(emptyList(), BoardDevices.locales(live))
            (live / "res").createDirectory()
            (live / "res/values.json").writeText("""
                {
                  "string":{"1":{"|":"Home","fr|":"Accueil","fr|night":"Accueil","en-XA|":"[Home]"}},
                  "plurals":{"2":{"ar|":{},"ar-XB|":{}}},
                  "array":{"3":{"fr|":[],"pt-BR|":[]}}
                }
            """.trimIndent())
            assertEquals(listOf("ar","fr","pt-BR"), BoardDevices.locales(live))
        } finally { live.removeTree() }
    }
}
