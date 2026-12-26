# Open HeliBoard reports

The state of all reports that were open at [HeliBorg/HeliBoard](https://github.com/HeliBorg/HeliBoard/issues) on 2026-12-26, seen from Cadmus. Feature requests are not listed, the chosen ones are built step by step.

Result: 913 open entries, 346 of them marked as a bug. 14 reports were fixed in 0.3.0 and 16 in 0.3.2. About 100 reports were read and checked against the code, the others were sorted by their title only.

## Fixed

| Report | What was wrong | Version |
|---|---|---|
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

## Already right in Cadmus

| Report | Why |
|---|---|
| 1793 | Emojis are deleted one by one |
| 427 | Words are only added to the personal dictionary when the setting is on, and never when their capital letter was set automatically |
| 1247, 1615, 2146 | A new word goes to the dictionary whose page is open |
| 1499, 1521 | Languages are loaded before anything can use them |
| 2171, 2185 | The emoji dictionaries come with the app |
| 2177 | The space after a suggestion is on by default |
| 2156 | Fields can switch off the correction, a setting overrules them |
| 2963 | A removed abbreviation stays away now |

## Intended

| Report | Why |
|---|---|
| 2200 | Moving up and down goes by lines |
| 2094 | Shift on text an app has selected prepares a capital letter for the new text |
| 2599 | The space after a suggestion is only written with the next word, so there is none to delete |
| 1971 | A swipe from the delete key only selects until the finger is lifted, moving back undoes it |
| 1357 | Toolbar keys use the long press delay of Android |
| 2213 | Only affects a setting that is off by default |

## Comes with other work

| Report | Where |
|---|---|
| 1485, 1673 | Text snippets with a short form |
| 2262 | Long press without umlauts that have their own key |
| 784, 2212 | Buttons and suggestions in two rows |
| 2904 | List of blocked words |
| 2203, 1870, 2830 | New design of the emoji page and the menus |
| 1724, 2076, 2274, 1257 | Audit for speed and energy |

## Perhaps fixed

The cause looks the same, but nobody has checked it in the app that was reported.

| Report | Probably fixed with |
|---|---|
| 2465, 2702 | Text duplicated by the held delete key, 0.3.0 |
| 2806 | Space bar swipe, 0.3.2 |
| 1811 | Removed words, 0.3.2 |

## Not reproduced

These need a certain app or phone: 801, 1335, 2014, 2075, 2235, 2246, 2837, 2850, 1545, 1638, 1823, 2161, 2408, 2435, 2497, 2635, 2794, 2802, 2805, 2883, 2895, 2948, 2955, 2956, 2965.

## Sorted by title only

The remaining reports were not read in full. By their titles most are about parts or languages Cadmus does not have (one-handed mode, physical keyboards, right-to-left and Asian languages, other layouts), about the closed swipe library, or about a single phone or app. 899 went away with the right-to-left languages, 1720 is in the closed swipe library.
