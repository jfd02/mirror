package android.content

import android.app.UiModeManager
import android.app.NotificationManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.content.res.TypedArray
import android.os.Looper
import android.os.Environment
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.InputMethodManager
import java.io.File
import kotlin.reflect.KClass
import mirror.live.AppResources

/** Enough of Context for UI code that reads resources or fires intents (which only log here). */
open class Context(private val locale: String = "", private val night: Boolean = false) {
    internal var previewConfiguration: Configuration? = null
    open val resources: Resources by lazy { Resources(locale, night) { previewConfiguration } }
    open val assets by lazy { android.content.res.AssetManager() }
    open val theme: Resources.Theme by lazy { resources.newTheme() }
    open val contentResolver: ContentResolver by lazy { ContentResolver() }
    private val inspectionView by lazy { View(this, isInEditMode = true) }
    private val appView by lazy { View(this) }
    private val inputMethodManager by lazy { InputMethodManager() }
    private val accessibilityManager by lazy { AccessibilityManager() }
    private val uiModeManager by lazy { UiModeManager() }
    private val notificationManager by lazy { NotificationManager(this) }
    private val preferences = mutableMapOf<String, SharedPreferences>()

    open val applicationContext: Context get() = this
    open val mainLooper: Looper get() = Looper.getMainLooper()
    open val packageName: String get() = AppResources.applicationId() ?: "mirror.live"
    open val applicationInfo: ApplicationInfo by lazy { ApplicationInfo(packageName) }
    open val packageManager by lazy { PackageManager(this) }
    open val filesDir: File get() = File("/data/data/$packageName/files")
    open val cacheDir: File get() = File("/data/data/$packageName/cache").apply { mkdirs() }
    open fun getExternalFilesDir(type: String?): File =
        File(File(Environment.getExternalStorageDirectory(), "Android/data/$packageName/files"), type.orEmpty()).apply { mkdirs() }
    open val externalCacheDir: File get() =
        File(Environment.getExternalStorageDirectory(), "Android/data/$packageName/cache").apply { mkdirs() }
    open val externalMediaDirs: Array<File> get() =
        arrayOf(File(Environment.getExternalStorageDirectory(), "Android/media/$packageName").apply { mkdirs() })
    internal var isHardwareAccelerated = false
    internal var previewHapticFeedback: ((Int) -> Unit)? = null

    internal fun hostView(inspection: Boolean): View = if (inspection) inspectionView else appView

    open fun getSystemService(name: String): Any? = when (name) {
        ACCESSIBILITY_SERVICE -> accessibilityManager
        UI_MODE_SERVICE -> uiModeManager
        NOTIFICATION_SERVICE -> notificationManager
        INPUT_METHOD_SERVICE -> inputMethodManager
        else -> null
    }

    fun <T : Any> getSystemService(serviceClass: KClass<T>): T? {
        val name = when (serviceClass) {
            AccessibilityManager::class -> ACCESSIBILITY_SERVICE
            InputMethodManager::class -> INPUT_METHOD_SERVICE
            UiModeManager::class -> UI_MODE_SERVICE
            NotificationManager::class -> NOTIFICATION_SERVICE
            else -> return null
        }
        @Suppress("UNCHECKED_CAST")
        return getSystemService(name) as T?
    }

    open fun checkSelfPermission(permission: String): Int = PackageManager.PERMISSION_DENIED

    open fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
        val app = applicationContext
        return if (app === this) preferences.getOrPut(name) { SharedPreferences() }
        else app.getSharedPreferences(name, mode)
    }

    fun getString(id: Int): String = resources.getString(id)
    fun getString(id: Int, vararg formatArgs: Any?): String = resources.getString(id, *formatArgs)
    fun getText(id: Int): CharSequence = resources.getText(id)
    fun getColor(id: Int): Int = resources.getColor(id)
    fun obtainStyledAttributes(attrs: IntArray): TypedArray = theme.obtainStyledAttributes(attrs)
    fun obtainStyledAttributes(resId: Int, attrs: IntArray): TypedArray = theme.obtainStyledAttributes(resId, attrs)
    fun obtainStyledAttributes(set: android.util.AttributeSet?, attrs: IntArray): TypedArray =
        theme.obtainStyledAttributes(set, attrs, 0, 0)
    fun obtainStyledAttributes(set: android.util.AttributeSet?, attrs: IntArray, defStyleAttr: Int, defStyleRes: Int): TypedArray =
        theme.obtainStyledAttributes(set, attrs, defStyleAttr, defStyleRes)
    open fun setTheme(resId: Int) = theme.applyStyle(resId, force = true)
    open fun startActivity(intent: Intent) = println("startActivity: $intent")
    open fun startActivity(intent: Intent, options: Any?) = startActivity(intent)
    open fun sendBroadcast(intent: Intent) = println("sendBroadcast: $intent")

    companion object {
        const val MODE_PRIVATE = 0
        const val INPUT_METHOD_SERVICE = "input_method"
        const val ACCESSIBILITY_SERVICE = "accessibility"
        const val UI_MODE_SERVICE = "uimode"
        const val NOTIFICATION_SERVICE = "notification"
    }
}

open class ContextWrapper(val baseContext: Context) : Context() {
    override val resources get() = baseContext.resources
    override val packageName get() = baseContext.packageName
    override val filesDir get() = baseContext.filesDir
    override val cacheDir get() = baseContext.cacheDir
    override fun getExternalFilesDir(type: String?) = baseContext.getExternalFilesDir(type)
    override val externalCacheDir get() = baseContext.externalCacheDir
    override val externalMediaDirs get() = baseContext.externalMediaDirs
    override val packageManager get() = baseContext.packageManager
    override fun checkSelfPermission(permission: String) = baseContext.checkSelfPermission(permission)
    override fun getSystemService(name: String) = baseContext.getSystemService(name)
}
