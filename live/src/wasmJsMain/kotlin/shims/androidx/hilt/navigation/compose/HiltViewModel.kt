package androidx.hilt.navigation.compose

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel as lifecycleHiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner

@Composable
inline fun <reified VM : ViewModel> hiltViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
): VM = lifecycleHiltViewModel(viewModelStoreOwner, key)

@Composable
inline fun <reified VM : ViewModel, reified VMF> hiltViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
    noinline creationCallback: (VMF) -> VM,
): VM = lifecycleHiltViewModel(viewModelStoreOwner, key, creationCallback)
