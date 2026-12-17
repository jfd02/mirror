package androidx.core.content

import android.content.Context
import android.net.Uri
import mirror.live.AppResources
import java.io.File

/** Encodes a path under the same configured roots as the Android content URI. */
open class FileProvider {
    constructor()
    constructor(resourceId: Int)

    companion object {
        fun getUriForFile(context: Context, authority: String, file: File): Uri {
            val roots = AppResources.fileProviderRoots(authority)
                ?: throw IllegalArgumentException("Couldn't find meta-data for provider with authority $authority")
            val path = file.canonicalPath
            val configured = linkedMapOf<String, String>()
            for (root in roots) {
                val base = when (root.kind) {
                    "root-path" -> File("/")
                    "files-path" -> context.filesDir
                    "cache-path" -> context.cacheDir
                    "external-path" -> File("/storage/emulated/0")
                    "external-files-path" -> context.getExternalFilesDir(null)
                    "external-cache-path" -> context.externalCacheDir
                    "external-media-path" -> context.externalMediaDirs.firstOrNull() ?: continue
                    else -> continue
                }
                require(root.name.isNotEmpty()) { "Name must not be empty" }
                configured[root.name] = File(base, root.path).canonicalPath
            }
            val best = configured.entries.filter { path.startsWith(it.value.trimEnd('/') + "/") }
                .maxByOrNull { it.value.length }
                ?: throw IllegalArgumentException("Failed to find configured root that contains $path")
            val uri = Uri.Builder().scheme("content").authority(authority).appendPath(best.key)
            path.removePrefix(best.value.trimEnd('/') + "/").split('/').forEach { uri.appendPath(it) }
            return uri.build()
        }

        fun getUriForFile(context: Context, authority: String, file: File, displayName: String): Uri =
            getUriForFile(context, authority, file).buildUpon().appendQueryParameter("displayName", displayName).build()
    }
}
