#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Measures two keyboards on a phone or emulator over adb, in turns, with the same taps."""
import argparse
import os
import random
import re
import signal
import statistics
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "usage-report"))
import usage_report  # noqa: E402  reads the translations

PROG = "measure"
# builds made for the audit (docs/development/audit.md), never the keyboard somebody types with
CADMUS = "de.wg.cadmus.audit"
HELIBOARD = "helium314.keyboard.audit"
# a search field that keeps nothing of the test text
FIELD = "am start -W -a android.settings.APP_SEARCH_SETTINGS"
# the audit build's own text field, which asks for suggestions
OWN_FIELD = "am start -W -n {package}/helium314.keyboard.cadmus.audit.AuditFieldActivity -f 0x10008000"
# the panel alone: the screen stays awake and unlocked, but takes no taps while it is off
PANEL_ON, PANEL_OFF = "cmd display power-reset 0", "cmd display power-off 0"
TICKS = 100  # of the CPU times in /proc per second on Android
_catalog = {}


class MeasureError(Exception):
    """expected error: a message without a traceback"""


def _(text):
    return _catalog.get(text, text)


def set_language(choice):
    global _catalog
    if not choice:
        choice = next((v for k in ("LANGUAGE", "LC_ALL", "LC_MESSAGES", "LANG") if (v := os.environ.get(k))), "en")
    usage_report.set_language(choice)
    _catalog = usage_report.load_catalog(HERE / "po" / "de.po") if choice.startswith("de") else {}


class Device:
    def __init__(self, serial):
        self.serial = serial

    def shell(self, command, check=True):
        args = ["adb"] + (["-s", self.serial] if self.serial else []) + ["shell", command]
        try:
            done = subprocess.run(args, capture_output=True, text=True, timeout=900, stdin=subprocess.DEVNULL)
        except (OSError, subprocess.TimeoutExpired) as error:
            raise MeasureError(_("adb did not run: {reason}").format(reason=error.__class__.__name__))
        if check and done.returncode != 0:
            reason = (done.stderr or done.stdout).strip().splitlines()
            raise MeasureError(_("the device refused \"{command}\": {reason}").format(
                command=command[:60], reason=reason[-1] if reason else done.returncode))
        return done.stdout


# ---------------------------------------------------------------- reading what Android says

def number(pattern, text):
    found = re.search(pattern, text, re.MULTILINE)
    return int(found.group(1)) if found else None


def frames(text):
    """from dumpsys gfxinfo: frames drawn, share of janky ones and the frame times"""
    return {
        "frames": number(r"Total frames rendered: (\d+)", text),
        "janky": number(r"Janky frames: (\d+)", text),
        "p50": number(r"^\s*50th percentile: (\d+)ms", text),
        "p95": number(r"^\s*95th percentile: (\d+)ms", text),
    }


def memory_kb(text):
    """total PSS from dumpsys meminfo"""
    return number(r"TOTAL PSS:\s+(\d+)", text) or number(r"^\s*TOTAL\s+(\d+)", text)


def cpu_ms(stat):
    """user and system time from /proc/PID/stat; the name in brackets may hold spaces"""
    fields = stat.rsplit(")", 1)[-1].split()
    if len(fields) <= 12:
        raise MeasureError(_("the CPU time of the app cannot be read; did it stop?"))
    return (int(fields[11]) + int(fields[12])) * 1000 // TICKS


def switches(status):
    """voluntary context switches of each thread, from the status files of all of them"""
    found = re.findall(r"^Pid:\s+(\d+)$.*?^voluntary_ctxt_switches:\s+(\d+)", status, re.MULTILINE | re.DOTALL)
    return {thread: int(count) for thread, count in found}


def wakeups(before, after):
    """how often the app was woken in between

    Counted thread by thread: a thread that ended takes its count with it, which a plain sum would show as
    a negative number of wakeups.
    """
    return sum(count - before.get(thread, 0) for thread, count in after.items())


def keyboard_top(window):
    """upper edge of what the keyboard accepts touches in, from dumpsys window InputMethod"""
    found = re.search(r"touchable region=SkRegion\(\((-?\d+),(\d+),", window)
    return int(found.group(2)) if found else number(r"mGivenContentInsets=\[0,(\d+)\]", window)


def screen(size):
    found = re.findall(r"(\d+)x(\d+)", size)
    if not found:
        raise MeasureError(_("the screen size is unknown"))
    return int(found[-1][0]), int(found[-1][1])


def taps(count, width, height, top, seed=1):
    """the same spots for every app: letters in the three upper rows, the space bar after about five"""
    spots = random.Random(seed)
    # the lowest part belongs to the navigation bar and the bottom row
    row = (height * 0.94 - top) / 4.6
    letters_top = top + row * 0.7  # below the suggestion strip
    result = []
    for index in range(count):
        if index % 6 == 5:
            result.append((width // 2, int(letters_top + row * 3.5)))
        else:
            result.append((int(width * (0.15 + 0.7 * spots.random())), int(letters_top + row * (spots.randrange(3) + 0.5))))
    return result


# ---------------------------------------------------------------- measuring

def input_method(device, package):
    found = [line.strip() for line in device.shell("ime list -a -s").splitlines() if line.startswith(package + "/")]
    if not found:
        raise MeasureError(_("{package} is not installed; see docs/development/audit.md").format(package=package))
    return found[0]


def pid_of(device, package):
    pid = device.shell(f"pidof {package}", check=False).split()
    if not pid:
        raise MeasureError(_("{package} is not running").format(package=package))
    return pid[0]


def open_field(device, package, sleep, field=FIELD):
    """opens the test field and waits until the keyboard shows

    Returns the milliseconds, coarse over Wi-Fi. The search app of the field starts in them too, and the
    keyboard's process may already run since "ime set": not the cold start of the keyboard alone.
    """
    start = time.monotonic()
    device.shell(field)
    while time.monotonic() - start < 15:
        if "mInputShown=true" in device.shell("dumpsys input_method | grep mInputShown", check=False):
            return int((time.monotonic() - start) * 1000)
        sleep(0.05)
    raise MeasureError(_("the keyboard of {package} did not come up").format(package=package))


def measure(device, package, method, keys, idle, sleep=time.sleep, wait=0, field=FIELD, dark=False):
    result = {}
    if dark:
        device.shell(PANEL_ON)
        sleep(1)
    device.shell("am force-stop com.android.settings.intelligence")
    device.shell(f"am force-stop {package}")
    device.shell(f"ime enable {method}")
    device.shell(f"ime set {method}")
    result["shown_ms"] = open_field(device, package, sleep, field)
    sleep(3)  # the dictionaries load after the first view
    pid = pid_of(device, package)
    top = keyboard_top(device.shell("dumpsys window InputMethod"))
    if not top:
        raise MeasureError(_("the place of the keyboard on the screen is unknown"))
    width, height = screen(device.shell("wm size"))
    if top < height // 3:
        # an introduction lies over the whole screen: the taps would go into it and type nothing
        raise MeasureError(_("{package} takes touches over most of the screen; close its introduction and start again")
                           .format(package=package))
    result["memory_before_kb"] = memory_kb(device.shell(f"dumpsys meminfo {package}"))
    device.shell(f"dumpsys gfxinfo {package} reset")
    before = cpu_ms(device.shell(f"cat /proc/{pid}/stat"))
    spots = taps(keys, width, height, top)
    for start in range(0, len(spots), 200):  # a command line has a limit
        device.shell("; ".join(f"input tap {x} {y}" for x, y in spots[start:start + 200]))
    sleep(2)
    after = cpu_ms(device.shell(f"cat /proc/{pid}/stat"))
    result["cpu_ms_per_1000_keys"] = (after - before) * 1000 // keys
    result.update(frames(device.shell(f"dumpsys gfxinfo {package}")))
    result["memory_kb"] = memory_kb(device.shell(f"dumpsys meminfo {package}"))
    if wait:
        # the keyboard stays shown: what it does late happens here and no longer after hiding
        if dark:
            device.shell(PANEL_OFF)
        waiting = cpu_ms(device.shell(f"cat /proc/{pid}/stat"))
        sleep(wait)
        result["wait_cpu_ms"] = cpu_ms(device.shell(f"cat /proc/{pid}/stat")) - waiting
        if dark:
            device.shell(PANEL_ON)
            sleep(1)
    device.shell("input keyevent HOME")
    if dark:
        device.shell(PANEL_OFF)
    sleep(5)
    threads = f"cat /proc/{pid}/task/*/status"
    woken = switches(device.shell(threads, check=False))
    busy = cpu_ms(device.shell(f"cat /proc/{pid}/stat"))
    sleep(idle)
    result["idle_wakeups"] = wakeups(woken, switches(device.shell(threads, check=False)))
    result["idle_cpu_ms"] = cpu_ms(device.shell(f"cat /proc/{pid}/stat")) - busy
    path = device.shell(f"pm path {package}").splitlines()[0].removeprefix("package:")
    result["apk_bytes"] = int(device.shell(f"stat -c %s '{path}'"))
    return result


def run(device, packages, rounds, keys, idle, say, sleep=time.sleep, wait=0, field=FIELD, dark=False):
    methods = {package: input_method(device, package) for package in packages}
    if "mDreamingLockscreen=true" in device.shell("dumpsys window | grep mDreamingLockscreen", check=False):
        raise MeasureError(_("the screen is locked; unlock it and start again"))
    previous = device.shell("settings get secure default_input_method").strip()
    if previous.split("/")[0] in packages:
        # it would be "set again" at the end, and the user would go on typing into a copy that records
        raise MeasureError(_("the keyboard in use is one of the measured copies; set your own first: adb shell ime set <yours>"))
    enabled = device.shell("ime list -s").split()
    awake = device.shell("settings get global stay_on_while_plugged_in").strip()
    # the taps are counted on the upright screen: a phone that turns would send them elsewhere
    turning = {name: device.shell(f"settings get system {name}").strip() for name in ("accelerometer_rotation", "user_rotation")}
    results = {package: [] for package in packages}
    try:
        device.shell("svc power stayon true")
        for name in turning:
            device.shell(f"settings put system {name} 0")
        for round_number in range(rounds):
            # in turns, and the other one first in every second round: warmth and load hit both alike
            for package in packages if round_number % 2 == 0 else packages[::-1]:
                say(_("Round {n} of {total}: {package} ...").format(n=round_number + 1, total=rounds, package=package))
                results[package].append(measure(device, package, methods[package], keys, idle, sleep,
                                                wait, field, dark))
    finally:
        if dark:
            device.shell(PANEL_OFF, check=False)
        device.shell(f"ime set {previous}", check=False)
        for method in methods.values():
            if method not in enabled:
                device.shell(f"ime disable {method}", check=False)
        device.shell(f"settings put global stay_on_while_plugged_in {awake if awake.isdigit() else 0}", check=False)
        for name, value in turning.items():
            if value.isdigit():
                device.shell(f"settings put system {name} {value}", check=False)
        if device.shell("settings get secure default_input_method", check=False).strip() == previous:
            say(_("Keyboard before the measurement is set again: {method}").format(method=previous))
        else:
            say(_("The keyboard of before is not set again. Set it with: adb shell ime set {method}").format(method=previous))
    return results


ROWS = (("shown_ms", "Test field until keyboard shown (ms, coarse)"), ("p50", "Frame time, median (ms)"),
        ("p95", "Frame time, 95 percent (ms)"), ("frames", "Frames drawn"), ("janky", "Janky frames"),
        ("cpu_ms_per_1000_keys", "CPU time per 1000 taps (ms)"), ("memory_before_kb", "Memory before the taps (PSS, kB)"), ("memory_kb", "Memory after the taps (PSS, kB)"),
        ("wait_cpu_ms", "CPU time while shown after the taps (ms)"), ("idle_wakeups", "Wakeups while hidden"), ("idle_cpu_ms", "CPU time while hidden (ms)"),
        ("apk_bytes", "App size (bytes)"))


def table(results, keys, idle, wait=0):
    """Markdown: median and spread of each number, per app"""
    packages = list(results)
    lines = [_("Median (lowest to highest), {rounds} rounds, {keys} taps, {idle} s hidden.").format(
        rounds=len(results[packages[0]]), keys=keys, idle=idle), "",
        "| " + " | ".join([_("Number")] + packages) + " |", "|---" * (len(packages) + 1) + "|"]
    for name, label in ROWS:
        if name == "wait_cpu_ms" and not wait:
            continue
        cells = []
        for package in packages:
            values = [r[name] for r in results[package] if r.get(name) is not None]
            cells.append(f"{int(statistics.median(values))} ({min(values)}-{max(values)})" if values else "-")
        lines.append("| " + " | ".join([_(label)] + cells) + " |")
    return "\n".join(lines) + "\n"


def parse(argv):
    parser = argparse.ArgumentParser(prog=PROG, add_help=False, usage="tools/audit/measure.py [options]")
    parser.add_argument("-s", "--serial", help=_("device as adb names it; needed with several"))
    parser.add_argument("--cadmus", default=CADMUS, metavar="PACKAGE", help=_("first app (default {value})").format(value=CADMUS))
    parser.add_argument("--heliboard", default=HELIBOARD, metavar="PACKAGE", help=_("second app (default {value})").format(value=HELIBOARD))
    parser.add_argument("--rounds", type=int, default=5, metavar="N", help=_("rounds per app (default 5)"))
    parser.add_argument("--keys", type=int, default=300, metavar="N", help=_("taps per round (default 300)"))
    parser.add_argument("--idle", type=int, default=60, metavar="SECONDS", help=_("time hidden per round (default 60)"))
    parser.add_argument("--wait", type=int, default=0, metavar="SECONDS",
                        help=_("time shown after the taps before hiding (default 0)"))
    parser.add_argument("--suggestions", action="store_true",
                        help=_("type into the audit build's own field, which asks for suggestions"))
    parser.add_argument("--dark", action="store_true", help=_("switch the panel off while nothing is tapped"))
    parser.add_argument("-o", "--output", type=Path, metavar="FILE", help=_("also save the result as Markdown"))
    parser.add_argument("-n", "--dry-run", action="store_true", help=_("show what would happen, change nothing"))
    parser.add_argument("-y", "--yes", action="store_true", help=_("start without asking"))
    parser.add_argument("--lang", choices=("de", "en"), help=_("language of the output"))
    parser.add_argument("-h", "--help", action="help", help=_("show this help"))
    parser._optionals.title = _("options")
    parser.description = _("Measure Cadmus and HeliBoard 4.2 on a phone or emulator, in turns with the same taps: "
                           "time to show, frames, CPU, memory, wakeups and size.")
    parser.epilog = _("Examples:\n  See the plan:\n    {prog} -n\n  Measure and keep the result:\n    {prog} -o audit.md\n"
                      "  A quick look on one of two devices:\n    {prog} -s emulator-5554 --rounds 1").format(prog="tools/audit/measure.py")
    parser.formatter_class = argparse.RawDescriptionHelpFormatter
    parser.error = lambda message: parser.exit(2, f"{PROG}: {_('error')}: {message}\n")
    args = parser.parse_args(argv)
    if args.rounds < 1 or args.keys < 1 or args.idle < 0 or args.wait < 0:
        parser.error(_("--rounds and --keys need at least 1, --idle and --wait at least 0"))
    return args


def main(argv=None):
    argv = sys.argv[1:] if argv is None else argv
    chosen = [a.split("=", 1)[1] for a in argv if a.startswith("--lang=")] + \
             [argv[i + 1] for i, a in enumerate(argv[:-1]) if a == "--lang"]
    set_language(chosen[-1] if chosen else None)
    args = parse(argv)
    packages = [args.cadmus, args.heliboard]
    say = lambda text: print(text, file=sys.stderr, flush=True)
    field, where = FIELD, _("the search of the system settings")
    if args.suggestions:
        field, where = OWN_FIELD.format(package=args.cadmus), _("the text field of the audit build")
    plan = _("Switches the keyboard of the device to {apps} in turns for {rounds} rounds, types into {field} "
             "and sets the keyboard of before again.").format(apps=", ".join(packages), rounds=args.rounds, field=where)
    if args.dry_run:
        print(plan)
        return 0
    say(plan)
    if not args.yes:
        if not sys.stdin.isatty():
            say(f"{PROG}: {_('error')}: {_('no terminal to ask on; start with --yes')}")
            return 2
        if input(_("Start? [y/N] ")).strip().lower() not in ("y", "yes", "j", "ja"):
            say(_("Nothing changed."))
            return 0
    for number_ in (signal.SIGTERM, signal.SIGHUP):  # so that the keyboard is still set back
        signal.signal(number_, lambda n, frame: sys.exit(128 + n))
    try:
        results = run(Device(args.serial), packages, args.rounds, args.keys, args.idle, say,
                      wait=args.wait, field=field, dark=args.dark)
        text = table(results, args.keys, args.idle, args.wait)
        print(text, end="")
        if args.output:
            args.output.write_text(text, encoding="utf-8")
            say(_("Saved: {file}").format(file=args.output))
    except (MeasureError, OSError) as error:
        say(f"{PROG}: {_('error')}: {error}")
        return 1
    except KeyboardInterrupt:
        return 130
    return 0


if __name__ == "__main__":
    sys.exit(main())
