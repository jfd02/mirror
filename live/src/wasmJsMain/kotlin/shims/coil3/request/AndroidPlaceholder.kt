package coil3.request

import coil3.Extras
import coil3.asImage
import mirror.live.drawableBitmap

// Coil Android resolves resource IDs when it starts the request. On Wasm that
// boundary is suspendable, since the drawable may still need to be fetched.
private val placeholderId = Extras.Key(0)

fun ImageRequest.Builder.placeholder(drawableResId: Int) = apply {
    extras[placeholderId] = drawableResId
}

internal suspend fun ImageRequest.resolvePlaceholder(night: Boolean): ImageRequest {
    val id = extras[placeholderId] ?: return this
    if (id == 0 || defined.placeholderFactory != null) return this
    val bitmap = drawableBitmap(id, night) ?: return this
    return newBuilder().placeholder(bitmap.asImage()).build()
}
