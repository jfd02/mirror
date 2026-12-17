package androidx.activity.result.contract

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.result.ActivityResult
import androidx.activity.result.PickVisualMediaRequest

class ActivityResultContracts private constructor() {
    class StartActivityForResult : ActivityResultContract<Intent, ActivityResult>() {
        override fun createIntent(context: Context, input: Intent): Intent = input
        override fun parseResult(resultCode: Int, intent: Intent?) = ActivityResult(resultCode, intent)

        companion object {
            const val EXTRA_ACTIVITY_OPTIONS_BUNDLE = "androidx.activity.result.contract.extra.ACTIVITY_OPTIONS_BUNDLE"
        }
    }

    open class TakePicture : ActivityResultContract<Uri, Boolean>() {
        override fun createIntent(context: Context, input: Uri): Intent =
            Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, input)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)

        final override fun parseResult(resultCode: Int, intent: Intent?): Boolean = resultCode == Activity.RESULT_OK
    }

    open class PickVisualMedia : ActivityResultContract<PickVisualMediaRequest, Uri?>() {
        sealed interface VisualMediaType
        object ImageAndVideo : VisualMediaType
        object ImageOnly : VisualMediaType
        object VideoOnly : VisualMediaType
        class SingleMimeType(val mimeType: String) : VisualMediaType

        sealed class DefaultTab(val value: Int) {
            object PhotosTab : DefaultTab(MediaStore.PICK_IMAGES_TAB_IMAGES)
            object AlbumsTab : DefaultTab(MediaStore.PICK_IMAGES_TAB_ALBUMS)
        }

        override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent = pickerIntent(input)

        final override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            if (resultCode == Activity.RESULT_OK) intent?.pickerUris()?.firstOrNull() else null

        companion object {
            fun isPhotoPickerAvailable(): Boolean = true
            fun isPhotoPickerAvailable(context: Context): Boolean = isPhotoPickerAvailable()
        }
    }

    open class PickMultipleVisualMedia(private val maxItems: Int = MediaStore.getPickImagesMaxLimit()) :
        ActivityResultContract<PickVisualMediaRequest, List<Uri>>() {

        init { require(maxItems > 1) { "Max items must be higher than 1" } }

        override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent {
            val limit = minOf(maxItems, input.maxItems)
            require(limit in 2..MediaStore.getPickImagesMaxLimit()) {
                "Max items must be greater than 1 and lesser than or equal to MediaStore.getPickImagesMaxLimit()"
            }
            return pickerIntent(input).putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, limit)
                .putExtra(MediaStore.EXTRA_PICK_IMAGES_IN_ORDER, input.isOrderedSelection)
        }

        final override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> =
            if (resultCode == Activity.RESULT_OK) intent?.pickerUris().orEmpty() else emptyList()
    }

    open class GetContent : ActivityResultContract<String, Uri?>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(input)

        final override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            intent?.data.takeIf { resultCode == Activity.RESULT_OK }
    }

    open class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").putExtra("android.intent.extra.MIME_TYPES", input)

        final override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            intent?.data.takeIf { resultCode == Activity.RESULT_OK }
    }

    open class OpenDocumentTree : ActivityResultContract<Uri?, Uri?>() {
        override fun createIntent(context: Context, input: Uri?): Intent =
            Intent("android.intent.action.OPEN_DOCUMENT_TREE").putExtra("android.provider.extra.INITIAL_URI", input)

        final override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            intent?.data.takeIf { resultCode == Activity.RESULT_OK }
    }

    open class CreateDocument(private val mimeType: String = "*/*") : ActivityResultContract<String, Uri?>() {
        override fun createIntent(context: Context, input: String): Intent =
            Intent("android.intent.action.CREATE_DOCUMENT").setType(mimeType).putExtra(Intent.EXTRA_TITLE, input)

        final override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
            intent?.data.takeIf { resultCode == Activity.RESULT_OK }
    }

    class RequestPermission : ActivityResultContract<String, Boolean>() {
        override fun createIntent(context: Context, input: String): Intent =
            RequestMultiplePermissions().createIntent(context, arrayOf(input))

        override fun parseResult(resultCode: Int, intent: Intent?): Boolean =
            resultCode == Activity.RESULT_OK && intent?.getIntArrayExtra(RequestMultiplePermissions.EXTRA_PERMISSION_GRANT_RESULTS)
                ?.any { it == PackageManager.PERMISSION_GRANTED } == true

        override fun getSynchronousResult(context: Context, input: String): SynchronousResult<Boolean>? =
            if (context.checkSelfPermission(input) == PackageManager.PERMISSION_GRANTED) SynchronousResult(true) else null
    }

    class RequestMultiplePermissions : ActivityResultContract<Array<String>, Map<String, Boolean>>() {
        override fun createIntent(context: Context, input: Array<String>): Intent =
            Intent(ACTION_REQUEST_PERMISSIONS).putExtra(EXTRA_PERMISSIONS, input)

        override fun parseResult(resultCode: Int, intent: Intent?): Map<String, Boolean> {
            if (resultCode != Activity.RESULT_OK || intent == null) return emptyMap()
            val permissions = intent.getStringArrayExtra(EXTRA_PERMISSIONS) ?: return emptyMap()
            val results = intent.getIntArrayExtra(EXTRA_PERMISSION_GRANT_RESULTS) ?: return emptyMap()
            return permissions.zip(results.asList()) { permission, result -> permission to (result == 0) }.toMap()
        }

        companion object {
            const val ACTION_REQUEST_PERMISSIONS = "androidx.activity.result.contract.action.REQUEST_PERMISSIONS"
            const val EXTRA_PERMISSIONS = "androidx.activity.result.contract.extra.PERMISSIONS"
            const val EXTRA_PERMISSION_GRANT_RESULTS = "androidx.activity.result.contract.extra.PERMISSION_GRANT_RESULTS"
        }
    }
}

private fun pickerIntent(input: PickVisualMediaRequest): Intent = Intent(MediaStore.ACTION_PICK_IMAGES).apply {
    type = when (val media = input.mediaType) {
        ActivityResultContracts.PickVisualMedia.ImageOnly -> "image/*"
        ActivityResultContracts.PickVisualMedia.VideoOnly -> "video/*"
        ActivityResultContracts.PickVisualMedia.ImageAndVideo -> null
        is ActivityResultContracts.PickVisualMedia.SingleMimeType -> media.mimeType
    }
    putExtra(MediaStore.EXTRA_PICK_IMAGES_LAUNCH_TAB, input.defaultTab.value)
    if (input.isCustomAccentColorApplied) putExtra(MediaStore.EXTRA_PICK_IMAGES_ACCENT_COLOR, input.accentColor)
}

private fun Intent.pickerUris(): List<Uri> = buildSet {
    data?.let(::add)
    clipData?.let { clip ->
        for (i in 0 until clip.itemCount) clip.getItemAt(i).uri?.let(::add)
    }
}.toList()
