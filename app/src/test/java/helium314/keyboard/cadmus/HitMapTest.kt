// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class HitMapTest {
    private val rows = listOf("qwertzuiop", "asdfghjkl", "yxcvbnm")
    private val keys = rows.flatMapIndexed { row, letters -> letters.mapIndexed { i, c -> listOf(c.code, 50 * row + 100 * i, 150 * row, 100, 150) } } +
        listOf(listOf(' '.code, 200, 450, 600, 150), listOf(KeyCode.DELETE, 900, 300, 100, 150))
    private val layout = """{"day":"2026-12-26","layout":{"w":1000,"h":600,"keys":$keys}}"""

    /** taps the middle of each key; # deletes */
    private fun word(typed: String, chosen: String) = typed.map { c ->
        val key = keys.first { it[0] == if (c == '#') KeyCode.DELETE else c.code }
        listOf(key[0], key[1] + key[3] / 2, key[2] + key[4] / 2, 0, 0, 0, 0)
    }.let { """{"t":"x","c":"$chosen","p":$it}""" }

    private fun map(vararg words: Pair<String, String>) = HitMap.of(sequenceOf(layout) + words.map { word(it.first, it.second) })!!

    private fun HitMap.pairs() = taps.map { "${it.meant.toChar()}${it.hit.toChar()}" }

    @Test fun `the chosen word tells which key was meant`() {
        assertEquals(listOf("nb", "aa", "  "), map("ba " to "Na").pairs())
        assertEquals(listOf("nn", "nb", "aa", "  ").sorted(), map("b#na " to "na").pairs().sorted())
        assertEquals(listOf("nn", "aa", "  ", " b").sorted(), map("nab# " to "na").pairs().sorted())
    }

    @Test fun `what is no miss does not count`() {
        assertEquals(listOf("aa"), map("qa" to "pa").pairs()) // far away
        assertEquals(emptyList(), map("na" to "nah").pairs()) // letters are missing
        assertEquals(listOf("nn", "aa"), map("na#a" to "na").pairs())
    }

    @Test fun `names the keys often missed`() {
        val words = List(18) { "na" to "na" } + List(2) { "ba" to "na" }
        val miss = map(*words.toTypedArray()).misses.single()
        assertEquals('n'.code, miss.key)
        assertEquals(HitMap.Direction.LEFT, miss.direction)
        assertEquals(10, miss.percent)
        assertEquals(listOf('b'.code), miss.hit)
    }

    @Test fun `few taps say nothing`() {
        assertTrue(!map("ba" to "na").hasEnough)
        assertTrue(map("ba" to "na").misses.isEmpty())
        assertNull(HitMap.of(emptySequence()))
        assertNull(HitMap.of(sequenceOf(word("na", "na"), "{broken")))
    }
}
