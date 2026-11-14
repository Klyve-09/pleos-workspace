"""Verify a copied demo works without the workspace or a live emulator."""
import argparse
import copy
import io
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import follow  # noqa: E402


class StandaloneTest(unittest.TestCase):
    def test_copied_demo_checks_both_situations_from_an_unrelated_directory(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            demo = root / "bundle/demo"
            shutil.copytree(follow.HERE, demo, ignore=shutil.ignore_patterns("logs", "__pycache__"))
            working = root / "unrelated"
            working.mkdir()
            for situation in ("commute", "travel"):
                result = subprocess.run(
                    [sys.executable, "-I", "-B", str(demo / "follow.py"),
                     "--situation", situation, "--rate", "4", "--check"],
                    cwd=working, text=True, capture_output=True, timeout=20,
                    env={**os.environ, "PATH": "", "ANDROID_HOME": "", "ANDROID_SDK_ROOT": ""},
                )
                self.assertEqual(0, result.returncode, result.stderr)
                data = json.loads(result.stdout)
                self.assertEqual((3001, situation, 4),
                                 (data["samples"], data["situation"], data["playback_rate"]))
                self.assertEqual(25, len(data["feed_windows"]))
            self.assertFalse((root / "scripts").exists())
            self.assertFalse((demo / "logs").exists())

    def test_adb_can_be_resolved_from_sdk_without_path_or_environment_script(self):
        with tempfile.TemporaryDirectory() as directory:
            sdk = Path(directory)
            adb = sdk / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")
            adb.parent.mkdir()
            adb.write_text("#!/bin/sh\n")
            adb.chmod(0o755)
            with patch.dict(os.environ, {"ANDROID_HOME": "", "ANDROID_SDK_ROOT": str(sdk)}), \
                    patch("follow.shutil.which", return_value=None):
                self.assertEqual(str(adb), follow.find_adb())

    def test_explicit_missing_adb_does_not_silently_choose_another_device_tool(self):
        with patch("follow.shutil.which", return_value=None):
            with self.assertRaisesRegex(FileNotFoundError, "missing-adb"):
                follow.find_adb("missing-adb")

    def test_default_logs_stay_with_the_demo(self):
        with patch.object(sys, "argv", ["follow.py"]), \
                patch("follow.find_adb", return_value="adb"), \
                patch("follow.signal.signal"), patch("follow.Follower") as follower:
            follower.return_value.run.return_value = 0
            self.assertEqual(0, follow.main())
            args = follower.call_args.args[0]
            self.assertEqual(follow.HERE / "logs", args.output.parent)

    def test_gpx_rejects_missing_timezones_reversed_time_and_invalid_coordinates(self):
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "invalid.gpx"
            cases = [
                ("37", "2026-11-14T00:00:00", "2026-11-14T00:00:01", "timezone"),
                ("37", "2026-11-14T00:00:01Z", "2026-11-14T00:00:00Z", "increase"),
                ("91", "2026-11-14T00:00:00Z", "2026-11-14T00:00:01Z", "WGS84"),
                ("nan", "2026-11-14T00:00:00Z", "2026-11-14T00:00:01Z", "finite"),
            ]
            for latitude, first, second, error in cases:
                with self.subTest(error=error):
                    path.write_text(
                        '<gpx xmlns="http://www.topografix.com/GPX/1/1"><trk><trkseg>'
                        f'<trkpt lat="{latitude}" lon="127"><time>{first}</time></trkpt>'
                        f'<trkpt lat="37" lon="127"><time>{second}</time></trkpt>'
                        '</trkseg></trk></gpx>'
                    )
                    with self.assertRaisesRegex(ValueError, error):
                        follow.read_track(path)


class LifecycleTest(unittest.TestCase):
    ORIGINAL = {
        "browser": {"active": False}, "gear": {"actual": {"value": "Drive"}},
        "odometer": {"remaining_range_m": 123000},
        "ev_battery": {"state_of_charge": 77},
        "body": {"wipers": {"front": {"mode": "High"}}}, "controls": {"speed_kph": 12},
    }

    def run_follower(self, directory, failure=False, publish_failure=False):
        args = argparse.Namespace(adb="adb", serial="emulator-5554", console_port=8088,
                                  monitor_port=8089, no_monitor=False, output=Path(directory) / "run",
                                  rate=4, situation="commute")
        samples = follow.load_samples()
        follower = follow.Follower(args, samples, follow.load_voice_scenes("commute", samples))

        def adb(*parts):
            if parts == ("forward", "--list"):
                return ""
            if parts == ("shell", "am", "get-current-user"):
                return "10"
            if parts[0] == "shell":
                if failure:
                    raise RuntimeError("GPS connection lost")
                raise KeyboardInterrupt()
            return ""

        publish_failed = False

        def console(path, method="GET"):
            nonlocal publish_failed
            if publish_failure and not publish_failed and path == "/vehicle/controls?speed=0":
                publish_failed = True
                raise RuntimeError("Console input rejected")
            return copy.deepcopy(self.ORIGINAL) if path == "/vehicle/state" else {}

        with patch.object(follower, "adb", side_effect=adb) as adb_calls, \
                patch.object(follower, "console", side_effect=console) as console_calls, \
                patch("follow.demo_console") as monitor, \
                patch("sys.stdout", new_callable=io.StringIO), patch("sys.stderr", new_callable=io.StringIO):
            code = follower.run()
            monitor.assert_called_once_with(8088, 8089)
            monitor.return_value.shutdown.assert_called_once()
            monitor.return_value.server_close.assert_called_once()
        calls = console_calls.call_args_list
        for path in ("/vehicle/gear?gear=Drive", "/vehicle/controls?speed=12",
                     "/vehicle/odometer?remaining_range_m=123000",
                     "/vehicle/ev-battery?field=soc&value=77", "/vehicle/body?front_wiper=High"):
            self.assertTrue(any(call.args == (path, "PUT") for call in calls), path)
        self.assertTrue(any(call.args == (follower.session_path + "&closing=1", "POST") for call in calls))
        adb_calls.assert_any_call("forward", "--remove", "tcp:8088")
        result = json.loads((args.output / "result.json").read_text())
        self.assertTrue(result["vehicle_restored"])
        return code, result

    def test_interrupt_restores_vehicle_session_forwarding_and_monitor(self):
        with tempfile.TemporaryDirectory() as directory:
            code, result = self.run_follower(directory)
            self.assertEqual(0, code)
            self.assertNotIn("error", result)

    def test_adb_failure_still_restores_and_reports_failure(self):
        with tempfile.TemporaryDirectory() as directory:
            code, result = self.run_follower(directory, failure=True)
            self.assertEqual(1, code)
            self.assertEqual("GPS connection lost", result["error"])

    def test_publisher_failure_is_not_reported_as_a_successful_stop(self):
        with tempfile.TemporaryDirectory() as directory:
            code, result = self.run_follower(directory, publish_failure=True)
            self.assertEqual(1, code)
            self.assertIn("Console input rejected", result["error"])


if __name__ == "__main__":
    unittest.main()
