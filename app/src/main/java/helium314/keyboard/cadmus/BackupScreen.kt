// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import helium314.keyboard.dictionarypack.DictionaryPackConstants
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import helium314.keyboard.latin.R
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.LayoutUtilsCustom
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.NextScreenIcon
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.settings.preferences.Preference
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** when the last backup ran, or why there is none */
@Composable
fun lastBackupText(): String {
    val prefs = changingPrefs()
    val last = WeeklyBackup.last(prefs)
    return when {
        prefs.getBoolean(WeeklyBackup.PREF_ON, false) && prefs.getBoolean(WeeklyBackup.PREF_FAILED, false) ->
            stringResource(R.string.cadmus_backup_failed)
        last != null -> stringResource(R.string.cadmus_backup_last, DateUtils.formatDateTime(LocalContext.current, last,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_TIME))
        else -> stringResource(R.string.cadmus_backup_never)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = changingPrefs()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var isBusy by remember { mutableStateOf(false) }
    var restoreFrom: Pair<Uri, Set<Backup.Part>>? by remember { mutableStateOf(null) }
    val parts = WeeklyBackup.parts(prefs)
    val folder = WeeklyBackup.folder(prefs)
    val isWeekly = prefs.getBoolean(WeeklyBackup.PREF_ON, false) && folder != null

    /** does [work] away from the screen and shows the text it returns */
    fun run(work: suspend () -> String?) = scope.launch {
        isBusy = true
        val message = withContext(Dispatchers.IO) { work() }
        isBusy = false
        message?.let { snackbar.showSnackbar(it) }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        folder?.takeIf { it != uri }?.let { runCatching { ctx.contentResolver.releasePersistableUriPermission(it, flags) } }
        ctx.contentResolver.takePersistableUriPermission(uri, flags)
        prefs.edit { putString(WeeklyBackup.PREF_FOLDER, uri.toString()).putBoolean(WeeklyBackup.PREF_ON, true) }
        run { // the first one right away shows whether the folder works
            val works = WeeklyBackup.run(ctx)
            WeeklyBackup.schedule(ctx)
            ctx.getString(if (works) R.string.cadmus_backup_saved else R.string.cadmus_backup_folder_failed)
        }
    }
    val fileCreator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) run {
            try {
                val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("can't open the file")
                Backup.write(ctx, parts, out)
                prefs.edit { putLong(WeeklyBackup.PREF_LAST, System.currentTimeMillis()) }
                WeeklyBackup.schedule(ctx)
                ctx.getString(R.string.cadmus_backup_saved)
            } catch (e: Exception) {
                Log.w("BackupScreen", "backup not written", e)
                ctx.getString(R.string.backup_error, e.message)
            }
        }
    }
    val fileOpener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run {
            val found = runCatching { ctx.contentResolver.openInputStream(uri)?.use { Backup.partsIn(it) } }.getOrNull().orEmpty()
            if (found.isEmpty()) ctx.getString(R.string.cadmus_not_a_backup)
            else null.also { restoreFrom = uri to found }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.cadmus_page_backup)) }, navigationIcon = { BackButton(onClickBack) }) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            fun switchWeekly(on: Boolean) {
                if (on && folder == null) return folderPicker.launch(null)
                prefs.edit { putBoolean(WeeklyBackup.PREF_ON, on) }
                WeeklyBackup.schedule(ctx)
            }
            SettingsCard(listOfNotNull(
                { Preference(stringResource(R.string.cadmus_backup_weekly), { switchWeekly(!isWeekly) }, description = lastBackupText()) {
                    Switch(isWeekly, { switchWeekly(it) })
                } },
                if (folder == null) null else ({
                    Preference(stringResource(R.string.cadmus_backup_folder), { folderPicker.launch(folder) },
                        description = stringResource(R.string.cadmus_backup_folder_summary, WeeklyBackup.folderName(folder), WeeklyBackup.KEPT_FILES)
                    ) { NextScreenIcon() }
                })
            ))
            SettingsHeading(stringResource(R.string.cadmus_backup_what))
            PartsCard(availableParts(ctx), parts) { WeeklyBackup.setParts(prefs, it) }
            val save: @Composable (Modifier) -> Unit = { modifier ->
                Button(
                    onClick = { fileCreator.launch("Cadmus_${WeeklyBackup.today()}.zip") },
                    enabled = !isBusy && parts.isNotEmpty(),
                    modifier = modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.cadmus_backup_now)) }
            }
            val restore: @Composable (Modifier) -> Unit = { modifier ->
                FilledTonalButton(
                    onClick = { fileOpener.launch(arrayOf("application/zip", "application/octet-stream")) },
                    enabled = !isBusy,
                    modifier = modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.cadmus_backup_restore)) }
            }
            // side by side, large font would break the labels apart
            if (LocalDensity.current.fontScale > 1.3f) Column(Modifier.padding(top = 18.dp), Arrangement.spacedBy(8.dp)) {
                save(Modifier.fillMaxWidth())
                restore(Modifier.fillMaxWidth())
            } else Row(Modifier.padding(top = 18.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                save(Modifier.weight(1f))
                restore(Modifier.weight(1f))
            }
            if (isBusy) CircularProgressIndicator(Modifier.padding(top = 16.dp).align(Alignment.CenterHorizontally))
            BottomSpace()
        }
    }

    restoreFrom?.let { (uri, found) ->
        var picked by remember(uri) { mutableStateOf(found) }
        ThreeButtonAlertDialog(
            onDismissRequest = { restoreFrom = null },
            title = { Text(stringResource(R.string.cadmus_restore_what)) },
            confirmButtonText = stringResource(R.string.cadmus_backup_restore),
            checkOk = { picked.isNotEmpty() },
            scrollContent = true,
            onConfirmed = {
                run {
                    val hadLibrary = JniUtils.sHaveGestureLib
                    val error = runCatching {
                        val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("can't open the file")
                        Settings.getInstance().stopListener()
                        input.use { Backup.restore(ctx, picked, it) }
                    }.exceptionOrNull()
                    withContext(Dispatchers.Main) { onRestored(ctx) }
                    if (error == null && !hadLibrary && Backup.hasSwipeLibrary(ctx))
                        Runtime.getRuntime().exit(0) // the app starts again and loads the library
                    if (error == null) ctx.getString(R.string.backup_restored) else ctx.getString(R.string.restore_error, error.message)
                }
            },
            content = {
                Column {
                    Text(stringResource(R.string.cadmus_restore_replaces), Modifier.padding(bottom = 8.dp))
                    PartsCard(found.toList(), picked) { picked = it }
                }
            }
        )
    }
}

private fun availableParts(context: Context) =
    Backup.Part.entries.filter { it != Backup.Part.SWIPE_LIBRARY || Backup.hasSwipeLibrary(context) }

@Composable
private fun PartsCard(available: List<Backup.Part>, picked: Set<Backup.Part>, onChange: (Set<Backup.Part>) -> Unit) =
    SettingsCard(available.map { part -> {
        val isPicked = part in picked
        Row(
            Modifier.fillMaxWidth()
                .toggleable(isPicked, role = Role.Checkbox) { onChange(if (it) picked + part else picked - part) }
                .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            Arrangement.spacedBy(16.dp), Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(part.title), style = MaterialTheme.typography.bodyLarge)
                if (part == Backup.Part.CLIPBOARD)
                    Text(stringResource(R.string.cadmus_backup_private), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Checkbox(isPicked, null)
        }
    } })

/** everything that keeps settings, layouts or words in memory reads them again */
private fun onRestored(context: Context) {
    checkVersionUpgrade(context)
    Settings.getInstance().startListener()
    SubtypeSettings.reloadEnabledSubtypes(context)
    context.sendBroadcast(Intent(DictionaryPackConstants.NEW_DICTIONARY_INTENT_ACTION).setPackage(context.packageName))
    LayoutUtilsCustom.onLayoutFileChanged()
    LayoutUtilsCustom.removeMissingLayouts(context)
    WeeklyBackup.schedule(context)
    (context.getActivity() as? SettingsActivity)?.prefChanged()
    SupportedEmojis.load(context)
    KeyboardSwitcher.getInstance().setThemeNeedsReload()
}
