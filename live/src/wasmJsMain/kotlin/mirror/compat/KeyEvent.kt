package mirror.compat

import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.utf16CodePoint

val KeyEvent.androidUnicodeChar: Int get() = utf16CodePoint

typealias Character = java.lang.Character
