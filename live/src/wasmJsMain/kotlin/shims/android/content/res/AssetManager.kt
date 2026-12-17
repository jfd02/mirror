package android.content.res

import java.io.FileDescriptor

class AssetManager {
    // A browser resource cannot be opened as an uncompressed Android file descriptor.
    fun openFd(fileName: String): AssetFileDescriptor = throw UnsupportedOperationException(fileName)
}

class AssetFileDescriptor internal constructor(
    val fileDescriptor: FileDescriptor,
    val startOffset: Long,
    val length: Long,
) : AutoCloseable {
    override fun close() {}
}
