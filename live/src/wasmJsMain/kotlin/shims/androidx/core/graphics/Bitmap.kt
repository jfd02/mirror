package androidx.core.graphics

import android.graphics.Bitmap
import android.graphics.BitmapConfig
import android.graphics.Canvas
import android.graphics.createFrameworkBitmap

/** AndroidX core-ktx defaults to mutable, transparent ARGB_8888 pixels. */
fun createBitmap(width: Int, height: Int): Bitmap = createFrameworkBitmap(width, height, BitmapConfig.ARGB_8888)

inline fun Canvas.withSave(block: Canvas.() -> Unit) {
    val count = save()
    try {
        block()
    } finally {
        restoreToCount(count)
    }
}
