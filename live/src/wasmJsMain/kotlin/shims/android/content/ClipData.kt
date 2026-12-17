package android.content

import android.os.PersistableBundle
import android.net.Uri

class ClipDescription internal constructor(val label: CharSequence?) {
    var extras: PersistableBundle? = null

    companion object {
        const val MIMETYPE_TEXT_PLAIN = "text/plain"
        const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
    }
}

class ClipData internal constructor(val description: ClipDescription, items: List<Item>) {
    private val items = items.toMutableList()
    constructor(label: CharSequence?, mimeTypes: Array<String>, item: Item) : this(ClipDescription(label), listOf(item))

    class Item private constructor(val text: CharSequence?, val uri: Uri?) {
        constructor(text: CharSequence?) : this(text, null)
        constructor(uri: Uri) : this(null, uri)
    }

    val itemCount: Int get() = items.size
    fun getItemAt(index: Int): Item = items[index]
    fun addItem(item: Item) { items += item }

    companion object {
        fun newPlainText(label: CharSequence?, text: CharSequence?): ClipData =
            ClipData(ClipDescription(label), listOf(Item(text)))

        fun newRawUri(label: CharSequence?, uri: Uri): ClipData =
            ClipData(ClipDescription(label), listOf(Item(uri)))
    }
}
