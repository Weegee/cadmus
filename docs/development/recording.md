# What the recorder keeps

`typing.jsonl` in the storage of the app, one JSON object per line, written by `TypingRecorder`. Off by default, 30 MB at most; when it is full, the older half goes.

| Line | Fields |
| --- | --- |
| Layout, once a day and after each change | `day`, `layout`: `w`, `h`, `keys` as code, x, y, width, height |
| Word | `t` typed, `c` chosen, `k` how it was finished (`LastComposedWord.COMMIT_TYPE_*`), `l` language, `b` word before, `a` up to four other suggestions |
| tapped | `p`: per touch code, x, y, x and y where the finger left, ms since the touch before (-1 for the first), ms held, size of the finger. With deleted letters and the space bar at the end; code 0 is a character from a long press. Missing if the touches do not explain the word |
| swiped | `s`: x, y and ms since the start |
| corrected later | `o`: the word before the correction |
| Swipe deleted at once | `n` the wrong word, `s` |
| Correction taken back | `r` typed, `c` the correction |

`view` names the view if it was not the letters. All positions are pixels of the keyboard.

Never recorded: password fields, incognito mode, fields that forbid learning, words with anything but letters, digits, apostrophe and hyphen. Changing field drops touches that are not part of a finished word.
