package android.app

import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager.LayoutParams
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.window.Dialog as ComposeDialog
import androidx.compose.ui.window.DialogProperties
import mirror.live.PanDialog
import mirror.live.WindowContent
import mirror.live.hostWindow

open class Dialog(val context: Context, themeResId: Int = 0) : DialogInterface {
    private val dialogWindow = Window(context)
    val window: Window? get() = getWindow()
    open fun getWindow(): Window? = dialogWindow

    protected constructor(context: Context, cancelable: Boolean, cancelListener: DialogInterface.OnCancelListener?) : this(context) {
        setCancelable(cancelable)
        setOnCancelListener(cancelListener)
    }

    private var created = false
    private var cancelable by mutableStateOf(true)
    private var outside by mutableStateOf(true)
    private var cancelListener: DialogInterface.OnCancelListener? = null
    private var dismissListener: DialogInterface.OnDismissListener? = null
    private var showListener: DialogInterface.OnShowListener? = null
    private val content: @Composable () -> Unit = {
        val adjustment = dialogWindow.attributes.softInputMode and LayoutParams.SOFT_INPUT_ADJUST_MASK
        val resize = adjustment != LayoutParams.SOFT_INPUT_ADJUST_PAN &&
            adjustment != LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        ComposeDialog(onDismissRequest = ::cancel, properties = DialogProperties(
            dismissOnBackPress = cancelable, dismissOnClickOutside = cancelable && outside,
            usePlatformInsets = false, useSoftwareKeyboardInset = resize,
        )) {
            if (adjustment == LayoutParams.SOFT_INPUT_ADJUST_PAN) {
                PanDialog { dialogWindow.installedViews.forEach { it.WindowContent() } }
            } else {
                dialogWindow.installedViews.forEach { it.WindowContent() }
            }
        }
    }
    private val showing get() = context.hostWindow?.children?.contains(content) == true
    val isShowing get() = isShowing()
    open fun isShowing(): Boolean = showing

    open fun setContentView(layoutResId: Int) = replaceContent(null)
    open fun setContentView(view: View) = replaceContent(view)
    open fun setContentView(view: View, params: ViewGroup.LayoutParams?) = replaceContent(view)
    open fun addContentView(view: View, params: ViewGroup.LayoutParams?) {
        dialogWindow.appendContent(view)
        if (showing) (view as? ComposeView)?.attachDialog(dialogWindow)
        onContentChanged()
    }

    private fun replaceContent(view: View?) {
        attachViews(null)
        dialogWindow.installContent(view)
        if (showing) attachViews(dialogWindow)
        onContentChanged()
    }

    private fun attachViews(window: Window?) {
        dialogWindow.installedViews.forEach { (it as? ComposeView)?.attachDialog(window) }
    }

    open fun <T : View> findViewById(id: Int): T? = dialogWindow.decorView.findViewById(id)
    fun requestWindowFeature(featureId: Int): Boolean = dialogWindow.requestFeature(featureId)
    open fun setTitle(title: CharSequence?) {}
    open fun setTitle(titleId: Int) = setTitle(context.getString(titleId))
    open fun onCreateOptionsMenu(menu: Menu): Boolean = true
    open fun onPrepareOptionsMenu(menu: Menu): Boolean = true
    open fun onOptionsItemSelected(item: MenuItem): Boolean = false
    open fun onOptionsMenuClosed(menu: Menu) {}
    open fun invalidateOptionsMenu() {}
    open fun onWindowFocusChanged(hasFocus: Boolean) {}
    open fun onAttachedToWindow() {}
    open fun onDetachedFromWindow() {}
    open fun onContentChanged() {}
    open fun onTouchEvent(event: MotionEvent): Boolean = false
    open fun dispatchTouchEvent(ev: MotionEvent): Boolean = onTouchEvent(ev)
    open fun onBackPressed() { if (cancelable) cancel() }

    protected open fun onCreate(savedInstanceState: Bundle?) {}
    protected open fun onStart() {}
    protected open fun onStop() {}
    open fun create() = createOnce(null)

    private fun createOnce(savedInstanceState: Bundle?) {
        if (created) return
        onCreate(savedInstanceState)
        created = true
    }
    open fun onSaveInstanceState(): Bundle = Bundle().apply {
        putBoolean("android:dialogShowing", showing)
        if (created) putBundle("android:dialogHierarchy", Bundle())
    }
    open fun onRestoreInstanceState(savedInstanceState: Bundle) {
        if (savedInstanceState.getBundle("android:dialogHierarchy") == null) return
        createOnce(savedInstanceState)
        if (savedInstanceState.getBoolean("android:dialogShowing")) show()
    }

    open fun setCancelable(flag: Boolean) { cancelable = flag }
    open fun setCanceledOnTouchOutside(cancel: Boolean) {
        outside = cancel
        if (cancel) cancelable = true
    }
    open fun setOnShowListener(listener: DialogInterface.OnShowListener?) { showListener = listener }
    open fun setOnCancelListener(listener: DialogInterface.OnCancelListener?) { cancelListener = listener }
    open fun setOnDismissListener(listener: DialogInterface.OnDismissListener?) { dismissListener = listener }

    open fun show() {
        val host = context.hostWindow ?: return
        if (showing) return
        createOnce(null)
        onStart()
        dialogWindow.insetsController.keyboard = host.insetsController.keyboard
        attachViews(dialogWindow)
        host.children.add(content)
        showListener?.onShow(this)
    }

    override fun dismiss() {
        if (context.hostWindow?.children?.remove(content) != true) return
        attachViews(null)
        onStop()
        dismissListener?.onDismiss(this)
    }

    override fun cancel() {
        if (showing) cancelListener?.onCancel(this)
        dismiss()
    }
}
