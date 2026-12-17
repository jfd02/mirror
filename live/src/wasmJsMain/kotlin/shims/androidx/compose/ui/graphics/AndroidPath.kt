package androidx.compose.ui.graphics

/** Views the same Skia geometry as an Android path, including mutations by Android drawing APIs. */
fun Path.asAndroidPath(): android.graphics.Path = android.graphics.Path(asSkiaPath())
