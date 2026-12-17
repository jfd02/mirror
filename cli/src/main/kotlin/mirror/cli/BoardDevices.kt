package mirror.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.Path
import kotlin.io.path.*

/** Keep the registry IDs and annotation constraints. Only the simulated screen
 * changes. The recorder and the independent checker read the same qualifiers. */
internal object BoardDevices {
    val presets = linkedMapOf("small" to (360 to 800), "phone" to (411 to 891),
        "foldable" to (673 to 841), "tablet" to (1280 to 800))

    fun matches(p: JsonObject, w: Int, h: Int): Boolean {
        val screen = Verify.screen.find(p.str("qualifiers"))?.groupValues
        return (screen?.get(1)?.toInt() ?: 411) == w && (screen?.get(2)?.toInt() ?: 891) == h
    }

    // A changed translation or text scale can grow a wrap-content component.
    // Reserve its maximum constraints before any live composition starts, so
    // measuring newly visible text can never move another frame.
    fun liveLayouts(tiles: List<Board.Tile>, live: Set<String>) =
        (presets + ("declared" to (0 to 0))).mapValues { (_, screen) -> liveGeometry(tiles, live, screen) }

    private fun liveGeometry(tiles: List<Board.Tile>, live: Set<String>, screen: Pair<Int, Int>): Map<String, Any> {
        val local = tiles.map { tile ->
            Board.Tile(tile.entries.map { p ->
                if (p.str("id") !in live) p else {
                    val dims = Verify.screen.find(p.str("qualifiers"))?.groupValues
                    val w = screen.first.takeIf { it > 0 } ?: dims?.get(1)?.toInt() ?: 411
                    val h = screen.second.takeIf { it > 0 } ?: dims?.get(2)?.toInt() ?: 891
                    val bounds = listOf(p.int("widthDp").takeIf { it > 0 } ?: w,
                        p.int("heightDp").takeIf { it > 0 } ?: h)
                    JsonObject(p + ("size" to kotlinx.serialization.json.JsonArray(bounds.map { JsonPrimitive(it) })))
                }
            })
        }
        return geometry(local, Board.layout(local, live))
    }

    fun locales(live: Path): List<String> {
        val file = live / "res/values.json"
        if (!file.isRegularFile()) return emptyList()
        val values = file.readJson().obj
        return listOf("string","plurals","array").flatMap { type ->
            values.obj(type).values.flatMap { entry -> entry.obj.keys.map { it.substringBefore('|') } }
        }.filter { it.isNotBlank() && it !in listOf("en-XA","ar-XB") }.distinct().sorted()
    }

    private fun geometry(tiles: List<Board.Tile>, sections: List<Map<String, Any?>>): Map<String, Any> {
        val fields = listOf("x","y","w","h")
        return mapOf("tiles" to tiles.map { t -> fields.map { t.fields[it] } },
            "sections" to sections.map { s -> (fields + "color").map { s[it] } })
    }

    // Position arrays use the page's original tile/section order. Keep bulky
    // stream descriptors in separate lazy indexes, outside the startup manifest.
    fun layouts(out: Path, page: String, tiles: List<Board.Tile>, ids: Set<String>, records: JsonObject,
                placements: Map<String, Map<String, Int>>): Map<String, Any> =
        presets.mapValues { (key, size) ->
            val (w,h) = size
            val saved = records.obj(key)
            if (records.isEmpty()) {
                val resized = ids.isNotEmpty() && tiles.any { tile ->
                    tile.entries.any { it.str("id") in ids && !matches(it, w, h) }
                }
                val layout = if (resized) liveGeometry(tiles, ids, size) else geometry(tiles, Board.layout(tiles, ids))
                return@mapValues layout + ("screen" to listOf(w, h))
            }
            val index = linkedMapOf<String, Any>()
            val local = tiles.map { original ->
                val entries = original.entries.map { p ->
                    val id = p.str("id")
                    val selected = listOf(id, "~$id").mapNotNull { variant ->
                        val picture = saved[variant]?.obj ?: return@mapNotNull null
                        index[variant] = picture + ("atlas" to placements["$key/$variant"])
                        picture
                    }
                    if (selected.isEmpty()) p else {
                        val dimensions = listOf("w", "h").mapIndexed { i, field ->
                            val declared = if (original.entries.size == 1 && selected.size == 1)
                                p.arr("size").getOrNull(i).double else 0.0
                            JsonPrimitive(maxOf(declared, selected.maxOf { it[field].double }))
                        }
                        JsonObject(p + ("size" to kotlinx.serialization.json.JsonArray(dimensions)))
                    }
                }
                Board.Tile(entries)
            }
            val sections = Board.layout(local, ids)
            val name = "devices/$page-$key.json"
            Board.publish(out / name, index)
            geometry(local, sections) + mapOf("screen" to listOf(w,h), "index" to name)
        }
}
