# Language model and open swipe recognition

State: 2026-12-28. Both are put off; neither is in Cadmus.

| Point | Decision | Why | Looked at again |
| --- | --- | --- | --- |
| Small language model for the sentence | Put off | No model was measured, so there is no gain to show | In the month of use before 1.0.0 |
| Open swipe recognition | Put off | The open recognisers could not be measured on the recorded swipes | When that measurement is approved |

The figures come from the maintainer's own recordings, on a computer. Speed, memory and battery on a phone are unverified. Only shares are given here.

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

The closed library on the recorded swipes, German and English together:

- Its first word is the one that stayed in about 8 of 10 swipes.
- The word is among its first three in 96 of 100.
- This favours the library: every recorded swipe is one whose word it had offered.

The rule: Cadmus switches only if an open recogniser hits no worse. None was measured, so nothing is said about how well they hit.

| Candidate | Licence | State on 2026-12-28 |
| --- | --- | --- |
| OpenSwipe, one Kotlin file | `OpenSwipe.kt` says GPL-3.0-only; the repository declares none (checked 2026-12-26) | Written for HeliBoard. It only indexes words that start with a to z, so none that start with ä, ö or ü |
| [FlorisBoard classifier](https://github.com/florisboard/florisboard/blob/main/app/src/main/kotlin/dev/patrickgold/florisboard/ime/text/gestures/StatisticalGlideTypingClassifier.kt) | Apache-2.0 | The whole class is commented out on their main branch |
| [HeliBoard issue 668](https://github.com/HeliBorg/HeliBoard/issues/668) | open issue | Last activity 2026-12-12. The newest work there comes from reverse engineering the closed library, which Cadmus does not use |

To measure: build both recognisers outside the app, give them the word lists of the bundled dictionaries and the recorded traces, run them without network access, and print only the rank of the right word.
