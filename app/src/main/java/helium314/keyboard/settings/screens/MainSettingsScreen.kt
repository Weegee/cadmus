// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.cadmus.BottomSpace
import helium314.keyboard.cadmus.SettingsCard
import helium314.keyboard.cadmus.SettingsPage
import helium314.keyboard.cadmus.WordsTab
import helium314.keyboard.cadmus.lastBackupText
import helium314.keyboard.cadmus.usedLocales
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.NextScreenIcon
import helium314.keyboard.compat.locale
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.preferences.Preference

/** The start of the settings: one entry per task, and each says what is inside. */
@Composable
fun MainSettingsScreen(onClickBack: () -> Unit) {
    SearchSettingsScreen(onClickBack, stringResource(R.string.english_ime_name), emptyList()) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            TestField()
            Spacer(Modifier.height(16.dp))
            SettingsCard(listOf(
                { Entry(R.string.cadmus_page_languages, languages(),
                    R.drawable.ic_settings_languages, SettingsDestination.Languages) },
                { Entry(SettingsPage.WRITING) },
                { Entry(SettingsPage.SWIPING) },
                { Entry(SettingsPage.KEYS) },
            ))
            Spacer(Modifier.height(16.dp))
            SettingsCard(listOf(
                { Entry(SettingsPage.TOOLBAR) },
                { Entry(SettingsPage.EMOJI) },
                { Entry(SettingsPage.LOOK) },
            ))
            Spacer(Modifier.height(16.dp))
            SettingsCard(listOf(
                { Entry(R.string.cadmus_page_words, stringResource(R.string.cadmus_page_words_summary),
                    R.drawable.ic_dictionary, SettingsDestination.Words + WordsTab.OWN.name) },
                { Entry(R.string.cadmus_page_backup, lastBackupText(), R.drawable.sym_keyboard_copy_rounded, SettingsDestination.Backup) },
                { Entry(R.string.cadmus_page_help, stringResource(R.string.cadmus_page_help_summary, BuildConfig.VERSION_NAME),
                    R.drawable.ic_settings_about, SettingsDestination.About) },
            ))
            BottomSpace()
        }
    }
}

/** to try a changed setting without leaving the app (HeliBoard #2905); the text is gone when the page is left */
@Composable
private fun TestField() {
    var text by remember { mutableStateOf("") }
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.cadmus_try_keyboard)) })
}

@Composable
private fun Entry(page: SettingsPage) = Entry(page.title, stringResource(page.summary), page.icon, page.route)

@Composable
private fun Entry(@StringRes title: Int, summary: String, @DrawableRes icon: Int, destination: String) =
    Preference(stringResource(title), { SettingsDestination.navigateTo(destination) }, description = summary, icon = icon) { NextScreenIcon() }

/** those the keyboard writes, without their layouts */
@Composable
private fun languages() = usedLocales().map { it.getDisplayLanguage(LocalConfiguration.current.locale()) }.distinct().joinToString()

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            MainSettingsScreen { }
        }
    }
}
