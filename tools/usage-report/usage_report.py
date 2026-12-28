#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Turns the recordings of one's own typing into numbers. No word of the recordings is ever written out."""
import argparse
import ast
import json
import math
import os
import re
import statistics
import sys
from collections import Counter, defaultdict
from pathlib import Path

PROG = "usage_report"
DELETE = -7                  # KeyCode.DELETE
MANUAL_PICK, AUTOCORRECT = 1, 2  # LastComposedWord.COMMIT_TYPE_*
UMLAUTS = "äöüß"
ROWS = {
    ("de", 10): ("qwertzuiop", "asdfghjkl", "yxcvbnm"),
    ("de", 11): ("qwertzuiopü", "asdfghjklöä", "yxcvbnm"),
    ("en", 10): ("qwertyuiop", "asdfghjkl", "zxcvbnm"),
}
BORROW = {"ü": "p", "ö": "l", "ä": "l"}  # a new key in column 11 is reached like its neighbour at the edge
BASE_LETTER = {"ä": "a", "ö": "o", "ü": "u", "ß": "s"}
HEIGHTS = (0.9, 1.0, 1.1, 1.2)
SHIFTS = (0.0, 0.1, 0.2)     # hit areas moved down, in row heights
LETTERS_LEFT = 0.1           # as in cadmus/TouchAreas.kt: letters in portrait reach further left, in key widths
MARKS = ".,"                 # recorded in lines of their own
LONG_SIDE_PER_SHORT = 2992 / 1344  # Pixel 8 Pro, for data recorded only in landscape
NEEDED_FOR_LAYOUTS = 4000    # touches to tell miss rates one point apart (about 5 percent, 95 percent)


class UsageError(Exception):
    """expected error: a message without a traceback"""


# ---------------------------------------------------------------- language

def load_catalog(path):
    """msgid to msgstr of a .po file without plural forms, so that no build step is needed"""
    catalog, key, parts = {}, None, {"msgid": "", "msgstr": ""}

    def keep():
        if parts["msgid"] and parts["msgstr"]:
            catalog[parts["msgid"]] = parts["msgstr"]

    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("msgid "):
            keep()
            key, parts = "msgid", {"msgid": ast.literal_eval(line[6:]), "msgstr": ""}
        elif line.startswith("msgstr "):
            key = "msgstr"
            parts[key] = ast.literal_eval(line[7:])
        elif line.startswith('"') and key:
            parts[key] += ast.literal_eval(line)
    keep()
    return catalog


_catalog = {}
_german = False
_min_n = 30  # cases a line needs for a statement, --min-n


def _(text):
    return _catalog.get(text, text)


def set_language(choice):
    global _catalog, _german
    if not choice:
        choice = next((v for k in ("LANGUAGE", "LC_ALL", "LC_MESSAGES", "LANG") if (v := os.environ.get(k))), "en")
    _german = choice.startswith("de")
    _catalog = load_catalog(Path(__file__).resolve().parent / "po" / "de.po") if _german else {}


# ---------------------------------------------------------------- numbers

def num(value, digits=1):
    if value is None:
        return "–"
    text = f"{value:.{digits}f}"
    if text.startswith("-") and not text.strip("-0."):
        text = text[1:]
    return text.replace(".", ",") if _german else text


def thin(count):
    return _("too little data (n=%d, needed %d)") % (count, _min_n)


def share(hits, total):
    """percentage with the 95 % Wilson interval and the count"""
    if total < _min_n:
        return thin(total)
    p, z = hits / total, 1.96
    middle = (p + z * z / (2 * total)) / (1 + z * z / total)
    half = z * math.sqrt(p * (1 - p) / total + z * z / (4 * total * total)) / (1 + z * z / total)
    return f"{num(100 * p)} % ({num(100 * max(0, middle - half))}–{num(100 * min(1, middle + half))}, n={total})"


def mean_sd(values, digits=2):
    if len(values) < _min_n:
        return thin(len(values))
    sd = statistics.stdev(values) if len(values) > 1 else None
    return f"{num(statistics.fmean(values), digits)} ± {num(sd, digits)}"


def quartiles(values, digits=0):
    """median with the quartiles"""
    if len(values) < _min_n:
        return thin(len(values))
    if len(values) < 2:
        return f"{num(values[0], digits)} (n=1)"
    low, middle, high = statistics.quantiles(values, n=4, method="inclusive")
    return f"{num(middle, digits)} ({num(low, digits)}–{num(high, digits)})"


def table(head, rows):
    lines = ["| " + " | ".join(head) + " |", "|" + " --- |" * len(head)]
    lines += ["| " + " | ".join(str(cell) for cell in row) + " |" for row in rows]
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------- layout

class Layout:
    def __init__(self, data):
        self.w, self.h = data["w"], data["h"]
        self.keys = {}  # character: (centre x, centre y, x, y, width, height)
        for code, x, y, width, height in data["keys"]:
            if code >= 32:
                self.keys[chr(code).lower()] = (x + width / 2, y + height / 2, x, y, width, height)
        rows = defaultdict(list)
        for char, key in self.keys.items():
            if char.isalpha():
                rows[key[3]].append((key[0], char))
        steps = [b[0] - a[0] for row in rows.values() for a, b in zip(sorted(row), sorted(row)[1:])]
        tops = sorted(rows)
        heights = [b - a for a, b in zip(tops, tops[1:])]
        any_key = next(iter(self.keys.values()), (0, 0, 0, 0, self.w / 10, self.h / 4))
        self.pitch = statistics.median(steps) if steps else any_key[4]
        self.row = statistics.median(heights) if heights else any_key[5]
        # the drawn key is lower than the row by the gap
        self.key = statistics.median(k[5] for c, k in self.keys.items() if c.isalpha()) if rows else any_key[5]
        self.columns = len(rows[tops[0]]) if rows else max(1, round(self.w / self.pitch))
        self.edge = {char for row in rows.values() for _x, char in (min(row), max(row))}
        self.orientation = "landscape" if self.w >= 2.2 * self.h else "portrait"

    def is_centre(self, char, x, y):
        key = self.keys.get(BASE_LETTER.get(char, char) if char not in self.keys else char)
        return bool(key) and abs(x - key[0]) <= 1 and abs(y - key[1]) <= 1

    def key_at(self, x, y):
        def distance(char):
            _cx, _cy, left, top, width, height = self.keys[char]
            return max(left - x, 0, x - left - width) ** 2 + max(top - y, 0, y - top - height) ** 2, \
                (x - _cx) ** 2 + (y - _cy) ** 2
        return min(self.keys, key=distance, default=None)


# ---------------------------------------------------------------- reading

def language_of(value):
    match = re.match(r"([a-z]{2,3})(?:[-_]|$)", value) if isinstance(value, str) else None
    return match[1] if match else "?"


class Word:
    def __init__(self, line, layout, language):
        self.layout, self.language = layout, language
        self.typed = line.get("t", "")
        self.before = line.get("b") or ""  # the word before this one
        self.final = line.get("c", "")
        self.kind = line.get("k", 0)
        self.touches = line.get("p")
        self.old_x, self.old_y = line.get("x"), line.get("y")
        self.old_deleted = line.get("d", [])
        self.swipe = line.get("s")
        self.resumed = "o" in line
        self.view = "view" in line
        self.reverted = False
        self.corrected = False
        self.with_marks = False  # recorded by a version that keeps period and comma

    @property
    def intended(self):
        return self.typed if self.reverted else self.final

    @property
    def orientation(self):
        return self.layout.orientation if self.layout else "?"


class Mark:
    """the touch of a period or comma, with the touch before it if there was one"""

    def __init__(self, touches, layout, language, view):
        self.layout, self.language, self.view = layout, language, view
        self.touch = touches[-1]
        self.before = touches[0] if len(touches) > 1 else None
        self.char = chr(int(self.touch[0]))

    @property
    def orientation(self):
        return self.layout.orientation if self.layout else "?"


class Data:
    def __init__(self):
        self.words = []
        self.marks = []
        self.rejected = []      # (language, orientation)
        self.days = set()
        self.bad_lines = 0
        self.traces = []


def read_typing(paths, data):
    """reads exports of the recorder; each export holds the older ones again, so equal lines count once"""
    seen = Counter()
    for path in paths:
        here = Counter()
        layout, language = None, "?"
        unplaced = []           # marks before the first word of the file, which tells their language
        with open(path, encoding="utf-8", errors="replace") as file:
            for text in file:
                text = text.strip()
                if not text:
                    continue
                try:
                    line = json.loads(text)
                    if "layout" in line:
                        layout = Layout(line["layout"])
                        data.days.add(str(line.get("day", "")))
                        continue
                    here[text] += 1
                    if here[text] <= seen[text]:
                        continue
                    if "m" in line:
                        check_mark(line)
                        mark = Mark(line["m"], layout, language, "view" in line)
                        data.marks.append(mark)
                        if language == "?":
                            unplaced.append(mark)
                    elif "r" in line:
                        take_back(data, line)
                    elif "n" in line:
                        data.rejected.append((language, layout.orientation if layout else "?"))
                    else:
                        check(line)
                        language = language_of(line.get("l"))
                        word = Word(line, layout, language)
                        if not isinstance(word.typed, str) or not isinstance(word.final, str) or not word.final:
                            raise ValueError
                        if "o" in line:
                            if correct_earlier(data, line["o"], word.final):
                                continue  # the same word again, not a new one
                            word.corrected = True
                        word.with_marks = bool(data.marks)
                        data.words.append(word)
                        for mark in unplaced:
                            mark.language = language
                        unplaced = []
                except (ValueError, TypeError, KeyError, AttributeError):
                    data.bad_lines += 1  # the line itself is never shown: it holds words
        seen |= here


def numbers(value):
    return isinstance(value, list) and all(isinstance(v, (int, float)) for v in value)


def check(line):
    """raises on touches that the evaluation could not use"""
    touches = line.get("p", [])
    if not isinstance(touches, list) or not all(numbers(t) and len(t) >= 3 for t in touches):
        raise ValueError
    if "s" in line and not (len(line["s"]) == 3 and all(map(numbers, line["s"]))):
        raise ValueError
    if not (numbers(line.get("x", [])) and numbers(line.get("y", []))):
        raise ValueError


def check_mark(line):
    touches = line["m"]
    if not (isinstance(touches, list) and 1 <= len(touches) <= 2 and all(numbers(t) and len(t) >= 3 for t in touches)
            and chr(int(touches[-1][0])) in MARKS):
        raise ValueError


def take_back(data, line):
    """a correction taken back counts only with its word, so that it is a share of the corrections"""
    for word in reversed(data.words[-30:]):
        if word.typed == line["r"] and word.final == line["c"] and not word.reverted:
            word.reverted = True
            return


def correct_earlier(data, before, after):
    """the touches of the word first written were meant for what it became"""
    for word in reversed(data.words[-200:]):
        if word.final == before and not word.corrected:
            word.final, word.corrected = after, True
            return True
    return False


def read_traces(path, data):
    """swipes collected by HeliBoard: one object per line, or the array of its export. A line of the database
    holds the object as data, with the word beside it"""
    text = path.read_text(encoding="utf-8", errors="replace")
    if text.lstrip().startswith("["):
        try:
            items = json.loads(text)
        except ValueError:
            items, data.bad_lines = [], data.bad_lines + 1
    else:
        items = []
        for line in text.splitlines():
            if line.strip():
                try:
                    items.append(json.loads(line.rstrip(",")))
                except ValueError:
                    data.bad_lines += 1
    seen = set()
    for item in items:
        try:
            outer_word = item.get("word")
            item = item.get("data", item)
            uuid = item.get("uuid")
            if uuid and uuid in seen:
                continue
            seen.add(uuid)
            board = item["keyboardInfo"]
            letters = [k for k in board["keys"] if len(k["value"]) == 1 and k["value"].isalpha()]
            rows = defaultdict(list)
            for key in letters:
                rows[key["top"]].append(key["left"] + key["width"] / 2)
            steps = [b - a for row in rows.values() for a, b in zip(sorted(row), sorted(row)[1:])]
            points = item["gesture"]
            path_px = sum(math.hypot(b["x"] - a["x"], b["y"] - a["y"])
                          for a, b in zip(points, points[1:]) if a["id"] == b["id"])
            dictionaries = sorted(item.get("dictionaries", []), key=lambda d: d.get("type") != "main")
            word = item.get("targetWord") or outer_word or ""
            data.traces.append({
                "language": next((language_of(d["language"]) for d in dictionaries if d.get("language")), "?"),
                "orientation": "landscape" if board["width"] >= 2.2 * board["height"] else "portrait",
                "ms": points[-1]["millis"] - points[0]["millis"],
                "path": path_px / statistics.median(steps) if steps else None,
                "length": len(word) or None,
                "umlaut": any(c in UMLAUTS for c in word.lower()) if word else None,
            })
        except (ValueError, TypeError, KeyError, AttributeError, IndexError):
            data.bad_lines += 1


# ---------------------------------------------------------------- touches

def align(typed, final):
    """the character meant by each typed one, None where that cannot be told"""
    a, b = typed.lower(), final.lower()
    if a == b:
        return list(b)
    cost = [[i + j if not i or not j else 0 for j in range(len(b) + 1)] for i in range(len(a) + 1)]
    for i in range(1, len(a) + 1):
        for j in range(1, len(b) + 1):
            cost[i][j] = min(cost[i - 1][j] + 1, cost[i][j - 1] + 1, cost[i - 1][j - 1] + (a[i - 1] != b[j - 1]))
    meant = [None] * len(a)
    i, j = len(a), len(b)
    # trailing letters of a completion were never typed
    while j and cost[i][j - 1] + 1 == cost[i][j]:
        j -= 1
    if cost[i][j] > 2:  # another word altogether
        return meant
    while i and j:
        if cost[i][j] == cost[i - 1][j - 1] + (a[i - 1] != b[j - 1]):
            i, j = i - 1, j - 1
            meant[i] = b[j]
        elif cost[i][j] == cost[i - 1][j] + 1:
            i -= 1
        else:
            j -= 1
    return meant


def surviving(touches):
    """the touches that stayed, without the space bar, and how often delete was pressed"""
    kept, deleted, space = [], 0, None
    for touch in touches:
        code = touch[0]
        if code == DELETE:
            deleted += 1
            if kept:
                kept.pop()
        elif code == 32:
            space = touch
        elif code >= 0:
            kept.append(touch)
    return kept, deleted, space


class Sample:
    """one touch whose key was meant: offsets from the centre of that key"""

    def __init__(self, layout, meant, hit, x, y, scale, held=None, pause=None, travel=None, long=False, char=None):
        self.char = char or meant  # ü, where the key meant for it is u
        cx, cy = layout.keys[meant][:2]
        self.meant, self.hit, self.long = meant, hit, long
        self.width, self.height = (x - cx) / layout.pitch, (y - cy) / layout.row
        self.down = (y - cy) / layout.pitch
        # a touch further away was not aimed at that key, but is a slip of another kind; the space bar is wide
        self.near = (abs(x - cx) <= max(1.5 * layout.pitch, layout.keys[meant][4] / 2 + 0.5 * layout.pitch)
                     and abs(self.height) <= 1.5)
        self.x_mm, self.y_mm = (x - cx) / scale, (y - cy) / scale
        self.row_mm, self.key_mm = layout.row / scale, layout.key / scale
        self.edge = meant in layout.edge
        self.left = cx < layout.w / 2
        self.held, self.pause, self.travel = held, pause, travel


def samples_of(word, scale):
    layout = word.layout
    if not layout or word.view:
        return []
    out = []
    if word.touches:
        kept, _deleted, space = surviving(word.touches)
        meant = align(word.typed, word.intended)
        if len(kept) != len(word.typed):
            return []
        before = None
        for index, touch in enumerate(kept + ([space] if space else [])):
            code, x, y = touch[0], touch[1], touch[2]
            aim = " " if code == 32 else meant[index]
            aim_key = BASE_LETTER.get(aim, aim) if aim not in layout.keys else aim
            hit = word.typed[index].lower() if code == 0 else chr(code).lower()
            pause = touch[5] if len(touch) > 5 and 0 <= touch[5] < 9999 else None
            held = touch[6] if len(touch) > 6 and 0 <= touch[6] < 9999 else None
            travel = math.hypot(x - before[0], y - before[1]) / scale if before else None
            before = x, y
            if hit not in layout.keys:
                hit = BASE_LETTER.get(hit, hit)
            if aim_key in layout.keys:
                out.append(Sample(layout, aim_key, hit, x, y, scale, held, pause, travel, code == 0, aim))
    elif word.old_x and word.old_y:
        for typed, aim, x, y in zip(word.typed.lower(), align(word.typed, word.intended), word.old_x, word.old_y):
            if layout.is_centre(typed, x, y):
                continue  # not a touch: the first format holds the middle of the key for a word taken up again
            aim = BASE_LETTER.get(aim, aim) if aim not in layout.keys else aim
            if aim in layout.keys and x >= 0 and y >= 0:
                out.append(Sample(layout, aim, layout.key_at(x, y), x, y, scale))
    return out


def scales_of(words, screen_mm):
    """pixels per millimetre; the widest portrait keyboard is as wide as the screen"""
    portrait = max((w.layout.w for w in words if w.layout and w.layout.orientation == "portrait"), default=None)

    def scale(layout):
        if portrait:
            return portrait / screen_mm
        return layout.w / (screen_mm * LONG_SIDE_PER_SHORT)
    return scale


# ---------------------------------------------------------------- evaluation

def is_tapped(word):
    return not word.swipe and bool(word.touches or word.old_x)


def backspaces(word):
    if word.touches:
        return surviving(word.touches)[1]
    return len(word.old_deleted)


def change(word):
    """how the word meant differs from what was typed: None, "completion", "umlaut" or "typo" """
    typed, meant = word.typed.lower(), word.intended.lower()
    if typed == meant:
        return None
    if meant.startswith(typed):
        return "completion"
    plain = str.maketrans(BASE_LETTER)
    return "umlaut" if typed.translate(plain) == meant.translate(plain) else "typo"


def mistyped(word):
    return change(word) == "typo" or backspaces(word) > 0


def overview(data, words, language, orientation):
    tapped = [w for w in words if is_tapped(w)]
    swiped = [w for w in words if w.swipe]
    chars = sum(len(w.typed) for w in tapped)
    auto = [w for w in words if w.kind == AUTOCORRECT and w.typed != w.final and not w.corrected]
    pauses, swipe_ms = [], []
    for word in tapped:
        pauses += [t[5] for t in (word.touches or [])[1:] if len(t) > 5 and 0 < t[5] <= 2000]
    for word in swiped:
        times = word.swipe[2] if len(word.swipe) == 3 else []
        if times:
            swipe_ms.append(times[-1])
    deletes = sum(map(backspaces, tapped))
    spread = 1.96 * math.sqrt(deletes)  # counts of rare events
    long = sum(t[0] == 0 for w in tapped if w.touches for t in surviving(w.touches)[0])
    new_chars = sum(len(w.typed) for w in tapped if w.touches)
    rejected = data.rejected.count((language, orientation))
    return [
        (_("Words"), len(words)),
        (_("Swiped, of tapped and swiped words"), share(len(swiped), len(swiped) + len(tapped))),
        (_("Tapped words with a typo or a delete press"), share(sum(map(mistyped, tapped)), len(tapped))),
        (_("Tapped words completed from a suggestion"), share(sum(change(w) == "completion" for w in tapped), len(tapped))),
        (_("Tapped words that only got their umlaut or ß"), share(sum(change(w) == "umlaut" for w in tapped), len(tapped))),
        (_("Words corrected later or taken back"), share(sum(w.corrected or w.reverted for w in words), len(words))),
        (_("Swipes deleted at once"), share(rejected, rejected + len(swiped))),
        (_("Delete presses per 100 characters"), f"{num(100 * deletes / chars)} ({num(100 * max(0, deletes - spread) / chars)}–"
                                               f"{num(100 * (deletes + spread) / chars)}, n={chars})" if chars >= _min_n else thin(chars)),
        (_("Long presses per 1000 characters"), f"{num(1000 * long / new_chars)} (n={new_chars})" if new_chars >= _min_n else thin(new_chars)),
        (_("False corrections, of automatic ones"), share(sum(w.reverted for w in auto), len(auto))),
        (_("Pause between two letters in ms, median (quartiles)"), quartiles(pauses)),
        (_("Speed inside a word, words per minute, median (quartiles)"), quartiles([12000 / p for p in pauses])),
        (_("Duration of a swipe in ms, median (quartiles)"), quartiles(swipe_ms)),
    ]


def umlaut_report(words, samples):
    chars = sum(len(w.intended) for w in words)
    ways, with_umlaut, without = Counter(), [], []
    for word in words:
        final = word.intended.lower()
        found = [c for c in final if c in UMLAUTS]
        (with_umlaut if found else without).append(word)
        if not found:
            continue
        if word.swipe:
            ways[_("swiped")] += len(found)
            continue
        kept = surviving(word.touches)[0] if word.touches else []
        usable = len(kept) == len(word.typed)
        typed = word.typed.lower()
        for index, meant in enumerate(align(word.typed, word.intended)):
            if meant in found and typed[index] == meant and usable:
                ways[_("long press") if kept[index][0] == 0 else _("own key")] += 1
                found.remove(meant)
        if found:
            if any(typed.count(c) > final.count(c) - found.count(c) for c in set(found)):
                way = _("unknown")
            elif word.kind == MANUAL_PICK:
                way = _("picked suggestion")
            elif typed != final:
                way = _("correction")
            else:
                way = _("unknown")
            ways[way] += len(found)
    total = sum(ways.values())
    held = [s.held for s in samples if s.long and s.char in UMLAUTS and s.held is not None]
    tap_held = [s.held for s in samples if not s.long and s.held is not None]
    pause_umlaut = [s.pause for s in samples if s.char in UMLAUTS and s.pause]
    pause_other = [s.pause for s in samples if s.char not in UMLAUTS and s.char != " " and s.pause]
    rows = [(_("Umlauts and ß per 1000 characters"), f"{num(1000 * total / chars)} (n={chars})" if chars >= _min_n else thin(chars))]
    rows += [(_("written by: %s") % way, share(count, total)) for way, count in ways.most_common()]
    wrong = lambda ws: share(sum(w.corrected or w.reverted or mistyped(w) for w in ws if not w.swipe),
                             sum(not w.swipe for w in ws))
    rows += [
        (_("Words with umlaut with a typo or corrected"), wrong(with_umlaut)),
        (_("Other words with a typo or corrected"), wrong(without)),
        (_("Long press for an umlaut held in ms, median (quartiles)"), quartiles(held)),
        (_("Tap held in ms, median (quartiles)"), quartiles(tap_held)),
        (_("Pause before an umlaut in ms, median (quartiles)"), quartiles(pause_umlaut)),
        (_("Pause before other letters in ms, median (quartiles)"), quartiles(pause_other)),
    ]
    return rows


def miss_share(residuals, key_mm, row_mm, pitch_mm, height, shift, left, outer_left, outer_right, top):
    """share of the touches for which the app would take another key; the residuals are from the middle of the
    drawn key. As hitBox in Key.java: a key takes the whole gap below it and half of the gap on each side.
    left: how far the areas lie further left than the keys are drawn, in key widths"""
    row, key = row_mm * height, key_mm * height
    missed = 0
    for x, y in residuals:
        x += left * pitch_mm
        x_wrong = (x < -pitch_mm / 2 and not outer_left) or (x >= pitch_mm / 2 and not outer_right)
        y -= shift * row
        y_wrong = (y < -key / 2 and not top) or y >= row - key / 2
        missed += x_wrong or y_wrong
    return missed / len(residuals)


def simulate(words, samples, language, orientation, min_n, scale):
    """the same touches on other layouts: the scatter in millimetres stays, the cells change"""
    layouts = [columns for code, columns in ROWS if code == language]
    near = [s for s in samples if s.near and s.meant.isalpha() and not s.long]
    if not layouts or len(near) < min_n:
        return None, len(near)
    widest = max((w.layout for w in words if w.layout), key=lambda lay: lay.w)
    width_mm = widest.columns * widest.pitch / scale(widest)  # of the letters, without a margin at the sides
    row_mm = statistics.median(s.row_mm for s in near)
    key_mm = statistics.median(s.key_mm for s in near)
    left = LETTERS_LEFT if orientation == "portrait" else 0
    residuals = defaultdict(list)
    for sample in near:
        residuals[sample.meant].append((sample.x_mm, sample.y_mm))
    pooled = [r for values in residuals.values() for r in values]
    frequency = Counter(c for w in words if not w.swipe for c in w.intended.lower() if c.isalpha())
    result = []
    for columns in sorted(layouts):
        rows = ROWS[language, columns]
        for height in HEIGHTS:
            for shift in SHIFTS:
                total = missed = 0
                for char, count in frequency.items():
                    key = char if any(char in row for row in rows) else BASE_LETTER.get(char)
                    row = next((i for i, letters in enumerate(rows) if key and key in letters), None)
                    if row is None:
                        continue
                    source = key if len(residuals[key]) >= min_n else BORROW.get(key, key)
                    values = residuals[source] if len(residuals[source]) >= min_n else pooled
                    outer = row < 2  # the lowest row has shift and delete beside it
                    missed += count * miss_share(values, key_mm, row_mm, width_mm / columns, height, shift, left,
                                                 outer and key == rows[row][0], outer and key == rows[row][-1],
                                                 row == 0)
                    total += count
                if total:
                    long = sum(count for char, count in frequency.items()
                               if char in UMLAUTS and not any(char in row for row in rows))
                    result.append((columns, height, shift, missed / total, 1000 * long / sum(frequency.values())))
    return result, len(near)


def interval(p, n):
    z = 1.96
    middle = (p + z * z / (2 * n)) / (1 + z * z / n)
    half = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n)) / (1 + z * z / n)
    return f"{num(100 * max(0, middle - half))}–{num(100 * min(1, middle + half))}"


def area_rows(samples):
    rows = []
    for name, keep in ((_("all keys"), lambda s: True), (_("edge"), lambda s: s.edge),
                       (_("middle"), lambda s: not s.edge), (_("left half"), lambda s: s.left),
                       (_("right half"), lambda s: not s.left)):
        part = [s for s in samples if keep(s) and s.meant != " "]
        near = [s for s in part if s.near]
        rows.append((name, share(sum(s.hit == s.meant for s in part), len(part)),
                     mean_sd([s.width for s in near]), mean_sd([s.down for s in near]),
                     mean_sd([s.x_mm for s in near], 1), mean_sd([s.y_mm for s in near], 1)))
    return rows


def mark_rows(marks, words, scale):
    """one column per mark: how often, where the taps land and the way to them"""
    columns = []
    for char in MARKS:
        part = [m for m in marks if m.char == char]
        placed, travel, held = [], [], []
        for mark in part:
            layout, touch = mark.layout, mark.touch
            if layout and not mark.view:
                factor = scale(layout)
                if char in layout.keys:
                    placed.append(Sample(layout, char, char, touch[1], touch[2], factor))
                pause = touch[5] if len(touch) > 5 else -1
                if mark.before and 0 <= pause < 9999:
                    travel.append(math.hypot(touch[1] - mark.before[1], touch[2] - mark.before[2]) / factor)
            if len(touch) > 6 and 0 <= touch[6] < 9999:
                held.append(touch[6])
        near = [s for s in placed if s.near]
        since = sum(w.with_marks for w in words)
        columns.append((
            len(part),
            f"{num(100 * len(part) / since)} (n={since})" if since >= _min_n else thin(since),
            share(sum(bool(m.before) and m.before[0] == 32 for m in part), len(part)),
            mean_sd([s.width for s in near]), mean_sd([s.down for s in near]),
            mean_sd([s.x_mm for s in near], 1), mean_sd([s.y_mm for s in near], 1),
            quartiles(travel, 1), quartiles(held)))
    names = (_("Taps"), _("Taps per 100 words"), _("Right after the space bar"), _("x in key widths"),
             _("y in key widths"), "x mm", "y mm", _("Way from the touch before in mm"), _("Held in ms"))
    return [(name, *values) for name, *values in zip(names, *columns)]


def key_label(char, letters):
    if char == " ":
        return _("space")
    if char is None or (char not in letters and not (char.isascii() and char.isprintable())):
        return _("other")
    return "`" + char.replace("|", "\\|").replace("`", "'") + "`"


def key_tables(samples, min_n):
    keys = defaultdict(list)
    for sample in samples:
        keys[sample.meant].append(sample)
    letters = set(keys) | set(UMLAUTS)
    offsets, reach, thin = [], [], []
    for char, part in sorted(keys.items(), key=lambda item: -len(item[1])):
        label = key_label(char, letters)
        if len(part) < min_n:
            thin.append(f"{label} {len(part)}")
            continue
        near = [s for s in part if s.near]
        confused = Counter(s.hit for s in part if s.hit != s.meant).most_common(3)
        # the space bar only ends a word when it was hit, so its misses are not in the data
        offsets.append((label, len(part), "–" if char == " " else share(sum(s.hit == s.meant for s in part), len(part)),
                        mean_sd([s.width for s in near]), mean_sd([s.down for s in near]),
                        mean_sd([s.x_mm for s in near], 1), mean_sd([s.y_mm for s in near], 1),
                        ", ".join(f"{key_label(c, letters)} {n}" for c, n in confused) or "–"))
        reach.append((label, len(part), quartiles([s.travel for s in part if s.travel is not None], 1),
                      quartiles([s.held for s in part if s.held is not None]),
                      sum(s.long for s in part)))
    out = ""
    if offsets:
        out += table([_("Key"), "n", _("Hit"), _("x in key widths"), _("y in key widths"), "x mm", "y mm",
                      _("Hit instead")], offsets)
        out += "\n" + table([_("Key"), "n", _("Way from the touch before in mm"), _("Held in ms"),
                             _("Long presses")], reach)
    if thin:
        out += "\n" + _("Too few touches for a statement (needed: %d per key): %s") % (min_n, ", ".join(thin)) + "\n"
    return out


def trace_rows(traces):
    groups = defaultdict(list)
    for trace in traces:
        groups[trace["language"], trace["orientation"]].append(trace)
    rows = []
    for (language, orientation), part in sorted(groups.items()):
        rows.append((language, _(orientation), len(part),
                     quartiles([t["ms"] for t in part]),
                     quartiles([t["path"] for t in part if t["path"] is not None], 1),
                     quartiles([t["length"] for t in part if t["length"]]),
                     share(sum(t["umlaut"] for t in part if t["umlaut"] is not None),
                           sum(t["umlaut"] is not None for t in part))))
    return rows


def layout_table(result, n):
    text = table([_("Columns"), _("Row height"), _("Hit areas lower by"), _("Missed"), _("95 percent interval"),
                  _("Long presses for umlauts per 1000 letters")],
                 [(columns, f"{num(100 * height, 0)} %", f"{num(100 * shift, 0)} %", f"{num(100 * miss)} %",
                   interval(miss, n), num(long)) for columns, height, shift, miss, long in result])
    if any(row[0] == 11 for row in result):
        text += "\n" + _("11 columns rest on an assumption: without %d own touches on a new key, ü is taken to scatter like p, "
                         "ö and ä like l, and ß stays a long press. The 95 percent interval covers only the sample, "
                         "not this assumption.") % _min_n + "\n"
    return text


def build_reports(data, screen_mm, min_n):
    global _min_n
    _min_n = min_n
    groups = defaultdict(list)
    for word in data.words:
        groups[word.language, word.orientation].append(word)
    scale = scales_of(data.words, screen_mm)
    head = "# " + _("Typing report") + "\n\n"
    head += _("Basis: words %d, swipe traces of HeliBoard %d, days with a layout %d, unreadable lines %d.") % (
        len(data.words), len(data.traces), len(data.days), data.bad_lines) + "\n\n"
    main, summary = "", []
    detail = "# " + _("Typing report: keys") + "\n\n"
    notes = "## " + _("How to read") + "\n\n" + "\n".join("- " + text for text in filter(None, (
        _("In brackets: 95 percent interval and count, or the quartiles. ± is the standard deviation."),
        _("Delete presses and errors are lower limits: only finished words are recorded."),
        _("Deleted touches are not placed on a key, their aim is unknown: misses are understated."),
        data.marks and _("Period and comma: a tap meant for them that landed on another key cannot be told."),
        _("Millimetres assume that the widest portrait keyboard is %s mm wide.") % num(screen_mm),
    ))) + "\n"
    for (language, orientation), words in sorted(groups.items(), key=lambda item: -len(item[1])):
        title = f"{language}, {_(orientation) if orientation != '?' else _('unknown orientation')}"
        samples = [s for w in words if is_tapped(w) for s in samples_of(w, scale(w.layout) if w.layout else 1)]
        tapped = [w for w in words if is_tapped(w)]
        swiped = sum(bool(w.swipe) for w in words)
        letters = [s for s in samples if s.meant != " "]
        row = [title, len(words), share(swiped, swiped + len(tapped)), share(sum(map(mistyped, tapped)), len(tapped)),
               share(sum(s.hit == s.meant for s in letters), len(letters)), "–", "–"]
        summary.append(row)
        if len(words) < min_n:
            main += f"## {title}\n\n" + _("Too few words for a statement: %d, needed at least %d.") % (len(words), min_n) + "\n\n"
            continue
        main += f"## {title}\n\n" + table([_("Measure"), _("Value")], overview(data, words, language, orientation))
        marks = [m for m in data.marks if (m.language, m.orientation) == (language, orientation)]
        main += "\n### " + _("Period and comma") + "\n\n"
        if marks:
            main += table([_("Measure"), _("Period"), _("Comma")], mark_rows(marks, words, scale))
        else:
            main += _("No taps on period or comma recorded yet (needed: %d per key). "
                      "This takes a version of Cadmus that records them.") % min_n + "\n"
        main += "\n### " + _("Umlauts") + "\n\n" + table([_("Measure"), _("Value")], umlaut_report(words, samples))
        if not samples:
            main += "\n" + _("No touches that can be placed on a layout.") + "\n\n"
            continue
        main += "\n### " + _("Where the touches land") + "\n\n"
        main += table([_("Area"), _("Hit"), _("x in key widths"), _("y in key widths"), "x mm", "y mm"],
                      area_rows(samples))
        main += "\n### " + _("The same touches on other layouts") + "\n\n"
        result, n = simulate(words, samples, language, orientation, min_n, scale)
        detail += f"## {title}\n\n" + key_tables(samples, min_n) + "\n"
        if result is None:
            main += _("Too few letter touches: %d, needed at least %d.") % (n, min_n) + "\n\n"
        else:
            for columns, height, shift, miss, _long in result:
                if height == 1.0 and shift == 0:
                    row[5 if columns == 10 else 6] = f"{num(100 * miss)} % ({interval(miss, n)})"
            main += layout_table([row for row in result if row[1] == 1.0 or row[2] == 0], n)
            detail += "### " + _("The same touches on other layouts") + "\n\n" + layout_table(result, n) + "\n"
            areas = (_("With 0 % lower, touches count as in the app: the gap below a key belongs to it, "
                       "and the letters take touches a tenth of a key further left than drawn.")
                     if orientation == "portrait" else
                     _("With 0 % lower, touches count as in the app: the gap below a key belongs to it."))
            main += "\n" + areas + " " + _("A calculation, not a test: fingers adapt to other keys.")
            if n < NEEDED_FOR_LAYOUTS:
                main += " " + _("To tell layouts one point apart, about %d touches are needed; there are %d.") % (
                    NEEDED_FOR_LAYOUTS, n)
            main += "\n\n"
    if data.traces:
        main += "## " + _("Swipe traces of HeliBoard") + "\n\n" + table(
            [_("Language"), _("Orientation"), "n", _("Duration in ms"), _("Path in key widths"), _("Letters"),
             _("With umlaut")], trace_rows(data.traces))
    if summary:
        head += "## " + _("Summary") + "\n\n" + table(
            [_("Group"), _("Words"), _("Swiped"), _("Typo or delete"), _("Hit"),
             _("Missed, 10 columns"), _("Missed, 11 columns")], summary) + "\n"
    return head + main.rstrip("\n") + "\n\n" + notes, detail


# ---------------------------------------------------------------- command line

class Help(argparse.RawDescriptionHelpFormatter):
    def add_usage(self, usage, actions, groups, prefix=None):
        return super().add_usage(usage, actions, groups, prefix or _("Usage: "))


class Parser(argparse.ArgumentParser):
    def error(self, message):
        self.exit(2, f"{PROG}: " + _("error: %s") % message + "\n" + _("Help: %s --help") % PROG + "\n")


def parse(argv):
    examples = "\n".join((
        _("Examples:"),
        "  " + _("Report on the usual folder:"),
        f"    {PROG}.py",
        "  " + _("Another folder, German report:"),
        f"    {PROG}.py --lang de ~/usage",
        "  " + _("Print instead of writing files:"),
        f"    {PROG}.py -o -",
    ))
    parser = Parser(prog=PROG + ".py", add_help=False, allow_abbrev=False,
                    formatter_class=Help,
                    description=_("Turns typing recordings into numbers. No typed word is written out."),
                    epilog=examples)
    parser._positionals.title, parser._optionals.title = _("Arguments"), _("Options")
    parser.add_argument("folder", nargs="?", default="~/.local/state/cadmus/usage",
                        help=_("folder with the recordings (default: %(default)s)"))
    parser.add_argument("-o", "--output", metavar="FILE",
                        help=_("report file, - for the terminal (default: report.md in the folder)"))
    parser.add_argument("--lang", choices=("de", "en"), help=_("language (default: from the system)"))
    parser.add_argument("--screen-mm", default="69.7", metavar="MM",
                        help=_("width of the screen (default: %(default)s, Pixel 8 Pro)"))
    parser.add_argument("--min-n", default="30", metavar="N",
                        help=_("cases needed for a statement (default: %(default)s)"))
    parser.add_argument("-h", "--help", action="help", help=_("show this help"))
    args, unknown = parser.parse_known_args(argv)
    if unknown:  # argparse would say this in English only
        parser.error(_("unknown arguments: %s") % " ".join(unknown))
    # not the types of argparse: their messages are English
    for name, kind in (("screen_mm", float), ("min_n", int)):
        text = getattr(args, name)
        try:
            value = kind(text)
        except ValueError:
            value = 0
        if not 0 < value < math.inf:
            parser.error(_("%s needs a positive number, not: %s") % ("--" + name.replace("_", "-"), text))
        setattr(args, name, value)
    return args


def run(argv):
    args = parse(argv)
    set_language(args.lang)
    folder = Path(args.folder).expanduser()
    typing = sorted(folder.glob("cadmus-typing-*.jsonl")) + sorted(folder.glob("typing.jsonl"))
    traces = folder / "gesture-traces.jsonl"
    if not typing and not traces.is_file():
        raise UsageError(_("no recordings in %s (cadmus-typing-*.jsonl or gesture-traces.jsonl)") % folder)
    data = Data()
    read_typing(typing, data)
    if traces.is_file():
        read_traces(traces, data)
    if not data.words and not data.traces:
        raise UsageError(_("nothing readable in %s: %d unreadable lines") % (folder, data.bad_lines))
    report, detail = build_reports(data, args.screen_mm, args.min_n)
    if args.output == "-":
        print(report + "\n" + detail, end="")
        return 0
    path = Path(args.output).expanduser() if args.output else folder / "report.md"
    detail_path = path.with_name(path.stem + "-detail.md")
    report += "\n" + _("Per key: %s") % detail_path.name + "\n"
    for target, text in ((path, report), (detail_path, detail)):
        target.write_text(text, encoding="utf-8")
    colour = sys.stdout.isatty() and not os.environ.get("NO_COLOR") and os.environ.get("TERM", "dumb") != "dumb"
    mark = "\x1b[32;1m√\x1b[0m " if colour else ""
    print(mark + _("Words: %d, swipe traces: %d, unreadable lines: %d") % (
        len(data.words), len(data.traces), data.bad_lines))
    print(f"  {path}\n  {detail_path}")
    return 0


def main(argv=None):
    argv = sys.argv[1:] if argv is None else argv
    # the help and usage errors already need the language
    chosen = next((argv[i + 1] for i, a in enumerate(argv[:-1]) if a == "--lang"), None)
    set_language(chosen or next((a[7:] for a in argv if a.startswith("--lang=")), None))
    try:
        return run(argv)
    except UsageError as error:
        print(f"{PROG}: " + _("error: %s") % error, file=sys.stderr)
    except OSError as error:
        print(f"{PROG}: " + _("error: %s") % f"{error.filename}: {error.strerror}", file=sys.stderr)
    except KeyboardInterrupt:
        return 130
    except Exception as error:  # a traceback could show a typed word
        print(f"{PROG}: " + _("error: %s") % _("unexpected data (%s)") % type(error).__name__, file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
