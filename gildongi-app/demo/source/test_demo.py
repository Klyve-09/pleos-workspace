"""Check the generated drive files and how follow.py maps live GPS to vehicle inputs."""
from pathlib import Path
import json
import sys
import unittest
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from generate import build_samples  # noqa: E402
from follow import GpsFix, Tracker, load_samples, load_voice_scenes, parse_fix, target_for  # noqa: E402


def gear_speed(target):
    return target.gear, target.speed


def fix(sample, time, fresh=True):
    # dumpsys reports six decimals; matching must survive that rounding.
    return GpsFix(round(sample.latitude, 6), round(sample.longitude, 6), float(time), fresh)


class DriveFilesTest(unittest.TestCase):
    def test_checked_in_files_match_the_generator(self):
        _, generated = build_samples()
        samples = load_samples()
        self.assertEqual(len(generated), len(samples))
        for actual, expected in zip(samples, generated):
            self.assertEqual(expected["coordinate"], (actual.longitude, actual.latitude))
            self.assertEqual(expected["gear"], actual.gear)
            self.assertEqual(expected["speed_kph"], actual.speed)
            self.assertEqual(expected["range_m"], actual.range_m)
            if actual.phase.startswith("traffic_queue") or actual.phase.endswith("_wait"):
                self.assertEqual(("Drive", 0), (actual.gear, actual.speed))


class VoiceScenesTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.samples = load_samples()

    def test_each_situation_has_a_new_driving_input_and_restores_the_base_after_its_window(self):
        for situation in ("commute", "travel"):
            scenes = load_voice_scenes(situation, self.samples)
            self.assertTrue(scenes)
            for scene in scenes:
                start, end = scene["start_seconds"], scene["end_seconds"]
                before = target_for(self.samples[start - 1], True, scenes)
                active = target_for(self.samples[start], True, scenes)
                last = target_for(self.samples[end - 1], True, scenes)
                after = target_for(self.samples[end], True, scenes)
                self.assertEqual("", before.voice_scene)
                self.assertEqual(scene["id"], active.voice_scene)
                self.assertEqual(scene["id"], last.voice_scene)
                self.assertEqual("Drive", active.gear)
                self.assertGreater(active.speed, 0)
                if situation == "commute":
                    self.assertGreater(before.battery, 20)
                    self.assertLessEqual(active.battery, 20)
                    self.assertEqual("Off", active.front_wiper)
                else:
                    self.assertGreater(active.battery, 20)
                    self.assertEqual("Off", before.front_wiper)
                    self.assertEqual("Low", active.front_wiper)
                self.assertEqual(self.samples[end].battery, after.battery)
                self.assertEqual("Off", after.front_wiper)
                self.assertEqual("", after.voice_scene)

    def test_profiles_do_not_leak_inputs_into_the_other_situation(self):
        commute = load_voice_scenes("commute", self.samples)
        travel = load_voice_scenes("travel", self.samples)
        self.assertEqual("Off", target_for(self.samples[120], True, commute).front_wiper)
        self.assertGreater(target_for(self.samples[180], True, travel).battery, 20)

    def test_reset_to_departure_clears_scene_inputs_even_after_pausing_in_a_scene(self):
        for situation in ("commute", "travel"):
            scenes = load_voice_scenes(situation, self.samples)
            tracker = Tracker(self.samples)
            start = scenes[0]["start_seconds"]
            tracker.update(fix(self.samples[start], 100))
            paused = target_for(self.samples[tracker.index], False, scenes)
            self.assertEqual(("Drive", 0), gear_speed(paused))
            self.assertTrue(paused.voice_scene)
            tracker.update(fix(self.samples[0], 200))
            reset = target_for(self.samples[tracker.index], False, scenes)
            self.assertEqual(("Park", 0), gear_speed(reset))
            self.assertEqual(62, reset.battery)
            self.assertEqual("Off", reset.front_wiper)
            self.assertEqual("", reset.voice_scene)

    def test_invalid_or_parked_scene_is_rejected_before_connecting_to_an_emulator(self):
        valid = load_voice_scenes("commute", self.samples)[0]
        for change in ({"battery_percent": 101}, {"front_wiper": "Broken"},
                       {"start_seconds": 480, "end_seconds": 500},
                       {"start_seconds": -1}, {"end_seconds": 4000}):
            source = {"voice_scenes": {"commute": [{**valid, **change}]}}
            with patch("follow.SCENARIO", Mock(read_text=lambda: json.dumps(source))):
                with self.assertRaises(ValueError):
                    load_voice_scenes("commute", self.samples)


class TrackerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.samples = load_samples()

    def play(self, tracker, start, end, rate=1, clock=1000.0):
        """Feed fixes like Extended Controls: one GPX point per 1/rate seconds."""
        index = start
        for index in range(start, end):
            tracker.update(fix(self.samples[index], clock + (index - start) / rate))
        return tracker.index

    def test_waiting_before_play_keeps_park(self):
        tracker = Tracker(self.samples)
        # The emulator repeats the start fix every second while nobody presses Play.
        for second in range(240):
            tracker.update(fix(self.samples[0], 500 + second))
        self.assertEqual(0, tracker.index)
        self.assertTrue(tracker.stalled)
        self.assertEqual(("Park", 0), gear_speed(target_for(self.samples[0], not tracker.stalled)))

    def test_departure_holds_park_until_the_gps_moves(self):
        tracker = Tracker(self.samples)
        self.play(tracker, 0, 52)
        self.assertEqual("Park", self.samples[tracker.index].gear)
        moving = self.samples[self.play(tracker, 52, 120, clock=1052)]
        self.assertEqual("urban_drive", moving.phase)
        self.assertFalse(tracker.stalled)
        self.assertGreater(target_for(moving, True).speed, 0)

    def test_moving_point_is_found_by_position(self):
        tracker = Tracker(self.samples)
        self.assertEqual(300, tracker.update(fix(self.samples[300], 10)))

    def test_stop_reached_by_driving_turns_from_park_into_drive_zero(self):
        tracker = Tracker(self.samples)
        self.play(tracker, 1600, 1660)
        self.assertEqual(("coffee_break", "Park"),
                         (self.samples[tracker.index].phase, self.samples[tracker.index].gear))
        # The emulator keeps sending the stop position; five minutes later it is the D/0 wait.
        self.play(tracker, 1660, 1955, clock=1060)
        sample = self.samples[tracker.index]
        self.assertEqual(("coffee_depart_wait", "Drive"), (sample.phase, sample.gear))
        self.assertEqual(0, target_for(sample, not tracker.stalled).speed)
        self.assertGreater(self.samples[self.play(tracker, 1955, 1990, clock=1355)].speed, 0)

    def test_paused_route_at_a_moving_point_is_drive_zero(self):
        tracker = Tracker(self.samples)
        self.play(tracker, 290, 301)
        self.assertFalse(tracker.stalled)
        for second in range(5):
            tracker.update(fix(self.samples[300], 1011 + second))
        self.assertTrue(tracker.stalled)
        self.assertEqual(("Drive", 0), gear_speed(target_for(self.samples[tracker.index], False)))

    def test_reset_to_start_returns_to_park_and_waits(self):
        tracker = Tracker(self.samples)
        self.play(tracker, 1190, 1201)
        tracker.update(fix(self.samples[0], 2000))
        for second in range(120):
            tracker.update(fix(self.samples[0], 2001 + second))
        self.assertEqual(0, tracker.index)
        self.assertTrue(tracker.holding)

    def test_faster_playback_uses_the_rate_inside_stops(self):
        tracker = Tracker(self.samples, rate=4)
        self.play(tracker, 1600, 1955, rate=4)
        self.assertEqual("coffee_depart_wait", self.samples[tracker.index].phase)

    def test_off_route_keeps_the_last_second(self):
        tracker = Tracker(self.samples)
        tracker.update(fix(self.samples[300], 0))
        tracker.update(GpsFix(37.0, 127.0, 1.0, True))
        self.assertTrue(tracker.off_route)
        self.assertEqual(300, tracker.index)


class ParseFixTest(unittest.TestCase):
    REPORT = """Location Manager State:
  Location Providers:
    gps provider:
      user 0:
        last location=null
      user 10:
        last location=Location[gps 37.682463,126.769983 hAcc=5.0 et=+38m7s971ms alt=0.0 vel=0.0]
    network provider:
2289.00 3385.15"""

    def test_reads_the_current_user_and_freshness(self):
        parsed = parse_fix(self.REPORT, "10")
        self.assertEqual((37.682463, 126.769983), (parsed.latitude, parsed.longitude))
        self.assertAlmostEqual(2287.971, parsed.time)
        self.assertTrue(parsed.fresh)
        self.assertIsNone(parse_fix(self.REPORT, "0"))
        stale = self.REPORT.replace("2289.00", "2300.00")
        self.assertFalse(parse_fix(stale, "10").fresh)


if __name__ == "__main__":
    unittest.main()
