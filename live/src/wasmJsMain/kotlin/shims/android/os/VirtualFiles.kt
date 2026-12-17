package android.os

object VirtualFiles {
    private val files = mutableMapOf<String, ByteArray>()
    private val directories = mutableSetOf("/")

    fun put(path: String, bytes: ByteArray) {
        files[normalize(path)] = bytes.copyOf()
    }

    fun read(path: String): ByteArray? = files[normalize(path)]?.copyOf()

    fun exists(path: String): Boolean = normalize(path) in files

    fun isDirectory(path: String): Boolean = normalize(path) in directories || list(path).isNotEmpty()

    fun addDirectory(path: String): Boolean {
        val key = normalize(path)
        if (key in files || isDirectory(key)) return false
        return directories.add(key)
    }

    fun delete(path: String): Boolean {
        val key = normalize(path)
        return files.remove(key) != null || (key != "/" && list(key).isEmpty() && directories.remove(key))
    }

    fun list(dir: String): List<String> {
        val path = normalize(dir)
        val prefix = if (path.isEmpty() || path == "/") path else "$path/"
        return (files.keys.asSequence() + directories.asSequence())
            .filter { it.startsWith(prefix) && it != prefix }
            .map { it.removePrefix(prefix).substringBefore('/') }
            .distinct()
            .sorted()
            .toList()
    }

    internal fun normalize(path: String): String {
        val absolute = path.startsWith('/')
        val parts = mutableListOf<String>()
        for (part in path.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> when {
                    parts.isNotEmpty() && parts.last() != ".." -> parts.removeAt(parts.lastIndex)
                    !absolute -> parts.add(part)
                }
                else -> parts.add(part)
            }
        }
        return if (absolute) "/" + parts.joinToString("/") else parts.joinToString("/")
    }
}
