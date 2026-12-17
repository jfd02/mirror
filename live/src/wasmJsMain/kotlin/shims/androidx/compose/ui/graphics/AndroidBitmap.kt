package androidx.compose.ui.graphics

import android.graphics.Bitmap
import org.jetbrains.skia.Bitmap as SkiaBitmap

fun Bitmap.asImageBitmap(): ImageBitmap = skiaBitmap.asComposeImageBitmap()
fun SkiaBitmap.asImageBitmap(): ImageBitmap = asComposeImageBitmap()

fun ImageBitmap.asAndroidBitmap(): Bitmap = try {
    Bitmap.wrap(asSkiaBitmap())
} catch (_: UnsupportedOperationException) {
    throw UnsupportedOperationException("Unable to obtain android.graphics.Bitmap")
}
