package androidx.core.content.res

import android.content.res.Resources
import android.view.View
import androidx.compose.ui.unit.LayoutDirection
import mirror.live.drawableBitmap
import org.jetbrains.skia.Bitmap

object ResourcesCompat {
    suspend fun getDrawable(resources: Resources, id: Int, theme: Resources.Theme?): Bitmap? {
        val config = resources.configuration
        val direction = if (config.layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr
        return drawableBitmap(id, config.isNightModeActive, config.densityDpi, direction)
    }
}
