// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

private val ONE_TIME_CODE = Regex("\\d{4,8}|\\d{3}[ -]\\d{3}")
private val CARD_NUMBER = Regex("\\d(?:[ -]?\\d){12,18}")

/** whether [text] is nothing but a one-time code or a card number, which should not be readable over the shoulder */
fun isCodeOrCardNumber(text: CharSequence): Boolean {
    val trimmed = text.trim()
    return ONE_TIME_CODE.matches(trimmed) || CARD_NUMBER.matches(trimmed) && passesLuhn(trimmed.filter(Char::isDigit))
}

// the check digit every payment card has
private fun passesLuhn(digits: CharSequence) = digits.reversed().foldIndexed(0) { index, sum, char ->
    val value = char.digitToInt() * (1 + index % 2)
    sum + value / 10 + value % 10
} % 10 == 0
