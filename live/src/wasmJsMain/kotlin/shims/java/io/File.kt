package java.io

import android.net.Uri
import android.os.VirtualFiles
import java.net.URI

class File(path: String) {
    val path: String = (if (path.startsWith('/')) "/" else "") +
        path.split('/').filter { it.isNotEmpty() }.joinToString("/")

    constructor(parent: String?, child: String) : this(when {
        parent == null || child.isEmpty() && parent.isEmpty() -> child
        parent.isEmpty() -> "/$child"
        child.isEmpty() -> parent
        else -> "${parent.trimEnd('/')}/${child.trimStart('/')}"
    })

    constructor(parent: File?, child: String) : this(parent?.path, child)

    val name: String get() = path.substringAfterLast('/')
    val parent: String?
        get() = when (val separator = path.lastIndexOf('/')) {
            -1 -> null
            0 -> if (path == "/") null else "/"
            else -> path.substring(0, separator)
        }
    val parentFile: File? get() = parent?.let(::File)
    val absolutePath: String get() = if (path.startsWith('/')) path else "/$path"
    val canonicalPath: String get() = VirtualFiles.normalize(absolutePath)
    val canonicalFile: File get() = File(canonicalPath)
    val isFile: Boolean get() = VirtualFiles.exists(canonicalPath)
    val isDirectory: Boolean get() = VirtualFiles.isDirectory(canonicalPath)
    fun exists(): Boolean = isFile || isDirectory

    fun mkdir(): Boolean {
        if (canonicalFile.parentFile?.isDirectory != true) return false
        return VirtualFiles.addDirectory(canonicalPath)
    }

    fun mkdirs(): Boolean {
        if (exists()) return false
        val parent = canonicalFile.parentFile ?: return false
        if (!parent.isDirectory && !parent.mkdirs()) return false
        return mkdir()
    }

    fun createNewFile(): Boolean {
        if (exists()) return false
        if (canonicalFile.parentFile?.isDirectory != true) throw IOException("No parent directory for $this")
        VirtualFiles.put(canonicalPath, ByteArray(0))
        return true
    }

    fun delete(): Boolean = VirtualFiles.delete(canonicalPath)

    fun list(): Array<String>? = if (isDirectory) VirtualFiles.list(canonicalPath).toTypedArray() else null

    fun listFiles(): Array<File>? = list()?.map { File(this, it) }?.toTypedArray()

    fun readBytes(): ByteArray = FileInputStream(this).use { it.readAllBytes() }

    fun writeBytes(bytes: ByteArray) = FileOutputStream(this).use { it.write(bytes) }
    fun resolve(relative: String): File = if (relative.startsWith('/')) File(relative) else File(this, relative)

    fun toURI(): URI {
        val absolute = "/" + path.trimStart('/')
        val uriPath = if (absolute != "/" && isDirectory) "$absolute/" else absolute
        return URI(Uri.Builder().scheme("file").path(uriPath).build().toString())
    }

    override fun toString(): String = path
    override fun equals(other: Any?): Boolean = other is File && other.path == path
    override fun hashCode(): Int = path.hashCode()
}

open class IOException(message: String? = null) : Exception(message)

class FileNotFoundException(message: String? = null) : IOException(message)
