// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** all words here are invented or plain dictionary words */
@RunWith(RobolectricTestRunner::class)
class NewWordsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val file = File(context.filesDir, "new_words.txt")
    private fun words() = NewWords(file) // reads the file again, as after a restart

    @BeforeTest fun reset() {
        file.delete()
    }

    @Test fun aNewWordIsLearnedWithTheSecondUse() {
        val words = words()
        assertEquals(0, words.timesToLearn("Blorf", NewWords.USES, false))
        assertEquals(2, words.timesToLearn("blorf", NewWords.USES, false))
        assertEquals(1, words.timesToLearn("blorf", NewWords.USES, true))
    }

    @Test fun aWordThatLooksLikeATypoNeedsMoreUses() {
        val words = words()
        val times = List(NewWords.USES_NEAR) { words.timesToLearn("hauz", NewWords.USES_NEAR, false) }
        assertEquals(listOf(0, 0, 0, NewWords.USES_NEAR), times)
    }

    @Test fun takingAWordBackCountsAgainstIt() {
        words().apply {
            timesToLearn("blorf", NewWords.USES, false)
            takenBack("Blorf", false)
        }
        assertEquals(0, words().count("blorf"))
        assertEquals(0, words().timesToLearn("blorf", NewWords.USES, false))
    }

    @Test fun onlyAWordJustTypedOrCountedBeforeCanBeTakenBack() {
        val words = words()
        words.takenBack("blorf", false) // an old word of the text field
        assertEquals(0, words.count("blorf"))
        words.takenBack("blorf", true)
        assertEquals(-1, words.count("blorf"))
        repeat(10) { words.takenBack("blorf", true) }
        assertEquals(-4, words.count("blorf"))
    }

    @Test fun aDeletedWordStartsBelowZeroAndUndoRestoresIt() {
        val words = words()
        words.set("blorf", 5)
        val before = words.deleted("blorf")
        assertEquals(-NewWords.USES, words.count("blorf"))
        words.set("blorf", before)
        assertEquals(5, words().count("blorf"))
    }

    @Test fun clearingForgetsEverything() {
        val words = words()
        words.set("blorf", 3)
        words.clear()
        assertEquals(0, words.count("blorf"))
        assertEquals(0, words().count("blorf"))
    }

    private val frequencies = mapOf("nicht" to 200, "Haus" to 150, "der" to 220, "Zorp" to NewWords.FREQUENT - 1)
    private fun similar(word: String) = NewWords.similarFrequentWord(word) { frequencies[it] ?: -1 }

    @Test fun oneTypingMistakeAwayFromAFrequentWordIsSimilar() {
        assertEquals("nicht", similar("nict"))
        assertEquals("nicht", similar("nichtt"))
        assertEquals("nicht", similar("nivht"))
        assertEquals("nicht", similar("nihct"))
        assertEquals("Haus", similar("hauz"))
        assertEquals("der", similar("nder"))
    }

    @Test fun aWordIsLookedUpOnlyOnce() {
        val asked = mutableListOf<String>()
        val marks = TypoMarks { words ->
            asked.addAll(words)
            words.filter { it == "hauz" }.associateWith { "Haus" }
        }
        assertEquals(mapOf("hauz" to "Haus"), marks.of(listOf("hauz", "blorf")))
        assertEquals(mapOf("hauz" to "Haus"), marks.of(listOf("hauz", "blorf", "zorp")))
        assertEquals(listOf("hauz", "blorf", "zorp"), asked)
    }

    @Test fun otherWordsAreNotSimilar() {
        assertNull(similar("nicht"))
        assertNull(similar("blorf"))
        assertNull(similar("zorps")) // the near word is too rare
    }
}
