// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class WholeFileTest {
    @get:Rule val folder = TemporaryFolder()

    /** gives "new " and "text" one after the other and calls [between] before the second */
    private fun inTwoParts(between: () -> Unit) = object : InputStream() {
        private var parts = 0
        override fun read(): Int = throw UnsupportedOperationException()
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (parts == 1) between()
            val part = listOf("new ", "text").getOrNull(parts++)?.toByteArray() ?: return -1
            part.copyInto(buffer, offset)
            return part.size
        }
    }

    @Test fun `a reader sees the old file until the new one is whole`() {
        val dir = folder.newFolder("dicts")
        val temporary = folder.newFolder("cache")
        val target = File(dir, "main.dict").apply { writeText("old") }
        var seen = emptyList<String>()
        writeWhole(inTwoParts { seen = dir.listFiles()!!.map { it.readText() } }, target, temporary)
        assertEquals(listOf("old"), seen)
        assertEquals("new text", target.readText())
        assertEquals(emptyList(), temporary.list()!!.toList())
    }

    @Test fun `a write that fails leaves no file behind`() {
        val dir = folder.newFolder("dicts")
        val temporary = folder.newFolder("cache")
        assertFailsWith<IOException> {
            writeWhole(inTwoParts { throw IOException("broken") }, File(dir, "main.dict"), temporary)
        }
        assertEquals(emptyList(), dir.list()!!.toList() + temporary.list()!!.toList())
    }
}
