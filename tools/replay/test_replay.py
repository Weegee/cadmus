# SPDX-License-Identifier: GPL-3.0-only
"""Tests of the replay with invented words. The replay itself needs Gradle: run replay.py for that."""

import unittest

import replay
from usage_report import Layout, Word

LAYOUT = Layout({"w": 1000, "h": 400, "keys": [[ord("a"), 0, 100, 100, 100], [ord("b"), 100, 100, 100, 100]]})


def word(typed, final=None, touches=None, language="de", **more):
    line = {"t": typed, "c": final or typed, **more}
    if touches is None and "s" not in more:
        touches = [[ord(c), 50 if c == "a" else 150, 150] for c in typed]
    if touches:
        line["p"] = touches
    return Word(line, LAYOUT, language)


def numbers(**change):
    values = {"words": 100, "correct": 80, "wrong": 10, "offered": 5, "false": 2, "runs": 3, "p50": 1.0, "p50_low": 0.9, "p50_high": 1.1,
              "p95": 2.0, "p95_low": 1.9, "p95_high": 2.1}
    return {"de": dict(values, **change)}


class Cases(unittest.TestCase):
    def test_touch_in_key_widths_and_heights(self):
        touches = replay.touches_of(word("ab", touches=[[ord("a"), 75, 100], [ord("b"), 150, 150]]))
        self.assertEqual(touches, [("a", 0.25, -0.5), ("b", 0.0, 0.0)])

    def test_character_without_a_key_has_no_position(self):
        self.assertEqual(replay.touches_of(word("ax", touches=[[ord("a"), 50, 150], [0, 9, 9]]))[1], ("x",))

    def test_words_that_cannot_be_replayed(self):
        self.assertEqual(replay.touches_of(word("ab", s=[[1], [1], [1]])), "swiped")
        self.assertEqual(replay.touches_of(word("ab", view="symbols")), "view")
        self.assertEqual(replay.touches_of(word("ab", "abba")), "completion")
        self.assertEqual(replay.touches_of(word("ab", touches=[[ord("a"), 50, 150]])), "mismatch")
        self.assertEqual(replay.touches_of(word("ab", touches=[])), "untouched")

    def test_older_words_learn_and_newer_ones_are_replayed_per_language(self):
        words = [word("ab") for _ in range(10)] + [word("ba", language="en") for _ in range(4)]
        cases, skipped = replay.cases_of(words + [word("ab", language="fr")], 0.3)
        splits = [(c["language"], c["split"]) for c in cases]
        self.assertEqual(splits.count(("de", "train")), 7)
        self.assertEqual(splits.count(("de", "test")), 3)
        self.assertEqual(splits.count(("en", "test")), 2)
        self.assertEqual(splits.index(("de", "test")), 7)
        self.assertEqual(skipped, {"language": 1})


class Numbers(unittest.TestCase):
    def test_counts(self):
        cases, _skipped = replay.cases_of([word("ab"), word("aa", "ab")], 1.0)
        results = {0: ("ab", "ba", False), 1: ("aa", "ab", True)}
        found = replay.measure(cases, results, [{"de_DE": [1_000_000, 3_000_000]}])["de"]
        self.assertEqual((found["words"], found["correct"], found["wrong"], found["false"]), (2, 1, 1, 1))
        self.assertEqual((found["p50"], found["p95"]), (1.0, 3.0))
        self.assertEqual(found["delete"], 50.0)  # 3 presses for "ba" in 6 characters with spaces
        self.assertEqual(found["offered"], 1)  # "ab" was typed right and then changed
        self.assertEqual(found["runs"], 1)

    def test_a_word_neither_typed_nor_offered_is_out_of_reach(self):
        cases, _skipped = replay.cases_of([word("aa", "ab")], 1.0)
        found = replay.measure(cases, {0: ("aa", "aa", False)}, [{"de_DE": [1000]}])["de"]
        self.assertEqual((found["wrong"], found["offered"]), (1, 0))

    def test_missing_result_is_an_error(self):
        cases, _skipped = replay.cases_of([word("ab")], 1.0)
        with self.assertRaises(replay.ReplayError):
            replay.measure(cases, {}, [])

    def test_keep_rule(self):
        self.assertEqual(replay.verdict(numbers(wrong=9), numbers())[0], "keep")
        self.assertEqual(replay.verdict(numbers(), numbers())[0], "same")
        self.assertEqual(replay.verdict(numbers(wrong=9, false=3), numbers()),
                         ("drop", [("de", "false corrections")]))
        late = numbers(wrong=9, p95=3.0, p95_low=2.9, p95_high=3.1)
        self.assertEqual(replay.verdict(late, numbers()), ("drop", [("de", "slower")]))

    def test_time_counts_only_when_the_replays_do_not_overlap_and_words_suffice(self):
        noisy = numbers(wrong=9, p95=3.0, p95_low=2.0, p95_high=3.5)
        self.assertEqual(replay.verdict(noisy, numbers())[0], "keep")
        few = numbers(words=20, wrong=9, p95=3.0, p95_low=2.9, p95_high=3.1)
        self.assertEqual(replay.verdict(few, numbers(words=20))[0], "keep")

    def test_time_counts_only_from_three_replays(self):
        for runs, state in ((1, "keep"), (2, "keep"), (3, "drop")):
            late = numbers(runs=runs, wrong=9, p95=3.0, p95_low=2.9, p95_high=3.1)
            self.assertEqual(replay.verdict(late, numbers(runs=runs))[0], state, runs)

    def test_false_corrections_are_compared_as_a_share(self):
        # more of them, but of far more words typed right
        self.assertEqual(replay.verdict(numbers(wrong=9, false=3, correct=160), numbers())[0], "keep")
        # as many, but of fewer words typed right
        self.assertEqual(replay.verdict(numbers(wrong=9, correct=40), numbers()),
                         ("drop", [("de", "false corrections")]))
        self.assertEqual(replay.verdict(numbers(wrong=9, false=1, correct=40), numbers())[0], "keep")


class Report(unittest.TestCase):
    def test_report_holds_numbers_and_no_word(self):
        cases, skipped = replay.cases_of([word("abab") for _ in range(3)], 1.0)
        results = {c["id"]: ("abab", "baba", True) for c in cases}
        found = replay.measure(cases, results, [{"de_DE": [1000]}])
        for language in ("en", "de"):
            replay.set_language(language)
            text = "\n".join(replay.report(found, found, {}, skipped, ("Cadmus", "old"), False))
            self.assertNotIn("abab", text)
            self.assertNotIn("\033", text)
        self.assertIn("Wortfehler", text)
        replay.set_language("en")

    def test_more_words_offered_are_not_marked_as_worse(self):
        new, old = numbers(offered=9), numbers()
        for side in (new, old):
            side["de"].update(delete=1.0, same=0)
        replay.set_language("en")
        lines = replay.report(new, old, {}, {}, ("Cadmus", "old"), True)
        row = next(line for line in lines if "Errors with the right word offered" in line)
        self.assertNotIn("\033", row)

    def test_report_shows_both_bases_of_false_corrections(self):
        new, old = numbers(wrong=9, false=3, correct=160), numbers()
        for side in (new, old):
            side["de"].update(delete=1.0, same=0)
        replay.set_language("en")
        text = "\n".join(replay.report(new, old, {}, {}, ("Cadmus", "old"), True))
        self.assertIn("(3/160)", text)
        self.assertIn("(2/80)", text)
        self.assertIn("\033[32m" + f"{'1.9 % (3/160)':>20}", text)  # fewer by share, though more by count

    def test_report_says_when_the_times_are_not_judged(self):
        for runs, said in ((1, True), (3, False)):
            found = numbers(runs=runs, delete=1.0, same=0)
            for language, note in (("en", "Times not judged"), ("de", "Zeiten nicht gewertet")):
                replay.set_language(language)
                lines = replay.report(found, found, {}, {}, ("Cadmus", "old"), False)
                self.assertEqual(note in lines[1], said, (runs, language))
        replay.set_language("en")

    def test_native_build_block_is_cut(self):
        text = "a {\n  externalNativeBuild {\n    ndkBuild { path = 1 }\n  }\n  b = 2\n}\n"
        self.assertEqual(replay.drop_block(text, "externalNativeBuild"), "a {\n  \n  b = 2\n}\n")

    def test_adapter_for_a_version_that_cannot_learn(self):
        engine = (replay.REPO / replay.TESTS / "ReplayEngine.kt").read_text(encoding="utf-8")
        plain = replay.without_learning(engine)
        self.assertNotIn("TouchLearning", plain)
        self.assertIn("fun load(", plain)
        self.assertIn("fun correction(", plain)
        self.assertIn("var offered", plain)


if __name__ == "__main__":
    unittest.main()
