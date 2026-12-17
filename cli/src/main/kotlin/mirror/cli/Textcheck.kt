package mirror.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeoutException
import kotlin.io.path.*
import kotlin.math.abs
import kotlin.math.ceil

internal object Textcheck {
    private const val EXACT = 0.002
    private const val CLOSE = 0.1
    private const val REPLAY_TIMEOUT_SECONDS = 300.0
    private val levels = listOf("compose", "layout", "glyphs")
    private val gradedStatuses = setOf("exact", "close", "differs", "breaks", "glyphs")
    private val layoutExact = setOf("start", "end", "direction", "ellipsisStart", "ellipsisCount", "startHyphenEdit", "endHyphenEdit")

    private fun corpus(app: App) = (app.out / "text/samples").children().filter { it.extension == "json" }.sorted()
        .flatMap { it.readJson().obj.arr("samples").map { sample -> sample.obj } }

    fun run(app: App, only: String = "", baseline: String = "", save: String = "", level: String = "compose", query: String = "") {
        if (level !in levels) fail("--level is one of ${levels.joinToString(", ")}")
        val dist = app.out / "live/dist"
        if (!(dist / "index.html").exists()) fail("No live build; run: mirror live ${app.name}")
        val filter = only.takeIf { it.isNotEmpty() }?.toRegex()
        val samples = corpus(app).filter { filter == null || filter.containsMatchIn(it.str("id")) }
        if (samples.isEmpty()) fail("No recorded text; run: mirror render ${app.name} --text")
        val drop = if (level == "compose") setOf("compose", "android", "replay") else setOf("compose", "replay")
        val inputs = samples.map { s ->
            val input = s.filterKeys { it !in drop }.toMutableMap<String, Any?>()
            if (level != "compose") input["android"] = s.arr("android").map { stripResults(it.obj, level == "glyphs") }
            input
        }
        (dist / "text").createDirectories()
        (dist / "text/corpus.json").writeText(json(inputs))
        stageAssetFonts(dist, samples)
        if (level == "glyphs") {
            val renderIndex = app.renderDir / "index.json"
            val target = if (renderIndex.exists()) renderIndex.readJson().obj.int("targetSdk") else 0
            (dist / "text/target-sdk.txt").writeText((target.takeIf { it != 0 } ?: app.targetSdk() ?: 37).toString())
            stageGlyphFonts(app, dist, samples)
        }

        val raw = Verify.StaticServer(dist).use { server ->
            Verify.Browser().use { browser ->
                val url = "${server.base}/index.html?textcheck=$level" + if (query.isEmpty()) "" else "&$query"
                browser.navigate(url)
                val start = tick()
                val ready = "document.body && document.body.dataset.ready ? 'y' : ''"
                var remaining = REPLAY_TIMEOUT_SECONDS
                try {
                    // A large replay can keep the browser thread busy past the default DevTools timeout.
                    while (remaining > 0 && browser.eval(ready, timeout = ceil(remaining).toLong()).isEmpty()) {
                        Thread.sleep(200)
                        remaining = REPLAY_TIMEOUT_SECONDS - elapsed(start)
                    }
                    if (remaining > 0) browser.eval("window.__textcheck || ''") else ""
                } catch (_: TimeoutException) {
                    ""
                }
            }
        }
        if (raw.isEmpty()) fail("The text check page did not finish (is the live build current? run: mirror live)")
        val live = Json.parseToJsonElement(raw).obj
        live.str("error", "").takeIf { it.isNotEmpty() }?.let { fail("The $level check page failed: ${it.takeChars(500)}") }
        val byId = live.arr("results").map { it.obj }.associateBy { it.str("id") }
        if (live.bool("notImplemented")) fail("The $level check page isn't implemented yet in this build")
        val grader = when (level) {
            "layout" -> ::gradeLayout
            "glyphs" -> ::gradeGlyphs
            else -> ::grade
        }
        val rows = samples.map { grader(it, byId[it.str("id")]) }
        val summary = summarize(rows)
        summary["level"] = level
        summary["browserMs"] = live["ms"]
        if (level == "glyphs") {
            val glyphLines = rows.sumOf { it["glyphLines"] as Int }
            val exactGlyphLines = rows.sumOf { it["exactGlyphLines"] as Int }
            summary["glyphLines"] = glyphLines
            summary["exactGlyphLines"] = exactGlyphLines
            if (glyphLines > 0) summary["glyphLinesMatch"] = rounded(exactGlyphLines.toDouble() / glyphLines, 4)
        }
        val out = app.out / "text"
        val name = if (level == "compose") "report" else "report-$level"
        val report = linkedMapOf("app" to app.name, "level" to level, "when" to now(),
            "thresholds" to linkedMapOf("exact" to EXACT, "close" to CLOSE), "summary" to summary, "samples" to rows)
        val file = out / "$name.json"
        file.writeText(json(report, indent = 1))
        if (save.isNotEmpty()) file.copyFile(out / "baseline-$level-$save.json")
        val before = if (baseline.isNotEmpty()) (out / "baseline-$level-$baseline.json").readJson().obj else null
        (out / "$name.md").writeText(markdown(app.name, level, rows, summary, before))
        println(json(summary))
    }

    private fun stageAssetFonts(dist: Path, samples: List<JsonObject>) {
        val names = samples.asSequence().flatMap { sample ->
            sequenceOf(sample.obj("style")) + sample.arr("spans").asSequence().map { it.obj.obj("style") }
        }.flatMap { style -> style["fontFamily"].arr.asSequence() }
            .map { it.obj.str("res") }.filter { it.startsWith("asset:") }.toSet()
        val values = dist / "res/values.json"
        val assets = if (names.isNotEmpty() && values.exists()) values.readJson().obj.obj("assets").values else emptyList()
        val fonts = names.mapNotNull { name ->
            val asset = name.removePrefix("asset:")
            val compose = dist.resolve(asset).normalize()
            if (asset.startsWith("composeResources/") && compose.startsWith(dist / "composeResources") && compose.isRegularFile()) {
                name to compose.relativeTo(dist).invariantSeparatorsPathString
            } else {
                val paths = assets.mapNotNull { it.obj.str(asset).takeIf(String::isNotEmpty) }.distinct()
                val first = paths.firstOrNull() ?: return@mapNotNull null
                if (paths.any { Files.mismatch(dist / "res/$first", dist / "res/$it") != -1L }) return@mapNotNull null
                name to "res/$first"
            }
        }.toMap()
        (dist / "text/asset-fonts.json").writeText(json(fonts))
    }

    private fun stageGlyphFonts(app: App, dist: Path, samples: List<JsonObject>) {
        val values = dist / "res/values.json"
        val exported = if (values.exists()) values.readJson().obj else JsonObject(emptyMap())
        val names = exported.obj("names")
        val available = exported.obj("font").keys.map { names.str(it).removePrefix("font/") }.toSet()
        val resourceName = Regex("[a-zA-Z0-9_]+")
        val missing = samples.flatMap { sample ->
            if (sample.arr("android").none { paragraph -> paragraph.obj.arr("glyphs").any { it != JsonNull } }) {
                emptyList()
            } else {
                sample.obj("style")["fontFamily"].arr.map { it.obj.str("res") }
            }
        }.filter { it !in available && resourceName.matches(it) }.toSet()
        val candidates = mutableMapOf<String, MutableList<Path>>()
        if (missing.isNotEmpty()) {
            // A recorded preview can load a font from an Android dependency outside the live source modules.
            Files.walkFileTree(app.root, object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    val name = dir.name
                    if (name.startsWith(".") || name in setOf("build", "node_modules")) return FileVisitResult.SKIP_SUBTREE
                    if (name == "src") {
                        for (sourceSet in listOf("main", "debug")) {
                            for (font in (dir / "$sourceSet/res/font").children()) {
                                if (font.nameWithoutExtension in missing && font.extension in setOf("ttf", "otf", "ttc")) {
                                    candidates.getOrPut(font.nameWithoutExtension) { mutableListOf() }.add(font)
                                }
                            }
                        }
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    return FileVisitResult.CONTINUE
                }
            })
        }
        val fonts = candidates.mapNotNull { (name, paths) ->
            val first = paths.first()
            if (paths.any { Files.mismatch(first, it) != -1L }) return@mapNotNull null
            val relative = "text/fonts/${first.name}"
            val target = dist / relative
            target.parent.createDirectories()
            first.copyFile(target)
            name to relative
        }.toMap()
        (dist / "text/fonts.json").writeText(json(fonts))
    }

    private fun row(sample: JsonObject) =
        linkedMapOf<String, Any?>("id" to sample.str("id"), "text" to sample.str("text").takeChars(60))

    private fun MutableMap<String, Any?>.finish(status: String, note: String): MutableMap<String, Any?> = apply {
        this["status"] = status
        this["note"] = note
    }

    private data class Worst(var error: Double = 0.0, var note: String = "") {
        fun check(path: String, a: JsonElement?, b: JsonElement?) {
            if (a == null || a == JsonNull || b == null || b == JsonNull) {
                if (!equal(a, b)) {
                    error = Double.POSITIVE_INFINITY
                    note = "$path: ${display(a)} vs ${display(b)}"
                }
                return
            }
            val difference = abs(a.double - b.double)
            if (difference > error) {
                error = difference
                note = "$path: ${display(a)} vs ${display(b)}"
            }
        }
    }

    private fun equal(a: JsonElement?, b: JsonElement?): Boolean {
        if (a == b || (a == null || a == JsonNull) && (b == null || b == JsonNull)) return true
        if (a is JsonArray && b is JsonArray) return a.size == b.size && a.indices.all { equal(a[it], b[it]) }
        if (a is JsonPrimitive && b is JsonPrimitive && !a.isString && !b.isString) {
            val x = a.content.toDoubleOrNull()
            return x != null && x == b.content.toDoubleOrNull()
        }
        return false
    }

    private fun status(error: Double) = when {
        error <= EXACT -> "exact"
        error <= CLOSE -> "close"
        else -> "differs"
    }

    private fun grade(sample: JsonObject, got: JsonObject?): Map<String, Any?> {
        val row = row(sample)
        if (sample.bool("unsupported")) return row.finish("unsupported", sample.arr("unsupported").strings.joinToString(", "))
        if (sample.str("replay") != "same") return row.finish("unreplayable", display(sample["replay"]).takeChars(200))
        if (got == null || "error" in got) return row.finish("error", got?.str("error", "no result").orEmpty().ifEmpty {
            if (got == null) "no result" else ""
        }.takeChars(300))
        val want = sample.obj("compose")
        val wantLines = want.arr("lines")
        val gotLines = got.arr("lines")
        val breaks = wantLines.size == gotLines.size && wantLines.zip(gotLines).all { (a, b) ->
            equal(JsonArray(a.arr.take(3)), JsonArray(b.arr.take(3)))
        } && equal(want["didExceedMaxLines"], got["didExceedMaxLines"])
        val vertical = Worst()
        val horizontal = Worst()
        for (key in listOf("height", "firstBaseline", "lastBaseline")) vertical.check(key, want[key], got[key])
        for (key in listOf("width", "minIntrinsicWidth", "maxIntrinsicWidth")) horizontal.check(key, want[key], got[key])
        for ((i, pair) in wantLines.zip(gotLines).withIndex()) {
            val a = pair.first.arr
            val b = pair.second.arr
            for ((j, field) in listOf("top", "bottom", "baseline").withIndex()) vertical.check("line $i $field", a[3 + j], b[3 + j])
            for ((j, field) in listOf("left", "right", "width").withIndex()) horizontal.check("line $i $field", a[6 + j], b[6 + j])
        }
        for ((i, pair) in want.arr("positions").zip(got.arr("positions")).withIndex()) {
            horizontal.check("offset $i x", pair.first, pair.second)
        }
        for ((i, pair) in want.arr("boxes").zip(got.arr("boxes")).withIndex()) {
            val a = pair.first.arr
            val b = pair.second.arr
            horizontal.check("box $i left", a[0], b[0])
            horizontal.check("box $i right", a[2], b[2])
            vertical.check("box $i top", a[1], b[1])
            vertical.check("box $i bottom", a[3], b[3])
        }
        row["breaks"] = breaks
        row["vertical"] = vertical.error.takeIf { it.isFinite() }?.let { rounded(it, 4) }
        row["horizontal"] = horizontal.error.takeIf { it.isFinite() }?.let { rounded(it, 4) }
        row["lines"] = listOf(wantLines.size, gotLines.size)
        val why = if (breaks) status(maxOf(vertical.error, horizontal.error)) else "breaks"
        row["status"] = why
        if (why != "exact") row["note"] = when {
            !breaks -> firstBreakDifference(sample, want, got)
            vertical.error >= horizontal.error -> vertical.note
            else -> horizontal.note
        }
        return row
    }

    private fun stripResults(paragraph: JsonObject, forGlyphs: Boolean): Map<String, Any?> {
        val out = paragraph.filterKeys { it !in setOf("lines", "glyphs", "height") }.toMutableMap<String, Any?>()
        out["glyphLines"] = paragraph.arr("glyphs").map {
            if (it.truth()) listOf(it.obj["start"], it.obj["end"]) else null
        }
        if (forGlyphs) {
            // The Android shaper receives the visible text after StaticLayout's ellipsis substitution.
            out["glyphEllipses"] = paragraph.arr("lines").mapNotNull { row ->
                val line = row.arr
                val count = line.getOrNull(13)?.int ?: 0
                if (count > 0) listOf(line[0].int + line[12].int, count) else null
            }
        }
        return out
    }

    private data class Metric(val path: String, val a: JsonElement?, val b: JsonElement?)
    private fun worst(pairs: List<Metric>): Worst {
        val result = Worst()
        for ((path, a, b) in pairs) {
            result.check(path, a, b)
            if (result.error == Double.POSITIVE_INFINITY) break
        }
        return result
    }

    private fun result(row: MutableMap<String, Any?>, structural: Boolean, worst: Worst, first: String, structuralStatus: String): Map<String, Any?> {
        row["error"] = worst.error.takeIf { it.isFinite() }?.let { rounded(it, 4) }
        val status = if (structural) status(worst.error) else structuralStatus
        row["status"] = status
        if (status != "exact") row["note"] = first.ifEmpty { worst.note }
        return row
    }

    private fun gradeLayout(sample: JsonObject, got: JsonObject?): Map<String, Any?> {
        val row = row(sample)
        if (got == null || "error" in got) return row.finish("error", (got?.str("error") ?: "no result").takeChars(300))
        val want = sample.arr("android")
        val have = got.arr("paragraphs")
        val metrics = mutableListOf<Metric>()
        var structural = true
        var first = ""
        for ((pi, pair) in want.zip(have).withIndex()) {
            val a = pair.first.obj
            val b = pair.second.obj
            if ("error" in a) return row.finish("unreplayable", a.str("error").takeChars(200))
            if ("error" in b) return row.finish("error", "paragraph $pi: ${b.str("error")}".takeChars(300))
            val aLines = a.arr("lines")
            val bLines = b.arr("lines")
            if (aLines.size != bLines.size) {
                structural = false
                if (first.isEmpty()) first = "paragraph $pi: ${aLines.size} lines vs ${bLines.size}"
            }
            val fields = a.arr("lineFields").strings
            for ((li, lines) in aLines.zip(bLines).withIndex()) {
                val left = lines.first.arr
                val right = lines.second.arr
                for (i in 0 until minOf(fields.size, left.size, right.size)) {
                    val name = fields[i]
                    val place = "paragraph $pi line $li $name"
                    if (name in layoutExact) {
                        if (structural && !equal(left[i], right[i])) {
                            structural = false
                            first = "$place: ${display(left[i])} vs ${display(right[i])}"
                        }
                    } else metrics += Metric(place, left[i], right[i])
                }
            }
            metrics += Metric("paragraph $pi height", a["height"], b["height"])
        }
        if (want.size != have.size) {
            structural = false
            first = "${want.size} paragraphs vs ${have.size}"
        }
        return result(row, structural, worst(metrics), first, "breaks")
    }

    private fun gradeGlyphs(sample: JsonObject, got: JsonObject?): Map<String, Any?> {
        val row = row(sample)
        val want = sample.arr("android").map { it.obj }
        val lines = want.sumOf { paragraph -> paragraph.arr("glyphs").count { it != JsonNull } }
        row["glyphLines"] = lines
        row["exactGlyphLines"] = 0
        if (got == null || "error" in got) return row.finish("error", (got?.str("error") ?: "no result").takeChars(300))
        var overall = Worst()
        var first = ""
        var error: Pair<String, String>? = null
        var exactLines = 0
        val have = got.arr("paragraphs").map { it.obj }
        for ((pi, paragraph) in want.withIndex()) {
            val actual = have.getOrNull(pi)
            if ("error" in paragraph) error = error ?: ("unreplayable" to paragraph.str("error").takeChars(200))
            if (actual != null && "error" in actual) error = error ?: ("error" to "paragraph $pi: ${actual.str("error")}".takeChars(300))
            val actualLines = actual?.arr("glyphs").orEmpty()
            for ((li, line) in paragraph.arr("glyphs").withIndex()) {
                if (line == JsonNull) continue
                val (difference, worst) = compareGlyphLine("paragraph $pi line $li", line.obj, actualLines.getOrNull(li))
                if (first.isEmpty()) first = difference
                if (worst.error > overall.error) overall = worst
                if (difference.isEmpty() && worst.error <= EXACT) exactLines++
            }
        }
        row["exactGlyphLines"] = exactLines
        error?.let { (status, note) -> return row.finish(status, note) }
        if (lines == 0) return row.finish("unsupported", "no single-style left-to-right lines")
        return result(row, first.isEmpty(), overall, first, "glyphs")
    }

    private fun compareGlyphLine(place: String, a: JsonObject, actual: JsonElement?): Pair<String, Worst> {
        val worst = Worst()
        val b = actual as? JsonObject ?: return "$place: not shaped" to worst
        val glyphsA = a.arr("glyphs").map { it.arr }
        val glyphsB = b.arr("glyphs").map { it.arr }
        val idsA = JsonArray(glyphsA.map { it[0] })
        val idsB = JsonArray(glyphsB.map { it[0] })
        if (!equal(idsA, idsB)) {
            return "$place: glyph ids ${display(JsonArray(idsA.take(8)))} vs ${display(JsonArray(idsB.take(8)))}" to worst
        }
        fun fonts(glyphs: List<JsonArray>, info: JsonObject) = glyphs.map { info.arr("fonts")[it[3].int] }
        val fontsA = fonts(glyphsA, a)
        val fontsB = fonts(glyphsB, b)
        if (fontsA != fontsB) {
            fun names(fonts: List<JsonElement>) = display(JsonArray(fonts.distinct().sortedBy { it.str }))
            return "$place: fonts ${names(fontsA)} vs ${names(fontsB)}" to worst
        }
        for ((gi, glyph) in glyphsA.zip(glyphsB).withIndex()) {
            worst.check("$place glyph $gi x", glyph.first[1], glyph.second[1])
            worst.check("$place glyph $gi y", glyph.first[2], glyph.second[2])
        }
        for (field in listOf("start", "end", "advance")) worst.check("$place $field", a[field], b[field])
        return "" to worst
    }

    private fun firstBreakDifference(sample: JsonObject, want: JsonObject, got: JsonObject): String {
        val aLines = want.arr("lines")
        val bLines = got.arr("lines")
        val text = sample.str("text")
        fun line(values: List<JsonElement>) =
            if (values.isEmpty()) "-" else repr(text.sliceChars(values[0].int, values[1].int).takeChars(40))
        for (i in 0 until maxOf(aLines.size, bLines.size)) {
            val a = aLines.getOrNull(i).arr.take(3)
            val b = bLines.getOrNull(i).arr.take(3)
            if (!equal(JsonArray(a), JsonArray(b))) return "line $i: android ${line(a)} vs live ${line(b)}"
        }
        return "didExceedMaxLines ${display(want["didExceedMaxLines"])} vs ${display(got["didExceedMaxLines"])}"
    }

    private fun summarize(rows: List<Map<String, Any?>>): MutableMap<String, Any?> {
        val counts = rows.groupingBy { it["status"] as String }.eachCount()
        val graded = rows.filter { it["status"] in gradedStatuses }
        val n = graded.size.coerceAtLeast(1).toDouble()
        val out = linkedMapOf<String, Any?>("samples" to rows.size, "counts" to counts)
        if (graded.any { "breaks" in it }) {
            out["breaksMatch"] = rounded(graded.count { it["breaks"] == true } / n, 4)
            out["verticalWithinClose"] = rounded(graded.count { (it["vertical"] as? Double ?: Double.POSITIVE_INFINITY) <= CLOSE } / n, 4)
            out["horizontalWithinClose"] = rounded(graded.count { (it["horizontal"] as? Double ?: Double.POSITIVE_INFINITY) <= CLOSE } / n, 4)
        } else {
            out["structureMatch"] = rounded(graded.count { it["status"] !in setOf("breaks", "glyphs") } / n, 4)
            out["withinClose"] = rounded(graded.count { it["status"] in setOf("exact", "close") } / n, 4)
        }
        out["exact"] = rounded((counts["exact"] ?: 0) / n, 4)
        return out
    }

    private fun markdown(app: String, level: String, rows: List<Map<String, Any?>>, summary: Map<String, Any?>,
                         baseline: JsonObject?): String = buildString {
        appendLine("# Text check: $app ($level level)")
        appendLine()
        appendLine("${summary["samples"]} samples. Exact ≤ $EXACT px, close ≤ $CLOSE px.")
        appendLine()
        appendLine("| | now |" + if (baseline != null) " before |" else "")
        appendLine("|---|---|" + if (baseline != null) "---|" else "")
        val before = baseline.obj.obj("summary")
        for (key in listOf("breaksMatch", "verticalWithinClose", "horizontalWithinClose", "structureMatch", "withinClose", "exact", "glyphLinesMatch")) {
            val value = summary[key] as? Double ?: continue
            appendLine("| $key | ${percent(value, 1)} |" + if (baseline != null) " ${percent(before[key].double, 1)} |" else "")
        }
        val counts = rows.groupingBy { it["status"] as String }.eachCount()
        for ((key, value) in counts.toSortedMap()) {
            appendLine("| $key | $value |" + if (baseline != null) " ${before.obj("counts").int(key)} |" else "")
        }
        appendLine()
        appendLine("## Worst samples")
        appendLine()
        appendLine("| status | id | text | note |")
        appendLine("|---|---|---|---|")
        val order = mapOf("error" to 0, "breaks" to 1, "glyphs" to 1, "differs" to 2, "close" to 3)
        val worst = rows.filter { it["status"] in order }.sortedWith(compareBy({ order[it["status"]] }, {
            -listOf("vertical", "horizontal", "error").maxOf { key -> it[key] as? Double ?: 0.0 }
        }))
        for (r in worst.take(60)) {
            appendLine("| ${r["status"]} | `${r["id"].toString().substringAfterLast('.')}` | ${json(r["text"]).take(40)} | " +
                "${r["note"]?.toString().orEmpty().takeChars(120)} |")
        }
    }
}
