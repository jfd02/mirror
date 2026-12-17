package android.provider

import android.content.ContentResolver
import android.net.Uri

object Settings {
    const val ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS = "android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"
    const val ACTION_APPLICATION_DETAILS_SETTINGS = "android.settings.APPLICATION_DETAILS_SETTINGS"
    const val ACTION_NFC_SETTINGS = "android.settings.NFC_SETTINGS"

    object Secure {
        const val ANDROID_ID = "android_id"

        // Browsers do not expose Android secure settings.
        fun getString(resolver: ContentResolver, name: String): String? = null
    }

    object Global {
        const val ANIMATOR_DURATION_SCALE = "animator_duration_scale"

        fun getFloat(resolver: ContentResolver, name: String, defaultValue: Float): Float =
            if (name == ANIMATOR_DURATION_SCALE) animationScale() else defaultValue

        fun getInt(resolver: ContentResolver, name: String, defaultValue: Int): Int =
            if (name == "reduce_motion") 1 - animationScale().toInt() else defaultValue

        fun getUriFor(name: String): Uri = Uri.parse("content://settings/global/${Uri.encode(name)}")
    }
}

private fun animationScale(): Float =
    js("matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 1")
