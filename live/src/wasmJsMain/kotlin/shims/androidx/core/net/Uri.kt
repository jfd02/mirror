package androidx.core.net

import android.net.Uri
import java.io.File

fun String.toUri(): Uri = Uri.parse(this)
fun File.toUri(): Uri = Uri.Builder().scheme("file").authority("").path("/${path.trimStart('/')}").build()
