package android.content

interface DialogInterface {
    fun cancel()
    fun dismiss()
    fun interface OnCancelListener { fun onCancel(dialog: DialogInterface) }
    fun interface OnDismissListener { fun onDismiss(dialog: DialogInterface) }
    fun interface OnShowListener { fun onShow(dialog: DialogInterface) }
}
