@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as ComposeRect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.IntSize
import mirror.live.generated.Registry
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.await
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Picture
import org.jetbrains.skia.Pixmap
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.use
import org.w3c.dom.HTMLElement
import kotlin.js.Promise
import kotlin.math.roundToInt

private const val MARGIN = 160f
private const val MAX_WAITING_SCENES = 4
private const val PICTURE_BUDGET = 64 * 1024 * 1024
private const val REFERENCE_BUDGET = 32 * 1024 * 1024
private fun boardBackdrop(night: Boolean) = if (night) 0xff18181b.toInt() else 0xffededf0.toInt()

internal fun startBoard(root: HTMLElement, checking: Boolean, recording: Boolean) {
    MainScope().launch {
        try {
            val manifest = checkNotNull(boardManifest() ?: fetchText("../manifest.json")) { "Board manifest is missing" }
            // The board always uses Android text and SystemFiles. Only the
            // standalone Skia resolver needs the extra fallback typefaces.
            AppResources.load(includeFallbackFonts = false)
            SystemFiles.load()
            setAndroidDither(true)
            registerPreviewSceneImplementation()
            useAndroidTextRasterization(null, false, true)
            val board = BoardCanvas(root, Json.parseToJsonElement(manifest).jsonObject, checking)
            if (!checking && !recording) {
                installDesignFrames(root)
                exposeRecording(board::picture)
            }
            if (recording) board.export() else board.start()
        } catch (error: Throwable) {
            val message = error.message ?: error.toString()
            document.getElementById("status")?.textContent = message
            reportBoard("", "error", message)
        }
    }
}

private data class AtlasRegion(val path: String, val rect: Rect)

private data class Preview(
    val id: String, val entry: PreviewEntry?, val screen: Screen, val dark: Boolean,
    val width: Float, val height: Float, val referencePath: String?, val atlas: AtlasRegion?,
) {
    fun path(overview: Boolean) = atlas?.path?.takeIf { overview } ?: referencePath
}

private class BoardTile(val x: Float, val y: Float, val w: Float, val h: Float, val light: Preview, val dark: Preview) {
    fun variant(night: Boolean) = if (night) dark else light
}

private data class Camera(val x: Float, val y: Float, val zoom: Float, val width: Float, val height: Float) {
    fun sees(tile: BoardTile, margin: Float = 0f): Boolean {
        val dx = (tile.x - x) * zoom
        val dy = (tile.y - y) * zoom
        return dx < width + margin && dy < height + margin && dx + tile.w * zoom > -margin && dy + tile.h * zoom > -margin
    }

    fun priority(tile: BoardTile): Float {
        val dx = (tile.x + tile.w / 2 - x) * zoom - width / 2
        val dy = (tile.y + tile.h / 2 - y) * zoom - height / 2
        return dx * dx + dy * dy
    }
}

private class Recording(
    val picture: Picture, val width: Float, val height: Float, val density: Float, val gpuOnly: Boolean, wireBytes: Int = 0,
) {
    val bytes = picture.approximateBytesUsed + wireBytes
}

private fun Preview.session(frozen: Boolean = true, invalidate: () -> Unit = {},
                            platform: PlatformContext = PlatformContext.Empty(),
                            onUnported: ((String) -> Unit)? = null): PreviewSession {
    val resolved = checkNotNull(entry)
    return PreviewSession(id, resolved, screen, dark, resolved.spec.captureDensity,
        frozen = frozen, invalidate = invalidate, platform = platform,
        resourceTimeoutMillis = if (frozen) 10_000 else null, onUnported = onUnported)
}

private class BoardCanvas(private val root: HTMLElement, manifest: JsonObject, private val checking: Boolean) {
    private val packedCheck = manifest["packedCheck"]?.jsonPrimitive?.booleanOrNull == true
    private val transparentChecks = manifest["transparentChecks"]?.jsonArray.orEmpty()
        .mapTo(mutableSetOf()) { it.jsonPrimitive.content }
    private val previews = mutableMapOf<String, Preview>()
    private val tiles = manifest.getValue("tiles").jsonArray.map { value ->
        val tile = value.jsonObject
        val w = tile.getValue("w").jsonPrimitive.float
        val h = tile.getValue("h").jsonPrimitive.float
        val variants = tile.getValue("variants").jsonObject
        fun preview(mode: String): Preview {
            val id = (variants[mode] ?: variants.values.first()).jsonPrimitive.content
            return previews.getOrPut(id) {
                val meta = manifest.getValue("previews").jsonObject.getValue(id).jsonObject
                val entry = Registry.entries[id]?.configured(meta)
                val qualifiers = meta["qualifiers"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val screen = Regex("""-w(\d+)dp-h(\d+)dp-""").find(qualifiers)
                val size = meta["size"]?.jsonArray
                val hasReference = meta["error"]?.jsonPrimitive?.contentOrNull.isNullOrEmpty() &&
                    meta["liveOnly"]?.jsonPrimitive?.booleanOrNull != true && size?.size == 2
                val atlas = meta["atlas"]?.jsonObject?.let { region ->
                    fun field(key: String) = region.getValue(key).jsonPrimitive.float
                    val x = field("x")
                    val y = field("y")
                    AtlasRegion("../atlas-" + region.getValue("i").jsonPrimitive.content + ".png",
                        Rect.makeXYWH(x, y, field("w"), field("h")))
                }
                Preview(id, entry, Screen(
                    screen?.groupValues?.get(1)?.toInt() ?: entry?.spec?.screenWidthDp ?: SCREEN_W,
                    screen?.groupValues?.get(2)?.toInt() ?: entry?.spec?.screenHeightDp ?: SCREEN_H,
                ), meta["night"]?.jsonPrimitive?.booleanOrNull ?: entry?.spec?.night ?: false,
                    size?.getOrNull(0)?.jsonPrimitive?.float ?: w, size?.getOrNull(1)?.jsonPrimitive?.float ?: h,
                    if (hasReference) "../shots/" + encodeId(id) + ".png" else null, atlas)
            }
        }
        BoardTile(tile.getValue("x").jsonPrimitive.float, tile.getValue("y").jsonPrimitive.float, w, h,
            preview("light"), preview("dark"))
    }

    private val surface = BoardSurface(root, ::draw)
    private val scope = MainScope()
    private val recordings = linkedMapOf<String, Recording>()
    private val references = linkedMapOf<String, Image>()
    private val loading = mutableSetOf<String>()
    private val missingReferences = mutableSetOf<String>()
    private val failed = mutableSetOf<String>()
    private val fetchingPictures = mutableSetOf<String>()
    private val readyPictures = mutableMapOf<String, JsAny>()
    private val missingPictures = mutableSetOf<String>()
    private val pictureIndex = manifest["pictures"]?.jsonObject.orEmpty()
    private val recordingErrors = manifest["recordingErrors"]?.jsonObject.orEmpty()
    private var recordingBytes = 0
    private var referenceBytes = 0L
    private var camera = Camera(0f, 0f, 1f, 1f, 1f)
    private var visible = emptyList<BoardTile>()
    private var nearby = emptyList<BoardTile>()
    private var lastCameraMove = Double.NEGATIVE_INFINITY
    private var night = false
    private var view = "live"
    private var scheduled = false
    private var pending: PreviewSession? = null
    private val downloading = linkedMapOf<String, PreviewSession>()
    private var checkId: String? = null
    private var verification: Verification? = null
    private class Verification(
        val id: String, val recording: Recording, val crop: PreviewCrop,
        val direct: String?, val replay: String?, val scene: PreviewSession?, val saved: Recording?, val backdrop: Int,
    )
    private var active: PreviewSession? = null
    private var activeTile: BoardTile? = null
    private var recordingsMade = 0
    private var presented = false
    private val difference = Paint().apply { blendMode = BlendMode.DIFFERENCE }
    private val magenta = Paint().apply {
        // Amplify the channel differences and show them in magenta over black.
        colorFilter = ColorFilter.makeMatrix(ColorMatrix(
            2f, 2f, 2f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            2f, 2f, 2f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
    }

    // Synchronous borrow for the Design prewarm. Never hold this pointer across eviction.
    @OptIn(org.jetbrains.skiko.InternalSkikoApi::class)
    fun picture(id: String): Int = recordings[id]?.let { org.jetbrains.skia.impl.getPtr(it.picture) } ?: 0

    fun start() {
        document.getElementById("status")?.remove()
        connectBoard(::update, ::interact, ::pointer, ::key, if (checking) ::checkPreview else null)
        reportBoard("", "ready", "")
    }

    fun export() {
        val entries = previews.values.filter { it.entry != null }
        val iterator = entries.iterator()
        // Several scenes can settle together, but a single SKP may be hundreds
        // of MiB. Hold only one serialized buffer in Skia until its POST completes.
        val upload = Mutex()
        var remaining = minOf(4, entries.size)
        if (remaining == 0) finishExport()
        repeat(remaining) {
            scope.launch {
                try {
                    while (iterator.hasNext()) {
                        val preview = iterator.next()
                        val begin = window.performance.now()
                        var images: ImageLoads? = null
                        try {
                            preview.session().use { session ->
                                images = session.images
                                session.settleForRecording(scope)
                                val settled = window.performance.now()
                                val crop = session.crop()
                                val record = record(session, crop)
                                record.picture.use {
                                    val drawn = window.performance.now()
                                    try {
                                        upload.withLock {
                                            serialize(crop, record).use { data ->
                                                val serialization = window.performance.now() - drawn
                                                uploadPicture(preview.id, record.width, record.height, record.density, record.gpuOnly,
                                                    data.writableData(), data.size, writtenPictureFonts(),
                                                    settled - begin, drawn - settled, serialization, session.images.remote, session.images.localModel,
                                                    session.images.drawables.joinToString(",")).await<JsAny?>()
                                            }
                                        }
                                    } catch (error: Throwable) {
                                        reportBoard(preview.id, "unrecorded", error.message ?: error.toString())
                                    }
                                }
                            }
                        } catch (error: Throwable) {
                            reportBoard(preview.id, "error", error.message ?: error.toString())
                        } finally {
                            if (images?.dependsOnMode == true) reportBoard(preview.id, "image-dependent", "")
                        }
                        delay(1)
                    }
                } finally {
                    if (--remaining == 0) finishExport()
                }
            }
        }
    }

    private fun serialize(crop: PreviewCrop, original: Recording): Data {
        fun checked(data: Data): Data? {
            try {
                val exact = readPicture(data, writtenPictureFonts())?.use {
                    // GPU effects are compared on the GPU by the board checker.
                    original.gpuOnly || sameRaster(crop.bounds.size, original.picture, it)
                } == true
                if (exact) return data
            } catch (error: Throwable) {
                data.close()
                throw error
            }
            data.close()
            return null
        }
        checked(original.picture.serializeToData())?.let { return it }
        var result: Result<Data?>? = null
        withRawPictureImages {
            result = runCatching { checked(original.picture.serializeToData()) }
        }
        return checkNotNull(result?.getOrThrow()) { "Serialized picture changed the preview pixels" }
    }

    private fun sameRaster(size: IntSize, first: Picture, second: Picture): Boolean =
        Surface.makeRasterN32Premul(size.width, size.height).use { a ->
            Surface.makeRasterN32Premul(size.width, size.height).use { b ->
                a.canvas.clear(Color.TRANSPARENT)
                b.canvas.clear(Color.TRANSPARENT)
                a.canvas.drawPicture(first)
                b.canvas.drawPicture(second)
                Pixmap().use { left ->
                    Pixmap().use { right ->
                        check(a.peekPixels(left) && b.peekPixels(right) && left.rowBytes == right.rowBytes)
                        samePixels(left.addr, right.addr, left.rowBytes * size.height)
                    }
                }
            }
        }

    private fun update(x: Double, y: Double, zoom: Double, width: Int, height: Int, dark: Boolean, view: String) {
        if (width <= 0 || height <= 0 || zoom <= 0) return
        val next = Camera(x.toFloat(), y.toFloat(), zoom.toFloat(), width.toFloat(), height.toFloat())
        if (camera.width > 1 && (camera.x != next.x || camera.y != next.y || camera.zoom != next.zoom)) {
            lastCameraMove = window.performance.now()
        }
        camera = next
        night = dark
        this.view = view
        visible = tiles.filter { camera.sees(it) }
        nearby = tiles.filter { camera.sees(it, MARGIN) }.sortedWith(
            compareBy<BoardTile> { !camera.sees(it) }.thenBy(camera::priority),
        )
        if (view != "live" || activeTile?.variant(night)?.id != active?.id) interact("")
        if (view != "live") requestReferences()
        resize()
        invalidate()
        schedule()
    }

    private fun resize() {
        val scale = window.devicePixelRatio
        surface.resize((camera.width * scale).roundToInt(), (camera.height * scale).roundToInt(),
            software = camera.zoom == 1f && view == "live" && active == null &&
                visible.none { recordings[it.variant(night).id]?.gpuOnly == true })
    }

    private fun invalidate() = surface.invalidate()

    private fun schedule() {
        if (scheduled) return
        scheduled = true
        window.requestAnimationFrame {
            scheduled = false
            work()
        }
    }

    private fun work() {
        if (verification != null) return
        val requested = checkId
        if (requested == null && view != "jvm") {
            workOnSavedPictures()
        }
        // Let other tiles settle during network I/O, but bound the number of retained scenes.
        val waiting = downloading.iterator()
        while (waiting.hasNext()) {
            val (id, session) = waiting.next()
            if (view == "jvm" || nearby.none { it.variant(night).id == id } || id == active?.id) {
                waiting.remove()
                session.close()
            }
        }
        if (pending == null && downloading.isNotEmpty()) {
            val ready = downloading.values.firstOrNull { it.images.pending == 0 || it.images.timedOut }
            if (ready != null) pending = downloading.remove(ready.id)
        }
        val needed = if (requested != null) previews[requested] else if (view == "jvm" || downloading.size >= MAX_WAITING_SCENES) null else
            nearby.asSequence().map { it.variant(night) }.firstOrNull {
                it.entry != null && it.id !in recordings && it.id !in downloading && it.id !in failed && it.id != active?.id &&
                    it.id !in recordingErrors && (it.id !in pictureIndex || it.id in missingPictures)
            }

        // Finish a scene while it is in range. Abandon only transient work that the camera has left behind.
        val current = pending
        if (current != null && current.id != requested && (
                requested != null || view == "jvm" || nearby.none { it.variant(night).id == current.id }
            )) {
            current.close()
            pending = null
        }
        val preview = pending?.let { previews.getValue(it.id) } ?: needed ?: run {
            if (downloading.isNotEmpty()) schedule()
            return
        }
        try {
            val session = pending ?: preview.session().also { pending = it }
            val steps = if (requested == null) 12 else 64
            val budget = if (requested == null) 4.0 else 12.0
            if (session.settle(scope, steps, budget)) {
                finish(session, requested != null)
                if (requested != null) return
            } else if (requested == null && session.images.pending > 0 && !session.images.timedOut) {
                // Only viewport work can be parked. Explicit checks have no
                // nearby tiles, so the next viewport sweep would drop them.
                downloading[session.id] = session
                pending = null
            }
        } catch (error: Throwable) {
            pending?.close()
            pending = null
            failed += preview.id
            checkId = null
            reportBoard(preview.id, "error", error.message ?: error.toString())
        }
        schedule()
    }

    private fun workOnSavedPictures() {
        val relevant = nearby.mapTo(linkedSetOf()) { it.variant(night).id }
        readyPictures.keys.retainAll(relevant)
        // Large pictures can contain many images. Decode them after the camera settles.
        val moving = window.performance.now() - lastCameraMove < 120
        val ready = relevant.firstOrNull { id ->
            val parts = readyPictures[id]
            parts != null && (!moving || pictureSize(parts) <= 256 * 1024)
        }
        if (ready != null) {
            val parts = readyPictures.remove(ready) ?: error("Picture disappeared before decoding")
            val record = runCatching { decodeRecording(ready, parts) }.getOrNull()
            if (record == null) missingPictures.add(ready) else installRecording(ready, record)
        }
        for (id in relevant) {
            if (fetchingPictures.size + readyPictures.size >= 12) break
            if (id in recordings || id in readyPictures || id in missingPictures || id !in pictureIndex || !fetchingPictures.add(id)) continue
            scope.launch {
                try {
                    val parts = loadPictureParts(id)
                    if (parts == null) missingPictures.add(id)
                    else if (nearby.any { it.variant(night).id == id }) readyPictures[id] = parts
                } catch (_: Throwable) {
                    missingPictures.add(id)
                } finally {
                    fetchingPictures.remove(id)
                    schedule()
                }
            }
        }
        if (readyPictures.isNotEmpty()) schedule()
    }

    private fun record(session: PreviewSession, crop: PreviewCrop): Recording {
        val size = crop.bounds.size
        check(size.width > 0 && size.height > 0) { "Preview has no content bounds" }
        val picture = session.atTime { session.scene.record(crop) }
        return Recording(picture, size.width / session.density, size.height / session.density,
            session.density, session.scene.requiresGpu)
    }

    private suspend fun loadPictureParts(id: String): JsAny? = readBoardPictureParts(id)?.await<JsAny?>()

    private fun decodeRecording(id: String, parts: JsAny): Recording? {
        val meta = pictureIndex[id]?.jsonObject ?: return null
        val size = pictureSize(parts)
        val fonts = meta["fonts"]?.jsonPrimitive?.contentOrNull.orEmpty()
        // Reconstruct directly into Skia's buffer, including the shared font and image ranges.
        val picture = Data.makeUninitialized(size).use { data ->
            copyPictureParts(parts, data.writableData(), size)
            readPicture(data, fonts)
        } ?: return null
        return Recording(picture, meta.getValue("w").jsonPrimitive.float, meta.getValue("h").jsonPrimitive.float,
            meta.getValue("density").jsonPrimitive.float, meta["gpu"]?.jsonPrimitive?.booleanOrNull == true, size)
    }

    private fun installRecording(id: String, record: Recording, images: ImageLoads? = null) {
        recordings[id] = record
        recordingsMade++
        recordingBytes += record.bytes
        evictPictures()
        reportBoard(id, "recorded", listOf(record.width, record.height, recordings.size, recordingBytes, recordingsMade,
            images?.successes ?: 0, images?.failures ?: 0, images?.packaged ?: 0).joinToString(","))
        resize()
        invalidate()
    }

    private fun finish(session: PreviewSession, verify: Boolean) {
        val id = session.id
        var checkingSession = false
        try {
            val crop = session.crop()
            val size = crop.bounds.size
            val record = record(session, crop)
            if (verify) {
                checkingSession = true
                scope.launch {
                    var saved: Recording? = null
                    try {
                        if (id in pictureIndex) saved = loadPictureParts(id)?.let { decodeRecording(id, it) }
                        val backdrop = if (packedCheck && id !in transparentChecks) boardBackdrop(previews.getValue(id).dark)
                            else Color.TRANSPARENT
                        val direct = if (record.gpuOnly) null else session.atTime { session.scene.raster(crop, backdrop) }
                        // Only the pack builder requests this pair. Full board verification
                        // also captures the fresh recording and its GPU replay. Avoid those
                        // two extra rasterizations and PNG encodes for CPU pack checks.
                        if (packedCheck && direct != null) {
                            val packed = saved?.let { picture ->
                                rasterPreview(size, background = backdrop) { it.drawPicture(picture.picture) }
                            }
                            reportBoard(id, "verified", listOf(direct, "", "", packed.orEmpty()).joinToString(","))
                            record.picture.close()
                            saved?.picture?.close()
                            checkId = null
                            return@launch
                        }
                        val replay = if (record.gpuOnly) null else rasterPreview(size) { it.drawPicture(record.picture) }
                        surface.resize(size.width, size.height, software = false)
                        verification = Verification(id, record, crop, direct, replay, session.takeIf { record.gpuOnly }, saved, backdrop)
                        invalidate()
                    } catch (error: Throwable) {
                        record.picture.close()
                        saved?.picture?.close()
                        reportBoard(id, "error", error.message ?: error.toString())
                        checkId = null
                    } finally {
                        if (!record.gpuOnly || verification == null) session.close()
                    }
                }
            } else {
                installRecording(id, record, session.images)
            }
        } finally {
            pending = null
            if (!checkingSession) session.close()
        }
    }

    private fun evictPictures() {
        if (recordingBytes <= PICTURE_BUDGET) return
        val protected = nearby.mapTo(mutableSetOf()) { it.variant(night).id }
        val candidates = recordings.iterator()
        while (candidates.hasNext() && recordingBytes > PICTURE_BUDGET) {
            val (id, record) = candidates.next()
            if (id in protected) continue
            candidates.remove()
            record.picture.close()
            recordingBytes -= record.bytes
            reportBoard(id, "evicted", "")
        }
    }

    private fun overview() = camera.zoom * window.devicePixelRatio < 0.6

    private fun requestReferences() {
        for (tile in visible) {
            if (loading.size >= 4) break
            val preview = tile.variant(night)
            val path = preview.path(overview()) ?: continue
            if (path in references || path in missingReferences || !loading.add(path)) continue
            scope.launch {
                try {
                    val bytes = fetchBytes(path) ?: return@launch
                    val image = Image.makeFromEncoded(bytes)
                    references[path] = image
                    referenceBytes += image.width.toLong() * image.height * 4
                    val iterator = references.iterator()
                    while (iterator.hasNext() && referenceBytes > REFERENCE_BUDGET && references.size > 1) {
                        val (key, old) = iterator.next()
                        if (visible.any { it.variant(night).path(overview()) == key }) continue
                        iterator.remove()
                        referenceBytes -= old.width.toLong() * old.height * 4
                        old.close()
                    }
                } catch (_: Throwable) {
                    missingReferences.add(path)
                } finally {
                    if (path !in references) missingReferences.add(path)
                    loading.remove(path)
                    if (view != "live") requestReferences()
                    invalidate()
                }
            }
        }
    }

    private fun draw(canvas: Canvas, timestamp: Double) {
        verification?.let { check ->
            try {
                val size = check.crop.bounds.size
                val session = check.scene
                val direct = check.direct ?: checkNotNull(session).let { preview ->
                    canvas.clear(check.backdrop)
                    preview.atTime { preview.scene.draw(canvas, check.crop) }
                    readGpu(canvas, size)
                }
                canvas.clear(check.backdrop)
                canvas.scale(check.recording.density, check.recording.density)
                drawPicture(canvas, check.recording)
                val gpu = readGpu(canvas, size)
                val saved = check.saved?.let { saved ->
                    if (session == null) rasterPreview(size) { it.drawPicture(saved.picture) } else {
                        canvas.resetMatrix()
                        canvas.clear(check.backdrop)
                        canvas.scale(saved.density, saved.density)
                        drawPicture(canvas, saved)
                        readGpu(canvas, size)
                    }
                }.orEmpty()
                reportBoard(check.id, if (session == null) "verified" else "verified-gpu",
                    listOf(direct, check.replay ?: gpu, gpu, saved).joinToString(","))
            } catch (error: Throwable) {
                reportBoard(check.id, "error", error.message ?: error.toString())
            } finally {
                check.recording.picture.close()
                check.saved?.picture?.close()
                check.scene?.close()
                verification = null
                checkId = null
            }
            return
        }
        canvas.clear(boardBackdrop(night))
        val scale = window.devicePixelRatio.toFloat()
        canvas.scale(scale * camera.zoom, scale * camera.zoom)
        canvas.translate(-camera.x, -camera.y)
        for (tile in visible) {
            val preview = tile.variant(night)
            val record = recordings[preview.id]
            val reference = preview.path(overview())?.let(references::get)
            if (tile !== activeTile && view == "live" && record == null) continue
            val save = canvas.save()
            canvas.translate(tile.x, tile.y)
            val live = active
            if (tile === activeTile && live != null) {
                try {
                    live.scene.advance(timestamp)
                    val crop = live.crop()
                    canvas.clipRect(Rect.makeWH(record?.width ?: tile.w, record?.height ?: tile.h))
                    canvas.scale(1 / live.density, 1 / live.density)
                    live.scene.draw(canvas, crop)
                } catch (error: UnportedCall) {
                    canvas.restoreToCount(save)
                    canvas.save()
                    canvas.translate(tile.x, tile.y)
                    if (record != null) drawPicture(canvas, record)
                    reportUnported(preview.id, error.message.orEmpty())
                } catch (error: Throwable) {
                    reportBoard(preview.id, "interaction-error", error.message ?: error.toString())
                    interact("")
                }
            } else when (view) {
                "jvm" -> if (reference != null) drawReference(canvas, preview, reference)
                "diff" -> if (reference != null && record != null) drawDiff(canvas, preview, record, reference)
                else -> if (record != null) drawPicture(canvas, record)
            }
            canvas.restoreToCount(save)
        }
        if (!presented && visible.none { tile ->
                val preview = tile.variant(night)
                if (view == "jvm") preview.path(overview())?.let { it !in references && it !in missingReferences } == true
                else preview.id in pictureIndex && preview.id !in recordings && preview.id !in missingPictures
            }) {
            presented = true
            reportBoard("", "presented", "")
        }
    }

    private fun readGpu(canvas: Canvas, size: IntSize): String = Bitmap().use { bitmap ->
        require(bitmap.allocPixels(ImageInfo.makeN32Premul(size.width, size.height)))
        require(canvas.readPixels(bitmap, 0, 0))
        Image.makeFromBitmap(bitmap).use(Image::encodePreview)
    }

    private fun drawPicture(canvas: Canvas, record: Recording) {
        canvas.clipRect(Rect.makeWH(record.width, record.height))
        canvas.scale(1 / record.density, 1 / record.density)
        canvas.drawPicture(record.picture)
    }

    private fun drawReference(canvas: Canvas, preview: Preview, reference: Image) {
        val src = preview.atlas?.rect?.takeIf { overview() }
            ?: Rect.makeWH(reference.width.toFloat(), reference.height.toFloat())
        canvas.drawImageRect(reference, src, Rect.makeWH(preview.width, preview.height),
            SamplingMode.LINEAR, null, strict = true)
    }

    private fun drawDiff(canvas: Canvas, preview: Preview, record: Recording, reference: Image) {
        val bounds = Rect.makeWH(maxOf(preview.width, record.width), maxOf(preview.height, record.height))
        val save = canvas.saveLayer(bounds, magenta)
        canvas.clipRect(bounds)
        canvas.clear(Color.WHITE)
        drawReference(canvas, preview, reference)
        val compare = canvas.saveLayer(bounds, difference)
        canvas.clear(Color.WHITE)
        drawPicture(canvas, record)
        canvas.restoreToCount(compare)
        canvas.restoreToCount(save)
    }

    private fun checkPreview(id: String) {
        val preview = previews[id]
        if (preview?.entry == null) {
            reportBoard(id, "error", "Preview is missing from the board")
            return
        }
        checkId = id
        schedule()
    }

    private fun interact(id: String) {
        if (active?.id == id) return
        active?.close()
        active = null
        activeTile = null
        if (id.isNotEmpty()) {
            val tile = tiles.firstOrNull { it.variant(night).id == id } ?: return
            val preview = tile.variant(night)
            if (preview.entry == null || view != "live") return
            try {
                val input = BoardTextInput(id, root, { rect ->
                    val origin = active?.crop()?.origin
                    val x = (tile.x - camera.x - (origin?.x ?: 0) / preview.entry.spec.captureDensity) * camera.zoom
                    val y = (tile.y - camera.y - (origin?.y ?: 0) / preview.entry.spec.captureDensity) * camera.zoom
                    val scale = camera.zoom / preview.entry.spec.captureDensity
                    ComposeRect(x + rect.left * scale, y + rect.top * scale,
                        x + rect.right * scale, y + rect.bottom * scale)
                }, ::invalidate) { key ->
                    active?.let { session ->
                        handleUnported({ reportUnported(id, it) }, true) {
                            session.scene.inModule { session.scene.scene.sendKeyEvent(key) }
                        }
                    } ?: false
                }
                active = preview.session(frozen = false, invalidate = ::invalidate, platform = input,
                    onUnported = { reportUnported(id, it) })
                activeTile = tile
            } catch (error: Throwable) {
                reportBoard(id, "interaction-error", error.message ?: error.toString())
            }
        }
        resize()
        invalidate()
    }

    private fun pointer(kind: String, x: Double, y: Double, dx: Double, dy: Double, touch: Boolean) {
        val session = active ?: return
        val tile = activeTile ?: return
        val crop = session.crop()
        val point = Offset(
            ((camera.x + x / camera.zoom - tile.x) * session.density + crop.origin.x).toFloat(),
            ((camera.y + y / camera.zoom - tile.y) * session.density + crop.origin.y).toFloat(),
        )
        if (kind == "pointercancel") {
            session.scene.scene.cancelPointerInput()
            return
        }
        val type = when (kind) {
            "pointerdown" -> PointerEventType.Press
            "pointerup" -> PointerEventType.Release
            "pointerleave" -> PointerEventType.Exit
            "wheel" -> PointerEventType.Scroll
            else -> PointerEventType.Move
        }
        val pointer = if (touch) PointerType.Touch else PointerType.Mouse
        session.pointerInteraction(point, pointer, { reportUnported(session.id, it) }) {
            session.scene.inModule {
                session.scene.scene.sendPointerEvent(type, point, type = pointer,
                    scrollDelta = Offset(dx.toFloat() / camera.zoom, dy.toFloat() / camera.zoom),
                    button = if (type == PointerEventType.Press || type == PointerEventType.Release) PointerButton.Primary else null)
            }
        }
        invalidate()
    }

    private fun key(event: JsAny): Boolean = active?.let { session ->
        handleUnported({ reportUnported(session.id, it) }, true) {
            session.scene.inModule { session.scene.scene.sendKeyEvent(boardKeyEvent(event)) }
        }
    } ?: false

    private fun reportUnported(id: String, message: String) = reportBoard(id, "unported", message)
}

private fun encodeId(id: String): String = js("encodeURIComponent(id)")

private fun boardManifest(): String? = js("window.parent.boardManifest ? JSON.stringify(window.parent.boardManifest) : null")
private fun readBoardPictureParts(id: String): Promise<JsAny?>? = js("window.readBoardPicture?.parts(id) ?? null")
private fun pictureSize(parts: JsAny): Int = js("parts.size")
private fun copyPictureParts(parts: JsAny, address: Int, size: Int): Unit = js("""{
    parts.copyInto(new Uint8Array(globalThis.__canvasSkikoMemory(), address >>> 0, size));
}""")
private fun finishExport(): Unit = js("window.boardExportDone = true")
private fun writtenPictureFonts(): String = js("globalThis.__canvasWrittenPictureFonts()")
private fun withPictureFonts(fonts: String, decode: () -> Unit): Unit = js("globalThis.__canvasWithPictureFonts(fonts, decode)")
private fun readPicture(data: Data, fonts: String): Picture? {
    var result: Result<Picture?>? = null
    withPictureFonts(fonts) { result = runCatching { Picture.makeFromData(data) } }
    return result?.getOrThrow()
}
private fun withRawPictureImages(draw: () -> Unit): Unit = js("globalThis.__canvasWithRawPictureImages(draw)")
private fun samePixels(first: Int, second: Int, length: Int): Boolean = js("""{
    const memory = globalThis.__canvasSkikoMemory();
    const a = new Uint32Array(memory, first >>> 0, length >>> 2);
    const b = new Uint32Array(memory, second >>> 0, length >>> 2);
    for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return false;
    return true;
}""")
private fun uploadPicture(id: String, w: Float, h: Float, density: Float, gpu: Boolean, ptr: Int, length: Int, fonts: String,
                          settle: Double, draw: Double, serialize: Double, remote: Boolean, localModel: Boolean,
                          drawables: String): Promise<JsAny?> = js("""{
    const query = new URLSearchParams({ id, w, h, density, gpu, fonts, settle, draw, serialize, remote, localModel, drawables });
    const bytes = new Uint8Array(globalThis.__canvasSkikoMemory(), ptr >>> 0, length);
    return fetch('../__record?' + query, { method: 'POST', body: bytes }).then(response => {
        if (!response.ok) throw new Error('Could not save recording: ' + response.status);
    });
}""")

private fun exposeRecording(picture: (String) -> Int): Unit = js("window.boardFrames.picture = picture")

private fun connectBoard(
    update: (Double, Double, Double, Int, Int, Boolean, String) -> Unit,
    interact: (String) -> Unit,
    pointer: (String, Double, Double, Double, Double, Boolean) -> Unit,
    key: (JsAny) -> Boolean,
    check: ((String) -> Unit)?,
): Unit = js("""{
    const renderer = { update, interact, pointer, key, check };
    if (window.attachLiveBoard) window.attachLiveBoard(renderer);
    else window.boardRenderer = renderer;
    window.addEventListener("keydown", (event) => {
        if (event.key === "Escape") window.parent.boardNotice?.("", "exit-interaction", "");
    });
}""")

private fun reportBoard(id: String, state: String, value: String): Unit = js("""{
    if (window.forwardLiveBoardNotice) window.forwardLiveBoardNotice(id, state, value);
    else if (window.parent !== window) window.parent.boardNotice?.(id, state, value);
    else window.boardNotice?.(id, state, value);
}""")
