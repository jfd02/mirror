package android.app

import android.content.Context
import android.graphics.Color
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb

class WallpaperColors internal constructor(val primaryColor: Color)

class WallpaperManager private constructor(private val context: Context) {
    fun getWallpaperColors(which: Int): WallpaperColors? = when (which) {
        // The preview uses Android's default system palette in place of a host wallpaper.
        FLAG_SYSTEM -> WallpaperColors(Color.valueOf(dynamicLightColorScheme(context).primary.toArgb()))
        FLAG_LOCK -> null
        else -> throw IllegalArgumentException("Expected a single wallpaper flag")
    }

    companion object {
        const val FLAG_SYSTEM = 1
        const val FLAG_LOCK = 2

        fun getInstance(context: Context): WallpaperManager = WallpaperManager(context)
    }
}
