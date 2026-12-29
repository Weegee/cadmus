#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
import contextlib
import io
import re
import unittest

import measure

STAT = "1234 (de.wg.cadmus audit) S " + " ".join(["0"] * 10) + " 250 50 0 0"


class FakeDevice:
    """answers like a phone; fails on the command named in broken"""

    def __init__(self, broken=None):
        self.broken = broken
        self.commands = []

    def shell(self, command, check=True):
        self.commands.append(command)
        if self.broken and command.startswith(self.broken):
            raise measure.MeasureError("broken")
        if command == "ime list -a -s":
            return "a.one/.Ime\nb.two/.Ime\nold.board/.Ime\n"
        if command == "ime list -s":
            return "old.board/.Ime\n"
        if command.startswith("settings get secure"):
            return "old.board/.Ime\n"
        if command.startswith("settings get system accelerometer_rotation"):
            return "1\n"
        if command.startswith("settings get system"):
            return "0\n"
        if command.startswith("settings get global"):
            return "7\n"
        if command.startswith("dumpsys input_method"):
            return "  mInputShown=true\n"
        if command.startswith("dumpsys window InputMethod"):
            return "  touchable region=SkRegion((0,1500,1008,2244))\n"
        if command.startswith("wm size"):
            return "Physical size: 1008x2244\n"
        if command.startswith("pidof"):
            return "1234\n"
        if command.endswith("/stat"):
            return STAT
        if command.startswith("pm path"):
            return "package:/data/app/x/base.apk\n"
        if command.startswith("stat -c"):
            return "1000\n"
        return ""


class ReadingTest(unittest.TestCase):
    def test_frames_and_memory(self):
        text = "Total frames rendered: 120\nJanky frames: 3 (2.5%)\n50th percentile: 7ms\n95th percentile: 19ms\n"
        self.assertEqual(measure.frames(text), {"frames": 120, "janky": 3, "p50": 7, "p95": 19})
        self.assertEqual(measure.memory_kb("           TOTAL PSS:    51234   TOTAL RSS:  9\n"), 51234)

    def test_cpu_and_wakeups(self):
        self.assertEqual(measure.cpu_ms(STAT), 3000)
        before = measure.switches("Pid:\t7\nvoluntary_ctxt_switches:\t4\nnonvoluntary_ctxt_switches:\t9\n"
                                  "Pid:\t8\nTracerPid:\t0\nvoluntary_ctxt_switches:\t100\n")
        self.assertEqual(before, {"7": 4, "8": 100})
        # thread 8 ended and 9 began: the sum of all would be negative
        self.assertEqual(measure.wakeups(before, {"7": 6, "9": 3}), 5)

    def test_same_taps_inside_the_keyboard(self):
        spots = measure.taps(60, 1008, 2244, 1500)
        self.assertEqual(spots, measure.taps(60, 1008, 2244, 1500))
        self.assertTrue(all(0 < x < 1008 and 1500 < y < 2244 for x, y in spots))


class RunTest(unittest.TestCase):
    def run_with(self, device):
        return measure.run(device, ["a.one", "b.two"], 2, 6, 0, lambda text: None, sleep=lambda s: None)

    def test_wait_in_the_dark_ends_dark(self):
        device = FakeDevice()
        results = measure.run(device, ["a.one", "b.two"], 1, 6, 0, lambda text: None, sleep=lambda s: None,
                              wait=30, dark=True)
        self.assertEqual(results["a.one"][0]["wait_cpu_ms"], 0)
        self.assertIn("after the taps (ms)", measure.table(results, 6, 0, 30))
        self.assertNotIn("after the taps (ms)", measure.table(results, 6, 0))
        panel = [c for c in device.commands if c.startswith("cmd display")]
        self.assertEqual(panel[:2], [measure.PANEL_ON, measure.PANEL_OFF])
        self.assertEqual(panel[-1], measure.PANEL_OFF)
        # nothing is tapped while the panel is off
        lit = False
        for command in device.commands:
            lit = {measure.PANEL_ON: True, measure.PANEL_OFF: False}.get(command, lit)
            if command.startswith("input tap"):
                self.assertTrue(lit)

    def test_keyboard_of_before_is_set_again(self):
        for broken in (None, "pidof"):
            device = FakeDevice(broken)
            if broken:
                with self.assertRaises(measure.MeasureError):
                    self.run_with(device)
            else:
                results = self.run_with(device)
                self.assertEqual(len(results["a.one"]), 2)
                self.assertIn("1000 (1000-1000)", measure.table(results, 6, 0))
            after = device.commands[-7:]
            self.assertEqual(after, ["ime set old.board/.Ime", "ime disable a.one/.Ime", "ime disable b.two/.Ime",
                                     "settings put global stay_on_while_plugged_in 7",
                                     "settings put system accelerometer_rotation 1",
                                     "settings put system user_rotation 0",
                                     "settings get secure default_input_method"])

    def test_refuses_while_an_introduction_covers_the_screen(self):
        class Covered(FakeDevice):
            def shell(self, command, check=True):
                if command.startswith("dumpsys window InputMethod"):
                    self.commands.append(command)
                    return "  touchable region=SkRegion((0,151,1008,2344))\n"
                return super().shell(command, check)

        device = Covered()
        with self.assertRaises(measure.MeasureError):
            measure.run(device, ["a.one", "b.two"], 1, 6, 0, lambda text: None, lambda seconds: None)
        self.assertFalse([c for c in device.commands if c.startswith("input tap")])
        self.assertIn("ime set old.board/.Ime", device.commands)

    def test_screen_stays_upright_and_turns_again_afterwards(self):
        device = FakeDevice()
        measure.run(device, ["a.one"], 1, 6, 0, lambda text: None, lambda seconds: None)
        commands = device.commands
        first_tap = next(i for i, c in enumerate(commands) if c.startswith("input tap"))
        self.assertIn("settings put system accelerometer_rotation 0", commands[:first_tap])
        self.assertIn("settings put system accelerometer_rotation 1", commands[first_tap:])

    def test_many_taps_go_in_parts(self):
        device = FakeDevice()
        measure.measure(device, "a.one", "a.one/.Ime", 450, 0, sleep=lambda s: None)
        sent = [c.count("input tap") for c in device.commands if c.startswith("input tap")]
        self.assertEqual(sent, [200, 200, 50])

    def test_refuses_while_a_copy_is_in_use(self):
        device = FakeDevice()
        with self.assertRaises(measure.MeasureError):
            measure.run(device, ["old.board", "a.one"], 1, 6, 0, print)
        self.assertFalse([c for c in device.commands if c.startswith(("ime set", "ime enable", "am ", "svc "))])

    def test_missing_app_changes_nothing(self):
        device = FakeDevice()
        with self.assertRaises(measure.MeasureError):
            measure.run(device, ["c.none"], 1, 6, 0, print)
        self.assertEqual(device.commands, ["ime list -a -s"])


class CommandTest(unittest.TestCase):
    def test_dry_run_and_no_terminal(self):
        with contextlib.redirect_stdout(io.StringIO()) as out, contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(measure.main(["-n", "--lang", "en"]), 0)
            self.assertEqual(measure.main(["--lang", "en"]), 2)
        self.assertIn("types into the search", out.getvalue())

    def test_german_has_every_text(self):
        measure.set_language("de")
        source = (measure.HERE / "measure.py").read_text(encoding="utf-8")
        texts = []
        for call in re.findall(r'\b_\(((?:\s*"(?:[^"\\]|\\.)*")+)\s*\)', source):
            texts.append("".join(re.findall(r'"((?:[^"\\]|\\.)*)"', call)).encode().decode("unicode_escape"))
        missing = [t for t in texts + [label for _, label in measure.ROWS] if t not in measure._catalog]
        measure.set_language("en")
        self.assertEqual(missing, [])


if __name__ == "__main__":
    unittest.main()
