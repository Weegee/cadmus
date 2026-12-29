# Audit: speed, energy, memory and size

Compared with HeliBoard 4.2 (2026-12-28, checkout after 0.6.0). Speed and size are no worse. False corrections on German are lowered but still above 4.2 (3.2 % against 2.1 %), at far fewer word errors. What needs Android is still open.

## Results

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

Preliminary: it rests on the time for suggestions alone. Memory, start and energy are not measured, and no part was timed apart or rebuilt for comparison. Decide again with the values from the phone.

| Part | For now | Why |
| --- | --- | --- |
| C++ core: dictionaries and suggestions | keep | suggestions are as fast as in 4.2; it reads dictionary files a user can add, a memory risk a rewrite would remove, but not a small one |
| Key path in Java and Kotlin | keep | nothing measured points at it |
| Swipe recognition | nothing to rewrite | Cadmus has no recogniser of its own |
| Learning | keep in Kotlin | time per key with it on is not slower |
| New core parts | new in Rust | as the order for the audit says |

## Open: measure on Android

Memory, leaks, StrictMode, stability and the views can be looked at first in the emulator of the project, where times count only as a comparison of the two apps. Values that hold for the phone need the phone.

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
5. Install both with `adb install`, open each once, finish the introduction, then set your own keyboard again: `adb shell ime set` with the noted name.
6. Run `tools/audit/measure.py -o audit-phone.md` (about 20 minutes, the phone lies unused).
7. In the settings of the Cadmus copy, switch on the recording, both kinds of learning and the debug log. If it asks to be chosen as keyboard, set your own again afterwards. Run step 6 again.
8. Share the debug log of the copy and read its `speed`, `main`, `memory` and `touch.dropped` lines.
9. Check that your keyboard is set (`adb shell ime set` with the noted name), then remove the copies: `adb uninstall de.wg.cadmus.audit && adb uninstall helium314.keyboard.audit`.

The script has not run on a device yet. Start with `--rounds 1`.

It does not measure these:

| What | How |
| --- | --- |
| Touch to character and to suggestions | Perfetto trace while typing |
| Drawing and finding the key | the same trace |
| Battery | unplugged, adb over Wi-Fi: `dumpsys batterystats` |
| Leaks over a long session | compare memory before and after the taps with `--keys 10000` |
| GC pauses | Perfetto trace over a long session |
| Cold start of the keyboard alone | Perfetto trace; the script's time includes the test field |
| Fast typing and swiping, swallowed keys | by hand, then `touch.dropped` in the debug log |
| File access nobody timed | a debug build with StrictMode |
| Emoji search, clipboard, settings pages | by hand, with `dumpsys gfxinfo` |
| Opening with a very long copied text (HeliBoard 2697) | copy the text, then open the keyboard |
| Update keeps settings, words and recording | install over the version in use, then look |
| Learned words are back after restoring a backup (HeliBoard 1714) | back up, restore in a copy, then look |

## Work after hiding

Read in the code, not timed. A typed word is learned 25 s later (`DictionaryFacilitatorImpl.addWordToUserHistory`, `unlearnDuration`), so that deleting it takes it back. HeliBoard 4.2 learns it at once. `measure.py` types its keys quickly and hides the keyboard, so the words of the last 25 s are learned inside the minute after hiding: each in a timer of its own on `Dispatchers.Default`, with the count of new words and, for a word no dictionary knows, the look for a typing mistake (`timesToLearn`). This fits the burst 5 to 25 s after hiding and the many wake-ups.

It is mostly work moved from the typing to later, not extra work, so the value per 1000 keys leaves part of the learning out. Not changed: learning at once would lose taking a word back. To check it: wait 30 s before hiding and compare both minutes.
