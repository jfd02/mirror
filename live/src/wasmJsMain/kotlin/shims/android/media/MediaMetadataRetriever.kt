package android.media

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

/** The preview has no video decoder. As on a device with no matching codec, extraction returns null. */
class MediaMetadataRetriever {
    fun setDataSource(context: Context, uri: Uri) {}
    fun setDataSource(fd: java.io.FileDescriptor, offset: Long, length: Long) {}
    fun getFrameAtTime(timeUs: Long, option: Int): Bitmap? = null
    val frameAtTime: Bitmap? get() = null
    fun release() {}

    companion object { const val OPTION_CLOSEST_SYNC = 2 }
}
