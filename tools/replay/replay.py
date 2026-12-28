#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Replays recorded typing through two versions of the keyboard on this computer and compares them.
The recordings hold typed words: they go to a private work folder that is emptied again, only numbers come out."""

import argparse
import datetime
import glob
import math
import os
import re
import shutil
import signal
import subprocess
import sys
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
sys.path.insert(0, str(HERE.parent / "usage-report"))
import usage_report  # noqa: E402  reads the recordings

PROG = "replay"
HELIBOARD_42 = "0c60dffb03a4e2e7a37cb82210f5299f93c03979"  # tag v4.2
TESTS = "app/src/test/java/helium314/keyboard/cadmus"
JNI = "app/src/main/jni"
SLOWER = 1.10          # a time counts as slower from 10 percent more
ENOUGH = 30            # cases a number needs to say something
RUNS = 3               # replays per version that a time needs to be judged
LANGUAGES = ("de", "en")

_catalog = {}


class ReplayError(Exception):
    """expected error: a message without a traceback"""


def _(text):
    return _catalog.get(text, text)


def set_language(choice):
    global _catalog
    if not choice:
        choice = next((v for k in ("LANGUAGE", "LC_ALL", "LC_MESSAGES", "LANG") if (v := os.environ.get(k))), "en")
    usage_report.set_language(choice)
    _catalog = usage_report.load_catalog(HERE / "po" / "de.po") if choice.startswith("de") else {}


# ---------------------------------------------------------------- cases

def touches_of(word):
    """[(character, offset x, offset y) or (character,)], or the reason why the word cannot be replayed"""
    if word.swipe:
        return "swiped"
    if word.view:
        return "view"
    if not word.layout or not (word.touches or word.old_x):
        return "untouched"
    if usage_report.change(word) == "completion":
        return "completion"
    if word.touches:
        points = [(t[1], t[2]) for t in usage_report.surviving(word.touches)[0] if len(t) >= 3]
    else:
        points = list(zip(word.old_x, word.old_y or []))
    if len(points) != len(word.typed) or not points or any(c.isspace() for c in word.typed + word.intended):
        return "mismatch"
    if not word.touches and all(word.layout.is_centre(c.lower(), x, y) for c, (x, y) in zip(word.typed, points)):
        return "untouched"  # the first format wrote the middle of the key where there was no touch
    touches = []
    for char, (x, y) in zip(word.typed, points):
        key = word.layout.keys.get(char.lower())
        if key and key[4] and key[5]:  # in key widths and heights, so that it holds on another layout
            touches.append((char, (x - key[0]) / key[4], (y - key[1]) / key[5]))
        else:  # from a long press: no key of its own
            touches.append((char,))
    return touches


def cases_of(words, test_share):
    """per language the older words for learning and the newer ones to replay, and the words left out"""
    usable, skipped = defaultdict(list), Counter()
    for word in words:
        if word.language not in LANGUAGES:
            skipped["language"] += 1
            continue
        touches = touches_of(word)
        if isinstance(touches, str):
            skipped[touches] += 1
            continue
        usable[word.language].append((word, touches))
    cases = []
    for language, items in usable.items():
        older = len(items) - math.ceil(len(items) * test_share)
        for number, (word, touches) in enumerate(items):
            cases.append({"id": len(cases), "language": language,
                          "locale": "de_DE" if language == "de" else "en_GB",
                          "split": "train" if number < older else "test",
                          "before": " ".join(word.before.split()) if isinstance(word.before, str) else "",
                          "target": word.intended, "stayed": word.final, "touches": touches,
                          "deleted": usage_report.backspaces(word)})
    return cases, skipped


def case_line(case):
    points = " ".join(":".join([str(ord(t[0]))] + [f"{v:.4f}" for v in t[1:]]) for t in case["touches"])
    return "\t".join([case["locale"], case["split"], str(case["id"]), case["before"], case["target"], points])


# ---------------------------------------------------------------- numbers

def fix_cost(out, target):
    """delete presses to put a wrong result right after the space bar"""
    same = len(os.path.commonprefix([out.lower(), target.lower()]))
    return 0 if out.lower() == target.lower() else len(out) - same + 1


def percentile(values, share):
    ordered = sorted(values)
    return ordered[max(0, math.ceil(share * len(ordered)) - 1)] if ordered else 0


def measure(cases, results, rounds):
    """per language: counts from results {id: (typed, out, target was offered)}, times from rounds [{locale: [nanoseconds]}]"""
    numbers = {}
    for language in LANGUAGES:
        words = [c for c in cases if c["language"] == language and c["split"] == "test"]
        if not words:
            continue
        missing = sum(c["id"] not in results for c in words)
        if missing:
            raise ReplayError(_("{count} words came back without a result").format(count=missing))
        correct = wrong = offered = false = delete = chars = same = 0
        for case in words:
            typed, out, on_hand = results[case["id"]]
            target = case["target"].lower()
            wrong += out.lower() != target
            offered += out.lower() != target and (on_hand or typed.lower() == target)
            same += out.lower() == case["stayed"].lower()
            if typed.lower() == target:
                correct += 1
                false += out.lower() != target
            delete += case["deleted"] + fix_cost(out, target)
            chars += len(target) + 1
        numbers[language] = {"words": len(words), "correct": correct, "wrong": wrong, "offered": offered,
                             "false": false,
                             "delete": 100 * delete / chars, "same": same, "runs": len(rounds)}
        for key, share in (("p50", 0.5), ("p95", 0.95)):
            each = [percentile(times.get(words[0]["locale"], []), share) / 1e6 for times in rounds]
            numbers[language].update({key: percentile(each, 0.5), key + "_low": min(each), key + "_high": max(each)})
    return numbers


def slower(new, old, key):
    """measurably: 10 percent more, and every replay of the one above every replay of the other"""
    return new[key] > old[key] * SLOWER and new[key + "_low"] > old[key + "_high"]


def false_share(side):
    """of the words typed right, those that were changed; each version has its own number typed right"""
    return side["false"] / side["correct"] if side["correct"] else side["false"]


def timed(side):
    """whether its times say something: enough words, and replayed often enough to see the noise"""
    return side["words"] >= ENOUGH and side["runs"] >= RUNS


def verdict(new, old):
    """("keep", []), ("same", []) or ("drop", reasons): fewer word errors, no higher share of false corrections,
    not slower"""
    reasons, better = [], False
    for language, n in new.items():
        o = old[language]
        if n["wrong"] > o["wrong"]:
            reasons.append((language, "word errors"))
        if false_share(n) > false_share(o):
            reasons.append((language, "false corrections"))
        if timed(n) and (slower(n, o, "p50") or slower(n, o, "p95")):
            reasons.append((language, "slower"))
        better |= n["wrong"] < o["wrong"]
    if reasons:
        return "drop", reasons
    return ("keep" if better else "same"), []


# ---------------------------------------------------------------- report

def paint(text, code, colour):
    return f"\033[{code}m{text}\033[0m" if colour and code else text


def report(new, old, older, skipped, names, colour):
    """the lines of the result: the verdict first, then one table per language, then what was left out"""
    state, reasons = verdict(new, old)
    what = {"word errors": _("more word errors"), "false corrections": _("a higher share of false corrections"),
            "slower": _("slower")}
    spoken = {"de": _("German"), "en": _("English")}
    if state == "keep":
        first = paint("✓ " + _("Cadmus passes the keep rule: fewer word errors, nothing worse"), "1;32", colour)
    elif state == "same":
        first = paint("● " + _("Cadmus fails the keep rule: word errors did not fall"), "1;33", colour)
    else:
        why = ", ".join(f"{spoken[language]} {what[reason]}" for language, reason in reasons)
        first = paint("✗ " + _("Cadmus fails the keep rule: {why}").format(why=why), "1;31", colour)
    lines = [first]
    runs = min(n["runs"] for n in new.values())
    if runs < RUNS:  # right below the verdict, which would else read as if the times had passed
        lines.append("  " + paint(_("Times not judged: {count} of {needed} replays per version; use --repeat {needed}").format(
            count=runs, needed=RUNS), "33", colour))
    rows = [(_("Word errors"), "wrong", "words"),
            (_("Errors with the right word offered"), "offered", "words"),
            (_("False corrections (of typed right)"), "false", "correct"),
            (_("Delete presses per 100 characters"), "delete", None),
            (_("Time per key, median"), "p50", None), (_("Time per key, 19 of 20 below"), "p95", None)]
    for language, n in new.items():
        o = old[language]
        lines += ["", paint(_("{language}, {count} newer words replayed; {older} older kept for learning").format(
            language=spoken[language], count=n["words"], older=older.get(language, 0)),
            "1", colour), "  " + paint(f"{'':36}{names[0]:>20}{names[1]:>20}", "2", colour)]
        for label, key, of in rows:
            values = []
            for side in (n, o):
                if of:
                    count = f"{side[key]}/{side[of]}" if key == "false" else side[key]
                    values.append(f"{usage_report.num(100 * side[key] / side[of]) if side[of] else '–'} % ({count})")
                elif key == "delete":
                    values.append(usage_report.num(side[key]))
                else:
                    values.append(f"{usage_report.num(side[key], 2)} ms")
            if key.startswith("p"):
                tone = "31" if timed(n) and slower(n, o, key) else ""
            elif key == "offered":  # not judged: at the same number of errors, more of them in reach is better
                tone = ""
            else:
                ours, theirs = (false_share(n), false_share(o)) if key == "false" else (n[key], o[key])
                tone = "31" if ours > theirs else "32" if ours < theirs else ""
            lines.append(f"  {label:36}" + paint(f"{values[0]:>20}", tone, colour) + f"{values[1]:>20}")
        if n["words"] < ENOUGH:
            lines.append("  " + paint(_("Too few words for a statement, {count} needed").format(count=ENOUGH),
                                      "33", colour))
    reason_names = {"swiped": _("swiped"), "view": _("other view"), "untouched": _("without touches"),
                    "completion": _("completed by a tap"), "mismatch": _("touches do not fit"),
                    "language": _("other language")}
    if skipped:
        lines += ["", paint(_("Left out: {list}").format(list=", ".join(
            f"{count} {reason_names[reason]}" for reason, count in skipped.most_common())), "2", colour)]
    words = sum(n["words"] for n in new.values())
    lines.append(paint(_("Lower is better. Keep rule: fewer word errors, no higher share of false corrections, not slower."),
                       "2", colour))
    lines.append(paint(_("The right word offered is not judged: with equal errors, more is better."), "2", colour))
    lines.append(paint(_("{name} makes the same of {share} % of these words here as the phone did.").format(
        name=names[0], share=usage_report.num(100 * sum(n["same"] for n in new.values()) / words)), "2", colour))
    lines.append(paint(_("The target is the word that stayed, which favours the version it was typed with."),
                       "2", colour))
    lines.append(paint(_("Times are from this computer: compare the columns, not with the phone."), "2", colour))
    return lines


# ---------------------------------------------------------------- running

def java_home():
    for home in [os.environ.get("JAVA_HOME"), "/usr/lib/jvm/java-21-openjdk",
                 *sorted(glob.glob("/usr/lib/jvm/*"), reverse=True)]:
        if home and Path(home, "include", "jni.h").is_file():
            return home
    raise ReplayError(_("no Java development kit with jni.h found; set JAVA_HOME"))


def build_library(tree, out, home):
    """the native dictionary code of a tree for this computer"""
    compiler = shutil.which("g++") or shutil.which("clang++")
    if not compiler:
        raise ReplayError(_("no C++ compiler found; install g++"))
    jni = tree / JNI
    sources = [p for p in sorted(jni.rglob("*.cpp")) if "tests" not in p.parts]
    out.mkdir(parents=True, exist_ok=True)
    flags = ["-O2", "-fPIC", "-std=c++17", "-w", f"-I{jni}", f"-I{jni / 'src'}",
             f"-I{home}/include", f"-I{home}/include/linux"]

    def compile_one(source):
        target = out / ("_".join(source.relative_to(jni).parts) + ".o")
        subprocess.run([compiler, "-c", *flags, str(source), "-o", str(target)], check=True)
        return str(target)

    with ThreadPoolExecutor(min(8, os.cpu_count() or 1)) as pool:
        objects = list(pool.map(compile_one, sources))
    library = out / "libjni_latinime.so"
    subprocess.run([compiler, "-shared", *objects, "-o", str(library)], check=True)
    return library


def reference_tree(ref, work):
    """the sources of the version to compare with, with the replay test put into them"""
    found = subprocess.run(["git", "-C", str(REPO), "rev-parse", "--verify", "-q", ref + "^{commit}"],
                           capture_output=True, text=True)
    if found.returncode:
        raise ReplayError(_("unknown commit {ref}; fetch it first with git fetch").format(ref=ref))
    commit = found.stdout.strip()
    tree = work / "trees" / commit[:12]
    if not (tree / ".complete").exists():
        shutil.rmtree(tree, ignore_errors=True)
        tree.mkdir(parents=True)
        archive = subprocess.Popen(["git", "-C", str(REPO), "archive", commit], stdout=subprocess.PIPE)
        subprocess.run(["tar", "-x", "-C", str(tree)], stdin=archive.stdout, check=True)
        if archive.wait():
            raise ReplayError(_("git archive failed for {ref}").format(ref=ref))
        build = tree / "app" / "build.gradle.kts"
        # unit tests need no Android native build, and so no second NDK
        text = drop_block(build.read_text(), "externalNativeBuild")
        build.write_text("\n".join(line for line in text.splitlines() if "ndkVersion" not in line) + "\n")
        (tree / ".complete").touch()
    # before 4.3 the suggestion code sat one folder higher
    old = (tree / "app/src/main/java/helium314/keyboard/latin/Suggest.kt").is_file()
    (tree / TESTS).mkdir(parents=True, exist_ok=True)
    shutil.copy(REPO / TESTS / "ReplayTest.kt", tree / TESTS)
    # a commit that has the replay brings the adapter that fits its own code, unless it predates what the test asks for
    own = subprocess.run(["git", "-C", str(REPO), "show", f"{commit}:{TESTS}/ReplayEngine.kt"],
                         capture_output=True, text=True)
    if own.returncode or "var offered" not in own.stdout:
        engine = (HERE / "ReplayEngine-4.2.kt" if old else REPO / TESTS / "ReplayEngine.kt").read_text(encoding="utf-8")
        learning = ("TouchLearning.kt", "SlipLearning.kt")  # the adapter's learning part needs both
        if not all((tree / "app/src/main/java/helium314/keyboard/cadmus" / name).is_file() for name in learning):
            engine = without_learning(engine)
        (tree / TESTS / "ReplayEngine.kt").write_text(engine, encoding="utf-8")
    return tree, "HeliBoard 4.2" if commit == HELIBOARD_42 else commit[:10]


def without_learning(text):
    """the replay adapter without its part for versions that learn"""
    return re.sub(r"(?ms)^ *// region learning.*?^ *// endregion\n", "", text)


def drop_block(text, name):
    """text without the block `name { ... }`"""
    start = text.find(name + " {")
    if start < 0:
        return text
    depth = 0
    for position in range(text.index("{", start), len(text)):
        depth += {"{": 1, "}": -1}.get(text[position], 0)
        if depth == 0:
            return text[:start] + text[position + 1:]
    return text


def replay(tree, run, cases, library, home, learn=None):
    """results and times of one replay of a tree; the folder with the words is removed again"""
    env = dict(os.environ, JAVA_HOME=home, CADMUS_REPLAY=str(run), CADMUS_REPLAY_LIB=str(library),
               CADMUS_REPLAY_LEARN=learn or "0")
    env.setdefault("ANDROID_HOME", str(Path.home() / "Android" / "Sdk"))
    command = ["./gradlew", "--no-daemon", "--max-workers=3", "-Pandroid.builder.sdkDownload=false",
               ":app:testDebugUnitTest", "--tests", "helium314.keyboard.cadmus.ReplayTest", "--rerun"]
    results, times = {}, defaultdict(list)
    log = run.parent / (run.name + "-gradle.log")
    try:
        run.mkdir(mode=0o700, parents=True, exist_ok=True)
        (run / "cases.tsv").write_text("".join(case_line(c) + "\n" for c in cases), encoding="utf-8")
        with open(log, "w") as out:
            done = subprocess.run(command, cwd=tree, env=env, stdout=out, stderr=out, stdin=subprocess.DEVNULL)
        if done.returncode or not (run / "results.tsv").is_file():
            raise ReplayError(_("the build or the replay failed; see {log}").format(log=log))
        try:
            for line in (run / "results.tsv").read_text(encoding="utf-8").splitlines():
                number, typed, result, on_hand = line.split("\t")
                results[int(number)] = (typed, result, on_hand == "1")
            for line in (run / "times.tsv").read_text().splitlines():
                locale, nanos = line.split("\t")
                times[locale].append(int(nanos))
        except ValueError:  # its message would quote the line, which holds words
            raise ReplayError(_("the replay wrote an unreadable result; see {log}").format(log=log)) from None
    finally:
        shutil.rmtree(run, ignore_errors=True)
    return results, times


def commit_name():
    done = subprocess.run(["git", "-C", str(REPO), "describe", "--always", "--dirty"], capture_output=True, text=True)
    return done.stdout.strip() or "?"


def parse(argv):
    parser = argparse.ArgumentParser(prog=PROG, add_help=False, usage="tools/replay/replay.py [options]")
    parser.add_argument("--data", type=Path, metavar="FOLDER", default=Path.home() / ".local/state/cadmus/usage",
                        help=_("folder with the exports cadmus-typing-*.jsonl"))
    parser.add_argument("--against", default=HELIBOARD_42, metavar="COMMIT",
                        help=_("version to compare with; default HeliBoard 4.2"))
    parser.add_argument("--learn", nargs="?", const="all", choices=("taps", "slips", "all"), metavar="WHAT",
                        help=_("let this checkout first learn from the older words: taps (where the fingers land), "
                               "slips (confused letters) or all (default)"))
    parser.add_argument("-o", "--output", type=Path, metavar="FILE", help=_("also save the result as Markdown"))
    parser.add_argument("--repeat", type=int, default=3, metavar="N", help=_("replays per version, for the times; judged from 3 (default 3)"))
    parser.add_argument("--work", type=Path, metavar="FOLDER", default=Path.home() / ".cache/cadmus-replay",
                        help=_("folder for builds; typed words are removed from it again"))
    parser.add_argument("--lang", choices=("de", "en"), help=_("language of the output"))
    parser.add_argument("-h", "--help", action="help", help=_("show this help"))
    parser._optionals.title = _("options")
    parser.description = _("Replay your recorded typing through this checkout (uncommitted changes count) and through "
                           "HeliBoard 4.2 on this computer, and compare word errors, false corrections and time per key.")
    parser.epilog = _("Examples:\n  Compare with HeliBoard 4.2:\n    {prog}\n  Did the last change help?\n"
                      "    {prog} --against HEAD~1\n  Keep the baseline:\n"
                      "    {prog} -o ~/.local/state/cadmus/usage/baseline.md").format(prog="tools/replay/replay.py")
    parser.formatter_class = argparse.RawDescriptionHelpFormatter
    parser.error = lambda message: parser.exit(2, f"{PROG}: {_('error')}: {message}\n")
    args = parser.parse_args(argv)
    if args.repeat < 1:
        parser.error(_("--repeat needs at least 1"))
    return args


def main(argv=None):
    argv = sys.argv[1:] if argv is None else argv
    chosen = [a.split("=", 1)[1] for a in argv if a.startswith("--lang=")] + \
             [argv[i + 1] for i, a in enumerate(argv[:-1]) if a == "--lang"]
    set_language(chosen[-1] if chosen else None)
    args = parse(argv)
    for number in (signal.SIGTERM, signal.SIGHUP):  # so that the words are still removed
        signal.signal(number, lambda got, _frame: sys.exit(128 + got))
    try:
        paths = sorted(args.data.glob("cadmus-typing-*.jsonl"))
        if not paths:
            raise ReplayError(_("no cadmus-typing-*.jsonl in {folder}; export the recording first").format(
                folder=args.data))
        data = usage_report.Data()
        usage_report.read_typing(paths, data)
        cases, skipped = cases_of(data.words, 0.3)
        if not any(c["split"] == "test" for c in cases):
            raise ReplayError(_("no tapped German or English word with touches in {folder}").format(folder=args.data))
        home = java_home()
        args.work.mkdir(mode=0o700, parents=True, exist_ok=True)
        work = args.work.resolve()
        tree, name = reference_tree(args.against, work)
        sides = [("Cadmus", REPO, work / "run-new"), (name, tree, work / "run-old")]
        libraries = [build_library(folder, work / (run.name + "-lib"), home) for _side, folder, run in sides]
        results, rounds = [{}, {}], [[], []]
        # in turns, so that other load on the computer hits both alike
        for turn in range(args.repeat):
            for index, (side, folder, run) in enumerate(sides):
                print(_("Replaying through {name}, run {turn} of {count} ...").format(
                    name=side, turn=turn + 1, count=args.repeat), file=sys.stderr)
                results[index], times = replay(folder, run, cases, libraries[index], home,
                                               args.learn if index == 0 else None)
                rounds[index].append(times)
        numbers = [measure(cases, results[index], rounds[index]) for index in range(2)]
        older = Counter(c["language"] for c in cases if c["split"] == "train")
        colour = sys.stdout.isatty() and "NO_COLOR" not in os.environ and os.environ.get("TERM") != "dumb"
        names = (_("Cadmus learned") if args.learn else "Cadmus", name)
        print("\n".join(report(*numbers, older, skipped, names, colour)))
        if args.output:
            head = _("# Replay: {date}, Cadmus {new} against {old}").format(
                date=datetime.date.today().isoformat(), new=commit_name(), old=name)
            body = "\n".join(report(*numbers, older, skipped, names, False))
            args.output.expanduser().write_text(f"{head}\n\n```text\n{body}\n```\n", encoding="utf-8")
            print(_("Saved to {file}").format(file=args.output), file=sys.stderr)
    except (ReplayError, OSError, subprocess.CalledProcessError) as error:
        print(f"{PROG}: {_('error')}: {error}", file=sys.stderr)
        return 1
    except KeyboardInterrupt:
        return 130
    return 0


if __name__ == "__main__":
    sys.exit(main())
