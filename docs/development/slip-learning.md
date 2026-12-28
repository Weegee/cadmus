# Learning which letters get confused

State: built, **off from the start**, as it misses the [rule for a stage](replay.md#the-rule-for-a-stage). The switch is **Writing > Learn from my slips**.

## What it learns

Numbers per pair of letters, never a word: how often a slip was corrected and left that way, and how often its correction was taken back.

| Slip | Example (typed for meant) |
| --- | --- |
| Neighbouring key | `hsus` for `haus` |
| Two letters swapped | `veil` for `viel` |
| Letter left out | `alein` for `allein` |
| Letter doubled | `hauus` for `haus` |
| Missing mark | `spat` for `spät` |

A word left as typed counts the neighbouring keys deleted and typed again. Never learned in password fields, in incognito mode, or where an app forbids learning. Stored in `cadmus_slips.json`; the backup takes it with the settings.

Neighbours are those of the layout shown now. After a change of layout, an old pair counts only if its keys still touch.

## What it changes

- A suggestion that undoes slips made often gets up to 30 % more score.
- A correction whose slip was taken back at least twice, and more often than left standing, is only suggested.

## Measured

`replay.py --learn slips --against` the version before this stage (2026-12-28, one person's record, three replays each):

| Newer words replayed | German, 614 | English, 31 |
| --- | --- | --- |
| Word errors, with / without | 86 / 81 | 2 / 2 |
| False corrections, with / without | 19 / 13 of 375 | 0 / 0 of 16 |
| Time per key, median, with / without | 0.78 / 0.61 ms | 0.83 / 0.81 ms |

The stage **fails**: in German more words are wrong and more are corrected falsely. Times were taken on a busy computer and are unverified. So it is off from the start.

A likely cause, not tested: the higher score also carries a word over the threshold for correcting on its own. Next to try: let the slips decide which word comes first, but not whether it is corrected.

The replay has no corrections taken back, so the second rule is covered by unit tests only. Behaviour on a phone is untested.
