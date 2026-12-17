package org.koin.androidx.compose

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import org.koin.compose.viewmodel.koinViewModel as multiplatformKoinViewModel
import org.koin.core.parameter.ParametersDefinition
import org.koin.core.qualifier.Qualifier
import org.koin.core.scope.Scope

@Composable
inline fun <reified T : ViewModel> koinViewModel(
    qualifier: Qualifier? = null,
    viewModelStoreOwner: ViewModelStoreOwner? = null,
    key: String? = null,
    extras: CreationExtras = CreationExtras.Empty,
    scope: Scope? = null,
    noinline parameters: ParametersDefinition? = null,
): T = multiplatformKoinViewModel(
    qualifier = qualifier,
    viewModelStoreOwner = viewModelStoreOwner ?: checkNotNull(LocalViewModelStoreOwner.current),
    key = key,
    extras = extras,
    scope = scope ?: org.koin.compose.currentKoinScope(),
    parameters = parameters,
)
