package androidx.hilt.lifecycle.viewmodel.compose

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner

@Composable
inline fun <reified VM : ViewModel> hiltViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
): VM = error("hiltViewModel() requires Android Hilt. Pass a ViewModel or preview state explicitly.")

@Composable
inline fun <reified VM : ViewModel, reified VMF> hiltViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
    noinline creationCallback: (VMF) -> VM,
): VM = error("hiltViewModel() requires Android Hilt. Pass a ViewModel or preview state explicitly.")
