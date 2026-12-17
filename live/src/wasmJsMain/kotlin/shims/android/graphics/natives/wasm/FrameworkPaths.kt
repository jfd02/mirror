package android.graphics.natives.wasm

import org.jetbrains.skia.Path
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.use
import org.jetbrains.skiko.InternalSkikoApi

/** Android Path keeps a stable handle while Skia's path builder produces new snapshots. */
internal object FrameworkPaths {
    private val paths = HashMap<Long, Path>()
    private val borrowed = mutableSetOf<Long>()
    private var next = 1L

    fun create(copy: Long = 0): Long {
        val path = if (copy == 0L) Path() else PathBuilder(path(copy)).use { it.detach() }
        return next++.also { paths[it] = path }
    }

    fun borrow(path: Path): Long = next++.also { handle ->
        paths[handle] = path
        borrowed += handle
    }

    fun release(handle: Long) {
        val path = paths.remove(handle)
        if (!borrowed.remove(handle)) path?.close()
    }

    fun path(handle: Long): Path = paths.getValue(handle)

    @OptIn(InternalSkikoApi::class)
    fun pointer(handle: Long): Int = if (handle == 0L) 0 else getPtr(path(handle))

    fun replace(handle: Long, replacement: Path) {
        if (handle in borrowed) {
            // Compose observes this Skia object. Keep its identity and replace its contents.
            path(handle).swap(replacement)
            replacement.close()
        } else {
            paths.put(handle, replacement)?.close()
        }
    }

    fun copy(target: Long, source: Long) = replace(target, PathBuilder(path(source)).use { it.detach() })

    fun update(handle: Long, block: PathBuilder.() -> Unit) {
        val replacement = PathBuilder(path(handle)).use { builder ->
            builder.block()
            builder.detach()
        }
        replace(handle, replacement)
    }
}
