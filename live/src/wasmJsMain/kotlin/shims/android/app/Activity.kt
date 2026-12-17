package android.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import android.os.PersistableBundle
import android.util.AttributeSet
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window

open class Activity(locale: String = "", night: Boolean = false) : Context(locale, night) {
    open var intent: Intent = Intent()
    open val window: Window = Window(this)
    open fun getWindow(): Window? = window
    var isFinishing: Boolean = false
        private set
    internal var resultCode: Int = RESULT_CANCELED
        private set
    internal var resultData: Intent? = null
        private set
    private var attachedContext: Context? = null
    private var attachedResources: Resources? = null
    val baseContext: Context get() = attachedContext ?: this
    override val resources: Resources get() = attachedResources ?: super.resources
    override val packageName: String get() = attachedContext?.packageName ?: super.packageName
    open var title: CharSequence = ""

    protected open fun attachBaseContext(newBase: Context) {
        attachedContext = newBase
        attachedResources = newBase.resources.withConfiguration { previewConfiguration ?: newBase.resources.configuration }
    }

    override fun getSystemService(name: String): Any? = attachedContext?.getSystemService(name) ?: super.getSystemService(name)
    protected open fun onCreate(savedInstanceState: Bundle?) {}
    open fun onCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) = onCreate(savedInstanceState)
    protected open fun onPostCreate(savedInstanceState: Bundle?) {}
    open fun onPostCreate(savedInstanceState: Bundle?, persistentState: PersistableBundle?) = onPostCreate(savedInstanceState)
    protected open fun onStart() {}
    protected open fun onRestart() {}
    protected open fun onResume() {}
    protected open fun onPostResume() {}
    protected open fun onPause() {}
    protected open fun onStop() {}
    protected open fun onDestroy() {}
    protected open fun onSaveInstanceState(outState: Bundle) {}
    open fun onSaveInstanceState(outState: Bundle, outPersistentState: PersistableBundle) = onSaveInstanceState(outState)
    protected open fun onRestoreInstanceState(savedInstanceState: Bundle) {}
    open fun onRestoreInstanceState(savedInstanceState: Bundle?, persistentState: PersistableBundle?) {
        savedInstanceState?.let(::onRestoreInstanceState)
    }
    open fun onConfigurationChanged(newConfig: Configuration) { previewConfiguration = newConfig }
    protected open fun onNewIntent(intent: Intent?) {}
    open fun onNewIntent(intent: Intent, caller: ComponentCaller) = onNewIntent(intent)
    protected open fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {}
    open fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?, caller: ComponentCaller) =
        onActivityResult(requestCode, resultCode, data)
    open fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {}
    open fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray, deviceId: Int) =
        onRequestPermissionsResult(requestCode, permissions, grantResults)

    open fun onWindowFocusChanged(hasFocus: Boolean) {}
    open fun onAttachedToWindow() {}
    open fun onDetachedFromWindow() {}
    open fun onContentChanged() {}
    open fun onTouchEvent(event: MotionEvent?): Boolean = false
    open fun dispatchTouchEvent(ev: MotionEvent?): Boolean = onTouchEvent(ev)

    open val menuInflater: MenuInflater get() = MenuInflater(this)
    open fun getMenuInflater(): MenuInflater = menuInflater
    open fun onCreateOptionsMenu(menu: Menu?): Boolean = true
    open fun onPrepareOptionsMenu(menu: Menu?): Boolean = true
    open fun onOptionsItemSelected(item: MenuItem): Boolean = false
    open fun onOptionsMenuClosed(menu: Menu?) {}
    open fun invalidateOptionsMenu() {}

    open fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? = null
    open fun onCreateView(parent: View?, name: String, context: Context, attrs: AttributeSet): View? =
        onCreateView(name, context, attrs)
    protected open fun onCreateDialog(id: Int): Dialog? = null
    protected open fun onCreateDialog(id: Int, args: Bundle?): Dialog? = onCreateDialog(id)

    open fun setContentView(layoutResId: Int) {
        window.installContent(null)
        onContentChanged()
    }

    open fun setContentView(view: View?) = replaceContentView(view)
    open fun setContentView(view: View?, params: ViewGroup.LayoutParams?) = replaceContentView(view)

    private fun replaceContentView(view: View?) {
        window.installContentView(view)
        onContentChanged()
    }

    open fun addContentView(view: View?, params: ViewGroup.LayoutParams?) {
        window.appendContent(view)
        onContentChanged()
    }
    open fun <T : View> findViewById(id: Int): T? = window.decorView.findViewById(id)
    open fun recreate() {}
    open fun overridePendingTransition(enterAnim: Int, exitAnim: Int) {}

    open fun getIntent(): Intent = intent
    open fun setIntent(intent: Intent) { this.intent = intent }
    fun requestWindowFeature(featureId: Int): Boolean = window.requestFeature(featureId)

    fun setResult(resultCode: Int) = setResult(resultCode, null)

    fun setResult(resultCode: Int, data: Intent?) {
        this.resultCode = resultCode
        resultData = data
    }

    open fun onBackPressed() = finish()

    open fun finish() {
        isFinishing = true
    }

    companion object {
        const val INPUT_METHOD_SERVICE = Context.INPUT_METHOD_SERVICE
        const val RESULT_OK = -1
        const val RESULT_CANCELED = 0
        const val RESULT_FIRST_USER = 1
    }
}
