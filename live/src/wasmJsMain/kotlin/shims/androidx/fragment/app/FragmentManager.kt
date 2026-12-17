package androidx.fragment.app

/** A preview host has no attached Android fragments or pending transactions. */
@Suppress("UNUSED_PARAMETER")
class FragmentManager internal constructor() {
    val fragments: List<Fragment> get() = emptyList()
    val isStateSaved: Boolean get() = false
    val backStackEntryCount: Int get() = 0

    fun findFragmentById(id: Int): Fragment? = null
    fun findFragmentByTag(tag: String?): Fragment? = null
    fun beginTransaction(): FragmentTransaction = FragmentTransaction()
    fun popBackStack() {}
}

@Suppress("UNUSED_PARAMETER")
class FragmentTransaction internal constructor() {
    fun add(fragment: Fragment, tag: String?): FragmentTransaction = this
    fun add(containerViewId: Int, fragment: Fragment, tag: String? = null): FragmentTransaction = this
    fun replace(containerViewId: Int, fragment: Fragment, tag: String? = null): FragmentTransaction = this
    fun remove(fragment: Fragment): FragmentTransaction = this
    fun setReorderingAllowed(reorderingAllowed: Boolean): FragmentTransaction = this
    fun addToBackStack(name: String?): FragmentTransaction = this

    fun commit(): Int = -1
    fun commitAllowingStateLoss(): Int = -1
    fun commitNow() {}
    fun commitNowAllowingStateLoss() {}
}

inline fun FragmentManager.commit(allowStateLoss: Boolean = false, body: FragmentTransaction.() -> Unit) {
    val transaction = beginTransaction().apply(body)
    if (allowStateLoss) transaction.commitAllowingStateLoss() else transaction.commit()
}

inline fun FragmentManager.commitNow(allowStateLoss: Boolean = false, body: FragmentTransaction.() -> Unit) {
    val transaction = beginTransaction().apply(body)
    if (allowStateLoss) transaction.commitNowAllowingStateLoss() else transaction.commitNow()
}
