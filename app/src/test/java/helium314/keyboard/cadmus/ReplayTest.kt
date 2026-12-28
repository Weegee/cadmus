// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.os.Looper
import android.text.InputType
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.util.ReflectionHelpers
import java.io.File
import java.io.OutputStream
import java.io.PrintStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.test.Test

/**
 * Replays recorded words for `tools/replay`, which sets CADMUS_REPLAY to a private folder with `cases.tsv` and
 * CADMUS_REPLAY_LIB to the native library built for this computer. Does nothing in a normal test run.
 * The lines hold typed words: nothing here may print or log one. It also runs inside a HeliBoard 4.2 tree,
 * so what differs between the two belongs in [ReplayEngine].
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowLocaleManagerCompat::class])
class ReplayTest {
    private class Case(line: List<String>) {
        val locale = line[0]
        val split = line[1]
        val id = line[2]
        val before = line[3]
        val target = line[4]
        /** per touch: the recorded character, then the offset from the centre of its key in key widths and heights */
        val touches = line[5].split(' ').map { it.split(':') }
    }

    @Test fun replay() {
        val dir = System.getenv("CADMUS_REPLAY")?.takeIf { it.isNotEmpty() }?.let(::File) ?: return
        ShadowLog.stream = PrintStream(OutputStream.nullOutputStream())
        System.load(System.getenv("CADMUS_REPLAY_LIB")!!)
        // the screen of the Pixel 8 Pro
        RuntimeEnvironment.setQualifiers("de-rDE-w448dp-h997dp-port-xxhdpi")
        // the older words ("train") are learned from, the newer ones are replayed
        val (older, cases) = File(dir, "cases.tsv").readLines().map { Case(it.split('\t')) }.partition { it.split == "train" }
        unpackDictionaries(cases.map { it.locale }.distinct())
        val ime = Robolectric.setupService(LatinIME::class.java)
        SubtypeSettings.reloadEnabledSubtypes(ime)
        val switcher = KeyboardSwitcher.getInstance()
        switcher.onCreateInputView(ime, false)
        val engine = ReplayEngine(ime)
        // no app has opened a text field here, and HeliBoard 4.2 asks for it when the language changes
        val field = textField(ime)
        ReflectionHelpers.setField(ime, "mInputEditorInfo", field)
        val results = StringBuilder()
        val times = StringBuilder()
        for ((tag, words) in cases.groupBy { it.locale }) {
            val locale = tag.replace('_', '-').constructLocale()
            ime.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale(locale).first())
            switcher.reloadMainKeyboard()
            shadowOf(Looper.getMainLooper()).idle()
            Settings.getInstance().loadSettings(ime, locale, InputAttributes(field, false, ime.packageName))
            check(Settings.getValues().mAutoCorrectEnabled) { "autocorrect is off" }
            // the keyboard loads the same dictionaries, which would add to the time per key
            (ReflectionHelpers.getField<Any>(ime, "mDictionaryFacilitator") as DictionaryFacilitator)
                .waitForLoadingMainDictionaries(60, TimeUnit.SECONDS)
            load(engine, locale)
            engine.learn(switcher, older.filter { it.locale == tag }.map { taps(switcher.keyboard!!, it) to it.target })
            engine.learnSlips(switcher, older.filter { it.locale == tag }
                .map { Triple(taps(switcher.keyboard!!, it), typedOf(it), it.target) })
            shadowOf(Looper.getMainLooper()).idle()
            val keyboard = switcher.keyboard!!
            val detector = KeyDetector().apply { setKeyboard(keyboard, 0f, 0f) }
            var warm = 0
            var next = 0
            learnWords(engine, ime, locale, dir, tag)
            while (warm < WARM_UP_KEYS) {
                val word = words[next++ % words.size]
                quietly(word) { type(engine, keyboard, detector, word, null) }
                warm += word.touches.size
            }
            for (word in words) {
                val (typed, out) = quietly(word) {
                    type(engine, keyboard, detector, word) { times.append(tag).append('\t').appendLine(it) }
                }
                // could a better order alone have given the right word?
                val onHand = engine.offered.any { it.equals(word.target, ignoreCase = true) }
                results.appendLine("${word.id}\t$typed\t$out\t${if (onHand) 1 else 0}")
            }
        }
        File(dir, "results.tsv").writeText(results.toString())
        File(dir, "times.tsv").writeText(times.toString())
    }

    private fun textField(context: Context) = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        packageName = context.packageName
    }

    /**
     * Loads each language once while no keyboard exists. HeliBoard 4.2 unpacks a dictionary straight into the file it
     * is read from, so a second loader at that moment rejects and deletes it: after this, nothing is left to unpack.
     */
    private fun unpackDictionaries(tags: List<String>) {
        val app = RuntimeEnvironment.getApplication()
        for (tag in tags) {
            val locale = tag.replace('_', '-').constructLocale()
            Settings.getInstance().loadSettings(app, locale, InputAttributes(textField(app), false, app.packageName))
            load(ReplayEngine(app), locale)
        }
    }

    /**
     * The keyboard's log is off, as it can hold words: of it, only what says why a dictionary did not load goes into
     * the error. Those lines name a file or a language.
     */
    private fun load(engine: ReplayEngine, locale: Locale) = try {
        engine.load(locale)
    } catch (e: IllegalStateException) {
        val why = ShadowLog.getLogs().filter { line -> DICTIONARY_ERRORS.any { line.msg.startsWith(it) } }
            .joinToString("; ") { "${it.msg} ${it.throwable?.javaClass?.name.orEmpty()}".trim() }
        throw IllegalStateException("${e.message} (${why.ifEmpty { "nothing logged" }})")
    }

    /** the touches of a word as code, x and y on [keyboard] */
    private fun taps(keyboard: Keyboard, word: Case) = word.touches.mapNotNull { touch ->
        val code = touch[0].toInt()
        val key = if (touch.size < 3) null else keyFor(keyboard, code)
        key?.let {
            intArrayOf(code, (it.x + it.width * (0.5f + touch[1].toFloat())).roundToInt(),
                (it.y + it.height * (0.5f + touch[2].toFloat())).roundToInt())
        }
    }

    /** a version that learns has this in its [ReplayEngine], which then comes first */
    @Suppress("UNUSED_PARAMETER", "EXTENSION_SHADOWED_BY_MEMBER")
    private fun ReplayEngine.learn(switcher: KeyboardSwitcher, words: List<Pair<List<IntArray>, String>>) {}

    @Suppress("UNUSED_PARAMETER", "EXTENSION_SHADOWED_BY_MEMBER")
    private fun ReplayEngine.learnSlips(switcher: KeyboardSwitcher, words: List<Triple<List<IntArray>, String, String>>) {}

    /** the letters the touches of a word gave, before any correction */
    private fun typedOf(word: Case) = StringBuilder().apply {
        for (touch in word.touches) {
            val code = touch[0].toInt()
            if (code == KeyCode.DELETE) { if (isNotEmpty()) deleteCharAt(length - 1) }
            else if (code > ' '.code) appendCodePoint(code)
        }
    }.toString()

    /** the message of an error may hold the word, which must not reach a log: only its kind and place do */
    private fun <T> quietly(word: Case, block: () -> T): T = try {
        block()
    } catch (e: Throwable) {
        throw AssertionError("case ${word.id}: ${e.javaClass.name} at ${e.stackTrace.firstOrNull()}")
    }

    /** types one word and returns what was typed and what the keyboard makes of it at the space bar */
    private fun type(engine: ReplayEngine, keyboard: Keyboard, detector: KeyDetector, word: Case,
                     time: ((Long) -> Unit)?): Pair<String, String> {
        val composer = WordComposer()
        val context = if (word.before.isEmpty()) NgramContext.BEGINNING_OF_SENTENCE
            else NgramContext(NgramContext.WordInfo(word.before))
        var correction: String? = null
        for (touch in word.touches) {
            var code = touch[0].toInt()
            var x = Constants.NOT_A_COORDINATE
            var y = Constants.NOT_A_COORDINATE
            val key = if (touch.size < 3) null else keyFor(keyboard, code)
            if (key != null) {
                x = (key.x + key.width * (0.5f + touch[1].toFloat())).roundToInt()
                y = (key.y + key.height * (0.5f + touch[2].toFloat())).roundToInt()
                // the key this version finds at the touch, which need not be the one recorded
                val hit = detector.detectHitKey(x, y)
                if (hit != null && Character.isLetter(hit.code) && Character.isLetter(code)) {
                    code = if (Character.isUpperCase(code)) String(Character.toChars(hit.code)).uppercase(Locale.GERMAN)
                        .codePointAt(0) else hit.code
                }
            }
            val event = Event.createSoftwareKeypressEvent(code, 0, x, y, false)
            composer.applyProcessedEvent(composer.processEvent(event))
            val start = System.nanoTime()
            correction = engine.correction(composer, context, keyboard)
            time?.invoke(System.nanoTime() - start)
        }
        return composer.typedWord to (correction ?: composer.typedWord)
    }

    /**
     * Lets the version under test learn the older words ("train") of one language, as it did when they were typed. The
     * call for new dictionaries has another number of switches in HeliBoard 4.2, in both the personal ones come last
     * but one.
     */
    private fun learnWords(engine: ReplayEngine, context: Context, locale: Locale, dir: File, tag: String) {
        val older = File(dir, "cases.tsv").readLines().map { it.split('\t') }.filter { it[0] == tag && it[1] == "train" }
        val facilitator = ReflectionHelpers.getField<Any>(engine, "facilitator") as DictionaryFacilitator
        val reset = facilitator.javaClass.methods.first { it.name == "resetDictionaries" }
        val switches = reset.parameterTypes.count { it == Boolean::class.javaPrimitiveType }
        var switch = 0
        reset.invoke(facilitator, *reset.parameterTypes.map {
            when (it) {
                Context::class.java -> context
                Locale::class.java -> locale
                Boolean::class.javaPrimitiveType -> ++switch == switches - 1
                String::class.java -> ""
                else -> null
            }
        }.toTypedArray())
        facilitator.waitForLoadingMainDictionaries(60, TimeUnit.SECONDS)
        val now = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis())
        for (line in older) quietly(Case(line)) {
            val before = if (line[3].isEmpty()) NgramContext.BEGINNING_OF_SENTENCE
                else NgramContext(NgramContext.WordInfo(line[3]))
            facilitator.addToUserHistory(line[4], false, before, now, false)
        }
        Thread.sleep(LEARNING_TAKES)
    }

    private fun keyFor(keyboard: Keyboard, code: Int): Key? =
        keyboard.sortedKeys.firstOrNull { !it.isSpacer && it.code == Character.toLowerCase(code) }

    private companion object {
        const val WARM_UP_KEYS = 2000 // keys typed per language before times count, so that the JVM has compiled the code
        const val LEARNING_TAKES = 35_000L // a word is learned 25 seconds after it was typed
        val DICTIONARY_ERRORS = listOf("could not load dictionary", "could not initialize main dictionaries",
            "Could not extract assets dictionary")
    }
}
