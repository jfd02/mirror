package android.provider

object MediaStore {
    const val ACTION_IMAGE_CAPTURE = "android.media.action.IMAGE_CAPTURE"
    const val EXTRA_OUTPUT = "output"
    const val ACTION_PICK_IMAGES = "android.provider.action.PICK_IMAGES"
    const val EXTRA_PICK_IMAGES_MAX = "android.provider.extra.PICK_IMAGES_MAX"
    const val EXTRA_PICK_IMAGES_IN_ORDER = "android.provider.extra.PICK_IMAGES_IN_ORDER"
    const val EXTRA_PICK_IMAGES_LAUNCH_TAB = "android.provider.extra.PICK_IMAGES_LAUNCH_TAB"
    const val EXTRA_PICK_IMAGES_ACCENT_COLOR = "android.provider.extra.PICK_IMAGES_ACCENT_COLOR"
    const val PICK_IMAGES_TAB_ALBUMS = 0
    const val PICK_IMAGES_TAB_IMAGES = 1

    fun getPickImagesMaxLimit(): Int = 100
}
