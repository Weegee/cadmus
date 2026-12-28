// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Writes [content] to [target] so that a reader sees the old file or the whole new one, never a part of it. The
 * unfinished file lies in [temporaryDir], on the same file system and away from where [target] is looked for.
 */
fun writeWhole(content: InputStream, target: File, temporaryDir: File) {
    val unfinished = File.createTempFile("unfinished", null, temporaryDir)
    try {
        content.use { input -> unfinished.outputStream().use { input.copyTo(it) } }
        if (!unfinished.renameTo(target)) throw IOException("can't rename to ${target.name}")
    } finally {
        unfinished.delete() // nothing left to delete after the rename
    }
}
