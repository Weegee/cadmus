# Open HeliBoard reports

Every open report, wish and pull request at [HeliBorg/HeliBoard](https://github.com/HeliBorg/HeliBoard/issues) on 2026-12-28, seen from Cadmus: 878 issues and 36 pull requests. What has changed in the code since is under "Done in 0.7.0" and, for later fixes, marked "unreleased" under "Already done"; the counts below are those of 2026-12-28 before any change.

Merged at HeliBoard since 4.3-beta2: nothing. Its main branch was still that release (last change 2026-11-15).

| Verdict | Entries |
|---|---|
| Take over | 89 |
| Waiting for your choice | 20 |
| Already done | 165 |
| Does not affect Cadmus (text or earlier verdict) | 343 |
| Not reproducible without a certain app or phone | 152 |
| Recognised by the title only, not checked | 145 |

Read in full (description without template parts, very long ones up to about 4000 characters): to take over, not reproducible, wishes not taken over. Read in part: what counted as already done (first 900 characters) and what waits for a choice (first 450 characters). Not read again: the other entries, which keep their earlier verdict or the one from a short excerpt or the title. Comments, screenshots and logs were not read. "Take over" comes from the report text and the code, not from a test on a phone. Code locations name the file and, where one helps, the function, setting or version.

## Done in 0.7.0

Form w5zm98 was answered on 2026-12-28. Build: 551, 818, 890, 908, 1005, 1803, 1805, 2053, 2352, 2483, 2491, 2558, 2695, 2704, 2797, 2905 and removing the floating and split keyboard. Do not build: 771, 1699, 2524, 2964, 2966.

| Report | What | Proof |
|---|---|---|
| 1592, 2677, 2678, 2680, 2708, 2709, 2725, 2729, 2849, 2888, 2918, 2950 | Floating and split keyboard removed | `SplitRemovalTest` |
| 1502, 2797 | Back to the letters after an apostrophe on the symbol page | `InputTest` |
| 2840 | Cut without a selection takes the whole text | `InputTest` |
| 908 | Copy ends the selection | `InputTest` |
| 2491 | Codes and card numbers show as asterisks in the suggestion | `SecretNumbersTest` |
| 2352 | Words in all capitals keep ẞ | `AllCapsTest` |
| 1803, 1805 | A pending space lights up the space bar, Backspace removes only it | `InputLogicTest` |
| 1005 | Up to three copied texts in the strip | `InputLogicTest` |
| 818, 2053 | Pinned clips are sorted by their handle | `PinnedOrderTest` (the order; dragging not tried) |
| 1627 | After a full stop and a space, the second Backspace undoes the correction | `InputLogicTest` |
| 1816 | The search field of the settings asks for the interface language | code only |
| 1833 | No log line per key | code only |
| 2558 | A black theme with a pure black background exists ("Black") | `colors.xml`, `KeyboardTheme.kt` |
| 906, 1855 | The toolbar stays open after arrow, undo and redo keys | `KeepToolbarOpenTest` |
| 1915 | Space after punctuation also without suggestions, only in fields that capitalise the start of sentences | `InputLogicTest` |
| 2851 | Single letters and links are not underlined (a link without a slash is not covered) | `SpellCheckerTest` |
| 1078, 2959 | § is on the long press of &, a real minus on - and + | `LayoutSymbolsTest` |
| 1638 | Words starting with digits are suggested before a letter is typed | `SuggestTest` |
| 2695 | Switched-on toolbar keys have a coloured background | `ToolbarKeyStateTest` |
| 551 | Caps lock ends when the app empties the field | `InputTest` (the keyboard state only) |
| 2693 | Closing the number pad or D-pad returns to the letters | `InputTest` |
| 2704 | An emoji from the strip goes next to the word | `InputLogicTest` |
| 2905 | A test field at the top of the settings | rendered only |
| 2483 | Brackets and quotes close by themselves, with a switch | `InputLogicTest` |
| 2796, 2826, 2843 | The space bar keeps its width on the symbol page: the number pad key is gone there and the language key stays | `KeyboardParserTest` |
| 2936 | The D-pad switch did nothing and is removed; the pad is in the toolbar | code only |
| 930, 2241 | Clearing the clipboard history in the clipboard view can be undone for a few seconds (from the toolbar outside that view it deletes at once) | `ClipSearchTest` (the database only) |
| 93, 2504 | The spell checker accepts words of every enabled keyboard language | `SpellCheckerTest` |
| 890 | A tap on a suggestion replaces the selected word | `InputLogicTest`, passed on a phone on 2026-12-29 |
| 1298, 1860, 2227, 2549, 2594, 2821, 2929, 2958 | Touch areas reach the edges of the keyboard, rows are higher in landscape (from the research on hit areas) | `layout-decision.md` |
| 427, 2935 | A new word is learned after two uses, a possible typo after four, also with two languages; possible typos are marked under Learned | `NewWordsTest`, `NewWordsWiringTest` |
| 2799, 2983 | Emoji 18.0, listed under API 38: shown on a phone that can draw them. No names for the emoji search yet | `Emoji18Test`, `StringUtilsTest` |
| 1559 | A short word of the personal dictionary stays as typed, a mail address is not learned | `SuggestTest`, `InputLogicTest` |
| 2963 | "mw" is not corrected to "MW" by a dictionary suggestion | `SuggestTest` |

## To take over

### 1. Lock screen and capitals

| Report | What | Where |
|---|---|---|
| 2864 | On the locked phone the keyboard can switch to "No language" without capitals (two languages). Check on a phone first | `SubtypeSettings.kt`, `getEnabledSubtypes`, `method.xml` |
| 2527 | Clips copied in the private space may show up outside it. Check on a phone first | `ClipboardHistoryManager.kt`, `onPrimaryClipChanged` |

### 2. Typing and symbols

| Report | What | Where |
|---|---|---|
| 989 | A key pressed while a long-press popup is open may get lost. Check on a phone first | `PointerTracker.java`, `onDownEvent` |

### 3. Keys, toolbar, clipboard

| Report | What | Where |
|---|---|---|
| 594, 2638 | Colours can stay old after a new wallpaper. Check on a phone first | `LatinIME.java`, `onConfigurationChanged` |

### 4. Emoji search

| Report | What | Where |
|---|---|---|
| 2446, 2447 | An emoji picked in the search can get lost (pull request). One try on a phone passed on 2026-12-29, but it is not ruled out: the result is dropped if it arrives while the search field is still the current one | `StuffReceiver.kt`, `onReceive`, `isEmojiSearch` |

### 5. Learning and correction

| Report | What | Where |
|---|---|---|
| 135, 552, 780, 1043, 1131, 1584, 1739, 2045, 2490, 2510, 2561 | Capitals in suggestions and corrections (German nouns, a random "The"). [Measured](audit.md#capitals-and-typos-that-stay): about as many wrong capitals as 4.2; no rule yet | `CorrectionRules.kt`, `DictionaryFacilitatorImpl.kt`, `DictionaryFacilitatorImpl` |
| 1736, 2475 | A typed word is replaced ("to" by "two"), and near typos stay. [Measured](audit.md#capitals-and-typos-that-stay) in German; no further rule yet | `Suggest.kt`, `shouldBeAutoCorrected` |
| 2124, 2149 | With two languages on one layout, suggest and correct only from the language being typed (2149 is a pull request). Not measured: the replay runs one language at a time | `DictionaryFacilitatorImpl.kt`, `getSuggestions` |

### 8. Counted as done before, without proof

No change in the code or the changelog shows that these are fixed.

| Report | Check on a phone first | Where |
|---|---|---|
| 2203, 2212, 2262 | Swipe trail after the emoji page, pinned keys with "suggestions only", preselected letter on long press | `SuggestionStripView.kt` |
| 2436, 2804 | Imported dictionary words cannot be deleted, shortcuts fail now and then | `WordsScreen.kt` |
| 1773 | With swipe typing and the swipe library, Shift before a word does not repeat the previous word | `Settings.java` |
| 2339 | With the theme "Dynamic", a grey phone palette gives a grey keyboard | `Colors.kt`, `getAccent` |
| 2782 | Toolbar keys vibrate. The report says the phone's own duration, the only one Cadmus has, was silent there | `SuggestionStripView.kt`, `onClick` |

2230 and 2304 are the same wish as 771, 1699 and 2966, which is not built.

## Already done

Every row was compared with the code on 2026-12-28. Rows with a version are also in the changelog. None of this was tried on a phone.

### Seen on 2026-12-26

| Report | Why |
|---|---|
| 1793 | Emojis are deleted one by one |
| 1247, 1615, 2146 | A new word of your own has a language choice, preset to the first language (no pages per language since 0.6.0; not compared with the report text) |
| 1499, 1521 | Languages are loaded before anything can use them |
| 2171, 2185 | The emoji dictionaries come with the app |
| 2177 | The space after a suggestion is on by default |
| 2156 | Fields can switch off the correction, a setting overrules them |

### Fixed

| Report | What was wrong | Version |
|---|---|---|
| 2830 | A change of language switched Shift and caps lock off | unreleased |
| 907, 2404, 2495, 2611, 2642, 2665, 2707, 2730, 2793, 2818, 2848, 2960, 2975, 2987 | see the changelog | 0.3.0 |
| 2835, 2481 | A tap on the space bar moved the cursor | 0.3.2 |
| 1861 | Removed words came back | 0.3.2 |
| 1714 | A restored backup did not bring back the learned words | 0.3.2 |
| 2903 | Clips were hard to swipe away | 0.3.2 |
| 2663 | Copying cut off a long selection | 0.3.2 |
| 2697 | A huge clip made the history unusable. Whether the keyboard still opens slowly is measured in the audit | 0.3.2 |
| 2010 | Delete did not work in boxes for one-time codes | 0.3.2 |
| 1351, 1977 | German compounds were torn apart | 0.3.2 |
| 1082 | Hyphenated words were corrected | 0.3.2 |
| 1059 | "i.e." became "I.e." | 0.3.2 |
| 743 | "Select word" left out digits | 0.3.2 |
| 2698, 2906 | The emoji search kept the last query | 0.3.2 |
| 2179 | A smiley switched the suggestions to emojis | 0.3.2 |

Found on the way, without a report: swiping on the delete key counted words twice, and a failed restore deleted the user's own layouts.

### Since then, or new in this pass

| Report | Why | Where |
|---|---|---|
| 1102, 1637 | The spell checker does not underline numbers and symbols | `AndroidWordLevelSpellCheckerSession.kt`, `getSuggestionInfoForUncheckable` |
| 1474 | Emoji search and skin tones | `Settings.java`, `PREF_EMOJI_SKIN_TONE` |
| 879 | The emoji page has a key back to the letters | `emoji_bottom_row.json` |
| 1113 | New words are only added when the setting is on, and never one whose capital was set automatically | `Settings.java`, `PREF_ADD_TO_PERSONAL_DICTIONARY` |
| 2636 | The doubled digit of a picked suggestion was fixed in 0.3.0 (pull request) | `InputLogicTest`, a suggestion replaces the whole word with digits |
| 2800 | A word with a digit is not corrected, also with the digit first (0.3.0) | `Suggest.kt`, `isPartOfWordWithDigits` |
| 510, 535, 653, 695, 725, 768, 819, 917, 1057, 1136, 1170, 1178, 1292, 1313, 1479, 1639, 1841, 1858, 1882, 1941, 2143, 2263, 2402, 2448, 2477, 2506, 2529, 2576, 2590, 2591, 2595, 2736, 2832, 2836, 2854, 2868, 2875, 2927, 2952, 2968, 2985 | Built from the wishes chosen on 2026-12-26 (0.3.0 to 0.6.0) | `CHANGELOG.md`, 0.3.0 to 0.6.0 |
| 1090, 1485, 1673, 1730, 1853, 2258, 2407, 2767, 2780 | Snippets (0.5.0) do this. The personal dictionary keeps its own limits | `Snippets.kt` |
| 1033, 1252, 1270, 1512, 1616, 1932, 2427 | Selecting text with the keyboard (0.5.0) | `SelectionMode.kt` |
| 1708, 2328, 2706 | Arrow keys, D-pad and cursor on the space bar | `dpad.json` |
| 1755, 2150, 2820, 2970 | One page for your words, blocked words (0.6.0) | `WordsScreen.kt` |
| 1955, 2585 | Backup, also every week (0.6.0) | `Backup.kt` |
| 1109, 2238 | Settings sorted anew with jump marks (0.6.0) | `SettingsPages.kt`, `SettingsSection` |
| 736, 2041, 2089, 2141, 2211, 2577 | Clipboard history as a list with search, edit and a time limit; it survives a restart | `Settings.java`, `PREF_CLIPBOARD_HISTORY_RETENTION_TIME` |
| 1454, 1570, 2229 | Images and files are kept in the clipboard history | `Settings.java`, `PREF_CLIPBOARD_USE_FILES` |
| 211, 857, 2151, 2589, 2791 | Emoji page: most used first, smileys, search by word | `EmojiCounts.kt` |
| 1394, 1718, 1767, 1922 | Emoji suggestions while typing | `Settings.java`, `PREF_SUGGEST_EMOJIS` |
| 633, 2523 | Toolbar above the suggestions, as its own row | `Settings.java`, `PREF_TOOLBAR_TWO_ROWS` |
| 433, 816, 1106, 2286 | Space after a picked suggestion, written with the next word | `Settings.java`, `PREF_AUTOSPACE_AFTER_SUGGESTION` |
| 1032, 1289, 1446, 1747, 2556 | Deleting whole words and forward | `Settings.java`, `PREF_DELETE_HOLD_WORDS` |
| 408, 1041 | Swipe from the delete key selects, moving back undoes it | `Settings.java`, `PREF_DELETE_SWIPE` |
| 2165 | Flick up for capitals, flick on delete joins words | `FlickUp.kt` |
| 927 | Correcting to shortcuts can be switched off | `Settings.java`, `PREF_AUTOCORRECT_SHORTCUTS` |
| 2395, 2753 | The typed word can always be picked | `CHANGELOG.md`, 0.4.0 |
| 1103 | New words are not added unless the setting is on | `Settings.java`, `PREF_ADD_TO_PERSONAL_DICTIONARY` |
| 820 | Shift+Enter sends a line break (toolbar or custom key) | `InputLogic.java`, `SHIFT_ENTER` |
| 319 | Copy, paste and select as toolbar keys | `ToolbarUtils.kt`, `ToolbarKey` |
| 22 | Zero-width joiner emojis are deleted as one | `InputLogic.java`, `getGraphemeLengthBeforeCursor` |
| 997, 2801 | Long press on s gives ß, there is no key of its own; umlauts on long press | `de.txt` |
| 998 | A number row in the symbols can be switched off | `Settings.java`, `PREF_SHOW_NUMBER_ROW_IN_SYMBOLS` |
| 2498 | Two languages typed on one layout | `SubtypeScreen.kt`, `getAvailableSecondaryLocales` |
| 2210 | Language switch by swiping the space bar | `Settings.java`, `PREF_SPACE_HORIZONTAL_SWIPE` |
| 465 | A short introduction that does not block | `Tour.kt` |
| 784, 2904 | Two rows, blocked words, umlauts and the new menus (0.4.0 to 0.6.0) | `CHANGELOG.md`, 0.4.0 to 0.6.0 |
| 2079, 2435 | Snippet shortcuts take digits and symbols | `Snippets.kt` |
| 2668 | Clips show their age and can be edited and deleted (0.5.0) | `CHANGELOG.md`, 0.5.0 |

## Does not affect Cadmus

### Intended

| Report | Why |
|---|---|
| 2727 | A mark picked from the suggestions moves in front of the space |
| 2200 | Moving up and down goes by lines |
| 2094 | Shift on text an app has selected prepares a capital letter for the new text |
| 2599 | The space after a suggestion is only written with the next word, so there is none to delete |
| 1971 | A swipe from the delete key only selects until the finger is lifted, moving back undoes it |
| 1357 | Toolbar keys use the long press delay of Android |
| 2213 | Only affects a setting that is off by default |
| 1048, 2597, 2598, 2892 | They want a word with a mistyped digit corrected. Cadmus never corrects a word with a digit, on purpose since 0.3.0 (`Suggest.kt`, `isPartOfWordWithDigits` and `shouldBeAutoCorrected`) |

### Outside what Cadmus is

| Report | Why | Where |
|---|---|---|
| 2908 | Importing word lists is only on the debug page | `DebugScreen.kt` |
| 983, 1527, 2292, 2620, 2626, 2669, 2694, 2779, 3001 | Toolbar, key and icon changes that are a matter of habit (mostly pull requests) | `ToolbarUtils.kt`, `ToolbarKey` |
| 712, 812, 957, 1383, 1470, 1636, 1686, 1738, 1764, 2052, 2220, 2277, 2439, 2687, 2689, 2810 | Small looks of themes, icons, popups and the toolbar; the interface is redone anyway | `KeyboardTheme.kt`, `STYLE_HOLO` |
| 1783 | Cadmus is its own app, there is no upgrade from HeliBoard | `build.gradle.kts`, `applicationId` |
| 700, 1703, 1821 | Cadmus cannot hide its app icon | `AndroidManifest.xml` |
| 1705, 2313 | Dictionaries for German and English come with the app | `method.xml` |
| 48, 291, 539, 668, 814, 865, 1003, 1114, 1133, 1729, 1785, 1924, 2174, 2226, 2337, 2348, 2351, 2469, 2573, 2614, 2828 | The closed swipe library is not part of Cadmus | `JniUtils.java` |
| 1345, 1414, 1791, 2175, 2684, 2925 | Own vibration length or strength needs a permission Cadmus does not have | `AudioAndHapticFeedbackManager.java`, `performHapticFeedback` |
| 764, 988, 1234, 2516, 2743, 2877, 3003 | Needs a network or another app's service | `AndroidManifest.xml` |
| 1435, 2240, 2774, 2867, 2940, 2941 | Another language, script or layout | `method.xml` |
| 660, 1026, 1130, 1171, 1322, 1377, 1385, 1388, 1752, 1757, 1780, 1830, 1856, 1898, 2279, 2285, 2298, 2378, 2535, 2555, 2572 | Own custom layouts or key codes | `functional_keys.json` |
| 1684 | Android before 12 | `build.gradle.kts`, `minSdk` |
| 1450, 2412, 2735, 2939 | Android gives the button or the setting, not the keyboard | - |
| 733 | HeliBoard's own build and dependency updates (pull request) | - |
| 1541 | Only changes how the code reads the system bars, no symptom is reported | `KeyboardView.java` |
| 1547, 1704, 2433, 2560, 2584, 2829 | Offered on 2026-12-26 and not chosen | - |
| 2766, 2917 | Keys that only an own layout has | `functional_keys.json` |
| 290, 999, 1886, 2125, 2338, 2406, 2512, 2531, 2670, 2681, 2775 | Pull requests for other languages, physical keyboards, Tasker or the HeliBoard project | `method.xml` |

### Wishes not taken over

Read in full. Each would add a setting, a key or a feature that a lean keyboard does not need, or polishes a detail nobody here has asked for. No code involved. One reason covers the whole list: the entries have no reason of their own and no code location.

14, 137, 306, 376, 487, 498, 532, 536, 547, 572, 667, 709, 720, 732, 742, 751, 772, 775, 802, 834, 835, 839, 849, 861, 904, 915, 920, 938, 940, 949, 951, 960, 962, 963, 967, 968, 978, 982, 985, 987, 993, 1021, 1055, 1064, 1079, 1086, 1088, 1112, 1119, 1122, 1128, 1135, 1140, 1142, 1143, 1152, 1165, 1185, 1195, 1222, 1227, 1295, 1297, 1311, 1312, 1316, 1317, 1320, 1339, 1349, 1350, 1403, 1412, 1427, 1431, 1432, 1437, 1448, 1453, 1459, 1478, 1489, 1492, 1495, 1509, 1524, 1539, 1558, 1563, 1566, 1585, 1590, 1625, 1626, 1628, 1629, 1630, 1634, 1654, 1658, 1664, 1688, 1709, 1725, 1733, 1746, 1770, 1779, 1782, 1794, 1795, 1827, 1834, 1843, 1846, 1848, 1875, 1891, 1923, 1925, 1933, 1945, 1952, 1961, 1991, 1998, 2007, 2015, 2016, 2018, 2060, 2067, 2070, 2077, 2078, 2088, 2115, 2129, 2131, 2138, 2144, 2145, 2172, 2183, 2184, 2193, 2196, 2197, 2198, 2207, 2219, 2223, 2259, 2273, 2276, 2278, 2281, 2282, 2290, 2325, 2369, 2391, 2419, 2440, 2441, 2443, 2476, 2511, 2513, 2525, 2526, 2528, 2534, 2547, 2559, 2567, 2571, 2581, 2596, 2615, 2623, 2662, 2666, 2667, 2671, 2719, 2734, 2740, 2741, 2744, 2748, 2750, 2755, 2807, 2809, 2811, 2859, 2860, 2865, 2871, 2874, 2876, 2878, 2899, 2900, 2921, 2951, 2961, 2967, 2973, 2989, 2992, 3000

| Report | Why not |
|---|---|
| 2916 | A slash ends a word in address fields: Cadmus keeps a whole address as one word on purpose (`InputLogicTest`) |
| 1257, 1724, 2076, 2274 | Speed, memory and energy: belongs to the audit of Cadmus, not to single reports |

## Not reproducible

Added on 2026-12-29: 1870 (capitals lost after the emoji page). One try on a phone passed, and `ShiftKeptTest` keeps a Shift pressed by hand through the emoji page.

Added on 2026-12-28: 2866 and 2873 (no capital after "!" or "?" in one app). The code ends a sentence at both marks; a capital directly after the mark, without a space, would also hit addresses and names.

Needs a certain app, phone or state, or the report does not say enough. Read in full, not tried. One reason covers the whole list: the entries have no reason of their own and no code location.

55, 208, 406, 426, 631, 662, 685, 697, 718, 723, 795, 796, 801, 813, 841, 843, 994, 995, 1084, 1100, 1168, 1260, 1276, 1282, 1293, 1305, 1326, 1335, 1359, 1367, 1375, 1404, 1415, 1420, 1440, 1471, 1472, 1535, 1538, 1545, 1586, 1587, 1609, 1623, 1649, 1697, 1710, 1732, 1740, 1751, 1763, 1772, 1778, 1792, 1796, 1806, 1809, 1818, 1823, 1832, 1854, 1864, 1890, 1918, 1928, 1929, 1939, 1944, 1953, 1962, 1968, 1974, 2013, 2014, 2038, 2075, 2111, 2112, 2122, 2152, 2161, 2190, 2206, 2215, 2216, 2235, 2243, 2244, 2246, 2248, 2275, 2280, 2287, 2296, 2297, 2320, 2345, 2359, 2379, 2399, 2408, 2417, 2420, 2434, 2444, 2451, 2496, 2497, 2532, 2545, 2565, 2602, 2628, 2635, 2637, 2639, 2640, 2661, 2679, 2721, 2757, 2781, 2794, 2802, 2805, 2823, 2825, 2827, 2831, 2837, 2838, 2850, 2869, 2883, 2895, 2896, 2907, 2910, 2922, 2938, 2944, 2948, 2949, 2954, 2955, 2956, 2962, 2965

### Perhaps fixed

The cause looks the same, but nobody has checked it in the app that was reported.

| Report | Probably fixed with |
|---|---|
| 2465, 2702 | Text duplicated by the held delete key, 0.3.0 |
| 2806 | Space bar swipe, 0.3.2 |
| 1811 | Removed words, 0.3.2 |

## Recognised by the title only

Not read and not checked.

| Report | By its title |
|---|---|
| 214, 452, 567, 639, 781, 786, 899, 900, 928, 1067, 1083, 1231, 1330, 1384, 1387, 1390, 1433, 1456, 1465, 1466, 1575, 1591, 1617, 1624, 1677, 1689, 1692, 1812, 1835, 1847, 1895, 1943, 1972, 2004, 2037, 2048, 2054, 2055, 2092, 2095, 2130, 2169, 2245, 2333, 2335, 2336, 2349, 2371, 2426, 2482, 2505, 2542, 2543, 2548, 2564, 2622, 2683, 2716, 2717, 2742, 2759, 2762, 2847, 2857, 2931, 2932, 2957, 2969, 2984, 2988, 2994 | Another language, script or layout |
| 464, 1158, 1949, 1966, 2109, 2154, 2155, 2217, 2424, 2834, 2879, 2920, 2996 | Physical keyboard |
| 976, 1025, 1230, 1406 | One-handed mode |
| 326, 416, 1077, 2272, 2486 | Tablet or TV |
| 363, 1232, 1233, 1810, 2101, 2423, 2518, 2980, 2995 | Needs a network, or online content like GIFs |
| 17, 168, 378, 549, 618, 619, 891, 1441, 1831, 1852, 2249, 2260, 2464, 3002 | The HeliBoard project itself |
| 192, 273, 278, 387, 707, 873, 969, 1096, 1099, 1365, 1544, 1711, 1873, 2046, 2061, 2157, 2509, 2587, 2633, 2699, 2728, 2733, 2737, 2745, 2795, 2845, 2976, 2978 | Large extras a lean keyboard leaves out |
| 1720 | In the closed swipe library |
