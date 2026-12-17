package mirror.cli

import kotlinx.serialization.json.JsonObject
import kotlin.io.path.*

internal object Diff {
    private const val TOLERANCE = 2
    private fun baselines(app: App) = app.out / "baselines"

    fun snapshot(app: App, name: String) {
        val src = app.renderDir
        if (!(src / "index.json").exists()) fail("Nothing rendered yet; run: mirror render ${app.name}")
        val dest = baselines(app) / name
        dest.removeTree()
        dest.createDirectories()
        (src / "index.json").copyFile(dest / "index.json")
        (src / "shots").copyTree(dest / "shots")
        println("saved ${(dest / "index.json").readJson().obj.arr("previews").size} previews as baseline '$name'")
    }

    fun run(app: App, name: String) {
        val base = baselines(app) / name
        if (!(base / "index.json").exists()) {
            val have = baselines(app).children().map { it.name }.sorted().joinToString(", ").ifEmpty { "none" }
            fail("No baseline '$name' (have: $have); save one with: mirror snapshot ${app.name} $name")
        }
        val before = readIndex(base / "index.json")
        val after = readIndex(app.renderDir / "index.json")
        val out = app.out / "diff" / name
        out.removeTree()
        out.createDirectories()

        val rows = (before.keys + after.keys).sorted().mapNotNull { id ->
            val a = before[id]
            val b = after[id]
            val row = linkedMapOf<String, Any?>("id" to id)
            when {
                a == null -> row["status"] = "added"
                b == null -> row["status"] = "removed"
                a.bool("error") != b.bool("error") -> {
                    row["status"] = if (b.bool("error")) "now-failing" else "now-rendering"
                    row["note"] = b.str("error").takeChars(200)
                }
                a["hash"] == b["hash"] -> return@mapNotNull null
                else -> {
                    val old = Png.read(base / "shots/$id.png")
                    val new = Png.read(app.renderDir / "shots/$id.png")
                    val cmp = Png.compare(old, new, TOLERANCE)
                    row.putAll(linkedMapOf("status" to "changed", "before" to cmp.size,
                        "after" to cmp.other, "ratio" to rounded(cmp.ratio, 5)))
                    if (cmp.different != 0) {
                        Png.write(out / "$id.png", Png.diffImage(if (cmp.size == cmp.other) new else old, cmp))
                    }
                }
            }
            row
        }
        val unchanged = before.keys.intersect(after.keys).size - rows.count { it["id"] in before && it["id"] in after }
        val report = linkedMapOf("app" to app.name, "baseline" to name, "when" to now(), "unchanged" to unchanged, "previews" to rows)
        (out / "diff.json").writeText(json(report, indent = 1))
        for (row in rows) {
            val extra = (row["ratio"] as? Double)?.let { percent(it, 2) } ?: row["note"]?.toString().orEmpty()
            println("${row["status"].toString().padEnd(13)} ${Verify.shortId(row["id"].toString())}  $extra")
        }
        println("${rows.size} differ, $unchanged unchanged → $out")
    }

    private fun readIndex(path: java.nio.file.Path): Map<String, JsonObject> =
        path.readJson().obj.arr("previews").map { it.obj }.associateBy { it.str("id") }

}
