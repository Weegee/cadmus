// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class BlockedWordsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(context.filesDir, "blacklists/de-DE.txt")

    @BeforeTest fun reset() {
        BlockedWords.forgetAll()
        file.delete()
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            assertTrue(System.nanoTime() < end, "$what, file: ${file.takeIf { it.exists() }?.readText()}")
            Thread.sleep(5)
        }
    }

    @Test fun aWordBlockedAfterAnotherWasAllowedAgainStaysReadable() {
        val words = BlockedWords.of(Locale.GERMANY, context)
        words.add("eins")
        words.add("zwei")
        words.remove("eins")
        words.add("drei") // used to end up as "zweidrei"
        waitFor("saved") { file.isFile && file.readLines() == listOf("drei", "zwei") }

        BlockedWords.forgetAll()
        val again = BlockedWords.of(Locale.GERMANY, context)
        waitFor("loaded") { "zwei" in again && "drei" in again }
        assertFalse("eins" in again)
    }

    @Test fun wordsInTheFileAreKeptWhenOneIsAdded() {
        file.parentFile!!.mkdirs()
        file.writeText("alt\nneu")
        BlockedWords.of(Locale.GERMANY, context).add("dazu")
        waitFor("saved") { file.readLines() == listOf("alt", "dazu", "neu") }
    }

    @Test fun aWordAllowedAgainBeforeTheFileWasReadStaysAllowed() {
        file.parentFile!!.mkdirs()
        repeat(50) {
            BlockedWords.forgetAll()
            file.writeText("alt\nneu")
            val words = BlockedWords.of(Locale.GERMANY, context)
            words.remove("alt")
            words.add("kurz")
            words.remove("kurz")
            waitFor("saved") { file.readLines() == listOf("neu") }
            assertEquals(listOf("neu"), words.all())
        }
    }

    @Test fun aRestoredFileIsNotOverwritten() {
        file.parentFile!!.mkdirs()
        repeat(50) {
            val words = BlockedWords.of(Locale.GERMANY, context)
            words.add("alt")
            BlockedWords.forgetAll()
            assertTrue("alt" in file.readLines()) // nothing is lost, for a restore without the blocked words
            file.writeText("neu")
            words.add("spät")
            Thread.sleep(2)
            assertEquals("neu", file.readText())
        }
    }

    @Test fun everyoneUsesTheSameList() {
        assertSame(BlockedWords.of(Locale.GERMANY, context), BlockedWords.of(Locale.GERMANY, context))
        assertEquals(false, "wort" in BlockedWords.of(Locale.US, context))
    }
}
