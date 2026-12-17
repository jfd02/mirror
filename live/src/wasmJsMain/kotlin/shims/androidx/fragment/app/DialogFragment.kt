package androidx.fragment.app

import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import androidx.activity.ComponentDialog

open class DialogFragment(contentLayoutId: Int = 0) : Fragment(contentLayoutId), DialogInterface.OnCancelListener,
    DialogInterface.OnDismissListener {
    private var cancelable = true
    private var showAsDialog = true
    private var dialogTheme = 0

    val dialog: Dialog? get() = getDialog()
    val theme: Int get() = getTheme()
    var isCancelable: Boolean
        get() = isCancelable()
        set(value) = setCancelable(value)
    var showsDialog: Boolean
        get() = getShowsDialog()
        set(value) = setShowsDialog(value)

    open fun getDialog(): Dialog? = null
    open fun getTheme(): Int = dialogTheme
    open fun isCancelable(): Boolean = cancelable
    open fun setCancelable(cancelable: Boolean) {
        this.cancelable = cancelable
        dialog?.setCancelable(cancelable)
    }
    open fun getShowsDialog(): Boolean = showAsDialog
    open fun setShowsDialog(showsDialog: Boolean) { showAsDialog = showsDialog }

    open fun setStyle(style: Int, theme: Int) {
        if (theme != 0) dialogTheme = theme
    }

    fun requireDialog(): Dialog = checkNotNull(dialog) { "DialogFragment $this does not have a Dialog." }
    fun requireComponentDialog(): ComponentDialog = checkNotNull(requireDialog() as? ComponentDialog) {
        "DialogFragment $this did not create a ComponentDialog."
    }

    open fun onCreateDialog(savedInstanceState: Bundle?): Dialog = Dialog(requireContext(), theme)
    open fun setupDialog(dialog: Dialog, style: Int) {
        if (style == STYLE_NO_INPUT) {
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        }
        if (style == STYLE_NO_INPUT || style == STYLE_NO_FRAME || style == STYLE_NO_TITLE) {
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        }
    }
    override fun onCancel(dialog: DialogInterface) {}
    override fun onDismiss(dialog: DialogInterface) {}

    open fun show(manager: FragmentManager, tag: String?) {
        show(manager.beginTransaction(), tag)
    }

    open fun show(transaction: FragmentTransaction, tag: String?): Int = transaction.add(this, tag).commit()
    open fun showNow(manager: FragmentManager, tag: String?) {
        manager.beginTransaction().add(this, tag).commitNow()
    }

    open fun dismiss() {}
    open fun dismissAllowingStateLoss() {}
    open fun dismissNow() {}

    companion object {
        const val STYLE_NORMAL = 0
        const val STYLE_NO_TITLE = 1
        const val STYLE_NO_FRAME = 2
        const val STYLE_NO_INPUT = 3
    }
}
