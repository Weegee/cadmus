// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.provider.UserDictionary
import androidx.annotation.StringRes
import androidx.core.content.edit
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.FileUtils
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.database.Database
import helium314.keyboard.latin.dictionary.history.UserHistoryDictUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ChecksumCalculator
import helium314.keyboard.latin.utils.DeviceProtectedUtils
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.LayoutUtilsCustom
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.protectedPrefs
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Writes and reads the backup, a ZIP file. The user picks the parts, and what is not picked stays as it is.
 * The files inside keep the names of HeliBoard, so its backups can be read as well.
 */
object Backup {
    enum class Part(@StringRes val title: Int) {
        SETTINGS(R.string.cadmus_backup_settings),
        OWN_WORDS(R.string.cadmus_backup_own_words),
        LEARNED_WORDS(R.string.cadmus_backup_learned_words),
        BLOCKED_WORDS(R.string.cadmus_backup_blocked_words),
        CLIPBOARD(R.string.cadmus_section_clipboard),
        SWIPE_LIBRARY(R.string.cadmus_backup_swipe_library);
    }

    class NotABackup(message: String) : IOException(message)

    @Serializable
    private class OwnWord(val word: String, val shortcut: String? = null, val weight: Int = 250, val locale: String? = null)

    private const val TAG = "Backup"
    private const val PREFS = "preferences.json"
    private const val PROTECTED_PREFS = "protected_preferences.json"
    private const val SNIPPETS = "snippets.json"
    private const val OWN_WORDS = "own_words.json"
    private const val PROTECTED_FOLDER = "unprotected/"

    /** Settings of these versions would need a conversion, which Cadmus does not have. Cadmus itself counts from 100. */
    private val oldHeliBoardVersions = 1000..4199

    /** belongs to this phone: where it saves, and which swipe library it trusts */
    private val stays = setOf(WeeklyBackup.PREF_ON, WeeklyBackup.PREF_FOLDER, WeeklyBackup.PREF_LAST, WeeklyBackup.PREF_FAILED,
        Settings.PREF_LIBRARY_CHECKSUM)

    private val patterns = listOf(
        "blacklists/.*\\.txt" to Part.BLOCKED_WORDS,
        // no period expected at the end, or older backups could not be restored
        "layouts/.*${LayoutUtilsCustom.CUSTOM_LAYOUT_PREFIX}+\\..{0,4}" to Part.SETTINGS,
        "dicts/.*/.*user\\.dict" to Part.SETTINGS,
        "UserHistoryDictionary.*/UserHistoryDictionary.*\\.(body|header)" to Part.LEARNED_WORDS,
        "new_words\\.txt" to Part.LEARNED_WORDS, // the counts of words on the way to being learned
        Regex.escape(TouchLearning.FILE) to Part.SETTINGS,
        Regex.escape(SlipLearning.FILE) to Part.SETTINGS,
        "custom_background_image.*" to Part.SETTINGS,
        "custom_font" to Part.SETTINGS,
        "custom_emoji_font" to Part.SETTINGS,
        "clipboard/.*" to Part.CLIPBOARD,
        Regex.escape(JniUtils.JNI_LIB_IMPORT_FILE_NAME) to Part.SWIPE_LIBRARY,
    ).map { it.first.toRegex() to it.second }

    fun hasSwipeLibrary(context: Context) = File(context.filesDir, JniUtils.JNI_LIB_IMPORT_FILE_NAME).isFile

    // region writing

    fun write(context: Context, parts: Set<Part>, out: OutputStream) = ZipOutputStream(out).use { zip ->
        fun add(name: String, content: (OutputStream) -> Unit) {
            zip.putNextEntry(ZipEntry(name))
            content(zip)
            zip.closeEntry()
        }
        folders(context).forEach { (prefix, folder) ->
            filesIn(folder).filter { partOf(it) in parts }.forEach { path ->
                add(prefix + path) { out -> File(folder, path).inputStream().use { it.copyTo(out) } }
            }
        }
        val prefs = context.prefs()
        if (Part.CLIPBOARD in parts) {
            val database = context.getDatabasePath(Database.NAME)
            if (database.exists()) add(Database.NAME) { out -> database.inputStream().use { it.copyTo(out) } }
        }
        if (Part.OWN_WORDS in parts) {
            add(SNIPPETS) { it.write(Json.encodeToString(Snippets.read(prefs)).toByteArray()) }
            add(OWN_WORDS) { it.write(Json.encodeToString(readOwnWords(context)).toByteArray()) }
        }
        if (Part.SETTINGS in parts) {
            add(PREFS) { it.write(toLines(prefs.all - stays - Settings.PREF_SNIPPETS).toByteArray()) }
            add(PROTECTED_PREFS) { it.write(toLines(context.protectedPrefs().all - stays).toByteArray()) }
        }
    }

    private fun folders(context: Context) = listOf("" to context.filesDir!!, PROTECTED_FOLDER to DeviceProtectedUtils.getFilesDir(context))
        .distinctBy { it.second.canonicalPath }

    private fun filesIn(folder: File) = folder.walk().filter { it.isFile }.map { it.relativeTo(folder).path }.toList()

    private fun partOf(path: String): Part? = patterns.firstOrNull { path.matches(it.first) }?.second

    // endregion

    // region reading

    /** the parts this backup has */
    fun partsIn(input: InputStream): Set<Part> {
        val parts = sortedSetOf<Part>()
        ZipInputStream(input).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                when (entry.name) {
                    PREFS -> {
                        parts.add(Part.SETTINGS)
                        // older backups have the snippets among the settings
                        if ("\"${Settings.PREF_SNIPPETS}\":" in zip.readBytes().decodeToString()) parts.add(Part.OWN_WORDS)
                    }
                    PROTECTED_PREFS -> parts.add(Part.SETTINGS)
                    SNIPPETS, OWN_WORDS -> parts.add(Part.OWN_WORDS)
                    Database.NAME -> parts.add(Part.CLIPBOARD)
                    else -> partOf(entry.name.removePrefix(PROTECTED_FOLDER))?.let { parts.add(it) }
                }
            }
        }
        return parts
    }

    /** Replaces the picked [parts]. If anything goes wrong, everything is as before and the reason is thrown. */
    fun restore(context: Context, parts: Set<Part>, input: InputStream) {
        val new = File(context.noBackupFilesDir, "restore_new")
        val old = File(context.noBackupFilesDir, "restore_old")
        new.deleteRecursively()
        old.deleteRecursively()
        try {
            unpack(input, new)
            replace(context, parts, new, old)
            TouchLearning.init(context)
            SlipLearning.init(context)
        } finally {
            new.deleteRecursively()
            old.deleteRecursively()
        }
    }

    private fun unpack(input: InputStream, target: File) {
        var isBackup = false
        ZipInputStream(input).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                val name = entry.name
                val isKnown = name in setOf(PREFS, PROTECTED_PREFS, SNIPPETS, OWN_WORDS, Database.NAME)
                    || partOf(name.removePrefix(PROTECTED_FOLDER)) != null
                if (entry.isDirectory || !isKnown) return@forEach
                val file = File(target, name)
                if (!file.canonicalPath.startsWith(target.canonicalPath + File.separator)) {
                    Log.w(TAG, "skipping a file that would end up outside of the backup")
                    return@forEach
                }
                FileUtils.copyStreamToNewFile(zip, file)
                isBackup = true
            }
        }
        if (!isBackup) throw NotABackup("no known file inside")
    }

    private fun replace(context: Context, parts: Set<Part>, new: File, old: File) {
        val prefs = context.prefs()
        val protectedPrefs = context.protectedPrefs()
        val oldPrefs = prefs.all.toMap()
        val oldProtectedPrefs = protectedPrefs.all.toMap()
        val moved = mutableListOf<Pair<File, File>>() // from, to
        val added = mutableListOf<File>()
        fun move(from: File, to: File) {
            to.parentFile?.mkdirs()
            if (!from.renameTo(to)) from.copyTo(to, true).also { from.delete() }
        }
        forgetFiles()
        try {
            folders(context).forEach { (prefix, folder) ->
                val newFolder = File(new, prefix)
                val replaced = parts.filter { it != Part.SWIPE_LIBRARY || isTrustedLibrary(newFolder) }
                filesIn(folder).filter { partOf(it) in replaced }.forEach { path ->
                    val kept = File(old, "$prefix/$path")
                    move(File(folder, path), kept)
                    moved.add(kept to File(folder, path))
                }
                if (newFolder.isDirectory) filesIn(newFolder).filter { partOf(it) in replaced }.forEach { path ->
                    val file = File(folder, path)
                    move(File(newFolder, path), file)
                    if (partOf(path) == Part.SWIPE_LIBRARY) file.setReadOnly()
                    added.add(file)
                }
            }
            val backupPrefs = File(new, PREFS).takeIf { it.exists() }?.let { fromLines(it.readLines()) }
            if (Part.SETTINGS in parts && backupPrefs != null) {
                if (backupPrefs[Settings.PREF_VERSION_CODE] in oldHeliBoardVersions)
                    throw IOException(context.getString(R.string.backup_too_old))
                val hasSnippets = Part.OWN_WORDS in parts && !File(new, SNIPPETS).exists()
                val kept = if (hasSnippets) stays else stays + Settings.PREF_SNIPPETS
                write(prefs, backupPrefs - kept + oldPrefs.filterKeys { it in kept })
                File(new, PROTECTED_PREFS).takeIf { it.exists() }?.let {
                    write(protectedPrefs, fromLines(it.readLines()) - stays + oldProtectedPrefs.filterKeys { key -> key in stays })
                }
            }
            if (Part.SWIPE_LIBRARY in parts && File(context.filesDir, JniUtils.JNI_LIB_IMPORT_FILE_NAME) in added)
                protectedPrefs.edit(commit = true) { remove(Settings.PREF_LIBRARY_CHECKSUM) } // it is the known one
            if (Part.OWN_WORDS in parts) {
                File(new, SNIPPETS).takeIf { it.exists() }?.let { Snippets.write(prefs, Json.decodeFromString(it.readText())) }
                File(new, OWN_WORDS).takeIf { it.exists() }?.let { addOwnWords(context, Json.decodeFromString(it.readText())) }
            }
            PinnedOrder.load(prefs) // the restored order, before the clips are read in and sorted by it
            val database = File(new, Database.NAME)
            if (Part.CLIPBOARD in parts && database.exists()) {
                val restored = context.getDatabasePath(Database.NAME + "_restored")
                move(database, restored)
                Database.copyFromDb(restored, context)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "backup not restored", t)
            added.forEach { it.delete() }
            moved.forEach { (from, to) -> move(from, to) }
            write(prefs, oldPrefs)
            write(protectedPrefs, oldProtectedPrefs)
            throw t
        } finally {
            forgetFiles()
            PinnedOrder.load(context.prefs()) // also after a rollback or with the settings alone
            ClipboardDao.getInstance(context)?.sort()
        }
    }

    /** words from the old files must not be written over the new ones */
    private fun forgetFiles() {
        UserHistoryDictUtils.forgetAll()
        BlockedWords.forgetAll()
        NewWords.forgetAll()
    }

    /** Native code runs with all rights of the keyboard, so from a file only the library with the known checksum is taken. */
    private fun isTrustedLibrary(folder: File): Boolean {
        val library = File(folder, JniUtils.JNI_LIB_IMPORT_FILE_NAME)
        return library.isFile && ChecksumCalculator.checksum(library) == JniUtils.expectedDefaultChecksum()
    }

    // endregion

    // region the personal dictionary of Android

    private fun readOwnWords(context: Context): List<OwnWord> {
        val columns = arrayOf(UserDictionary.Words.WORD, UserDictionary.Words.SHORTCUT, UserDictionary.Words.FREQUENCY, UserDictionary.Words.LOCALE)
        return context.contentResolver.query(UserDictionary.Words.CONTENT_URI, columns, null, null, null)?.use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor else null }
                .map { OwnWord(it.getString(0).orEmpty(), it.getString(1), it.getInt(2), it.getString(3)) }
                .filter { it.word.isNotEmpty() }.toList()
        }.orEmpty()
    }

    /** Only adds what is missing: other apps use this dictionary too. */
    private fun addOwnWords(context: Context, words: List<OwnWord>) {
        val present = readOwnWords(context).mapTo(HashSet()) { it.word to it.locale }
        words.filter { it.word to it.locale !in present }.forEach {
            context.contentResolver.insert(UserDictionary.Words.CONTENT_URI, ContentValues().apply {
                put(UserDictionary.Words.WORD, it.word)
                put(UserDictionary.Words.SHORTCUT, it.shortcut)
                put(UserDictionary.Words.FREQUENCY, it.weight)
                put(UserDictionary.Words.LOCALE, it.locale)
                put(UserDictionary.Words.APP_ID, 0)
            })
        }
    }

    // endregion

    // region settings as text: a line with the type, then a line of JSON

    private fun toLines(settings: Map<String, *>): String {
        fun <T> of(values: Map<String, T>, encode: (Map<String, T>) -> String) = encode(values)
        @Suppress("UNCHECKED_CAST")
        return listOf(
            "boolean settings", of(settings.filterValues { it is Boolean } as Map<String, Boolean>) { Json.encodeToString(it) },
            "int settings", of(settings.filterValues { it is Int } as Map<String, Int>) { Json.encodeToString(it) },
            "long settings", of(settings.filterValues { it is Long } as Map<String, Long>) { Json.encodeToString(it) },
            "float settings", of(settings.filterValues { it is Float } as Map<String, Float>) { Json.encodeToString(it) },
            "string settings", of(settings.filterValues { it is String } as Map<String, String>) { Json.encodeToString(it) },
            "string set settings", of(settings.filterValues { it is Set<*> } as Map<String, Set<String>>) { Json.encodeToString(it) },
        ).joinToString("\n")
    }

    private fun fromLines(lines: List<String>): Map<String, Any> = lines.zipWithNext().flatMap { (type, json) ->
        when (type) {
            "boolean settings" -> Json.decodeFromString<Map<String, Boolean>>(json)
            "int settings" -> Json.decodeFromString<Map<String, Int>>(json)
            "long settings" -> Json.decodeFromString<Map<String, Long>>(json)
            "float settings" -> Json.decodeFromString<Map<String, Float>>(json)
            "string settings" -> Json.decodeFromString<Map<String, String>>(json)
            "string set settings" -> Json.decodeFromString<Map<String, Set<String>>>(json)
            else -> emptyMap()
        }.entries
    }.associate { it.key to it.value }

    private fun write(prefs: SharedPreferences, settings: Map<String, *>) = prefs.edit(commit = true) {
        clear()
        settings.forEach { (key, value) ->
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                is Float -> putFloat(key, value)
                is String -> putString(key, value)
                is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
    }

    // endregion
}
