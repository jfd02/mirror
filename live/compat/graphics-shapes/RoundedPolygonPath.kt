package androidx.graphics.shapes

import android.graphics.Path

fun RoundedPolygon.toPath(path: Path = Path()): Path = cubics.writeTo(path)

fun Morph.toPath(progress: Float, path: Path = Path()): Path = asCubics(progress).writeTo(path)

private fun List<Cubic>.writeTo(path: Path): Path {
    path.rewind()
    val first = firstOrNull() ?: return path
    path.moveTo(first.anchor0X, first.anchor0Y)
    for (cubic in this) {
        path.cubicTo(cubic.control0X, cubic.control0Y, cubic.control1X, cubic.control1Y, cubic.anchor1X, cubic.anchor1Y)
    }
    path.close()
    return path
}
