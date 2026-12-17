@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package mirror.live.generated

import android.view.WindowManager.LayoutParams
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import mirror.live.PreviewEntry
import mirror.live.PreviewSpec
import org.jetbrains.compose.resources.StringResource

// The isolated registry has no generated resource modules.
internal fun composeStrings(): List<StringResource> = emptyList()

// Isolated inputs for cases where the app previews have read-only menus
// or a sheet with no editor. The pink edge marks the entire field height.
object Registry {
    const val targetSdk = 37
    val entries = buildMap {
        for (action in listOf(ImeAction.Done, ImeAction.Search, ImeAction.Go, ImeAction.Next,
            ImeAction.Send, ImeAction.None)) {
            val id = "input-$action"
            put(id, PreviewEntry(PreviewSpec(method = id)) { ActionFields(action) })
        }
        for (kind in listOf("dialog", "sheet", "menu", "anchor", "pan", "resize")) {
            for (size in listOf("small", "full")) {
                val id = "$kind-$size"
                put(id, PreviewEntry(PreviewSpec(method = id)) {
                    MaterialTheme(if (LocalSystemTheme.current == SystemTheme.Dark) darkColorScheme() else lightColorScheme()) {
                        Example(kind, size == "full")
                    }
                })
            }
        }
    }
}

// Make each action observable in the next editor, including the query the
// app received. Next and Tab use Compose's normal focus traversal.
@Composable
private fun ActionFields(action: ImeAction) {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    val next = remember { FocusRequester() }
    fun submit(name: String) {
        result = "$name($query)"
        next.requestFocus()
    }
    Column(Modifier.fillMaxSize()) {
        TextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = action != ImeAction.None,
            keyboardOptions = KeyboardOptions(imeAction = action),
            keyboardActions = KeyboardActions(
                onDone = { submit("Done") }, onSearch = { submit("Search") },
                onGo = { submit("Go") }, onSend = { submit("Send") },
            ))
        TextField(result, { result = it }, Modifier.fillMaxWidth().focusRequester(next), singleLine = true)
    }
}

@Composable
private fun Example(kind: String, full: Boolean) {
    var open by remember { mutableStateOf(false) }
    val close = { open = false }
    Surface(if (full) Modifier.fillMaxSize() else Modifier.size(280.dp, 112.dp)) {
        Box(contentAlignment = Alignment.Center) {
            if (kind == "anchor") {
                ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                    Search(Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable), autofocus = false)
                    ExposedDropdownMenu(expanded = open, onDismissRequest = close) {
                        DropdownMenuItem(text = { Text("Office") }, onClick = close)
                    }
                }
            } else {
                Button(onClick = { open = true }) { Text("Search") }
                if (open) when (kind) {
                    "pan", "resize" -> {
                        val context = LocalContext.current
                        val colors = MaterialTheme.colorScheme
                        DisposableEffect(kind) {
                            val dialog = android.app.Dialog(context)
                            checkNotNull(dialog.window).setSoftInputMode(
                                if (kind == "pan") LayoutParams.SOFT_INPUT_ADJUST_PAN else LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                            )
                            dialog.setContentView(ComposeView(context).apply {
                                setContent {
                                    MaterialTheme(colors) {
                                        Surface(Modifier.height(740.dp)) {
                                            Column(verticalArrangement = Arrangement.SpaceBetween) {
                                                Spacer(Modifier.size(16.dp).background(Color.Cyan))
                                                Search()
                                            }
                                        }
                                    }
                                }
                            })
                            dialog.show()
                            onDispose { dialog.dismiss() }
                        }
                    }
                    "dialog" -> AlertDialog(onDismissRequest = close, text = { Search() }, confirmButton = {})
                    "sheet" -> ModalBottomSheet(onDismissRequest = close) { Search() }
                    "menu" -> DropdownMenu(expanded = true, onDismissRequest = close) { Search() }
                }
            }
        }
    }
}

@Composable
private fun Search(modifier: Modifier = Modifier, autofocus: Boolean = true) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    Row(modifier.width(256.dp).height(56.dp)) {
        Spacer(Modifier.fillMaxHeight().width(8.dp).background(Color.Magenta))
        TextField(text, { text = it }, Modifier.focusRequester(focus), singleLine = true)
    }
    if (autofocus) LaunchedEffect(Unit) { focus.requestFocus() }
}
