package android.content

/** Android's typed preferences and atomic editor, backed by the isolated preview's memory. */
class SharedPreferences internal constructor() {
    private val values = mutableMapOf<String?, Any>()
    private val listeners = mutableSetOf<OnSharedPreferenceChangeListener>()

    // Android exposes Map<String, ?> even though its backing map also accepts a null key.
    @Suppress("UNCHECKED_CAST")
    val all: Map<String, *> get() = values.toMap() as Map<String, *>
    fun contains(key: String?): Boolean = key in values
    fun getBoolean(key: String?, defValue: Boolean): Boolean = values[key]?.let { it as Boolean } ?: defValue
    fun getFloat(key: String?, defValue: Float): Float = values[key]?.let { it as Float } ?: defValue
    fun getInt(key: String?, defValue: Int): Int = values[key]?.let { it as Int } ?: defValue
    fun getLong(key: String?, defValue: Long): Long = values[key]?.let { it as Long } ?: defValue
    fun getString(key: String?, defValue: String?): String? = values[key]?.let { it as String } ?: defValue

    @Suppress("UNCHECKED_CAST")
    fun getStringSet(key: String?, defValues: Set<String>?): Set<String>? =
        values[key]?.let { (it as Set<String>).toSet() } ?: defValues

    fun edit(): Editor = Editor()

    fun interface OnSharedPreferenceChangeListener {
        fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?)
    }

    fun registerOnSharedPreferenceChangeListener(listener: OnSharedPreferenceChangeListener) {
        listeners += listener
    }

    fun unregisterOnSharedPreferenceChangeListener(listener: OnSharedPreferenceChangeListener) {
        listeners -= listener
    }

    inner class Editor internal constructor() {
        private val pending = mutableMapOf<String?, Any?>()
        private var clear = false

        fun putBoolean(key: String?, value: Boolean): Editor = put(key, value)
        fun putFloat(key: String?, value: Float): Editor = put(key, value)
        fun putInt(key: String?, value: Int): Editor = put(key, value)
        fun putLong(key: String?, value: Long): Editor = put(key, value)
        fun putString(key: String?, value: String?): Editor = put(key, value)
        fun putStringSet(key: String?, values: Set<String>?): Editor = put(key, values?.toSet())
        fun remove(key: String?): Editor = put(key, null)
        fun clear(): Editor = apply { clear = true }

        private fun put(key: String?, value: Any?): Editor = apply { pending[key] = value }

        fun apply() { commit() }

        fun commit(): Boolean {
            val cleared = clear
            if (cleared) values.clear()
            clear = false
            val changed = mutableListOf<String?>()
            for ((key, value) in pending) {
                if (values[key] == value) continue
                if (value == null) values.remove(key) else values[key] = value
                changed += key
            }
            pending.clear()
            val callbacks = listeners.toList()
            if (cleared) callbacks.forEach { it.onSharedPreferenceChanged(this@SharedPreferences, null) }
            for (key in changed.asReversed()) callbacks.forEach { it.onSharedPreferenceChanged(this@SharedPreferences, key) }
            return true
        }
    }
}
