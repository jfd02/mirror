package androidx.appcompat.app

import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.appcompat.widget.Toolbar
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.os.LocaleListCompat

class AppCompatDelegate private constructor(private val activity: AppCompatActivity) {
    private var toolbarActionBar: ActionBar? = null
    private val windowActionBar by lazy { ActionBar().apply { title = activity.title } }
    private var themeResource = 0
    var localNightMode: Int = MODE_NIGHT_UNSPECIFIED
        set(value) {
            if (field == value) return
            field = value
            applyDayNight()
        }

    private fun hasWindowActionBar(): Boolean {
        val theme = activity.theme
        return !activity.window.hasFeature(Window.FEATURE_NO_TITLE) && theme.booleanAttribute("windowNoTitle") != true &&
            (activity.window.hasFeature(Window.FEATURE_ACTION_BAR) || theme.booleanAttribute("windowActionBar") == true)
    }

    val supportActionBar: ActionBar?
        get() = toolbarActionBar ?: if (hasWindowActionBar()) windowActionBar else null

    fun getSupportActionBar(): ActionBar? = supportActionBar

    fun setSupportActionBar(toolbar: Toolbar?) {
        check(!hasWindowActionBar()) { "This Activity already has an action bar supplied by the window decor." }
        toolbarActionBar = toolbar?.let { ActionBar(it).apply {
            if (title.isNullOrEmpty()) title = activity.title
        } }
    }

    fun setContentView(layoutResId: Int) = activity.window.installContent(null)
    fun setContentView(view: View?) = activity.window.installContentView(view)
    fun setContentView(view: View?, params: ViewGroup.LayoutParams?) = setContentView(view)
    fun <T : View> findViewById(id: Int): T? = activity.findViewById(id)

    fun requestWindowFeature(featureId: Int): Boolean = activity.requestWindowFeature(when (featureId) {
        FEATURE_SUPPORT_ACTION_BAR -> Window.FEATURE_ACTION_BAR
        FEATURE_SUPPORT_ACTION_BAR_OVERLAY -> Window.FEATURE_ACTION_BAR_OVERLAY
        else -> featureId
    })

    fun setTheme(resId: Int) { themeResource = resId }

    fun applyDayNight(): Boolean {
        val current = activity.resources.configuration
        val desired = when (localNightMode.takeUnless { it == MODE_NIGHT_UNSPECIFIED } ?: getDefaultNightMode()) {
            MODE_NIGHT_YES -> Configuration.UI_MODE_NIGHT_YES
            MODE_NIGHT_NO -> Configuration.UI_MODE_NIGHT_NO
            else -> return false
        }
        if ((current.uiMode and Configuration.UI_MODE_NIGHT_MASK) == desired) return false
        activity.previewConfiguration = Configuration(current).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or desired
        }
        if (themeResource != 0) activity.theme.applyStyle(themeResource, force = true)
        return true
    }

    companion object {
        const val FEATURE_SUPPORT_ACTION_BAR = 108
        const val FEATURE_SUPPORT_ACTION_BAR_OVERLAY = 109
        const val MODE_NIGHT_UNSPECIFIED = -100
        const val MODE_NIGHT_FOLLOW_SYSTEM = -1
        const val MODE_NIGHT_AUTO_TIME = 0
        const val MODE_NIGHT_NO = 1
        const val MODE_NIGHT_YES = 2
        const val MODE_NIGHT_AUTO_BATTERY = 3

        private val defaultNightMode = mutableIntStateOf(MODE_NIGHT_UNSPECIFIED)

        fun create(activity: AppCompatActivity): AppCompatDelegate = AppCompatDelegate(activity)

        fun getDefaultNightMode(): Int = defaultNightMode.intValue

        fun setDefaultNightMode(mode: Int) {
            when (mode) {
                MODE_NIGHT_FOLLOW_SYSTEM, MODE_NIGHT_AUTO_TIME, MODE_NIGHT_NO, MODE_NIGHT_YES, MODE_NIGHT_AUTO_BATTERY -> {
                    defaultNightMode.intValue = mode
                }
            }
        }

        private var applicationLocales = LocaleListCompat.getEmptyLocaleList()

        fun getApplicationLocales(): LocaleListCompat = applicationLocales
        fun setApplicationLocales(locales: LocaleListCompat) { applicationLocales = locales }
    }
}
