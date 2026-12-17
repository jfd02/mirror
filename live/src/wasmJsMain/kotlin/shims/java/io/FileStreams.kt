package java.io

import android.os.VirtualFiles

class FileInputStream(file: File) : InputStream() {
    private val bytes = VirtualFiles.read(file.canonicalPath) ?: throw FileNotFoundException(file.path)
    private var consumed = false
    private var closed = false

    constructor(name: String) : this(File(name))

    override fun readAllBytes(): ByteArray {
        if (closed) throw IOException("Stream closed")
        if (consumed) return ByteArray(0)
        consumed = true
        return bytes.copyOf()
    }

    override fun close() { closed = true }
}

class FileOutputStream(file: File, append: Boolean = false) : OutputStream() {
    private val path = file.canonicalPath
    private var closed = false

    init {
        if (file.isDirectory || file.canonicalFile.parentFile?.isDirectory != true) {
            throw FileNotFoundException(file.path)
        }
        if (!append || !file.isFile) VirtualFiles.put(path, ByteArray(0))
    }

    constructor(name: String, append: Boolean = false) : this(File(name), append)

    override fun write(value: Int) = write(byteArrayOf(value.toByte()))

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        if (closed) throw IOException("Stream closed")
        checkByteRange(bytes, offset, length)
        if (length == 0) return
        val previous = VirtualFiles.read(path) ?: ByteArray(0)
        val combined = previous.copyOf(previous.size + length)
        bytes.copyInto(combined, previous.size, offset, offset + length)
        VirtualFiles.put(path, combined)
    }

    override fun close() { closed = true }
}
