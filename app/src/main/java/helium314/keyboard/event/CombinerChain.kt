// SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
package helium314.keyboard.event

import android.text.TextUtils
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode

/** Collects the text of the word being typed from its events. */
class CombinerChain {
    private val text = StringBuilder()

    fun reset() = text.setLength(0)

    fun applyProcessedEvent(event: Event?) {
        if (event == null) return
        if (KeyCode.DELETE == event.keyCode) {
            if (text.isNotEmpty())
                text.setLength(text.length - Character.charCount(text.codePointBefore(text.length)))
        } else if (!TextUtils.isEmpty(event.textToCommit)) {
            text.append(event.textToCommit)
        }
    }

    val composingWord: CharSequence get() = text.toString()
}
