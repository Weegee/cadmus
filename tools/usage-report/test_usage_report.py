# SPDX-License-Identifier: GPL-3.0-only
"""Tests with invented words and touches only. Run: python3 -m unittest discover -s tools/usage-report"""
import ast
import contextlib
import io
import json
import random
import tempfile
import unittest
from pathlib import Path

import usage_report as report

HERE = Path(__file__).resolve().parent
ROWS = ("qwertzuiop", "asdfghjkl", "yxcvbnm")
WIDTH, HEIGHT, KEY, ROW = 1000, 600, 100, 150
INVENTED = ("blafa", "blafs", "quux", "quxx", "zörp", "zorp", "flunk", "grmpf", "nixda")


def centre(char):
    for row, letters in enumerate(ROWS):
        if char in letters:
            return int((letters.index(char) + 0.5 + (0, 0.5, 1.5)[row]) * KEY), int((row + 0.5) * ROW)
    return 500, 525  # space bar


def layout():
    keys = [[ord(c), centre(c)[0] - 45, row * ROW + 10, 90, 130] for row, letters in enumerate(ROWS) for c in letters]
    keys.append([32, 300, 460, 400, 130])
    return {"day": "2030-01-01", "v": "0", "layout": {"w": WIDTH, "h": HEIGHT, "keys": keys}}


def touch(char, code=None, dx=0, pause=200, held=80):
    x, y = centre(char)
    return [ord(char) if code is None else code, x + dx, y, x + dx, y, pause, held, 50, 40, 0, 500]


def word(typed, chosen=None, kind=0, touches=None, language="de", **more):
    line = {"t": typed, "c": chosen or typed, "k": kind, "l": language}
    line["p"] = touches if touches is not None else [touch(c) for c in typed] + [touch(" ", 32)]
    line.update(more)
    return line


def folder_with(directory, lines, name="cadmus-typing-2030-01-01.jsonl"):
    path = Path(directory) / name
    path.write_text("".join(line if isinstance(line, str) else json.dumps(line) + "\n" for line in lines),
                    encoding="utf-8")
    return path


def lines():
    long_press = [touch("z"), touch("o", 0, held=400), touch("r"), touch("p"), touch(" ", 32)]
    deleted = [touch("q"), touch("w"), touch("w", report.DELETE), touch("u"), touch("u"), touch("x")]
    return [
        layout(),
        word("quux", touches=deleted),
        word("blafs", "blafa", kind=2),
        {"r": "blafs", "c": "blafa"},
        word("zörp", touches=long_press),
        word("zorp", "zörp", kind=2),
        {"t": "flunk", "c": "flunk", "k": 0, "l": "de", "s": [[1, 2], [1, 2], [0, 300]]},
        {"n": "grmpf", "s": [[1], [1], [0]]},
        {"t": "quxx", "c": "quux", "k": 2, "l": "de", "x": [centre(c)[0] + 10 for c in "quxx"],
         "y": [centre(c)[1] for c in "quxx"], "d": [[ord("e"), 1, 1]]},
        word("nixda", language="en_US"),
        '{"t": "grmpf", broken\n',
        {"t": "grmpf", "c": "grmpf", "p": "grmpf"},
    ]


def trace(uuid, language="de"):
    keys = [{"left": i * KEY, "top": 0, "width": KEY, "height": ROW, "value": c, "alts": []}
            for i, c in enumerate(ROWS[0])]
    return {"targetWord": "zörp", "uuid": uuid, "activeMode": False,
            "dictionaries": [{"type": "main", "language": language, "hash": None}],
            "gesture": [{"id": 0, "x": 0, "y": 0, "millis": 0}, {"id": 0, "x": 300, "y": 400, "millis": 500}],
            "keyboardInfo": {"width": WIDTH, "height": HEIGHT, "keys": keys}}


def run(*argv):
    out, err = io.StringIO(), io.StringIO()
    with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
        try:
            code = report.main(list(argv))
        except SystemExit as exit_:
            code = exit_.code
    return code, out.getvalue(), err.getvalue()


class Reading(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        report.set_language("en")

    def read(self, *paths):
        data = report.Data()
        report.read_typing(paths, data)
        return data

    def test_both_formats_and_what_happened_to_the_words(self):
        data = self.read(folder_with(self.directory.name, lines()))
        self.assertEqual(7, len(data.words))
        self.assertEqual(2, data.bad_lines)
        self.assertEqual(1, sum(w.reverted for w in data.words))
        self.assertEqual("blafs", data.words[1].intended)
        self.assertEqual(1, len(data.rejected))
        old = data.words[-2]
        self.assertEqual(1, report.backspaces(old))
        self.assertEqual(4, len(report.samples_of(old, 10)))

    def test_later_exports_hold_the_older_ones_again(self):
        first = [layout(), word("quux"), word("quux")]
        one = folder_with(self.directory.name, first, "cadmus-typing-2030-01-01.jsonl")
        two = folder_with(self.directory.name, first + [word("quux"), word("blafa")], "cadmus-typing-2030-01-02.jsonl")
        self.assertEqual(4, len(self.read(one, two).words))

    def test_a_later_correction_says_what_was_meant(self):
        data = self.read(folder_with(self.directory.name, [layout(), word("blafs"), word("", "blafa", o="blafs", p=[])]))
        self.assertEqual("blafa", data.words[0].intended)
        self.assertTrue(data.words[0].corrected)
        self.assertEqual(1, len(data.words))

    def test_alignment(self):
        self.assertEqual(list("blafa"), report.align("blafs", "blafa"))
        self.assertEqual(list("quu"), report.align("quu", "quuxel"))
        self.assertEqual([None] * 4, report.align("quux", "nixda"))

    def test_completions_and_umlauts_are_no_typos(self):
        rows = [layout(), word("qu", "quux", kind=1), word("zorp", "zörp", kind=2), word("blafs", "blafa", kind=2)]
        words = self.read(folder_with(self.directory.name, rows)).words
        self.assertEqual(["completion", "umlaut", "typo"], [report.change(w) for w in words])

    def test_key_middles_of_the_first_format_are_no_touches(self):
        key = layout()["layout"]["keys"][0]
        middle = key[1] + key[3] // 2, key[2] + key[4] // 2
        rows = [layout(), {"t": "qq", "c": "qq", "k": 0, "l": "de",
                           "x": [middle[0], middle[0] + 20], "y": [middle[1], middle[1]]}]
        words = self.read(folder_with(self.directory.name, rows)).words
        self.assertEqual(1, len(report.samples_of(words[0], 10)))

    def test_offsets_in_key_widths_and_millimetres(self):
        data = self.read(folder_with(self.directory.name, [layout(), word("q", touches=[touch("q", dx=25)])]))
        sample, = report.samples_of(data.words[0], 10)
        self.assertAlmostEqual(0.25, sample.width)
        self.assertAlmostEqual(2.5, sample.x_mm)
        self.assertTrue(sample.edge and sample.left and sample.near)

    def test_eleven_columns_miss_more_with_the_same_scatter(self):
        random.seed(1)
        rows = [layout()] + [word("fghj", touches=[touch(c, dx=int(random.gauss(0, 35))) for c in "fghj"],
                                  b=str(i)) for i in range(200)]
        words = self.read(folder_with(self.directory.name, rows)).words
        samples = [s for w in words for s in report.samples_of(w, 10)]
        result, n = report.simulate(words, samples, "de", "portrait", 30, lambda _layout: 10)
        miss = {(columns, height, shift): value for columns, height, shift, value, _long in result}
        self.assertEqual(800, n)
        self.assertGreater(miss[11, 1.0, 0.0], miss[10, 1.0, 0.0])

    def missed_as_in_the_app(self, width, margin, left, orientation):
        """invented touches all over the keys, counted with boxes built like those of the app and by simulate"""
        random.seed(2)
        keys = [[ord(c), margin + centre(c)[0] - 45, row * ROW + 10, 90, 130]
                for row, letters in enumerate(ROWS) for c in letters]
        rows, missed, total = [{"day": "2030-01-01", "v": "0", "layout": {"w": width, "h": HEIGHT, "keys": keys}}], 0, 0
        for i in range(60):
            touches = []
            for row, letters in enumerate(ROWS):
                for c in letters:
                    start = margin + centre(c)[0] - 50
                    x = start + 50 + random.randrange(-99, 100, 2)
                    y = row * ROW + 75 + random.randrange(-100, 101, 2)
                    # the box: from the top of the key to the top of the next row, the letters further left
                    at_x, at_y = x + left, y
                    wrong_x = ((at_x < start and not (row < 2 and c == letters[0]))
                               or (at_x >= start + KEY and not (row < 2 and c == letters[-1])))
                    wrong_y = (at_y < row * ROW + 10 and row > 0) or at_y >= (row + 1) * ROW + 10
                    missed += wrong_x or wrong_y
                    total += 1
                    touches.append([ord(c), x, y, x, y, 200, 80, 50, 40, 0, 500])
            rows.append(word("".join(ROWS), touches=touches, b=str(i)))
        words = self.read(folder_with(self.directory.name, rows)).words
        samples = [s for w in words for s in report.samples_of(w, 10)]
        result, n = report.simulate(words, samples, "de", orientation, 30, lambda _layout: 10)
        self.assertEqual(total, n)
        miss = {(columns, height, shift): value for columns, height, shift, value, _long in result}
        self.assertAlmostEqual(missed / total, miss[10, 1.0, 0.0])

    def test_portrait_counts_the_gap_below_and_the_shift_to_the_left(self):
        self.missed_as_in_the_app(width=WIDTH, margin=0, left=KEY // 10, orientation="portrait")

    def test_landscape_with_margins_takes_the_width_from_the_keys(self):
        self.missed_as_in_the_app(width=1400, margin=200, left=0, orientation="landscape")

    def test_shift_to_the_left_is_the_one_of_the_app(self):
        source = HERE.parents[1] / "app/src/main/java/helium314/keyboard/cadmus/TouchAreas.kt"
        if not source.exists():
            self.skipTest("the app in this checkout shifts no touch areas")
        self.assertIn(f"LETTERS_LEFT = {report.LETTERS_LEFT}f", source.read_text(encoding="utf-8"))

    def test_heliboard_traces_as_lines_and_as_export(self):
        for text in ("".join(json.dumps(t) + "\n" for t in (trace("a"), trace("a"), trace("b"))),
                     json.dumps([trace("a"), trace("b")]),
                     "".join(json.dumps({"id": 1, "t": 2, "word": "zörp", "active": 0,
                                         "data": dict(trace(u), targetWord=None)}) + "\n" for u in "ab")):
            path = Path(self.directory.name) / "gesture-traces.jsonl"
            path.write_text(text, encoding="utf-8")
            data = report.Data()
            report.read_traces(path, data)
            self.assertEqual(2, len(data.traces))
            self.assertEqual((500, 5.0, "de", "portrait"), tuple(
                data.traces[0][k] for k in ("ms", "path", "language", "orientation")))
            self.assertEqual((4, True), (data.traces[0]["length"], data.traces[0]["umlaut"]))


def mark(char, before=None, dx=0, pause=300, **more):
    touches = [touch(before, 32 if before == " " else None)] if before else []
    x = {".": 800, ",": 250}[char] + dx  # the middle of the keys that layout_with_marks adds
    touches.append([ord(char), x, 525, x, 525, pause if before else -1, 90, 50, 40, 0, 500])
    return {"m": touches, **more}


def layout_with_marks():
    line = layout()
    line["layout"]["keys"] += [[ord(","), 205, 460, 90, 130], [ord("."), 755, 460, 90, 130]]
    return line


class Marks(unittest.TestCase):
    def read(self, rows):
        with tempfile.TemporaryDirectory() as directory:
            data = report.Data()
            report.read_typing([folder_with(directory, rows)], data)
        return data

    def test_marks_are_counted_and_placed_but_are_no_words(self):
        data = self.read([layout_with_marks(), word("blafa"), mark(".", " "), mark(".", "a"),
                          word("quux"), mark(",", view="SYMBOLS"), {"m": "blafa"}])
        self.assertEqual((2, 3, 1), (len(data.words), len(data.marks), data.bad_lines))
        self.assertEqual([False, True], [w.with_marks for w in data.words])
        self.assertEqual(["de"] * 3, [m.language for m in data.marks])
        report.set_language("en")
        report._min_n = 1
        try:
            rows = {name: values for name, *values in
                    report.mark_rows(data.marks, data.words, lambda lay: 10)}
        finally:
            report._min_n = 30
        self.assertEqual([2, 1], rows["Taps"])
        self.assertEqual("200.0 (n=1)", rows["Taps per 100 words"][0])
        self.assertIn("n=2", rows["Right after the space bar"][0])
        self.assertTrue(rows["x in key widths"][0].startswith("0.00"))
        self.assertEqual("too little data (n=0, needed 1)", rows["x in key widths"][1])  # the symbol view has other keys

    def test_the_report_shows_period_and_comma(self):
        with tempfile.TemporaryDirectory() as directory:
            data = report.Data()
            report.set_language("de")
            report.read_typing([folder_with(directory, [layout_with_marks()] + [word("blafa"), mark(".", "a")] * 40)], data)
            text = report.build_reports(data, 70, 30)[0]
        report.set_language("en")
        self.assertIn("### Punkt und Komma", text)


    def test_data_without_marks_says_what_is_needed(self):
        with tempfile.TemporaryDirectory() as directory:
            data = report.Data()
            report.read_typing([folder_with(directory, [layout()] + [word("blafa")] * 40)], data)
        for language, said, note in (("en", "No taps on period or comma recorded yet (needed: 30 per key).", "cannot be told"),
                                     ("de", "Noch keine Tipps auf Punkt oder Komma aufgezeichnet (nötig: 30 je Taste).",
                                      "ist nicht erkennbar")):
            report.set_language(language)
            text = report.build_reports(data, 70, 30)[0]
            self.assertIn(said, text)
            self.assertNotIn(note, text)
        report.set_language("en")


class CommandLine(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        folder_with(self.directory.name, lines())
        folder_with(self.directory.name, [trace("a")], "gesture-traces.jsonl")

    def test_no_word_leaves_the_recordings(self):
        for language in ("de", "en"):
            code, out, err = run(self.directory.name, "--lang", language, "--min-n", "1")
            self.assertEqual((0, ""), (code, err))
            written = out + "".join((Path(self.directory.name) / name).read_text(encoding="utf-8")
                                    for name in ("report.md", "report-detail.md"))
            for text in INVENTED:
                self.assertNotIn(text, written.lower())

    def test_report_in_both_languages(self):
        self.assertIn("## de, Hochformat", run(self.directory.name, "--lang", "de", "-o", "-")[1])
        self.assertIn("## de, portrait", run(self.directory.name, "--lang", "en", "-o", "-")[1])

    def test_too_little_data_says_how_much_is_needed(self):
        out = run(self.directory.name, "--lang", "en", "--min-n", "1000", "-o", "-")[1]
        self.assertIn("needed at least 1000", out)

    def test_a_thin_line_says_how_much_is_needed(self):
        report.set_language("en")
        rows = [layout()] + [word("blafa", b=str(i)) for i in range(40)] + [word("zorp", "zörp", kind=2)]
        folder_with(self.directory.name, rows)
        out = run(self.directory.name, "--lang", "en", "-o", "-")[1]
        line = next(text for text in out.splitlines() if text.startswith("| written by: correction"))
        self.assertIn("too little data (n=1, needed 30)", line)

    def test_the_assumption_for_eleven_columns_stands_in_the_report(self):
        for language, text in (("en", "rest on an assumption"), ("de", "beruhen auf einer Annahme")):
            out = run(self.directory.name, "--lang", language, "--min-n", "1", "-o", "-")[1]
            self.assertIn(text, out)

    def test_exit_codes(self):
        empty = tempfile.TemporaryDirectory()
        self.addCleanup(empty.cleanup)
        self.assertEqual(1, run(empty.name)[0])
        code, _out, err = run("--lang", "de", "--nothing")
        self.assertEqual(2, code)
        self.assertIn("unbekannte Argumente: --nothing", err)
        for option, value in (("--min-n", "0"), ("--min-n", "x"), ("--screen-mm", "nan")):
            code, _out, err = run("--lang", "de", empty.name, option, value)
            self.assertEqual(2, code)
            self.assertIn(f"{option} braucht eine positive Zahl, nicht: {value}", err)

    def test_false_corrections_are_a_share_of_the_automatic_ones(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        folder_with(directory.name, [
            layout(),
            word("quux", "Quux", kind=2),       # only the capital changed
            {"r": "quux", "c": "Quux"},
            word("blafs", "blafa", kind=2),
            {"r": "nixda", "c": "flunk"},       # its word was never recorded
            {"r": "zorp", "c": "zörp"},
        ])
        out = run(directory.name, "--lang", "en", "--min-n", "1", "-o", "-")[1]
        line = next(x for x in out.splitlines() if x.startswith("| False corrections"))
        self.assertIn("50.0 %", line)
        self.assertIn("n=2)", line)

    def test_every_text_has_a_translation(self):
        catalog = report.load_catalog(HERE / "po" / "de.po")
        tree = ast.parse((HERE / "usage_report.py").read_text(encoding="utf-8"))
        texts = {node.args[0].value for node in ast.walk(tree)
                 if isinstance(node, ast.Call) and getattr(node.func, "id", "") == "_"
                 and node.args and isinstance(node.args[0], ast.Constant)}
        self.assertEqual(set(), (texts | {"portrait", "landscape"}) - set(catalog))


if __name__ == "__main__":
    unittest.main()
