# Language model and open swipe recognition

State: 2026-12-29. Both are put off; neither is in Cadmus.

| Point | Decision | Why | Looked at again |
| --- | --- | --- | --- |
| Small language model for the sentence | Put off | No model was measured, so there is no gain to show | In the month of use before 1.0.0 |
| Open swipe recognition | Put off | The open recognisers hit far fewer words than the closed library | When one of them changes its recognition, or a new one appears |

The figures come from the maintainer's own recordings, on a computer. Speed, memory and battery on a phone are unverified.

## Language model

Measured with [the replay](replay.md) on commit `cc4b51bd` of main:

- About 7 of 10 German word errors had the right word on hand, as the typed word or among the suggestions. This is the most a perfect reordering could fix, not what a real model reaches.
- English had too few words for a statement.

From research:

- In Gboard a neural model changed 0.26 to 1.19 % fewer words than the word-pair model and took 17 to 28 % longer. German was not among the languages ([study](https://arxiv.org/html/2410.15575v1)).

The reach is large, so the idea is not dropped. It is looked at again in the month of use before 1.0.0, with the learning stages built in:

1. Run the replay and read "Errors with the right word offered".
2. If more than half of the word errors are still there, try reordering with word pairs first. It ships no model.
3. Consider a neural model only if that fails and a German and English model with a GPL-3.0 compatible licence exists.

A model goes in only if the replay shows fewer word errors, no higher share of false corrections and no measurably slower keys, and the phone carries its memory and battery use.

## Open swipe recognition

Neither open recogniser comes near the closed library on the recorded swipes, so Cadmus keeps the library. The rule: it switches only if an open recogniser hits no worse.

| Recogniser | First word right | Right word in first three | Time per swipe (median) | Licence | Commit |
| --- | --- | --- | --- | --- | --- |
| Closed library | 80 % | 96 % | not measured | closed | unknown |
| [FlorisBoard classifier](https://github.com/florisboard/florisboard/blob/9093de6d931686152ad0570b82fe5cbde10bd8cb/app/src/main/kotlin/dev/patrickgold/florisboard/ime/text/gestures/StatisticalGlideTypingClassifier.kt) | 51 % | 67 % | 3 ms | Apache-2.0 | `9093de6` (2026-12-22) |
| [OpenSwipe](https://github.com/cinnabar777/OpenSwipe) | 32 % | 44 % | 5 to 8 ms | `OpenSwipe.kt` says GPL-3.0-only; the repository has no licence file | `65dfbca` (2026-09-13) |

About 2,200 swipes, German and English, enough for differences of this size. With English alone there were too few for a statement of its own.

### How it was measured

- Same swipes and key positions for all. The right word is the one that stayed, capitals ignored.
- The open recognisers got the bundled main dictionaries (German, British English) that match the ones active for each swipe. No user words, no learning, no word before.
- Each ran on the computer, without network access, with stand-ins for the Android classes. Times leave out building the word index.
- FlorisBoard's class is commented out on its main branch. To compile it, the outer comment was removed and `setLayout` put back into its interface. It got the letter keys only, OpenSwipe also comma and period.
- Without the times of the touch points, which turns its pause detection off, OpenSwipe reaches 34 and 47 %.

### Why the comparison is not even

- It favours the library: every recorded swipe is one whose word it had offered.
- The library also had the user's history and own words, and another build of the German dictionary. 98 % of the right words are in the bundled lists; on those alone the shares are 81 and 96 % (library), 52 and 69 % (FlorisBoard), 33 and 45 % (OpenSwipe).
- How large this advantage is was not measured.

### What holds the open ones back

- About 1 swipe in 20 is a word with a letter outside a to z. There the first word is right in 78 % (library), 30 % (FlorisBoard) and 6 % (OpenSwipe).
- OpenSwipe knows only the keys a to z and leaves out words that start with another letter.
- FlorisBoard looks for a first or last ä, ö or ü at the keys a, o or u, while the swipe starts or ends on the umlaut key.
- Words from a to z alone are far behind too: 52 % (FlorisBoard) and 33 % (OpenSwipe) against 80 %.

The newest work in [HeliBoard issue 668](https://github.com/HeliBorg/HeliBoard/issues/668) comes from reverse engineering the closed library, which Cadmus does not use.
