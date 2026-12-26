// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.NextScreenIcon
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.preferences.Preference

const val TOUR = "cadmus_tour"

fun createTourSetting(context: Context) = Setting(context, TOUR, R.string.cadmus_tour, R.string.cadmus_tour_summary) {
    Preference(it.title, { SettingsDestination.navigateTo(SettingsDestination.Tour) }, description = it.description, icon = R.drawable.ic_settings_about) { NextScreenIcon() }
}

/** A text field that opens the keyboard with the introduction; afterwards there is room to try it all. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var text by rememberSaveable { mutableStateOf("") }
    val isActive = remember { UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, ctx.getSystemService(InputMethodManager::class.java)) }
    DisposableEffect(Unit) {
        Tour.isRequested = true
        onDispose { Tour.isRequested = false }
    }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.cadmus_tour)) }, navigationIcon = { BackButton(onClickBack) }) },
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).padding(horizontal = 16.dp)) {
            Text(stringResource(if (isActive) R.string.cadmus_tour_hint else R.string.cadmus_tour_not_active), Modifier.padding(vertical = 8.dp))
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.cadmus_tour_field)) })
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
