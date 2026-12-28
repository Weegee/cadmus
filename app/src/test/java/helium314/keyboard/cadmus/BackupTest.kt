// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.database.ClipboardDao
import android.content.Context
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.cadmus.Backup.Part
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.protectedPrefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.prefs()
    private val blocked = File(context.filesDir, "blacklists/de.txt")
    private val learned = File(context.filesDir, "UserHistoryDictionary.de/UserHistoryDictionary.de.body")
    private val library = File(context.filesDir, JniUtils.JNI_LIB_IMPORT_FILE_NAME)

    private fun write(file: File, text: String) = file.apply { parentFile!!.mkdirs() }.writeText(text)

    private fun backup(parts: Set<Part>) = ByteArrayOutputStream().also { Backup.write(context, parts, it) }.toByteArray()

    private fun zip(vararg files: Pair<String, String>) = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()

    private fun settings(vararg numbers: Pair<String, Int>, strings: String = "{}") = "boolean settings\n{}\nint settings\n{" +
        numbers.joinToString { "\"${it.first}\":${it.second}" } + "}\nlong settings\n{}\nfloat settings\n{}\nstring settings\n$strings\nstring set settings\n{}"

    @Test fun `the order of pinned clips comes back with the backup`() {
        val dao = ClipboardDao.getInstance(context)!!
        fun texts() = dao.getAll().map { it.text }
        dao.clear()
        PinnedOrder.load(prefs)
        dao.addClip(1, true, "a")
        dao.addClip(2, true, "b")
        dao.movePinned(1, 0) // a above the newer b
        val parts = setOf(Part.SETTINGS, Part.CLIPBOARD)
        val zip = backup(parts)
        dao.movePinned(1, 0)
        assertEquals(listOf<String?>("b", "a"), texts())
        Backup.restore(context, parts, zip.inputStream())
        assertEquals(listOf<String?>("a", "b"), texts())
        dao.clear()
    }

    @Test fun `what is saved comes back`() {
        write(blocked, "alt")
        write(learned, "alt")
        prefs.edit(commit = true) { putString("test", "alt").putInt("number", 1).putStringSet("set", setOf("a", "b")) }
        Snippets.write(prefs, mapOf("mfg" to "Mit freundlichen Grüßen"))
        val zip = backup(Part.entries.toSet())
        write(blocked, "neu")
        write(learned, "neu")
        prefs.edit(commit = true) { clear().putString("test", "neu").putString("new", "x") }
        Backup.restore(context, Part.entries.toSet(), zip.inputStream())
        assertEquals("alt", blocked.readText())
        assertEquals("alt", learned.readText())
        assertEquals("alt", prefs.getString("test", null))
        assertEquals(1, prefs.getInt("number", 0))
        assertEquals(setOf("a", "b"), prefs.getStringSet("set", null))
        assertFalse(prefs.contains("new"))
        assertEquals(mapOf("mfg" to "Mit freundlichen Grüßen"), Snippets.read(prefs))
    }

    @Test fun `the counts of new words come back with the learned words`() {
        NewWords.of(context).set("blorf", 1)
        NewWords.of(context).set("weg", -2) // deleted by the user
        val zip = backup(setOf(Backup.Part.LEARNED_WORDS))
        NewWords.of(context).set("blorf", 2)
        NewWords.of(context).clear()
        NewWords.of(context).set("neu", 1)
        Backup.restore(context, setOf(Backup.Part.LEARNED_WORDS), zip.inputStream())
        assertEquals(1, NewWords.of(context).count("blorf"))
        assertEquals(-2, NewWords.of(context).count("weg"))
        assertEquals(0, NewWords.of(context).count("neu"))
        NewWords.of(context).clear()
    }

    @Test fun `only the picked parts are replaced`() {
        write(blocked, "alt")
        write(learned, "alt")
        prefs.edit(commit = true) { putString("test", "alt") }
        val zip = backup(Part.entries.toSet())
        write(blocked, "neu")
        write(learned, "neu")
        prefs.edit(commit = true) { putString("test", "neu") }
        Snippets.write(prefs, mapOf("a" to "b"))
        Backup.restore(context, setOf(Part.BLOCKED_WORDS), zip.inputStream())
        assertEquals("alt", blocked.readText())
        assertEquals("neu", learned.readText())
        assertEquals("neu", prefs.getString("test", null))
        Backup.restore(context, setOf(Part.SETTINGS), zip.inputStream())
        assertEquals("alt", prefs.getString("test", null))
        assertEquals(mapOf("a" to "b"), Snippets.read(prefs))
    }

    @Test fun `only the picked parts are saved`() {
        write(blocked, "x")
        write(learned, "x")
        assertEquals(setOf(Part.BLOCKED_WORDS), Backup.partsIn(backup(setOf(Part.BLOCKED_WORDS)).inputStream()))
        assertEquals(setOf(Part.SETTINGS), Backup.partsIn(backup(setOf(Part.SETTINGS)).inputStream()))
    }

    @Test fun `where this phone saves is neither saved nor replaced`() {
        prefs.edit(commit = true) { putBoolean(WeeklyBackup.PREF_ON, true).putString(WeeklyBackup.PREF_FOLDER, "content://here") }
        context.protectedPrefs().edit(commit = true) { putString(Settings.PREF_LIBRARY_CHECKSUM, "mine") }
        val zip = backup(setOf(Part.SETTINGS))
        assertFalse("content://here" in zip.decodeToString())
        Backup.restore(context, setOf(Part.SETTINGS), zip.inputStream())
        assertTrue(prefs.getBoolean(WeeklyBackup.PREF_ON, false))
        assertEquals("content://here", prefs.getString(WeeklyBackup.PREF_FOLDER, null))
        assertEquals("mine", context.protectedPrefs().getString(Settings.PREF_LIBRARY_CHECKSUM, null))
    }

    @Test fun `older backups have the snippets in the settings`() {
        val old = zip("preferences.json" to settings(strings = "{\"${Settings.PREF_SNIPPETS}\":\"{\\\"a\\\":\\\"b\\\"}\"}"))
        assertEquals(setOf(Part.SETTINGS, Part.OWN_WORDS), Backup.partsIn(old.inputStream()))
        Backup.restore(context, setOf(Part.SETTINGS, Part.OWN_WORDS), old.inputStream())
        assertEquals(mapOf("a" to "b"), Snippets.read(prefs))
    }

    @Test fun `after an error everything is as before`() {
        write(blocked, "mine")
        prefs.edit(commit = true) { putString("test", "mine") }
        val tooOld = zip("blacklists/de.txt" to "other", "blacklists/en.txt" to "other", "preferences.json" to settings(Settings.PREF_VERSION_CODE to 3000))
        val broken = zip("blacklists/de.txt" to "other", "preferences.json" to "int settings\nbroken")
        listOf(tooOld, broken).forEach {
            assertFailsWith<Exception> { Backup.restore(context, Part.entries.toSet(), it.inputStream()) }
            assertEquals("mine", blocked.readText())
            assertFalse(File(context.filesDir, "blacklists/en.txt").exists())
            assertEquals("mine", prefs.getString("test", null))
        }
    }

    @Test fun `other files are refused`() {
        assertFailsWith<Backup.NotABackup> { Backup.restore(context, Part.entries.toSet(), zip("photo.jpg" to "x").inputStream()) }
        assertFailsWith<Backup.NotABackup> { Backup.restore(context, Part.entries.toSet(), "no zip".byteInputStream()) }
        assertEquals(emptySet(), Backup.partsIn(zip("photo.jpg" to "x").inputStream()))
    }

    @Test fun `an unknown swipe library is not taken`() {
        Backup.restore(context, Part.entries.toSet(), zip(JniUtils.JNI_LIB_IMPORT_FILE_NAME to "evil", "blacklists/de.txt" to "x").inputStream())
        assertFalse(library.exists())
        assertEquals("x", blocked.readText())
    }

    @Test fun `files stay inside`() {
        Backup.restore(context, Part.entries.toSet(), zip("blacklists/../../../evil.txt" to "x", "blacklists/de.txt" to "x").inputStream())
        assertFalse(File(context.filesDir, "../evil.txt").exists())
        assertFalse(File(context.noBackupFilesDir, "../evil.txt").exists())
    }

    @Test fun `waits a week, and a day after a failure`() {
        val day = TimeUnit.DAYS.toMillis(1)
        val now = 100 * day
        assertEquals(0, WeeklyBackup.waitingTime(now, null, false))
        assertEquals(5 * day, WeeklyBackup.waitingTime(now, now - 2 * day, false))
        assertEquals(0, WeeklyBackup.waitingTime(now, now - 9 * day, false))
        assertEquals(day, WeeklyBackup.waitingTime(now, now - 9 * day, true))
    }

    @Test fun `the newest weekly backups and all other files stay`() {
        val weekly = (1..7).map { "Cadmus_weekly_2027-01-0$it.zip" }
        assertEquals(weekly.take(2).toSet(), WeeklyBackup.outdated(weekly + "Cadmus_2020-01-01.zip" + "photo.jpg").toSet())
    }
}
