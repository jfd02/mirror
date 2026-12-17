package mirror.compat

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.decodeToImageBitmap as decodeImageBytes
import kotlin.io.encoding.Base64

fun ByteArray.decodeToImageBitmap(): ImageBitmap {
    val imageDataPrefix = "data:image/"
    if (size < imageDataPrefix.length || imageDataPrefix.indices.any { this[it] != imageDataPrefix[it].code.toByte() }) {
        return decodeImageBytes()
    }
    val url = decodeToString()
    val header = url.substringBefore(',')
    require(header.endsWith(";base64") && ',' in url) { "Expected a base64-encoded image data URL" }
    return Base64.decode(url.substringAfter(',')).decodeImageBytes()
}
