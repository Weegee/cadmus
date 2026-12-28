// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import helium314.keyboard.keyboard.internal.keyboard_parser.LayoutParser
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.TextKeyData
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class LayoutSymbolsTest {
    private fun popupLabels(path: String, keyLabel: String): List<String> {
        val rows = LayoutParser.parseJsonString(File(path).readText())
        val key = rows.flatten().filterIsInstance<TextKeyData>().first { it.label == keyLabel }
        return key.popup.relevant.orEmpty().filterIsInstance<TextKeyData>().map { it.label }
    }

    @Test fun sectionSignAndMinusReachable() {
        assertTrue("§" in popupLabels("src/main/assets/layouts/symbols/symbols.json", "&"))
        assertTrue("−" in popupLabels("src/main/assets/layouts/symbols/symbols.json", "-"))
        assertTrue("−" in popupLabels("src/main/assets/layouts/more_symbols/symbols_shifted.json", "+"))
    }
}
