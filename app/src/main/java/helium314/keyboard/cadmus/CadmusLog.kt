// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.app.Application
import android.content.SharedPreferences
import android.os.Debug
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import de.wg.debuglog.DebugLog
import de.wg.debuglog.DebugLogAndroid
import helium314.keyboard.latin.settings.Settings
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.roundToInt

/**
 * What Cadmus records in the debug log of [DebugLog]: figures and names from the code, never a word, a suggestion
 * or where a finger was. In a password or incognito field nothing about typing is counted.
 *
 * Everything that counts is called on the main thread only.
 */
object CadmusLog {
    /** Writes nothing until [start]. */
    @Volatile var log = DebugLog(directory = { null })
        private set

    /** Fields that never hold private data. */
    private val FIELDS = setOf("dur_ms", "p50_ms", "p95_ms", "max_ms", "name", "view", "setting", "java_kb", "native_kb")

    /** Longer ago than this, a key press is not what brought the suggestions. */
    private const val SUGGESTIONS_WITHIN_NS = 5_000_000_000L
    private const val MEMORY_EVERY_MS = 60 * 60 * 1000L
    private const val SHARED_LOG_MS = 24 * MEMORY_EVERY_MS

    private var mainThread: Thread? = null
    private var up = false
    private var secret = false
    private var chars = Durations()
    private var suggestions = Durations()
    private val mainIo = HashMap<String, Durations>()
    private val dropped = HashMap<String, Int>()
    private val views = HashMap<String, Int>()
    private var view = "letters"
    private var keyAt = 0L
    private var typedAt = 0L
    private var memoryAt: Long? = null
    private var settingsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    /** Call first in the process, on the main thread. */
    fun start(app: Application) {
        mainThread = Thread.currentThread()
        log = DebugLogAndroid.create(app, FIELDS)
        DebugLogAndroid.start(app, log)
        dropOldShared(app.cacheDir)
    }

    /** The service is up; it began at [startedMs] of [SystemClock.elapsedRealtime]. */
    @JvmStatic
    fun serviceCreated(startedMs: Long) =
        log.info("app", "service.create", "dur_ms" to SystemClock.elapsedRealtime() - startedMs)

    @JvmStatic
    fun serviceDestroyed() {
        hidden()
        log.info("app", "service.destroy")
    }

    /** Records which setting changed, never its value. */
    fun watch(prefs: SharedPreferences) {
        // the preferences hold their listeners weakly
        settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            val name = key?.let(::settingName) ?: return@OnSharedPreferenceChangeListener
            log.info("settings", "setting.changed", "setting" to name)
        }.also { prefs.registerOnSharedPreferenceChangeListener(it) }
    }

    /** What Cadmus notes for itself, which is no setting and may follow what was typed. */
    private val NOT_SETTINGS = setOf(
        Settings.PREF_RECENT_EMOJIS, Settings.PREF_EMOJI_COUNTS, Settings.PREF_EMOTICON_COUNTS,
        Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_ID, Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_PAGE_ID,
        Settings.PREF_VERSION_CODE, Settings.PREF_EMOJI_MAX_SDK, Settings.PREF_SAVED_APP_SUBTYPE_PREFIX,
    )

    private val OTHER_SETTINGS = setOf(TypingRecorder.PREF_RECORD_TYPING, WeeklyBackup.PREF_ON, WeeklyBackup.PREF_PARTS)

    private val settingKeys: Map<String, String> by lazy {
        Settings::class.java.fields.filter { it.name.startsWith("PREF_") && it.type == String::class.java }
            .associate { it.name to it.get(null) as String }
    }

    /**
     * The name of a setting as the code knows it, or null. A key can end in a name the user chose, such as that of
     * a theme, so only the fixed start of such a key is kept.
     */
    internal fun settingName(key: String): String? {
        if (NOT_SETTINGS.any { key == it || it.endsWith('_') && key.startsWith(it) }) return null
        if (key in settingKeys.values || key in OTHER_SETTINGS) return key
        return settingKeys.filter { it.key.endsWith("_PREFIX") && key.startsWith(it.value) }.values.maxByOrNull { it.length }
    }

    /** A field was opened; [isSecret] for passwords and incognito. */
    @JvmStatic
    fun field(isSecret: Boolean) {
        secret = isSecret
        typedAt = 0
    }

    /** A key press is about to be handled; [writes] a character or not. */
    @JvmStatic
    fun keyStarted(writes: Boolean, isSecret: Boolean) {
        secret = isSecret
        keyAt = if (isSecret || !writes || !log.enabled) 0 else System.nanoTime()
        // set before the key is handled: the suggestions may come while it is
        typedAt = keyAt
    }

    /** The key press is handled, what it writes is in the text field. */
    @JvmStatic
    fun keyHandled() {
        if (keyAt != 0L) chars.add(System.nanoTime() - keyAt)
        keyAt = 0
    }

    /** The suggestions are on the screen. */
    @JvmStatic
    fun suggestionsShown() {
        val since = typedAt
        if (since == 0L) return
        typedAt = 0
        val took = System.nanoTime() - since
        if (took < SUGGESTIONS_WITHIN_NS) suggestions.add(took)
    }

    /** A warning or error the code caught: where, and the stack of [error]. The message stays out, it can hold words. */
    fun caught(isError: Boolean, tag: String?, error: Throwable?) {
        if (isError) log.error(tag ?: "app", "app.error", error = error)
        else log.warn(tag ?: "app", "app.warning", error = error)
    }

    /** A touch was thrown away; [why] is a fixed name. */
    @JvmStatic
    fun dropped(why: String) {
        if (!secret && log.enabled) dropped.merge(why, 1, Int::plus)
    }

    /** The keyboard shows the layout [element]; counted when it is another kind of view. */
    fun view(element: String) {
        val kind = when {
            element.startsWith("ALPHABET") -> "letters"
            element.startsWith("SYMBOLS") -> "symbols"
            else -> element.lowercase()
        }
        if (kind == view) return
        view = kind
        if (!secret && log.enabled) views.merge(kind, 1, Int::plus)
    }

    /**
     * The window of the keyboard is about to show; the time runs until the next frame. Does nothing while the
     * keyboard is up: the framework can not be asked, it calls a view shown before the window is on the screen.
     */
    @JvmStatic
    fun showing() {
        if (up) return
        up = true
        val start = SystemClock.elapsedRealtime()
        Choreographer.getInstance().postFrameCallback {
            log.info("speed", "keyboard.show", "dur_ms" to SystemClock.elapsedRealtime() - start)
        }
    }

    /** Runs [block] and notes how long a file or database access held up the main thread. */
    @JvmStatic
    fun <T> io(name: String, block: () -> T): T {
        if (Thread.currentThread() !== mainThread) return block()
        val start = System.nanoTime()
        try {
            return block()
        } finally {
            if (log.enabled) mainIo.getOrPut(name) { Durations() }.add(System.nanoTime() - start)
        }
    }

    /** The keyboard went away: writes what was counted since it came up. */
    @JvmStatic
    fun hidden() {
        up = false
        typedAt = 0
        chars.take()?.let { log.info("speed", "speed.chars", *it) }
        suggestions.take()?.let { log.info("speed", "speed.suggestions", *it) }
        mainIo.forEach { (name, took) -> took.take()?.let { log.info("main", "main.io", "name" to name, *it) } }
        dropped.forEach { (name, count) -> log.info("touch", "touch.dropped", "name" to name, "count" to count) }
        views.forEach { (name, count) -> log.info("view", "view.changes", "view" to name, "count" to count) }
        dropped.clear()
        views.clear()
        memory()
    }

    /** At most once an hour, and only when the keyboard goes: no clock of its own wakes the phone. */
    private fun memory() {
        if (mainThread == null || !log.enabled) return
        val now = SystemClock.elapsedRealtime()
        if (memoryAt?.let { now - it < MEMORY_EVERY_MS } == true) return
        memoryAt = now
        thread(name = "debuglog-memory") {
            val runtime = Runtime.getRuntime()
            log.info(
                "memory", "memory.used", "pss_kb" to Debug.getPss(),
                "java_kb" to (runtime.totalMemory() - runtime.freeMemory()) / 1024,
                "native_kb" to Debug.getNativeHeapAllocatedSize() / 1024,
            )
        }
    }

    /** The copy made for sharing; it goes a day after, and with the log. */
    fun shared(cacheDir: File) = File(File(cacheDir, "debuglog"), "cadmus-debug.jsonl")

    internal fun dropOldShared(cacheDir: File, now: Long = System.currentTimeMillis()) {
        val copy = shared(cacheDir)
        if (copy.isFile && now - copy.lastModified() > SHARED_LOG_MS) copy.delete()
    }

    /** Count, median, 95th percentile and worst of some durations, without allocating for each of them. */
    internal class Durations {
        private val latest = IntArray(1024) // microseconds; the percentiles are of these
        private var count = 0
        private var worst = 0

        fun add(nanos: Long) {
            val micros = (nanos / 1000).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
            latest[count++ % latest.size] = micros
            if (micros > worst) worst = micros
        }

        /** The fields for the log, or null if there was nothing; starts over. */
        fun take(): Array<Pair<String, Any>>? {
            if (count == 0) return null
            val sorted = latest.copyOf(minOf(count, latest.size)).apply { sort() }
            fun at(percent: Int) = ms(sorted[(sorted.size * percent + 99) / 100 - 1])
            val fields = arrayOf<Pair<String, Any>>("count" to count, "p50_ms" to at(50), "p95_ms" to at(95), "max_ms" to ms(worst))
            count = 0
            worst = 0
            return fields
        }

        private fun ms(micros: Int) = (micros / 100.0).roundToInt() / 10.0
    }
}
