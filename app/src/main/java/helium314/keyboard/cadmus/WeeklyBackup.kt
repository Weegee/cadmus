// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.content.edit
import androidx.core.net.toUri
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Saves the picked parts once a week into a folder of the user, while the phone is not in use. */
object WeeklyBackup {
    const val PREF_ON = "cadmus_weekly_backup"
    const val PREF_FOLDER = "cadmus_backup_folder"
    const val PREF_LAST = "cadmus_last_backup"
    const val PREF_FAILED = "cadmus_backup_failed"
    const val PREF_PARTS = "cadmus_backup_parts"
    const val KEPT_FILES = 5
    private const val TAG = "WeeklyBackup"
    private const val JOB = 1
    private val interval = TimeUnit.DAYS.toMillis(7)
    private val fileName = "Cadmus_weekly_\\d{4}-\\d{2}-\\d{2}.*\\.zip".toRegex()

    /** Everything but the clipboard, which may hold passwords, until the user picks. */
    fun parts(prefs: SharedPreferences): Set<Backup.Part> {
        val names = prefs.getStringSet(PREF_PARTS, null) ?: return Backup.Part.entries.toSet() - Backup.Part.CLIPBOARD
        return Backup.Part.entries.filterTo(LinkedHashSet()) { it.name in names }
    }

    fun setParts(prefs: SharedPreferences, parts: Set<Backup.Part>) =
        prefs.edit { putStringSet(PREF_PARTS, parts.mapTo(HashSet()) { it.name }) }

    fun folder(prefs: SharedPreferences): Uri? = prefs.getString(PREF_FOLDER, null)?.toUri()

    /** the folder as the user knows it, such as Documents/Cadmus */
    fun folderName(folder: Uri): String = DocumentsContract.getTreeDocumentId(folder).substringAfter(':').ifEmpty { folder.authority.orEmpty() }

    fun last(prefs: SharedPreferences): Long? = prefs.getLong(PREF_LAST, 0).takeIf { it > 0 }

    fun today(): LocalDate = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate()

    /**
     * Waits for the next backup, or stops waiting. The app is started after each boot because it is the keyboard, so
     * calling this at its start is enough, without the permission to be started at boot.
     */
    fun schedule(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val prefs = context.prefs()
        if (!prefs.getBoolean(PREF_ON, false) || folder(prefs) == null) return scheduler.cancel(JOB)
        val wait = waitingTime(System.currentTimeMillis(), last(prefs), prefs.getBoolean(PREF_FAILED, false))
        scheduler.schedule(JobInfo.Builder(JOB, ComponentName(context, WeeklyBackupService::class.java))
            .setMinimumLatency(wait)
            .setOverrideDeadline(wait + TimeUnit.DAYS.toMillis(1))
            .setRequiresDeviceIdle(true)
            .build())
    }

    /** after a failure the next try is a day away, not a week */
    fun waitingTime(now: Long, last: Long?, hasFailed: Boolean): Long = when {
        hasFailed -> TimeUnit.DAYS.toMillis(1)
        last == null || last > now -> 0
        else -> maxOf(0, last + interval - now)
    }

    /** @return whether it worked */
    fun run(context: Context): Boolean {
        val prefs = context.prefs()
        val result = runCatching { save(context, folder(prefs) ?: throw IOException("no folder")) }
        result.exceptionOrNull()?.let { Log.w(TAG, "no weekly backup", it) }
        prefs.edit {
            putBoolean(PREF_FAILED, result.isFailure)
            if (result.isSuccess) putLong(PREF_LAST, System.currentTimeMillis())
        }
        return result.isSuccess
    }

    private fun save(context: Context, folder: Uri) {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val file = DocumentsContract.createDocument(resolver, parent, "application/zip", "Cadmus_weekly_${today()}.zip")
            ?: throw IOException("can't create the file")
        try {
            val out = resolver.openOutputStream(file) ?: throw IOException("can't open the file")
            Backup.write(context, parts(context.prefs()), out)
        } catch (e: Exception) { // half a backup is worse than none
            runCatching { DocumentsContract.deleteDocument(resolver, file) }
            throw e
        }
        runCatching { deleteOld(context, folder) }.onFailure { Log.w(TAG, "old backups stay", it) }
    }

    private fun deleteOld(context: Context, folder: Uri) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val files = mutableListOf<Pair<String, String>>() // name, id
        context.contentResolver.query(children, arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID), null, null, null)?.use {
            while (it.moveToNext()) files.add(it.getString(0).orEmpty() to it.getString(1))
        }
        val outdated = outdated(files.map { it.first })
        files.filter { it.first in outdated }.forEach {
            DocumentsContract.deleteDocument(context.contentResolver, DocumentsContract.buildDocumentUriUsingTree(folder, it.second))
        }
    }

    /** all but the newest weekly backups; other files are none of our business */
    fun outdated(names: List<String>) = names.filter { it.matches(fileName) }.sortedDescending().drop(KEPT_FILES)
}

class WeeklyBackupService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        thread {
            WeeklyBackup.run(this)
            jobFinished(params, false)
            WeeklyBackup.schedule(this)
        }
        return true
    }

    override fun onStopJob(params: JobParameters) = true
}
