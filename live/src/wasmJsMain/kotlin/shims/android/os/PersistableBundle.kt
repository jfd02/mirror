package android.os

class PersistableBundle(capacity: Int = 0) {
    private val values = HashMap<String, Boolean>(capacity)

    fun putBoolean(key: String, value: Boolean) {
        values[key] = value
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean = values[key] ?: defaultValue
}
