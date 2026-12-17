package androidx.activity.result

import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia

class PickVisualMediaRequest private constructor(
    val mediaType: PickVisualMedia.VisualMediaType,
    val maxItems: Int,
    val isOrderedSelection: Boolean,
    val defaultTab: PickVisualMedia.DefaultTab,
    val isCustomAccentColorApplied: Boolean,
    val accentColor: Long,
) {
    class Builder {
        private var mediaType: PickVisualMedia.VisualMediaType = PickVisualMedia.ImageAndVideo
        private var maxItems: Int = MediaStore.getPickImagesMaxLimit()
        private var orderedSelection = false
        private var defaultTab: PickVisualMedia.DefaultTab = PickVisualMedia.DefaultTab.PhotosTab
        private var accentColor: Long? = null

        fun setMediaType(mediaType: PickVisualMedia.VisualMediaType) = apply { this.mediaType = mediaType }
        fun setMaxItems(maxItems: Int) = apply { this.maxItems = maxItems }
        fun setOrderedSelection(isOrderedSelection: Boolean) = apply { orderedSelection = isOrderedSelection }
        fun setDefaultTab(defaultTab: PickVisualMedia.DefaultTab) = apply { this.defaultTab = defaultTab }
        fun setAccentColor(accentColor: Long) = apply { this.accentColor = accentColor }

        fun build(): PickVisualMediaRequest =
            PickVisualMediaRequest(mediaType, maxItems, orderedSelection, defaultTab, accentColor != null, accentColor ?: 0L)
    }
}

fun PickVisualMediaRequest(
    mediaType: PickVisualMedia.VisualMediaType = PickVisualMedia.ImageAndVideo,
    maxItems: Int = MediaStore.getPickImagesMaxLimit(),
    isOrderedSelection: Boolean = false,
    defaultTab: PickVisualMedia.DefaultTab = PickVisualMedia.DefaultTab.PhotosTab,
): PickVisualMediaRequest = PickVisualMediaRequest.Builder()
    .setMediaType(mediaType)
    .setMaxItems(maxItems)
    .setOrderedSelection(isOrderedSelection)
    .setDefaultTab(defaultTab)
    .build()
