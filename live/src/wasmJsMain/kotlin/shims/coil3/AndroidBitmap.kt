package coil3

import android.graphics.Bitmap as AndroidBitmap

/** Android's default-size conversion returns an Android bitmap rather than the Coil Skia alias. */
fun Image.toBitmap(): AndroidBitmap = AndroidBitmap.wrap(toBitmap(width, height))

fun AndroidBitmap.asImage(shareable: Boolean = true): BitmapImage = skiaBitmap.asImage(shareable)
