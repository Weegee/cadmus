// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.IntentUtils
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.preferences.Preference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

const val DEBUG_LOG = "cadmus_debug_log"
const val SAVE_DEBUG_LOG = "cadmus_save_debug_log"
const val SHARE_DEBUG_LOG = "cadmus_share_debug_log"
const val DELETE_DEBUG_LOG = "cadmus_delete_debug_log"

/** The rows of [createDebugLogSettings], in their order. */
val DEBUG_LOG_ROWS = listOf(DEBUG_LOG, SAVE_DEBUG_LOG, SHARE_DEBUG_LOG, DELETE_DEBUG_LOG)

private fun copyToShare(context: Context) = CadmusLog.shared(context.cacheDir).let { file ->
    file.parentFile?.mkdirs()
    file.outputStream().use(CadmusLog.log::writeTo)
    FileProvider.getUriForFile(context, context.packageName + ".debuglog", file)
}

private fun toast(context: Context, text: Int) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

/**
 * The debug log in the settings. There is no switch that stops the hiding of private data: what it hides in a
 * keyboard are the messages of errors, and those can hold what was typed.
 */
fun createDebugLogSettings(context: Context) = listOf(
    Setting(context, DEBUG_LOG, R.string.cadmus_debug_log, R.string.cadmus_debug_log_summary) { setting ->
        var enabled by remember { mutableStateOf(CadmusLog.log.enabled) }
        fun set(value: Boolean) {
            CadmusLog.log.enabled = value
            enabled = value
        }
        Preference(name = setting.title, description = setting.description, onClick = { set(!enabled) },
            icon = R.drawable.ic_settings_about_log) {
            Switch(checked = enabled, onCheckedChange = ::set)
        }
    },
    Setting(context, SAVE_DEBUG_LOG, R.string.cadmus_save_debug_log, R.string.cadmus_save_debug_log_summary) { setting ->
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = result.data?.data
            if (result.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    runCatching { checkNotNull(ctx.contentResolver.openOutputStream(uri, "wt")).use(CadmusLog.log::writeTo) }
                }
                toast(ctx, if (saved.isSuccess) R.string.cadmus_debug_log_saved else R.string.cadmus_debug_log_save_failed)
            }
        }
        Preference(name = setting.title, description = setting.description, onClick = {
            launcher.launch(IntentUtils.getResolvableTypeIntent(ctx, "application/json")
                .setAction(Intent.ACTION_CREATE_DOCUMENT)
                .putExtra(Intent.EXTRA_TITLE, "cadmus-debug-${LocalDate.now()}.jsonl"))
        }, icon = R.drawable.sym_keyboard_copy_rounded)
    },
    Setting(context, SHARE_DEBUG_LOG, R.string.cadmus_share_debug_log, R.string.cadmus_share_debug_log_summary) { setting ->
        val ctx = LocalContext.current
        val scope = rememberCoroutineScope()
        Preference(name = setting.title, description = setting.description, onClick = {
            scope.launch {
                runCatching {
                    val uri = withContext(Dispatchers.IO) { copyToShare(ctx) }
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    send.clipData = ClipData.newRawUri(null, uri)
                    ctx.startActivity(Intent.createChooser(send, null))
                }.onFailure { toast(ctx, R.string.cadmus_debug_log_share_failed) }
            }
        }, icon = R.drawable.sym_keyboard_send_rounded)
    },
    Setting(context, DELETE_DEBUG_LOG, R.string.cadmus_delete_debug_log) { setting ->
        val ctx = LocalContext.current
        var ask by remember { mutableStateOf(false) }
        Preference(name = setting.title, onClick = { ask = true }, icon = R.drawable.ic_bin_rounded)
        if (ask) ConfirmationDialog(
            onDismissRequest = { ask = false },
            onConfirmed = {
                CadmusLog.log.clear()
                CadmusLog.shared(ctx.cacheDir).delete()
                toast(ctx, R.string.cadmus_deleted_debug_log)
            },
            title = { Text(setting.title) },
            content = { Text(stringResource(R.string.cadmus_delete_debug_log_question)) },
            confirmButtonText = stringResource(R.string.delete)
        )
    },
)
