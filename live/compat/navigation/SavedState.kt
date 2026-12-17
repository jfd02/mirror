package mirror.compat

import androidx.savedstate.SavedState
import androidx.savedstate.read

// android.os.Bundle getters on the multiplatform SavedState (Bundle returns defaults where the reader throws).

fun SavedState.getLong(key: String, defaultValue: Long = 0L): Long = read { getLongOrNull(key) ?: defaultValue }
fun SavedState.getInt(key: String, defaultValue: Int = 0): Int = read { getIntOrNull(key) ?: defaultValue }
fun SavedState.getBoolean(key: String, defaultValue: Boolean = false): Boolean = read { getBooleanOrNull(key) ?: defaultValue }
fun SavedState.getString(key: String): String? = read { getStringOrNull(key) }
fun SavedState.getString(key: String, defaultValue: String): String = read { getStringOrNull(key) ?: defaultValue }
fun SavedState.containsKey(key: String): Boolean = read { contains(key) }
