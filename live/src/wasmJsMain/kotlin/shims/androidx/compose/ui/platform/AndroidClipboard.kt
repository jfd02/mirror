package androidx.compose.ui.platform

import android.content.ClipData

/** Convert Android plain-text clip items to the browser clipboard's plain-text entry. */
fun ClipData.toClipEntry(): ClipEntry =
    ClipEntry.withPlainText((0 until itemCount).mapNotNull { getItemAt(it).text }.joinToString("\n"))

// Android exposes this as a constructor. The browser entry stores plain text.
fun ClipEntry(clipData: ClipData): ClipEntry = clipData.toClipEntry()
