# Replay recorded typing and compare two versions

One command plays the recorded touches through the suggestion code of this checkout and of HeliBoard 4.2 on the computer, and prints what each would have typed, in numbers.

```sh
tools/replay/replay.py
```

It needs the Android SDK and NDK of the normal build, a JDK with `jni.h`, `g++` or `clang++`, and the exports of the [recording](recording.md) in `~/.local/state/cadmus/usage/` (`--data FOLDER`). One run takes a few minutes: each version is built and replayed three times, in turns. `--help` lists the rest.

```sh
tools/replay/replay.py --against HEAD~1                              # did the last commit help?
tools/replay/replay.py -o ~/.local/state/cadmus/usage/baseline.md    # keep the result
```

The saved file names the commit it measured: pass that to `--against` to compare with it. Uncommitted changes count for this checkout.

## The rule for a stage

A stage stays only if word errors fall, the share of false corrections does not rise and nothing is measurably slower, German and English apart. Slower means: at least 10 % more time per key, and every replay of the new version above every replay of the old one. With fewer than 30 words or fewer than three replays (`--repeat`), time is not judged; for too few replays the output says so below the verdict.

## What the numbers mean

| Number | Meaning |
| --- | --- |
| Word errors | the word after the space bar is not the word that stayed on the phone (capitals ignored) |
| Errors with the right word offered | of the word errors, those where the right word was the typed one or among the suggestions; the most a better order alone could fix |
| False corrections | of the words typed right, those the version changed. Each version has its own number typed right, so the shares are compared, not the counts |
| Delete presses per 100 characters | the recorded ones, plus those to fix each wrong result right after the space bar; a calculation, not measured typing |
| Time per key | time of one call for suggestions on this computer, median and 95 percent |

Per language each version first learns the older 70 % of the words, as if they were typed; the newer 30 % are replayed. With `--learn`, this checkout also learns from the older words where the taps land or which letters get confused ([touch learning](touch-learning.md), [slip learning](slip-learning.md)). Each touch is turned into key widths and heights with the recorded layout, so that old records hold on a new layout. The version under test then finds the key at that spot with its own code.

## Limits

- The target is the word that stayed. A wrong correction nobody noticed counts as right, which favours the version that was used for typing. The line "makes the same ... as the phone did" shows how close the replay is to the phone.
- Both versions run with their own default settings, not those of the phone, without own words. Before it replays, each version learns the older words of the language as if they were typed.
- Swiped words are left out: the swipe library is closed and never bundled. So are words from other views than the letters, without touches, or completed by a tap.
- Computer times compare two versions. They are not the times of the phone.

## How it works

`ReplayTest.kt` is a unit test that does nothing unless `replay.py` sets `CADMUS_REPLAY`. `replay.py` builds the native dictionary code for the computer, unpacks the other version into `~/.cache/cadmus-replay`, and puts the test into it. What differs between the two versions is in `ReplayEngine.kt` and `tools/replay/ReplayEngine-4.2.kt`. A change of those interfaces needs the same change there. Learning the older words themselves is in `ReplayTest.kt`, for both versions. A stage that learns something else reads the older words there and learns in `ReplayEngine.kt`; for a version without that stage `replay.py` leaves the marked part out.

The words of the recording go into a folder only you can read and are removed after each replay. Tests of the calculations, with invented words: `PYTHONPATH=tools/usage-report python3 -m unittest discover -s tools/replay`.
