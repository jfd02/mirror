package mirror.cli

import kotlinx.serialization.json.JsonObject
import java.nio.file.Path
import kotlin.io.path.*

/** Compact index for the comparison worker, independent of the page layout and Wasm runtime. */
internal class BoardCaptures(private val board: Path) {
    private val images = mutableMapOf<String, String>()
    private val inspection = mutableMapOf<String, String>()

    fun collect(stills: JsonObject, fallback: Map<*, *>) {
        val directory = (board / "captures").createDirectories()
        fun keep(id: String, path: String) {
            val source = board / "pictures" / path
            val target = directory / source.name
            // Alternate and drawable passes live in a private build cache. Export their
            // content-addressed PNGs without making that cache a public directory.
            if (!target.exists()) source.copyFile(target)
            images[id] = source.name
        }
        fallback.forEach { (id, path) -> keep(id.toString(), path.toString()) }
        // Display draws may resolve images that inspection replaces with placeholders.
        // Retain both when the validator supplied a draw for a missing Android PNG.
        inspection.putAll(images)
        stills.forEach { (id, path) -> keep(id, path.str) }
    }

    fun index(groups: List<Features.Group>, tiles: List<Board.Tile>, manifest: Map<String, Any?>): List<Map<String, Any>> {
        val failures = manifest["recordingErrors"] as? JsonObject
        val notes = manifest["liveNotes"] as? Map<*, *>
        val pages = groups.flatMap { group -> group.ids.map { it to group } }.toMap()
        return tiles.map { tile ->
            val p = tile.p
            val key = p.str("id")
            val page = pages.getValue(key)
            val attributes = p.filterKeys { it in setOf("method", "fontScale", "locale", "name", "group",
                "device", "previewIndex", "wallpaper") }
            val shots = tile.entries.associate { entry ->
                val id = entry.str("id")
                val theme = if (entry.bool("night")) "dark" else "light"
                val hash = if ((board / "shots/$id.png").isRegularFile()) entry.str("hash") else ""
                val shot = mutableMapOf("id" to id, "hash" to hash, "capture" to images[id])
                if (id in inspection) shot["inspection"] = inspection[id]
                // Keep failures with their declaration and theme, even after swapping versions.
                if (hash.isEmpty() && id !in images) {
                    shot["reason"] = entry.str("error").ifBlank { failures?.str(id).orEmpty() }
                        .ifBlank { notes?.get(id) as? String ?: "" }.take(600)
                }
                theme to shot
            }
            attributes + mapOf("page" to page.slug, "pageName" to page.name, "shots" to shots,
                "alternate" to images["~$key"].orEmpty(), "file" to p.str("file").substringAfterLast('/')
                    .ifEmpty { p.str("class").substringAfterLast('.') })
        }
    }
}
