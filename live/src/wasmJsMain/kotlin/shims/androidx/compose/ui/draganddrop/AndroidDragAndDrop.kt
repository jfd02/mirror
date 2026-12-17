package androidx.compose.ui.draganddrop

import android.content.ClipData
import android.content.ClipDescription
import org.w3c.dom.DataTransfer

fun DragAndDropTransferData(clipData: ClipData, flags: Int = 0): DragAndDropTransferData {
    val transfer = createDataTransfer()
    if (clipData.itemCount > 0) {
        transfer.setData(ClipDescription.MIMETYPE_TEXT_PLAIN, clipData.getItemAt(0).text?.toString().orEmpty())
    }
    transfer.effectAllowed = "copy"
    return DragAndDropTransferData(transfer)
}

class AndroidDragEvent internal constructor(val clipData: ClipData)

fun DragAndDropEvent.toAndroidDragEvent(): AndroidDragEvent {
    val data = transferData?.domDataTransferOrNull
    val label = ClipDescription(null)
    val items = if (data != null && ClipDescription.MIMETYPE_TEXT_PLAIN in mimeTypes()) {
        listOf(ClipData.Item(data.getData(ClipDescription.MIMETYPE_TEXT_PLAIN)))
    } else emptyList()
    return AndroidDragEvent(ClipData(label, items))
}

fun DragAndDropEvent.mimeTypes(): List<String> {
    val data = transferData?.domDataTransferOrNull ?: return emptyList()
    return (0 until mimeTypeCount(data)).map { mimeTypeAt(data, it) }
}

private fun createDataTransfer(): DataTransfer = js("new DataTransfer()")
private fun mimeTypeCount(data: DataTransfer): Int = js("data.types.length")
private fun mimeTypeAt(data: DataTransfer, index: Int): String = js("data.types[index]")
