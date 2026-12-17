package mirror.graphics

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region

/** The same calls run in Robolectric NATIVE graphics and in the browser. */
object GraphicsFixtures {
    fun run(
        canvas: () -> Canvas,
        saveWithFlags: (Canvas, Int) -> Int,
        interpolatePath: (Path, Path, Float, Path) -> Pair<Boolean, Boolean>,
    ): Map<String, String> = buildMap {
        fun record(name: String, vararg values: Any) {
            put(name, values.joinToString(",") { value ->
                when (value) {
                    is FloatArray -> value.joinToString(",")
                    is Rect -> "${value.left},${value.top},${value.right},${value.bottom}"
                    is RectF -> "${value.left},${value.top},${value.right},${value.bottom}"
                    is Matrix -> FloatArray(9).also { value.getValues(it) }.joinToString(",")
                    else -> value.toString()
                }
            })
        }

        val matrix = Matrix()
        record("matrix.identity", matrix.isIdentity, matrix.isAffine, matrix.rectStaysRect(), matrix)
        matrix.setScale(2f, 3f, 12f, -4f)
        matrix.preRotate(90f)
        matrix.postTranslate(3f, -5f)
        matrix.preSkew(0.25f, -0.5f)
        val pts = floatArrayOf(5f, -3f, 2f, 11f, -8f, 0f)
        val mapped = pts.copyOf()
        matrix.mapPoints(mapped)
        val vectors = pts.copyOf()
        matrix.mapVectors(vectors)
        val inverse = Matrix()
        val invertible = matrix.invert(inverse)
        inverse.mapPoints(mapped)
        record("matrix.concat", matrix, vectors, invertible, mapped, matrix.mapRadius(9f))
        val srcRect = RectF(2f, 4f, 8f, 10f)
        for (fit in Matrix.ScaleToFit.entries) {
            val dstRect = RectF()
            val valid = matrix.setRectToRect(srcRect, RectF(10f, -4f, 34f, 8f), fit)
            val staysRect = matrix.mapRect(dstRect, srcRect)
            record("matrix.rect.${fit.name}", valid, staysRect, dstRect, matrix)
        }
        val src = floatArrayOf(0f, 0f, 32f, 0f, 32f, 24f, 0f, 24f)
        val dst = floatArrayOf(2f, 7f, 34f, 9f, 26f, 25f, 8f, 24f)
        for (count in 0..4) {
            val success = matrix.setPolyToPoly(src, 0, dst, 0, count)
            val output = src.copyOf()
            matrix.mapPoints(output)
            record("matrix.poly.$count", success, matrix.isAffine, output)
        }
        record("matrix.poly.degenerate", matrix.setPolyToPoly(FloatArray(8), 0, dst, 0, 4), matrix)
        matrix.setScale(0f, 2f)
        record("matrix.inverse.singular", matrix.invert(inverse), inverse)

        val a = Path().apply { addRect(0f, 0f, 32f, 24f, Path.Direction.CW) }
        val b = Path().apply { addRect(8f, 4f, 44f, 18f, Path.Direction.CW) }
        for (op in Path.Op.entries) {
            val result = Path(a)
            val success = result.op(result, b, op)
            val bounds = RectF()
            result.computeBounds(bounds, true)
            val box = RectF()
            val rectangular = result.isRect(box)
            record("path.op.${op.name}", success, result.isEmpty, bounds, rectangular, box, result.fillType)
        }
        val transformed = Path()
        matrix.setRotate(90f, 2f, 3f)
        a.transform(matrix, transformed)
        a.transform(matrix, null)
        record("path.transform", a.approximate(0.5f), transformed.approximate(0.5f))
        val curve = Path().apply {
            moveTo(2f, 3f)
            quadTo(30f, -9f, 14f, 14f)
            cubicTo(24f, 24f, 4f, -3f, 21f, 19f)
            moveTo(4f, 0f)
            lineTo(8f, 4f)
            close()
        }
        record("path.approximate", curve.approximate(0.4f))
        val rounded = Path().apply {
            addRoundRect(0f, 0f, 30f, 20f, floatArrayOf(2f, 4f, 1f, 3f, 5f, 6f, 3f, 2f), Path.Direction.CCW)
        }
        record("path.roundRect", rounded.approximate(0.5f))
        val start = Path().apply { moveTo(0f, 0f); lineTo(20f, 20f) }
        val end = Path().apply { moveTo(2f, 4f); lineTo(40f, 10f) }
        val (interpolatable, interpolated) = interpolatePath(start, end, 0.25f, transformed)
        record("path.interpolate", interpolatable, interpolated, transformed.approximate(0.5f))

        val ra = Region(-10, -8, 24, 30)
        val rb = Region(-4, -11, 33, 15)
        for (op in Region.Op.entries) {
            val result = Region()
            val success = result.op(ra, rb, op)
            record("region.op.${op.name}", success, result.bounds, result.isRect(), result.isComplex(),
                result.contains(-6, 10), result.contains(10, 14), result.contains(25, 12),
                result.quickContains(0, 0, 8, 8), result.quickReject(30, 16, 40, 25), result)
        }
        val region = Region()
        region.setPath(rounded, ra)
        val boundary = region.boundaryPath
        val bounds = RectF()
        boundary.computeBounds(bounds, true)
        val moved = Region()
        region.translate(7, -4, moved)
        record("region.path", region.bounds, bounds, region == Region(region), moved.bounds, moved == region)

        val target = canvas()
        val clip = Rect()
        fun state(label: String) {
            val ctm = Matrix()
            target.getMatrix(ctm)
            record(label, target.width, target.height, target.saveCount, target.getClipBounds(clip), clip, ctm)
        }
        state("canvas.initial")
        val full = target.save()
        target.translate(5f, -3f)
        target.clipRect(10f, 10f, 85f, 58f)
        state("canvas.full.inside")
        target.restoreToCount(full)
        state("canvas.full.restored")
        for (flags in 0..3) {
            val parent = target.save()
            val count = saveWithFlags(target, flags)
            target.translate(4.25f, 2.5f)
            target.clipRect(5f, 6f, 60f, 48f)
            val child = saveWithFlags(target, 1)
            target.translate(5f, 3f)
            target.clipOutRect(30f, 4f, 72f, 50f)
            target.restoreToCount(child)
            target.restoreToCount(count)
            state("canvas.partial.$flags")
            target.restoreToCount(parent)
        }
        val layer = target.saveLayerAlpha(4f, 6f, 67f, 61f, 128)
        target.scale(1.5f, 2.25f)
        target.clipPath(rounded)
        state("canvas.layer")
        record("canvas.reject", target.quickReject(RectF(-10f, -10f, -1f, -1f)), target.quickReject(rounded))
        target.restoreToCount(layer)
        state("canvas.layer.restored")
    }
}
