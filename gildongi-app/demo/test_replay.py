"""Check recording cadence against the actual generated GPS and vehicle inputs."""
import unittest

from generate import build_samples, read_scenario
from replay import feed_request_offsets, load_samples, playback_schedule


class RecordingScheduleTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.scenario = read_scenario()
        cls.samples = load_samples(cls.scenario)

    def test_recording_has_one_request_per_minute_with_time_to_read(self):
        _, schedule = playback_schedule(self.scenario, self.samples, recording=True)
        offsets = feed_request_offsets(schedule, 60)
        self.assertEqual({5, 65, 125, 185, 245, 305}, offsets)
        self.assertEqual(360, schedule[-1][0])
        for offset in offsets:
            # Five seconds for new inputs, then at least forty seconds for lookup/card viewing.
            for _, sample in schedule[offset - 5:offset + 40]:
                self.assertTrue(sample.feed)
                self.assertEqual("Park", sample.gear)
                self.assertEqual(0, sample.speed)

    def test_excerpt_started_inside_a_stop_still_waits_for_fresh_inputs(self):
        _, schedule = playback_schedule(self.scenario, self.samples, start=1910, duration=70)
        self.assertEqual({5}, feed_request_offsets(schedule, 60))
        self.assertEqual(1915, schedule[5][1].elapsed)

    def test_faster_requests_keep_real_time_spacing_and_never_use_drive(self):
        _, schedule = playback_schedule(self.scenario, self.samples, recording=True)
        offsets = sorted(feed_request_offsets(schedule, 30))
        self.assertTrue(all(b - a >= 30 for a, b in zip(offsets, offsets[1:])))
        self.assertTrue(all(schedule[offset][1].feed for offset in offsets))
        self.assertEqual(12, len(offsets))

    def test_checked_in_inputs_match_the_generator_and_keep_drive_zero_restricted(self):
        _, generated = build_samples()
        for actual, expected in zip(self.samples, generated):
            self.assertEqual(expected["speed_kph"], actual.speed)
            self.assertEqual(expected["coordinate"], (actual.fix.longitude, actual.fix.latitude))
            self.assertEqual(expected["battery_percent"], actual.battery)
            self.assertEqual(expected["range_m"], actual.range_m)
            if actual.phase.startswith("traffic_queue"):
                self.assertEqual("Drive", actual.gear)
                self.assertEqual(0, actual.speed)
                self.assertFalse(actual.feed)


if __name__ == "__main__":
    unittest.main()
