/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */
package helium314.keyboard.latin.utils

import java.util.Locale

/**
 * A class to help with handling different writing scripts.
 */
object ScriptUtils {
    // must be the string constants from Locale.getScript(), since they are compared with it
    const val SCRIPT_UNKNOWN = ""
    const val SCRIPT_LATIN = "Latn"

    /** Returns whether the code point is a letter that makes sense for the script. */
    @JvmStatic
    fun isLetterPartOfScript(codePoint: Int, script: String): Boolean = when (script) {
        // C0, C1, Latin Extended A and B, IPA extensions
        SCRIPT_LATIN -> codePoint <= 0x2AF && Character.isLetter(codePoint)
        else -> true
    }

    /** returns the locale script, Latin if it has none: German, English and "no language" are Latin keyboards */
    @JvmStatic
    fun Locale.script(): String = script.ifEmpty { SCRIPT_LATIN }
}
