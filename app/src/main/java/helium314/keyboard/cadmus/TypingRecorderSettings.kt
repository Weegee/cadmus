// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.keyboard.KeyboardLayoutSet
import androidx.compose.ui.res.stringResource
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.IntentUtils
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

const val EXPORT_TYPING = "cadmus_export_typing"
const val DELETE_TYPING = "cadmus_delete_typing"
const val RESET_LEARNED = "cadmus_reset_learned"

fun createTypingRecorderSettings(context: Context) = listOf(
    Setting(context, TypingRecorder.PREF_RECORD_TYPING, R.string.cadmus_record_typing, R.string.cadmus_record_typing_summary) {
        SwitchPreference(it, TypingRecorder.DEFAULT_RECORD_TYPING)
    },
    Setting(context, TouchLearning.PREF, R.string.cadmus_learn_touches, R.string.cadmus_learn_touches_summary) {
        SwitchPreference(it, TouchLearning.DEFAULT) { KeyboardLayoutSet.onKeyboardThemeChanged() }
    },
    Setting(context, SlipLearning.PREF, R.string.cadmus_learn_slips, R.string.cadmus_learn_slips_summary) {
        SwitchPreference(it, SlipLearning.DEFAULT)
    },
    Setting(context, RESET_LEARNED, R.string.cadmus_reset_learned) { setting ->
        val ctx = LocalContext.current
        var ask by remember { mutableStateOf(false) }
        Preference(name = setting.title, onClick = { ask = true })
        if (ask) ConfirmationDialog(
            onDismissRequest = { ask = false },
            onConfirmed = {
                TouchLearning.ensure(ctx)
                TouchLearning.reset()
                SlipLearning.ensure(ctx)
                SlipLearning.reset()
                KeyboardLayoutSet.onKeyboardThemeChanged()
                Toast.makeText(ctx, R.string.cadmus_learned_reset, Toast.LENGTH_SHORT).show()
            },
            title = { Text(setting.title) },
            content = { Text(stringResource(R.string.cadmus_reset_learned_question)) },
            confirmButtonText = stringResource(R.string.cadmus_reset)
        )
    },
    createHitMapSetting(context),
    Setting(context, EXPORT_TYPING, R.string.cadmus_export_typing) { setting ->
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        val words = remember { TypingRecorder.countWords(ctx) }
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
            scope.launch(Dispatchers.IO) {
                ctx.contentResolver.openOutputStream(uri)?.use { TypingRecorder.export(ctx, it) }
            }
        }
        Preference(
            name = setting.title,
            description = pluralStringResource(R.plurals.cadmus_recorded_words, words, words),
            onClick = {
                launcher.launch(IntentUtils.getResolvableTypeIntent(ctx, "application/json")
                    .setAction(Intent.ACTION_CREATE_DOCUMENT)
                    .putExtra(Intent.EXTRA_TITLE, "cadmus-typing-${TypingRecorder.today()}.jsonl"))
            }
        )
    },
    Setting(context, DELETE_TYPING, R.string.cadmus_delete_typing) { setting ->
        val ctx = LocalContext.current
        var ask by remember { mutableStateOf(false) }
        var words by remember { mutableIntStateOf(0) }
        Preference(name = setting.title, onClick = { words = TypingRecorder.countWords(ctx); ask = true })
        if (ask) ConfirmationDialog(
            onDismissRequest = { ask = false },
            onConfirmed = {
                TypingRecorder.delete(ctx)
                Toast.makeText(ctx, R.string.cadmus_deleted_typing, Toast.LENGTH_SHORT).show()
            },
            title = { Text(setting.title) },
            content = { Text(pluralStringResource(R.plurals.cadmus_delete_typing_question, words, words)) },
            confirmButtonText = stringResource(R.string.delete)
        )
    },
)

@Composable
fun TypingRecorderSwitch() = SettingsActivity.settingsContainer[TypingRecorder.PREF_RECORD_TYPING]!!.Preference()
