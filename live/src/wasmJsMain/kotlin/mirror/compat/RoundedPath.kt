package mirror.compat

import android.graphics.Path as FrameworkPath
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath

fun Path.addAndroidRoundRect(roundRect: RoundRect, direction: Path.Direction = Path.Direction.CounterClockwise) {
    val radii = with(roundRect) {
        floatArrayOf(
            topLeftCornerRadius.x, topLeftCornerRadius.y,
            topRightCornerRadius.x, topRightCornerRadius.y,
            bottomRightCornerRadius.x, bottomRightCornerRadius.y,
            bottomLeftCornerRadius.x, bottomLeftCornerRadius.y,
        )
    }
    val winding = when (direction) {
        Path.Direction.Clockwise -> FrameworkPath.Direction.CW
        Path.Direction.CounterClockwise -> FrameworkPath.Direction.CCW
    }
    // The Android path starts at a different corner. Dash and path measurement expose that order.
    asAndroidPath().addRoundRect(roundRect.left, roundRect.top, roundRect.right, roundRect.bottom, radii, winding)
}
