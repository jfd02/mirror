package androidx.fragment.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup

/** Android fragment declarations can be referenced from detached preview code. */
@Suppress("UNUSED_PARAMETER")
open class Fragment(contentLayoutId: Int = 0) {
    var arguments: Bundle? = null
    val context: Context? get() = getContext()
    val activity: FragmentActivity? get() = null
    val view: View? get() = getView()
    val tag: String? get() = null
    val isAdded: Boolean get() = false
    val parentFragmentManager: FragmentManager by lazy { FragmentManager() }
    val childFragmentManager: FragmentManager by lazy { FragmentManager() }

    fun requireContext(): Context = checkNotNull(context) { "Fragment $this not attached to a context." }
    fun requireActivity(): FragmentActivity = checkNotNull(activity) { "Fragment $this not attached to an activity." }
    fun requireView(): View = checkNotNull(view) { "Fragment $this did not return a View from onCreateView()." }

    open fun getContext(): Context? = null
    open fun getView(): View? = null
    open fun onAttach(context: Context) {
        if (context is Activity) onAttach(context)
    }
    open fun onAttach(activity: Activity) {}
    open fun onCreate(savedInstanceState: Bundle?) {}
    open fun onGetLayoutInflater(savedInstanceState: Bundle?): LayoutInflater = LayoutInflater.from(requireContext())
    open fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? = null
    open fun onViewCreated(view: View, savedInstanceState: Bundle?) {}
    open fun onActivityCreated(savedInstanceState: Bundle?) {}
    open fun onViewStateRestored(savedInstanceState: Bundle?) {}
    open fun onStart() {}
    open fun onResume() {}
    open fun onPause() {}
    open fun onStop() {}
    open fun onSaveInstanceState(outState: Bundle) {}
    open fun onDestroyView() {}
    open fun onDestroy() {}
    open fun onDetach() {}
    open fun onConfigurationChanged(newConfig: Configuration) {}
    open fun onAttachFragment(childFragment: Fragment) {}
    open fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {}
    open fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {}
    open fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {}
    open fun onPrepareOptionsMenu(menu: Menu) {}
    open fun onOptionsItemSelected(item: MenuItem): Boolean = false
    open fun onOptionsMenuClosed(menu: Menu) {}
}
