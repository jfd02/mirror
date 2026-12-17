package androidx.compose.ui.graphics

/** Retain the backing framework object. Mutations after construction affect subsequent draws. */
class AndroidPaint(val frameworkPaint: android.graphics.Paint)
