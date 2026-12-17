package android.graphics

import android.graphics.natives.RenderEffectNatives
import android.graphics.natives.wasm.FrameworkPaths
import android.graphics.natives.wasm.at_canvas_clear_state
import android.graphics.natives.wasm.nativeCanvasHandle
import org.jetbrains.skia.Canvas as SkCanvas
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect as SkRect

/** Local clipping geometry for a display list. Copy the path when installing an outline. */
class Outline {
    var alpha = 0f
    var isOuterShadowOnly = false
    internal val path = Path()

    fun setRect(left: Int, top: Int, right: Int, bottom: Int) =
        setRoundRect(left, top, right, bottom, 0f)

    fun setRoundRect(left: Int, top: Int, right: Int, bottom: Int, radius: Float) {
        path.reset()
        if (left < right && top < bottom) {
            path.addRoundRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(),
                radius, radius, Path.Direction.CW)
        }
    }

    fun setPath(path: Path) { this.path.set(path) }
}

/** Record Android drawing commands as a Skia display list. The backdrop must
 * sample the destination at playback time, before drawing the node's content. */
class RenderNode(val name: String?) {
    var clipToOutline = false
    var clipToBounds = true
    var elevation = 0f
    private var outline: Path? = null
    private var bounds = SkRect.makeWH(0f, 0f)
    private var effect: RenderEffect? = null
    private var recorder: PictureRecorder? = null
    private var canvas: Canvas? = null
    private var picture: Picture? = null

    fun setPosition(left: Int, top: Int, right: Int, bottom: Int): Boolean {
        val previous = bounds
        bounds = SkRect.makeLTRB(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
        return previous != bounds
    }

    fun setOutline(value: Outline?) { outline = value?.let { Path(it.path) } }
    fun setBackdropRenderEffect(value: RenderEffect?) { effect = value }
    fun hasDisplayList() = picture != null

    fun beginRecording(width: Int = bounds.width.toInt(), height: Int = bounds.height.toInt()): Canvas {
        check(recorder == null) { "Recording is already in progress" }
        require(width >= 0 && height >= 0)
        val next = PictureRecorder()
        val target = next.beginRecording(SkRect.makeWH(width.toFloat(), height.toFloat()))
        recorder = next
        return Canvas(nativeCanvasHandle(target)).also { canvas = it }
    }

    fun endRecording() {
        val current = checkNotNull(recorder) { "No recording in progress" }
        recorder = null
        try {
            at_canvas_clear_state(checkNotNull(canvas).nativeCanvasWrapper.toInt())
            canvas = null
            discardDisplayList()
            picture = current.finishRecordingAsPicture()
        } finally {
            current.close()
        }
    }

    fun discardDisplayList() {
        picture?.close()
        picture = null
    }

    internal fun draw(target: SkCanvas) {
        val content = picture ?: return
        val count = target.save()
        try {
            target.translate(bounds.left, bounds.top)
            if (clipToBounds) target.clipRect(SkRect.makeWH(bounds.width, bounds.height))
            if (clipToOutline) outline?.let { target.clipPath(FrameworkPaths.path(it.mNativePath), true) }
            effect?.let { backdrop ->
                RenderEffectNatives.withFilter(backdrop.nativeInstance) { filter ->
                    if (filter != null) target.saveLayer(SkCanvas.SaveLayerRec(backdrop = filter))
                }
            }
            target.drawPicture(content)
        } finally {
            target.restoreToCount(count)
        }
    }
}
