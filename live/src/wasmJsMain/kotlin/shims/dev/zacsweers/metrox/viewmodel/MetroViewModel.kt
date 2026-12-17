package dev.zacsweers.metrox.viewmodel

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras

val LocalMetroViewModelFactory = staticCompositionLocalOf<MetroViewModelFactory> {
    error("Metro ViewModel injection is unavailable in browser previews. Pass a ViewModel or preview state explicitly.")
}

@Composable
inline fun <reified VM : ViewModel> metroViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
): VM = error("metroViewModel() is unavailable in browser previews. Pass a ViewModel or preview state explicitly.")

@Composable
inline fun <reified VM : ViewModel> assistedMetroViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
    extras: CreationExtras = CreationExtras.Empty,
): VM = metroViewModel(viewModelStoreOwner, key)

@Composable
inline fun <reified VM : ViewModel, reified FactoryType : ManualViewModelAssistedFactory> assistedMetroViewModel(
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
    extras: CreationExtras = CreationExtras.Empty,
    crossinline createViewModel: FactoryType.(CreationExtras) -> VM,
): VM = metroViewModel(viewModelStoreOwner, key)
