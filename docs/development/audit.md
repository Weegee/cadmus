# Audit: speed, energy, memory and size

Compared with HeliBoard 4.2 (2026-12-28, checkout after 0.6.0). Nothing measured so far calls for a change in the app. What needs Android is still open.

## Results

| What | Cadmus | HeliBoard 4.2 | How |
| --- | --- | --- | --- |
| Time for suggestions per key, German, median | 1.94 ms | 1.88 ms | [replay](replay.md), on a computer, 3 runs |
| The same, 19 of 20 below | 3.15 ms | 2.96 ms | |
| The same with both kinds of learning on, median | 2.04 ms | 2.03 ms | `replay.py --learn all` |
| The same, 19 of 20 below | 3.17 ms | 3.58 ms | |
| APK, release, arm64 only | 9.0 MB | 21.0 MB | both built from source with the same tools |
| APK, gzipped | 6.6 MB | 18.7 MB | stands in for the download |

By the rule of the replay (slower from 10 percent) suggestions are not slower. English had too few words to say anything.

## Seen in the code, not measured

- Files and databases read or written on the main thread are timed by the debug log (`main.io`): clipboard history, blocked words, emoji lists, layouts.
- The recording, the learned words and both kinds of learning write on threads of their own.
- No timer wakes the app: the debug log waits for entries, memory is noted when the keyboard goes, the weekly backup is a job of the system.
- Each committed word rewrites a small file while touch or slip learning is on. Both are off by default.

## Rust

No part is rewritten for now: suggestions take as long as in HeliBoard 4.2, so none stands out and none was rebuilt for comparison. The C++ core reads dictionary files a user can add, which is a risk a rewrite would remove, but it is not small. Decide again with the times from the phone.

## Open: measure on the phone

The script measures two copies built for this. They install beside the keyboard in use, so its settings, words and recording stay untouched.

1. Build Cadmus: `./gradlew --no-daemon -Paudit :app:assembleRelease`
2. Unpack HeliBoard 4.2 into an empty folder and change into it: `git archive 0c60dffb | tar -x -C FOLDER && cd FOLDER`
3. Use the NDK and processor of Cadmus, and an app id and signing key of its own:
   ```sh
   sed -i 's/ndkVersion = .*/ndkVersion = "30.0.16248370"/; s/abiFilters.addAll(.*/abiFilters.addAll(listOf("arm64-v8a"))/; 0,/isJniDebuggable = false/s//isJniDebuggable = false\n            applicationIdSuffix = ".audit"\n            signingConfig = signingConfigs.getByName("debug")/' app/build.gradle.kts
   sed -i 's/>helium314\.keyboard\.\([a-z]*provider\)</>helium314.keyboard.audit.\1</' app/src/main/res/values/*.xml
   ```
4. Build it there: `./gradlew --no-daemon :app:assembleRelease`
5. Install both with `adb install`, open each once and finish the introduction.
6. Run `tools/audit/measure.py -o audit-phone.md` (about 20 minutes, the phone lies unused).
7. In the Cadmus copy, switch on the recording, both kinds of learning and the debug log, and run step 6 again.
8. Share the debug log of the copy and read its `speed`, `main`, `memory` and `touch.dropped` lines.

The script has not run on a device yet. Start with `--rounds 1`.

It does not measure these:

| What | How |
| --- | --- |
| Touch to character and to suggestions | Perfetto trace while typing |
| Drawing and finding the key | the same trace |
| Battery | unplugged, adb over Wi-Fi: `dumpsys batterystats` |
| Leaks and GC pauses over a long session | `dumpsys meminfo` before and after 10000 taps (`--keys 10000`) |
| Fast typing and swiping, swallowed keys | by hand, then `touch.dropped` in the debug log |
| File access nobody timed | a debug build with StrictMode |
| Emoji search, clipboard, settings pages | by hand, with `dumpsys gfxinfo` |
