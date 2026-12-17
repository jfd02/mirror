package androidx.compose.foundation.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import mirror.live.PreviewIme

val WindowInsets.Companion.isImeVisible: Boolean
    @Composable get() = ime.getBottom(LocalDensity.current) > 0

val WindowInsets.Companion.imeAnimationSource: WindowInsets
    @Composable get() = (LocalPlatformWindowInsets.current as? PreviewIme)?.animationSource ?: ime

val WindowInsets.Companion.imeAnimationTarget: WindowInsets
    @Composable get() = (LocalPlatformWindowInsets.current as? PreviewIme)?.animationTarget ?: ime
