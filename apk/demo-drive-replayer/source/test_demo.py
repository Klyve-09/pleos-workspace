"""Check the generated drive files and how follow.py maps live GPS to vehicle inputs."""
from pathlib import Path
import json
import sys
import unittest
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from generate import build_samples  # noqa: E402
from follow import GpsFix, Tracker, feed_windows, load_samples, load_voice_scenes, parse_fix, target_for  # noqa: E402


def gear_speed(target):
    return target.gear, target.speed


def fix(sample, time, fresh=True):
    # dumpsys reports six decimals; matching must survive that rounding.
    return GpsFix(round(sample.latitude, 6), round(sample.longitude, 6), float(time), fresh)


class DriveFilesTest(unittest.TestCase):
    def test_four_times_playback_parks_every_thirty_seconds_for_fifteen_seconds(self):
        samples = load_samples()
        windows = feed_windows(samples, 4)
        self.assertEqual(list(range(0, 750, 30)),
                         [w["playback_start_seconds"] for w in windows])
        self.assertEqual([15] * 24 + [30],
                         [w["playback_duration_seconds"] for w in windows])
        self.assertEqual(("Park", 0), (samples[-1].gear, samples[-1].speed))
        for a, b in zip(samples, samples[1:]):
            if a.gear == "Park":
                self.assertEqual((a.latitude, a.longitude), (b.latitude, b.longitude))
                self.assertEqual(0, a.speed)
        self.assertLessEqual(max(s.speed for s in samples), 240)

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
        self.assertEqual("Off", target_for(self.samples[70], True, commute).front_wiper)
        self.assertGreater(target_for(self.samples[190], True, travel).battery, 20)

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
        self.play(tracker, 0, 60)
        self.assertEqual("Park", self.samples[tracker.index].gear)
        moving = self.samples[self.play(tracker, 62, 110, clock=1062)]
        self.assertEqual("drive_01", moving.phase)
        self.assertFalse(tracker.stalled)
        self.assertGreater(target_for(moving, True).speed, 0)

    def test_moving_point_is_found_by_position(self):
        tracker = Tracker(self.samples)
        self.assertEqual(210, tracker.update(fix(self.samples[210], 10)))

    def test_stop_reached_by_driving_keeps_park_for_the_feed_then_drives_again(self):
        tracker = Tracker(self.samples)
        self.play(tracker, 90, 130)
        self.assertEqual(("feed_01", "Park"),
                         (self.samples[tracker.index].phase, self.samples[tracker.index].gear))
        self.play(tracker, 130, 178, clock=1040)
        self.assertEqual("Park", self.samples[tracker.index].gear)
        sample = self.samples[self.play(tracker, 178, 200, clock=1088)]
        self.assertEqual("drive_02", sample.phase)
        self.assertGreater(target_for(sample, not tracker.stalled).speed, 0)

    def test_paused_route_at_a_moving_point_is_drive_zero(self):
        tracker = Tracker(self.samples)
        self.play(tracker, 200, 211)
        self.assertFalse(tracker.stalled)
        for second in range(5):
            tracker.update(fix(self.samples[210], 1011 + second))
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
        self.play(tracker, 90, 178, rate=4)
        self.assertEqual("feed_01", self.samples[tracker.index].phase)
        self.play(tracker, 178, 210, rate=4, clock=1022)
        self.assertEqual("drive_02", self.samples[tracker.index].phase)

    def test_four_times_playback_with_one_hertz_gps_finds_every_feed_window(self):
        tracker = Tracker(self.samples, rate=4)
        observed = []
        last_gear = None
        # Extended Controls can skip three GPX points between real one-second GPS fixes.
        for wall_second, index in enumerate(range(0, len(self.samples), 4)):
            sample = self.samples[tracker.update(fix(self.samples[index], 1000 + wall_second))]
            gear = target_for(sample, not tracker.stalled).gear
            if gear == "Park" and last_gear == "Drive":
                observed.append(wall_second)
            last_gear = gear
        self.assertEqual(24, len(observed))
        # A rounded ramp position can postpone the first parked observation by one GPS tick.
        for expected, actual in zip(range(30, 750, 30), observed):
            self.assertLessEqual(abs(actual - expected), 1)
        self.assertEqual([30] * 23, [b - a for a, b in zip(observed, observed[1:])])

    def test_pausing_longer_than_a_stop_keeps_drive_zero_until_gps_resumes(self):
        tracker = Tracker(self.samples, rate=4)
        self.play(tracker, 90, 130, rate=4)
        held = self.samples[130]
        for seconds in range(1, 40):
            tracker.update(fix(held, 1010 + seconds))
        target = target_for(self.samples[tracker.index], not tracker.stalled)
        self.assertEqual(("Drive", 0), gear_speed(target))

    def test_off_route_keeps_the_last_second(self):
        tracker = Tracker(self.samples)
        tracker.update(fix(self.samples[210], 0))
        tracker.update(GpsFix(37.0, 127.0, 1.0, True))
        self.assertTrue(tracker.off_route)
        self.assertEqual(210, tracker.index)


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
