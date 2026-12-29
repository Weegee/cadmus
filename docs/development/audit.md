# Audit: speed, energy, memory and size

Compared with HeliBoard 4.2, on a computer (2026-12-28) and on a Pixel 8 Pro with Android 17 (2026-12-29). Cadmus is less than half the size and feels as fast: cold start, drawing and the character in the field are the same. **Open: it uses more processor time (40 to 42 against 31 to 32 s per 1000 keys; why is not known), and more in the minute after hiding, where it learns the last words.** False corrections on German are lowered but still above 4.2 (3.2 % against 2.1 %), at far fewer word errors.

## Results on a computer

| What | Cadmus | HeliBoard 4.2 | How |
| --- | --- | --- | --- |
| Time for suggestions per key, German, median | 1.94 ms | 1.88 ms | [replay](replay.md), on a computer, 3 runs |
| The same, 19 of 20 below | 3.15 ms | 2.96 ms | |
| The same with both kinds of learning on, median | 2.04 ms | 2.03 ms | `replay.py --learn all` |
| The same, 19 of 20 below | 3.17 ms | 3.58 ms | |
| Word errors, German | 13.4 % (82 of 614) | 22.5 % (138 of 614) | replay, newer words, after the two rules below |
| False corrections, German | 3.2 % (12 of 375) | 2.1 % (7 of 335) | of the words typed right, after the two rules below |
| APK, release, arm64 only | 9.0 MB | 21.0 MB | both built from source with the same tools |
| APK, gzipped | 6.6 MB | 18.7 MB | stands in for the download |

By the rule of the replay (slower from 10 percent) suggestions are not slower. English had too few words to say anything.

## Results on the phone

Both built from source, installed beside the keyboard in use, each with its default settings and languages. Median, spread in brackets (lowest to highest round; for the two "19 of 20" rows the value 19 of 20 keys stay below). 24 to 26 degrees C, on the charger. The rows marked (new) are from main at 608415a8, where German is searched once, 3 rounds of 300 keys each, panel off while nothing was tapped. The others are older, from before that and before the two correction rules below, panel on.

| What | Cadmus | HeliBoard 4.2 | How |
| --- | --- | --- | --- |
| Cold start: process to first keyboard frame | 876 ms (825-898) | 879 ms (851-908) | 5 rounds, process stopped before |
| Text field tapped until the keyboard is shown | 951 ms (927-979) | 978 ms (909-1079) | `measure.py`, coarse, includes the field |
| Frame time, median | 7 ms | 7 ms | 3 rounds of 300 keys |
| Frame time, 19 of 20 below | 10 ms (10-11) | 13 ms (11-13) | the same |
| Janky frames of about 600 | 10 (8-13) | 10 (7-13) | the same |
| Janky frames of about 560, a later state (new) | 18 (12-22) | 6 (5-10) | `measure.py`, settings search, 3 rounds; with `--suggestions` 12 and 9 against 7 and 10 |
| First frame after a key until the character is in the field (19 of 20) | 13.9 ms (24.9) | 13.9 ms (23.2) | `gfxinfo framestats`, about 170 keys |
| First frame after a key until the last one, suggestions included (19 of 20) | 140 ms (159) | 132 ms (143) | the same |
| Processor time per 1000 keys (new) | 40 s (40-41) | 31 s (31-32) | `measure.py --suggestions`, field with suggestions |
| The same, another run (new) | 42 s (41-43) | 32 s (31-32) | the same with `--wait 30` |
| The same in a field that asks for none (new) | 37 s (37-39) | 20 s (20-21) | `measure.py`, settings search |
| Processor time in the minute after hiding (new) | 590 ms (550-600) | 20 ms (10-20) | hidden right after typing |
| The same, hidden 30 s after typing (new) | 100 ms (90-110) | 10 ms (10-10) | `--wait 30` |
| Processor time in those 30 s, keyboard shown (new) | 620 ms (600-660) | 10 ms (10-20) | the same |
| Wake-ups in the minute after hiding (new) | 239 (217-453) | 15 (11-41) | hidden right after typing, all threads |
| The same, hidden 30 s after typing (new) | 339 (338-341) | 64 (5-66) | `--wait 30` |
| Memory (PSS) after 300 keys | 239 MB (237-242) | 233 MB (233-234) | 3 rounds |
| Processor power while typing | 174 mW (171-178) | 161 mW (154-168) | power rails of the whole chip, 2 rounds of 45 s |
| Memory power while typing | 92 mW (91-93) | 89 mW (86-91) | the same |
| Processor power, keyboard shown, nothing typed | 52 mW (45-59) | 45 mW (44-46) | the same |

The power rails show what the chip drew, not what the battery lost: the phone was on the charger. Battery energy is UNVERIFIED. Showing the keyboard while its process runs was not measured.

The typing record, on against off (Cadmus, 2 rounds each): 51.0 and 52.6 s against 51.6 and 53.3 s per 1000 keys, 240 against 238 to 239 MB, after hiding no difference. No cost that shows.

## Where Cadmus is worse

- **Processor time while typing.** With German searched once (`cadmus/SameWords.kt`; `cadmus/NewDefaults.kt` moves an old default line unless words are stored for `de` alone; before: twice, 53 s) it is still 9 to 10 s per 1000 keys above 4.2 with suggestions, and 17 s where none are asked for. Why is not known.
- **Suggestions drawn about 8 ms later.** Measured while German was searched twice, not measured again since.
- **Fields that ask for no suggestions** get them anyway (`latin/settings/Defaults.kt:69-70`): 37 against 20 s per 1000 keys there. That is a chosen default.
- **After hiding** the words typed last are learned, see [Work after hiding](#work-after-hiding).

## Leaks, StrictMode, stability

- 100 times shown and hidden: PSS falls from 206 to about 139 MB after 25 times and stays (137 MB at the end); 112 views and 0 activities in the keyboard's process throughout. No growth.
- 3 minutes of random taps, swipes and long presses on the keyboard: 0 crashes, 0 ANRs, same process.
- StrictMode: no network and no disk write on the main thread, no leaked object reported. It does read from disk there, at the start unless noted:
  - `cadmus/CadmusLog.kt:53` and `:55`, from `latin/App.kt:31`
  - `latin/utils/DeviceProtectedUtils.java:42` (settings) and `:46` (files)
  - `latin/utils/JniUtils.java:55`, `:56`, `:97`
  - `latin/settings/Settings.java:442` (own background, again each time it is shown), `:488`, `:492` (own fonts), `:430`, `:432` (background image)
  - first emoji page: `latin/utils/DictionaryInfoUtils.java:71`, `:102`, `:119`, from `EmojiDictionaries.java:33`

  The longest message with such a read took 86 ms; how much of that was the read was not timed.

## False corrections

The first measurement had 4.5 % (17 of 375). The main cause is the correction strength Cadmus starts with: 0.9, "very aggressive", against 0.24 in 4.2. At that strength a word needs much less to be replaced, also one a dictionary knows.

Two rules lower them without touching the strength (`CorrectionRules.kt`, `Suggest.kt`). Shortcuts of a dictionary are exempt from both.

- A word the language being written knows, also without its capital, is not replaced, only suggested. With two languages that is the one typed most in the last words; while neither leads, words of both count. A word only the other language knows is weighed as before.
- A word from the typing history replaces only a close match (normalized score from 0.19, the threshold of 4.2).

| Against the state before the rules | False corrections | Word errors |
| --- | --- | --- |
| Newest 30 % of the words | 17 to 12 of 375 | 85 to 82 of 614 |
| Newest 50 % of the words, as a check | 27 to 24 of 606 | 146 to 147 of 1023 |

The rules were picked on the newest 30 %, so the second line is the more careful one. It overlaps the first and is no independent sample. On it, English has one word error more (8 to 9 of 52).

### Does the difference hold?

The same words replayed in both, German, newest 30 %. The test counts the words typed right in both versions that only one of them changed (McNemar, exact).

| Compared | Changed by one only | p |
| --- | --- | --- |
| Before the rules against 4.2 | 12 by Cadmus, 1 by 4.2 | 0.003 |
| With the rules against 4.2 | 8 by Cadmus, 1 by 4.2 | 0.04 |
| With the rules against before | 0 new, 5 gone | 0.06 |

So the gap to 4.2 is more than chance, also with the rules, though narrowly. What the rules gain is just short of that line. All words are from one person and repeat, so the values are on the hopeful side. A test that ignores the pairing (Fisher, 12 of 375 against 7 of 335: p = 0.49) sees no difference; it does not fit, as both versions got the same words.

The replay has one language at a time: with two, the rules are covered by unit tests only.

The rest is a matter of strength. Calculated from one replay with the newest 30 % (only 0.9 was also measured with the built rules):

| Strength | False corrections | Word errors |
| --- | --- | --- |
| 0.9 (now) | 12 of 375 | 82 |
| 0.5 | 9 of 375 | 94 |
| 0.24 (4.2) | 6 of 375 | 111 |

The strength stays at 0.9: each false correction avoided costs about five word errors. It can be changed in the settings.

## Capitals and typos that stay

HeliBoard reports 135 and 1736, with their groups. The newest 30 % of the recorded words, replayed on 2026-12-29 ([replay](replay.md)) with the counts taken from its results by a one-off script that is not part of the repository. Both versions got the same words.

| German, 614 words | Cadmus | HeliBoard 4.2 |
| --- | --- | --- |
| Words with a capital that came out exactly right | 120 of 170 | 107 of 170 |
| Right letters, a capital too many | 21 | 20 |
| Right letters, a capital missing | 10 | 10 |
| Typed right, then replaced | 12 of 375 | 7 of 335 |
| Typed wrong, then corrected | 169 of 239 | 148 of 279 |
| Typed wrong, left as typed | 48 of 239 | 125 of 279 |
| Of those, one letter off (the right word offered) | 27 (24) | 38 (33) |

- Wrong capitals are about as frequent as in 4.2: one more too many, as many missing.
- English has 31 words here, too few to say anything, also about "to" and "two".
- Reports 2124 and 2149 (two languages) are not measured: the replay runs one language at a time.

## Size and permissions

- The only permissions are reading and writing the personal dictionary, and one that Android libraries add for the app itself. No internet.
- Dictionaries are the largest part (5 files, 6.2 MB unpacked), code comes next (4.2 MB, stored unpacked).
- What could still go: one of the two English dictionaries (US 3.0 MB, GB 1.0 MB). Not removed: it takes a variant of English away from whoever uses it.

## Seen in the code, not measured

- Files and databases read or written on the main thread are timed by the debug log (`main.io`): clipboard history, blocked words, emoji lists, layouts.
- The recording, the learned words and both kinds of learning write on threads of their own.
- No timer wakes the app: the debug log waits for entries, memory is noted when the keyboard goes, the weekly backup is a job of the system.
- Each committed word rewrites a small file while touch or slip learning is on. Both are off by default.

## Rust

With the values from the phone, no part is rewritten for speed. Most processor time while typing goes into computing suggestions; how it splits between Java, Kotlin and C++ was not timed, and no part was rebuilt for comparison.

| Part | Now | Why |
| --- | --- | --- |
| C++ core: dictionaries and suggestions | keep | suggestions are as fast as in 4.2 with the same languages; it reads dictionary files a user can add, a memory risk a rewrite would remove, but not a small one |
| Key path in Java and Kotlin | keep | cold start, frames and the character in the field are as in 4.2 |
| Swipe recognition | nothing to rewrite | Cadmus has no recogniser of its own |
| Learning | keep in Kotlin | time per key with it on is not slower |
| New core parts | new in Rust | as the order for the audit says |

## Measure on the phone

The script measures two copies built for this. They install beside the keyboard in use and keep their own settings, words and recording. One of them has to be chosen as keyboard to finish its introduction: set your own back afterwards, or you go on typing into the copy.

Before step 1, note your keyboard: `adb shell settings get secure default_input_method`.

1. Build Cadmus: `./gradlew --no-daemon -Paudit :app:assembleRelease`
2. Unpack HeliBoard 4.2 into an empty folder and change into it: `git archive 0c60dffb | tar -x -C FOLDER && cd FOLDER`
3. Use the NDK and processor of Cadmus, and an app id and signing key of its own:
   ```sh
   sed -i 's/ndkVersion = .*/ndkVersion = "30.0.16248370"/; s/abiFilters.addAll(.*/abiFilters.addAll(listOf("arm64-v8a"))/; 0,/isJniDebuggable = false/s//isJniDebuggable = false\n            applicationIdSuffix = ".audit"\n            signingConfig = signingConfigs.getByName("debug")/' app/build.gradle.kts
   sed -i 's/>helium314\.keyboard\.\([a-z]*provider\)</>helium314.keyboard.audit.\1</' app/src/main/res/values/*.xml
   ```
4. Build it there: `./gradlew --no-daemon :app:assembleRelease`
5. Install both with `adb install`, open each once, finish or skip the introduction, then set your own keyboard again: `adb shell ime set` with the noted name.
6. Run `tools/audit/measure.py -o audit-phone.md` (about 20 minutes, the phone lies unused). It types into the search of the system settings, which asks for no suggestions; `--suggestions` types into the audit build's own field instead. `--wait 30` keeps the keyboard shown for 30 s before hiding it, `--dark` switches the panel off while nothing is tapped.
7. In the settings of the Cadmus copy, switch on the recording, both kinds of learning and the debug log. If it asks to be chosen as keyboard, set your own again afterwards. Run step 6 again.
8. Share the debug log of the copy and read its `speed`, `main`, `memory` and `touch.dropped` lines.
9. Check that your keyboard is set (`adb shell ime set` with the noted name), then remove the copies: `adb uninstall de.wg.cadmus.audit && adb uninstall helium314.keyboard.audit`.

The script keeps the screen upright while it runs and refuses while an introduction covers it.

A build with `-Paudit` also has:

- a text field of its own that asks for suggestions, for both keyboards: `adb shell am start -n de.wg.cadmus.audit/helium314.keyboard.cadmus.audit.AuditFieldActivity`
- StrictMode: `adb shell setprop log.tag.CadmusStrict DEBUG`, `adb shell am force-stop de.wg.cadmus.audit`, type, `adb logcat -d -s StrictMode`, then `retrace app/build/outputs/mapping/release/mapping.txt` for file and line

A phone without kernel tracing (as this one) still gives frame times with `dumpsys gfxinfo PACKAGE framestats` and power with the Perfetto data source `android.power`.

An update from 0.6.0 keeps settings, the personal dictionary, learned words, copied texts with their pins and the typing record (checked 2026-12-29 with the version code raised to 110). The app migrates only when the version code changes: installed under the same code 109, 6 of 9 learned words were no longer used.

Still open:

| What | How |
| --- | --- |
| Battery energy | unplugged, adb over Wi-Fi: `dumpsys batterystats` |
| Showing the keyboard while its process runs | `gfxinfo framestats` |
| GC pauses, leaks over a long session | Perfetto trace; memory before and after `--keys 10000` |
| Fast typing and real swiping, swallowed keys | by hand, then `touch.dropped` in the debug log |
| Frames of emoji search, clipboard, settings pages | by hand, with `dumpsys gfxinfo` |
| Opening with a very long copied text (HeliBoard 2697) | copy the text, then open the keyboard |
| Learned words are back after restoring a backup (HeliBoard 1714) | back up, restore in a copy, then look |

## Work after hiding

A typed word is learned 25 s later, so that deleting it takes it back: `latin/DictionaryFacilitatorImpl.kt:439` waits with `delay(unlearnDuration)`, the value stands in line 81. HeliBoard 4.2 learns it at once. `measure.py` types its keys quickly and hides the keyboard, so the words of the last 25 s are learned inside the minute after hiding: each in a timer of its own on `Dispatchers.Default`, with the count of new words and, for a word no dictionary knows, the look for a typing mistake (`timesToLearn`).

Measured on the phone: hidden 30 s after the typing instead of at once, the minute after hiding takes 100 ms instead of 590 ms, and those 30 s with the keyboard shown take 620 ms. So it is work moved from the typing to later, not extra work, and the value per 1000 keys leaves part of the learning out. Not changed: learning at once would lose taking a word back. The wake-ups did not fall with the wait (339 against 239); why is not known.
