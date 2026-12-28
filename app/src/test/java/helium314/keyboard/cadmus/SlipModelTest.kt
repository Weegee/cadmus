// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.cadmus.Slip.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class) // for org.json
class SlipModelTest {
    private fun slip(kind: Kind, a: Char, b: Char) = Slip(kind, a.code, b.code)

    @Test fun findsTheKindsOfSlips() {
        assertEquals(listOf(slip(Kind.NEIGHBOUR, 's', 'a')), Slip.between("Hsus", "haus"))
        assertEquals(listOf(slip(Kind.SWAP, 'i', 'e')), Slip.between("veil", "viel"))
        assertEquals(listOf(slip(Kind.LEFT_OUT, 'a', 'u')), Slip.between("has", "haus"))
        assertEquals(listOf(slip(Kind.LEFT_OUT, 'l', 'l')), Slip.between("alein", "allein"))
        assertEquals(listOf(slip(Kind.DOUBLE, 'u', 'u')), Slip.between("hauus", "haus"))
        assertEquals(listOf(slip(Kind.NEIGHBOUR, 'a', 'ä')), Slip.between("spat", "spät"))
        assertEquals(listOf(slip(Kind.OTHER, 'x', 'x')), Slip.between("hauxs", "haus"))
    }

    @Test fun completionsAndOtherWordsAreNoSlips() {
        assertTrue(Slip.between("hau", "haus").isEmpty())
        assertTrue(Slip.between("haus", "Haus").isEmpty())
        assertTrue(Slip.between("baum", "tier").isEmpty())
        assertTrue(Slip.between("ab", "cd").isEmpty())
    }

    @Test fun marksAreTold() {
        assertTrue(slip(Kind.NEIGHBOUR, 'u', 'ü').isMark)
        assertTrue(slip(Kind.NEIGHBOUR, 's', 'ß').isMark)
        assertFalse(slip(Kind.NEIGHBOUR, 's', 'a').isMark)
    }

    @Test fun weighsByHowOftenAndStopsWhatIsTakenBack() {
        val model = SlipModel()
        val often = slip(Kind.SWAP, 'i', 'e')
        model.add(often)
        assertEquals(0f, model.weight(often)) // once says nothing
        repeat(4) { model.add(often) }
        assertEquals(0.5f, model.weight(often))
        assertFalse(model.isRefused(often))
        repeat(6) { model.add(often, refused = true) }
        assertTrue(model.isRefused(often))
        assertEquals(0f, model.weight(often))
    }

    @Test fun keepsNumbersPerPairAcrossSaving() {
        val model = SlipModel()
        repeat(500) { model.add(slip(Kind.NEIGHBOUR, 's', 'a')) }
        model.add(slip(Kind.OTHER, 'x', 'x'))
        val read = SlipModel().apply { read(model.toJson()) }
        assertEquals(model.weight(slip(Kind.NEIGHBOUR, 's', 'a')), read.weight(slip(Kind.NEIGHBOUR, 's', 'a')))
        assertEquals(model.toJson(), read.toJson())
        assertEquals("""{"v":1,"pairs":{"n 115 97":[100,0]}}""", read.toJson())
        read.read("not a file")
        assertTrue(read.isEmpty)
    }
}
