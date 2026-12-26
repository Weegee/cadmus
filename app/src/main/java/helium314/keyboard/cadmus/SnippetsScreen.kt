// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.NextScreenIcon
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchScreen
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.settings.preferences.Preference

const val EDIT_SNIPPETS = "edit_snippets"

fun createSnippetsSetting(context: Context) =
    Setting(context, EDIT_SNIPPETS, R.string.cadmus_snippets, R.string.cadmus_snippets_summary) {
        Preference(
            name = it.title,
            description = it.description,
            onClick = { SettingsDestination.navigateTo(SettingsDestination.Snippets) },
        ) { NextScreenIcon() }
    }

@Composable
fun SnippetsScreen(onClickBack: () -> Unit) {
    val prefs = LocalContext.current.prefs()
    var snippets by remember { mutableStateOf(Snippets.read(prefs)) }
    var selected: String? by rememberSaveable { mutableStateOf(null) } // shortcut, empty for a new one
    SearchScreen(
        onClickBack = onClickBack,
        title = { Text(stringResource(R.string.cadmus_snippets)) },
        filteredItems = { term -> snippets.entries.filter { it.key.contains(term, true) || it.value.contains(term, true) } },
        itemContent = { (shortcut, text) ->
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { selected = shortcut }
                    .heightIn(min = 64.dp)
                    .padding(vertical = 8.dp, horizontal = 16.dp)
            ) {
                Text(shortcut, style = MaterialTheme.typography.bodyLarge)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        content = if (snippets.isNotEmpty()) null else ({
            Text(stringResource(R.string.cadmus_no_snippets), Modifier.padding(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        })
    )
    selected?.let { shortcut ->
        EditSnippetDialog(shortcut, snippets, { snippets = it; Snippets.write(prefs, it) }) { selected = null }
    }
    val add = stringResource(R.string.cadmus_add_snippet)
    ExtendedFloatingActionButton(
        onClick = { selected = "" },
        text = { Text(add) },
        icon = { Icon(painterResource(R.drawable.ic_plus), null) },
        modifier = Modifier.wrapContentSize(Alignment.BottomEnd).padding(all = 12.dp).then(Modifier.safeDrawingPadding())
    )
}

@Composable
private fun EditSnippetDialog(
    oldShortcut: String, snippets: Map<String, String>, onChange: (Map<String, String>) -> Unit, onDismissRequest: () -> Unit
) {
    val isNew = oldShortcut.isEmpty()
    val focusRequester = remember { FocusRequester() }
    var shortcut by rememberSaveable { mutableStateOf(oldShortcut) }
    var text by rememberSaveable { mutableStateOf(snippets[oldShortcut].orEmpty()) }
    val error = when {
        shortcut.any { it.isWhitespace() } -> R.string.cadmus_shortcut_has_space
        snippets.keys.any { it != oldShortcut && it.equals(shortcut, true) } -> R.string.cadmus_shortcut_exists
        else -> null
    }
    ThreeButtonAlertDialog(
        onDismissRequest = onDismissRequest,
        onConfirmed = { onChange(snippets - oldShortcut + (shortcut to text)) },
        checkOk = { shortcut.isNotEmpty() && text.isNotBlank() && error == null },
        confirmButtonText = stringResource(R.string.save),
        neutralButtonText = if (isNew) null else stringResource(R.string.delete),
        onNeutral = { onChange(snippets - oldShortcut); onDismissRequest() },
        title = { Text(stringResource(if (isNew) R.string.cadmus_add_snippet else R.string.cadmus_edit_snippet)) },
        scrollContent = true,
        content = {
            LaunchedEffect(Unit) { if (isNew) focusRequester.requestFocus() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    value = shortcut,
                    onValueChange = { shortcut = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(stringResource(it)) } },
                    label = { Text(stringResource(R.string.cadmus_shortcut)) },
                )
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 6,
                    label = { Text(stringResource(R.string.cadmus_snippet_text)) },
                )
            }
        }
    )
}
