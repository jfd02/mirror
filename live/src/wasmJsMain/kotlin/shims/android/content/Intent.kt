package android.content

import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import kotlin.reflect.KClass

/** Intents as plain data. Previews can build them; starting one only logs, since there is nothing to launch. */
class Intent(var action: String? = null, var data: Uri? = null) {
    var type: String? = null
    var flags: Int = 0
    var `package`: String? = null
    var component: ComponentName? = null
    var clipData: ClipData? = null
    val categories: MutableSet<String> = mutableSetOf()
    private var extraValues: Bundle? = null
    val extras: Bundle? get() = extraValues?.let(::Bundle)

    constructor(other: Intent) : this(other.action, other.data) {
        type = other.type
        flags = other.flags
        `package` = other.`package`
        component = other.component
        clipData = other.clipData
        categories.addAll(other.categories)
        extraValues = other.extras
    }

    constructor(context: Context, componentClass: KClass<*>) : this() {
        component = ComponentName(context.packageName, componentClass.qualifiedName ?: componentClass.simpleName.orEmpty())
    }

    fun setAction(action: String?): Intent = apply { this.action = action }
    fun setData(data: Uri?): Intent = apply { this.data = data }
    fun setType(type: String?): Intent = apply { this.type = type }
    fun setDataAndType(data: Uri?, type: String?): Intent = apply { this.data = data; this.type = type }
    fun setPackage(packageName: String?): Intent = apply { `package` = packageName }
    fun addFlags(flags: Int): Intent = apply { this.flags = this.flags or flags }
    fun setFlags(flags: Int): Intent = apply { this.flags = flags }
    fun addCategory(category: String): Intent = apply { categories += category }
    private fun ensureExtras() = extraValues ?: Bundle().also { extraValues = it }
    fun putExtra(name: String, value: Any?): Intent = apply { ensureExtras().putValue(name, value) }
    fun putExtras(extras: Bundle): Intent = apply { ensureExtras().putAll(extras) }
    fun replaceExtras(extras: Bundle?): Intent = apply { extraValues = extras?.let(::Bundle) }
    fun removeExtra(name: String) { extraValues?.remove(name) }
    fun hasExtra(name: String): Boolean = extraValues?.containsKey(name) ?: false
    fun getStringExtra(name: String): String? = extraValues?.getString(name)
    fun getCharSequenceExtra(name: String): CharSequence? = extraValues?.getCharSequence(name)
    fun getIntExtra(name: String, defaultValue: Int): Int = extraValues?.getInt(name, defaultValue) ?: defaultValue
    fun getLongExtra(name: String, defaultValue: Long): Long = extraValues?.getLong(name, defaultValue) ?: defaultValue
    fun getBooleanExtra(name: String, defaultValue: Boolean): Boolean = extraValues?.getBoolean(name, defaultValue) ?: defaultValue
    fun getBundleExtra(name: String): Bundle? = extraValues?.getBundle(name)
    fun <T : Parcelable> getParcelableExtra(name: String): T? = extraValues?.getParcelable(name)
    fun <T : Parcelable> getParcelableExtra(name: String, clazz: KClass<T>): T? = extraValues?.getParcelable(name, clazz)
    fun getIntArrayExtra(name: String): IntArray? = extraValues?.get(name) as? IntArray

    @Suppress("UNCHECKED_CAST")
    fun getStringArrayExtra(name: String): Array<String>? = extraValues?.get(name) as? Array<String>

    override fun toString(): String = "Intent(action=$action, data=$data, type=$type, component=$component, extras=$extras)"

    companion object {
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val ACTION_VIEW = "android.intent.action.VIEW"
        const val ACTION_SEND = "android.intent.action.SEND"
        const val ACTION_SEND_MULTIPLE = "android.intent.action.SEND_MULTIPLE"
        const val ACTION_SENDTO = "android.intent.action.SENDTO"
        const val ACTION_DIAL = "android.intent.action.DIAL"
        const val ACTION_CHOOSER = "android.intent.action.CHOOSER"
        const val ACTION_OPEN_DOCUMENT = "android.intent.action.OPEN_DOCUMENT"
        const val ACTION_GET_CONTENT = "android.intent.action.GET_CONTENT"
        const val CATEGORY_DEFAULT = "android.intent.category.DEFAULT"
        const val CATEGORY_BROWSABLE = "android.intent.category.BROWSABLE"
        const val CATEGORY_OPENABLE = "android.intent.category.OPENABLE"
        const val EXTRA_TEXT = "android.intent.extra.TEXT"
        const val EXTRA_SUBJECT = "android.intent.extra.SUBJECT"
        const val EXTRA_TITLE = "android.intent.extra.TITLE"
        const val EXTRA_EMAIL = "android.intent.extra.EMAIL"
        const val EXTRA_STREAM = "android.intent.extra.STREAM"
        const val EXTRA_INTENT = "android.intent.extra.INTENT"
        const val FLAG_ACTIVITY_NEW_TASK = 0x10000000
        const val FLAG_ACTIVITY_CLEAR_TOP = 0x04000000
        const val FLAG_ACTIVITY_SINGLE_TOP = 0x20000000
        const val FLAG_ACTIVITY_NEW_DOCUMENT = 0x00080000
        const val FLAG_GRANT_READ_URI_PERMISSION = 0x00000001
        const val FLAG_GRANT_WRITE_URI_PERMISSION = 0x00000002

        fun createChooser(target: Intent, title: CharSequence?): Intent =
            Intent(ACTION_CHOOSER).putExtra(EXTRA_INTENT, target).putExtra(EXTRA_TITLE, title)
    }
}

data class ComponentName(val packageName: String, val className: String)

class ActivityNotFoundException(message: String? = null) : RuntimeException(message)
