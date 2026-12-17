package android.view

import android.content.Context
import android.content.Intent
import android.content.res.Configuration

/** Layers a view theme over the base preview context without changing its resources. */
open class ContextThemeWrapper(val baseContext: Context, private val themeResId: Int) : Context() {
    init {
        isHardwareAccelerated = baseContext.isHardwareAccelerated
    }

    private var overrideConfiguration: Configuration? = null
    private val themedResources = lazy {
        val base = baseContext.resources
        overrideConfiguration?.let(base::withConfiguration) ?: base
    }
    override val resources get() = themedResources.value
    override val applicationContext get() = baseContext.applicationContext
    override val contentResolver get() = baseContext.contentResolver
    override val packageName get() = baseContext.packageName
    override val filesDir get() = baseContext.filesDir
    override val theme by lazy {
        resources.newTheme().apply {
            setTo(baseContext.theme)
            applyStyle(themeResId, force = true)
        }
    }

    fun applyOverrideConfiguration(configuration: Configuration) {
        check(!themedResources.isInitialized()) { "Resources have already been accessed" }
        check(overrideConfiguration == null) { "An override configuration has already been set" }
        overrideConfiguration = Configuration(configuration)
    }

    override fun getSystemService(name: String): Any? = baseContext.getSystemService(name)
    override fun startActivity(intent: Intent) = baseContext.startActivity(intent)
    override fun startActivity(intent: Intent, options: Any?) = baseContext.startActivity(intent, options)
    override fun sendBroadcast(intent: Intent) = baseContext.sendBroadcast(intent)
}
