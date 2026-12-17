package androidx.appcompat.app

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.FragmentActivity

open class AppCompatActivity : FragmentActivity {
    private val delegateState by lazy { AppCompatDelegate.create(this) }

    constructor()
    constructor(contentLayoutId: Int) : super(contentLayoutId)

    val delegate: AppCompatDelegate get() = delegateState
    fun getDelegate(): AppCompatDelegate = delegate
    open val supportActionBar: ActionBar? get() = delegate.supportActionBar
    open fun getSupportActionBar(): ActionBar? = supportActionBar

    open fun setSupportActionBar(toolbar: Toolbar?) = delegate.setSupportActionBar(toolbar)

    override fun onCreate(savedInstanceState: Bundle?) {
        delegate.applyDayNight()
        super.onCreate(savedInstanceState)
    }

    override fun setTheme(resId: Int) {
        super.setTheme(resId)
        delegate.setTheme(resId)
    }

    override fun setContentView(layoutResId: Int) {
        delegate.setContentView(layoutResId)
        onContentChanged()
    }

    override fun setContentView(view: View?) {
        delegate.setContentView(view)
        onContentChanged()
    }

    override fun setContentView(view: View?, params: ViewGroup.LayoutParams?) {
        delegate.setContentView(view, params)
        onContentChanged()
    }

    override fun onContentChanged() = onSupportContentChanged()

    open fun onSupportContentChanged() {}

    open fun supportRequestWindowFeature(featureId: Int): Boolean = delegate.requestWindowFeature(featureId)

    open val supportParentActivityIntent: Intent? get() = null
    open fun getSupportParentActivityIntent(): Intent? = supportParentActivityIntent

    open fun onSupportNavigateUp(): Boolean {
        val upIntent = getSupportParentActivityIntent() ?: return false
        startActivity(upIntent)
        finish()
        return true
    }
}
