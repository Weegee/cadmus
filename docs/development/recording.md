# What the recorder keeps

`typing.jsonl` in the storage of the app, one JSON object per line, written by `TypingRecorder`. Off by default, 30 MB at most; when it is full, the older half goes.

| Line | Fields |
| --- | --- |
| Layout, once a day and after each change | `day`, `v` version of the app, `layout`: `w`, `h`, `keys` as code, x, y, width, height |
| Word | `t` typed, `c` chosen, `k` how it was finished (`LastComposedWord.COMMIT_TYPE_*`), `l` language, `b` word before, `a` the five best suggestions with their scores |
| tapped | `p`: per touch code, x, y, x and y where the finger left, ms since the touch before (-1 for the first), ms held, long and short side of the finger in pixels, its angle in degrees, pressure times 1000. With deleted letters and the space bar at the end; code 0 is a character from a long press. Missing if the touches do not explain the word |
| swiped | `s`: x, y and ms since the start |
| corrected later | `o`: the word before the correction |
| Tap on period or comma | `m`: the touch before it, if there is one in the same field, then the touch itself, both as in `p`. The pause of the second is the time between the two. Written when the key is typed, so before the word it ends; also after the space bar. `view` as for words |
| Swipe deleted at once | `n` the wrong word, `s` |
| Correction taken back | `r` typed, `c` the correction |

`view` names the view if it was not the letters. All positions are pixels of the keyboard.

Never recorded: password, number, phone and date fields, incognito mode, fields that forbid learning, words with anything but letters, digits, apostrophe and hyphen. Changing field drops touches that are not part of a finished word.

The keyboard lets go of the space bar itself when the next finger leaves first, so a word or mark can be finished while a finger of it is still down. Its line is then written once that finger has left, with the real end and time held. If the text field changes while the finger is still down, or Android takes the touch away, the line is written at the next change of field or with the next first finger: ms held is -1, which means unknown, and the end is where the finger landed. The usage report leaves -1 out of the time held.

`p` is as before: it holds neither the period nor the comma that ended the word. A period or comma from a long press has no line, and neither has one in a field for addresses or links. An address typed in another text field leaves, per period or comma, that tap and the one key before it, never the text.

## Why these fields

Research of 2026-12-26. Gboard learned the offset per key from the 800 newest taps in unchanged words, with a small gain (German: 1.1 % fewer changed words). So the touch, the intended key and what became of the word matter most. For the shape of the finger, pressure and the pauses nobody has published a gain; they are kept to measure it here. The scores show when a correction was a close call, so that it can learn when not to correct. Not kept: motion sensors, as their cost for the battery is not measured yet.

## Numbers from the recordings

`tools/usage-report/usage_report.py` reads the exports (`cadmus-typing-*.jsonl`, also the first format with `x`, `y` and `d`) and the swipe traces of HeliBoard (`gesture-traces.jsonl`), by default in `~/.local/state/cadmus/usage/`. It writes `report.md` and `report-detail.md` there, in German or English. It writes out counts and keys, never a typed word. Python 3, nothing else to install.

```sh
python3 tools/usage-report/usage_report.py
```

Tests, with invented data only: `python3 -m unittest discover -s tools/usage-report`. Never put recordings or reports into the repository.

To see how a change of the keyboard would have done on the same touches, see [replay.md](replay.md).
