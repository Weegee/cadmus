// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.edit
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsContainer
import helium314.keyboard.settings.screens.AboutScreen
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.initPreview
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.settings.WelcomeWizard
import helium314.keyboard.settings.screens.ColorsScreen
import helium314.keyboard.settings.screens.DebugScreen
import helium314.keyboard.settings.screens.DictionaryScreen
import helium314.keyboard.settings.screens.LanguageScreen
import helium314.keyboard.settings.screens.SecondaryLayoutScreen
import helium314.keyboard.settings.screens.SubtypeScreen
import helium314.keyboard.settings.screens.MainSettingsScreen
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale
import kotlin.random.Random
import kotlin.test.Test

/** With CADMUS_PICTURES=DIR it draws the pages of the settings to PNG files, otherwise it does nothing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(shadows = [ShadowInputMethodManager2::class])
class SettingsPictureTest {
    private val folder = System.getenv("CADMUS_PICTURES").orEmpty()

    private fun draw(name: String, heightDp: Int = 860, page: @Composable () -> Unit) {
        // a page taller than the screen is drawn whole once more in the width of landscape
        val styles = listOf("light", "dark", "large", "landscape") + if (heightDp > 860) listOf("wide") else emptyList()
        styles.forEach { style ->
            val isDark = style == "dark"
            val size = when (style) {
                "landscape" -> "w915dp-h412dp"
                "wide" -> "w915dp-h${heightDp}dp"
                "large" -> "w412dp-h${heightDp * 2}dp"
                else -> "w412dp-h${heightDp}dp"
            }
            RuntimeEnvironment.setQualifiers("de-$size-${if (isDark) "night" else "notnight"}-xhdpi")
            RuntimeEnvironment.setFontScale(if (style == "large") 2f else 1f)
            val activity = Robolectric.buildActivity(ComponentActivity::class.java).create()
            initPreview(activity.get())
            AudioAndHapticFeedbackManager.init(activity.get())
            activity.get().setContent { Theme(isDark) { Surface { page() } } }
            activity.start().resume().visible()
            repeat(20) { // words are read in the background
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20)
            }
            val view = activity.get().window.decorView
            val metrics = view.resources.displayMetrics
            view.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            shadowOf(Looper.getMainLooper()).idle()
            val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(picture))
            File(folder, "$name-$style.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
            activity.pause().stop().destroy()
        }
    }

    @Test fun drawPages() {
        assumeTrue(folder.isNotEmpty())
        JniUtils.sHaveGestureLib = true
        val context = RuntimeEnvironment.getApplication()
        initPreview(context)
        draw("start") { MainSettingsScreen { } }
        SettingsPage.entries.forEach { page -> draw(page.route, 2400) { SettingsPageScreen(page) { } } }
        draw("page_writing_top") { SettingsPageScreen(SettingsPage.WRITING) { } }
        draw("tour_field") { TourScreen { } }
        draw("backup", 1000) { BackupScreen { } }
        SettingsActivity.settingsContainer = SettingsContainer(context)
        draw("help", 1500) { AboutScreen { } }
        listOf("dass", "Seplfing", "vieleicht").forEach { BlockedWords.of(Locale.GERMANY, context).add(it) }
        Snippets.write(context.prefs(), mapOf("mfg" to "Mit freundlichen Grüßen\nKim", "adr" to "Musterweg 2, 12345 Musterstadt"))
        WordsTab.entries.forEach { draw("words_" + it.name.lowercase()) { WordsScreen(it) { } } }
        draw("hit_map") { HitMapContent(sampleMap(), false) { } }
        draw("hit_map_empty") { HitMapContent(null, false) { } }
        learnFrom(context, sampleMap())
        draw("hit_map_learned") { HitMapContent(sampleMap(), false) { } }
        (0..3).forEach { step -> draw("setup_$step") { WelcomeWizard({}, step) { } } }
        draw("languages", 1500) { LanguageScreen { } }
        draw("dictionaries", 1500) { DictionaryScreen { } }
        draw("colors", 1500) { ColorsScreen(false, null) { } }
        val subtype = SubtypeSettings.getEnabledSubtypes(true).first().toSettingsSubtype()
        draw("subtype", 2000) { SubtypeScreen(subtype) { } }
        draw("layouts", 1500) { SecondaryLayoutScreen { } }
        draw("debug", 1500) { DebugScreen { } }
    }

    /** what the learning would keep after the taps of [map] */
    private fun learnFrom(context: Context, map: HitMap) {
        val letters = map.keys.filterKeys { Character.isLetter(it) }
        val model = TouchModel()
        val profile = model.learnOn(TouchLearning.layoutId(letters, false))
        map.taps.filter { it.meant in letters }.forEach { profile.add(it.meant, it.x, it.y) }
        File(context.filesDir, TouchLearning.FILE).writeText(model.toJson())
        TouchLearning.init(context)
        context.prefs().edit { putBoolean(TouchLearning.PREF, true) }
    }

    private fun sampleMap(): HitMap {
        val keys = mutableListOf<List<Int>>()
        listOf("qwertzuiop", "asdfghjkl", "yxcvbnm").forEachIndexed { row, letters ->
            val start = listOf(0, 54, 162)[row]
            letters.forEachIndexed { i, c -> keys.add(listOf(c.code, start + 108 * i, 150 * row, 108, 150)) }
        }
        keys.add(listOf(KeyCode.SHIFT, 0, 300, 162, 150))
        keys.add(listOf(KeyCode.DELETE, 918, 300, 162, 150))
        keys.add(listOf(KeyCode.SYMBOL_ALPHA, 0, 450, 130, 150))
        keys.add(listOf(KeyCode.EMOJI, 130, 450, 108, 150))
        keys.add(listOf(','.code, 238, 450, 108, 150))
        keys.add(listOf(' '.code, 346, 450, 432, 150))
        keys.add(listOf('.'.code, 778, 450, 108, 150))
        keys.add(listOf('\n'.code, 886, 450, 194, 150))
        val random = Random(1)
        val words = List(400) { "qwertzuiopasdfghjklyxcvbnm".toList().shuffled(random).take(6).joinToString("") }.map { word ->
            val taps = (word + " ").map { c ->
                val key = keys.first { it[0] == c.code }
                val offset = if (c == 'n') -40 else if (c == 'o') 30 else 0
                fun spread(size: Int) = ((random.nextFloat() + random.nextFloat() + random.nextFloat() - 1.5f) * size * 0.45f).toInt()
                val x = key[1] + key[3] / 2 + offset + spread(minOf(key[3], 200))
                val y = key[2] + key[4] / 2 + spread(key[4])
                val hit = keys.firstOrNull { x >= it[1] && x < it[1] + it[3] && y >= it[2] && y < it[2] + it[4] } ?: key
                listOf(if (hit[0] > 0) hit[0] else c.code, x, y, x, y, 100, 60)
            }
            """{"t":"x","c":"$word","p":$taps}"""
        }
        return HitMap.of(sequenceOf("""{"day":"2026-12-26","layout":{"w":1080,"h":600,"keys":$keys}}""") + words)!!
    }
}
