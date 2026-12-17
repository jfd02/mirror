package mirror.live.generated

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.google.samples.apps.nowinandroid.core.designsystem.theme.NiaTheme
import com.google.samples.apps.nowinandroid.feature.search.impl.SearchScreen
import mirror.live.PreviewEntry
import mirror.live.PreviewSpec

// The shipping preview passes a constant query and an empty callback.
// Supply the state owner that the screen normally gets from its ViewModel.
object Registry {
    const val targetSdk = 36
    init { mirror.compat.loadTimeZoneData() }

    val entries = mapOf("SearchInput" to PreviewEntry(PreviewSpec(method = "SearchInput", showBackground = true)) {
        NiaTheme {
            val query = remember { mutableStateOf("") }
            SearchScreen(searchQuery = query.value, onSearchQueryChanged = { query.value = it })
        }
    })
}
