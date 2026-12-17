package android.os

import kotlin.reflect.KClass

/** In-memory extras for preview code. */
class Bundle() : Parcelable {
    private val values = mutableMapOf<String, Any?>()

    constructor(other: Bundle) : this() {
        putAll(other)
    }

    val isEmpty: Boolean get() = values.isEmpty()

    operator fun get(key: String): Any? = values[key]
    fun containsKey(key: String): Boolean = values.containsKey(key)
    fun keySet(): Set<String> = values.keys.toSet()
    fun size(): Int = values.size
    fun remove(key: String) { values.remove(key) }
    fun clear() = values.clear()
    fun putAll(other: Bundle) { values.putAll(other.values) }
    internal fun putValue(key: String, value: Any?) { values[key] = value }

    fun putString(key: String, value: String?) { values[key] = value }
    fun putCharSequence(key: String, value: CharSequence?) { values[key] = value }
    fun putInt(key: String, value: Int) { values[key] = value }
    fun putLong(key: String, value: Long) { values[key] = value }
    fun putBoolean(key: String, value: Boolean) { values[key] = value }
    fun putFloat(key: String, value: Float) { values[key] = value }
    fun putDouble(key: String, value: Double) { values[key] = value }
    fun putBundle(key: String, value: Bundle?) { values[key] = value }
    fun putParcelable(key: String, value: Parcelable?) { values[key] = value }

    fun getString(key: String, defaultValue: String? = null): String? = values[key] as? String ?: defaultValue
    fun getCharSequence(key: String): CharSequence? = values[key] as? CharSequence
    fun getInt(key: String, defaultValue: Int = 0): Int = values[key] as? Int ?: defaultValue
    fun getLong(key: String, defaultValue: Long = 0L): Long = values[key] as? Long ?: defaultValue
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean = values[key] as? Boolean ?: defaultValue
    fun getFloat(key: String, defaultValue: Float = 0f): Float = values[key] as? Float ?: defaultValue
    fun getDouble(key: String, defaultValue: Double = 0.0): Double = values[key] as? Double ?: defaultValue
    fun getBundle(key: String): Bundle? = values[key] as? Bundle

    @Suppress("UNCHECKED_CAST")
    fun <T : Parcelable> getParcelable(key: String): T? = values[key] as? T

    @Suppress("UNCHECKED_CAST")
    fun <T : Parcelable> getParcelable(key: String, clazz: KClass<T>): T? =
        values[key]?.takeIf(clazz::isInstance) as? T
}
