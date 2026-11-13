#!/usr/bin/env python3
"""Replay the same GPS/vehicle inputs with travel or commute context on a Pleos emulator."""
import argparse
import csv
from dataclasses import dataclass, replace
import importlib.util
import json
import math
import os
from pathlib import Path
import re
import shlex
import signal
import sys
import threading
import time

from generate import distance_m, read_scenario

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
spec = importlib.util.spec_from_file_location("gildongi_route_replay", ROOT / "scripts/replay-gildongi-route.py")
route_replay = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = route_replay
spec.loader.exec_module(route_replay)


@dataclass(frozen=True)
class Sample:
    elapsed: int
    phase: str
    gear: str
    speed: float
    battery: float
    range_m: int
    feed: bool
    fix: route_replay.Fix


def load_samples(scenario):
    fixes = route_replay.read_track(HERE / "ilsan-seoul-50min.gpx")
    with (HERE / "vehicle.csv").open() as handle:
        rows = list(csv.DictReader(handle))
    if len(rows) != len(fixes) or len(rows) != scenario["duration_seconds"] + 1:
        raise ValueError("GPX and vehicle.csv must contain the same 3001 samples")
    samples = []
    for index, (row, fix) in enumerate(zip(rows, fixes)):
        phase = next(p for p in scenario["phases"]
                     if p["start_seconds"] <= index < p["end_seconds"] or
                     index == p["end_seconds"] == scenario["duration_seconds"])
        sample = Sample(int(row["elapsed_s"]), row["phase"], row["gear"], float(row["speed_kph"]),
                        float(row["battery_percent"]), int(row["range_m"]), row["feed_window"] == "1", fix)
        if sample.elapsed != index or fix.elapsed != index or sample.phase != phase["id"]:
            raise ValueError(f"Mismatched time/phase at sample {index}")
        if sample.gear != phase["gear"] or sample.feed != phase["feed_window"]:
            raise ValueError(f"Mismatched gear/feed window at sample {index}")
        if not all(math.isfinite(v) for v in (sample.speed, sample.battery, sample.range_m)) or not (
            0 <= sample.speed <= 240 and 0 <= sample.battery <= 100 and sample.range_m >= 0
        ):
            raise ValueError(f"Invalid vehicle values at sample {index}")
        after = fixes[min(index + 1, len(fixes) - 1)]
        speed = distance_m((fix.longitude, fix.latitude), (after.longitude, after.latitude)) * 3.6
        if abs(speed - sample.speed) > 0.01:
            raise ValueError(f"GPS/vehicle speed mismatch at sample {index}")
        if (sample.gear == "Park" or sample.feed) and sample.speed != 0:
            raise ValueError(f"A parked/feed sample moves at {index}")
        samples.append(sample)
    return samples


def playback_schedule(scenario, samples, *, recording=False, start=0, duration=None):
    end = min(scenario["duration_seconds"], start + (duration or scenario["duration_seconds"]))
    excerpts = scenario["recording_excerpts"] if recording else [(start, end)]
    selected = [sample for first, last in excerpts for sample in samples[first:last]]
    selected.append(samples[excerpts[-1][1]])
    return excerpts, list(enumerate(selected))


def feed_request_offsets(schedule, interval):
    """Wait for fresh parked inputs after every cut; space requests by recording wall time."""
    previous = None
    parked_since = None
    requested_at = None
    offsets = set()
    for offset, sample in schedule:
        if not sample.feed:
            parked_since = None
        elif previous is None or not previous.feed or sample.elapsed != previous.elapsed + 1:
            parked_since = offset
        if (parked_since is not None and offset >= parked_since + 5 and
                (requested_at is None or offset - requested_at >= interval)):
            offsets.add(offset)
            requested_at = offset
        previous = sample
    return offsets


def describe(scenario, samples, interval=60):
    distance = sum(distance_m((a.fix.longitude, a.fix.latitude), (b.fix.longitude, b.fix.latitude))
                   for a, b in zip(samples, samples[1:]))
    _, schedule = playback_schedule(scenario, samples, recording=True)
    requests = feed_request_offsets(schedule, interval)
    return {"name": scenario["name"], "samples": len(samples), "duration_seconds": samples[-1].elapsed,
            "distance_km": round(distance / 1000, 3), "max_speed_kph": max(s.speed for s in samples),
            "feed_windows": [{"id": p["id"], "start_seconds": p["start_seconds"],
                              "end_seconds": p["end_seconds"], "gear": p["gear"]}
                             for p in scenario["phases"] if p["feed_window"]],
            "recording": {"duration_seconds": schedule[-1][0], "feed_interval_seconds": interval,
                          "requests": [{"recording_seconds": offset, "elapsed_s": sample.elapsed,
                                        "phase": sample.phase}
                                       for offset, sample in schedule if offset in requests],
                          "max_request_gap_seconds": max(
                              (b - a for a, b in zip(sorted(requests), sorted(requests)[1:])), default=0)},
            "checks": "1 Hz GPX/CSV timestamps, displacement/speed, gear and feed windows agree"}


class DemoReplay(route_replay.Replay):
    def __init__(self, args, scenario, samples):
        super().__init__(args)
        self.scenario, self.samples = scenario, samples
        self.target = replace(samples[args.start_seconds], gear="Park", speed=0, feed=False)
        self.lock = threading.Lock()
        self.ready = threading.Event()
        self.session_path = f"/browser/session?client=gildongi-ilsan-seoul-{os.getpid()}"

    def set_target(self, sample):
        with self.lock:
            self.target = sample

    def forward_console(self):
        local = f"tcp:{self.args.console_port}"
        for line in self.adb("forward", "--list").splitlines():
            if not line.strip():
                continue
            serial, forwarded, remote = line.split()
            if forwarded == local:
                if serial != self.args.serial or remote != "tcp:8088":
                    raise RuntimeError(f"{local} is forwarded to another endpoint")
                return False
        self.adb("forward", "--no-rebind", local, "tcp:8088")
        return True

    def send_gps(self, fix, speed=0):
        # The Android emulator console expects velocity in knots, not km/h or m/s.
        result = self.adb("emu", "geo", "fix", str(fix.longitude), str(fix.latitude),
                          str(fix.altitude), "8", f"{speed / 1.852:.6f}")
        if "OK" not in result or "KO:" in result:
            raise RuntimeError("Emulator rejected GPS fix: " + result)

    def publish(self):
        previous = None
        gps_at = 0
        try:
            with (self.args.output / "observations.jsonl").open("w") as trace:
                while not self.stop.is_set():
                    with self.lock:
                        sample = self.target
                    self.console(self.session_path, "POST")
                    if previous is None or sample.gear != previous.gear:
                        self.console("/vehicle/controls?speed=0", "PUT")
                        self.console("/vehicle/gear?gear=" + sample.gear, "PUT")
                    if previous is None or sample.battery != previous.battery:
                        self.console(f"/vehicle/ev-battery?field=soc&value={sample.battery}", "PUT")
                    if previous is None or sample.range_m != previous.range_m:
                        self.console(f"/vehicle/odometer?remaining_range_m={sample.range_m}", "PUT")
                    # This Virtual Console accepts integer km/h only ("0.0" is rejected).
                    vehicle_speed = round(sample.speed)
                    self.console(f"/vehicle/controls?speed={vehicle_speed}", "PUT")
                    if time.monotonic() - gps_at >= 1 or previous != sample:
                        self.send_gps(sample.fix, vehicle_speed)
                        gps_at = time.monotonic()
                        actual = self.console("/vehicle/state")
                        if actual.get("browser", {}).get("clients", 1) > 1:
                            raise RuntimeError("Another Virtual Console client is active; run replay tools one at a time")
                        trace.write(json.dumps({"wall_time": time.time(), "elapsed_s": sample.elapsed,
                                                "phase": sample.phase, "gear": sample.gear,
                                                "speed_kph": vehicle_speed,
                                                "console_gear": (actual["gear"].get("actual") or {}).get("value"),
                                                "console_speed_kph": actual["controls"]["speed_kph"]}) + "\n")
                        trace.flush()
                    previous = sample
                    self.ready.set()
                    self.stop.wait(0.3)
        except Exception as error:
            self.fixture_errors.append(str(error))
            self.stop.set()
            self.ready.set()

    def check(self):
        if self.fixture_errors:
            raise RuntimeError("Input publisher failed: " + self.fixture_errors[0])
        if self.stop.is_set():
            raise KeyboardInterrupt

    def app_action(self, user, action, text=None):
        command = ["shell", "am", "start", "-W", "--user", user,
                   "-n", route_replay.PACKAGE + "/.MainActivity",
                   "-a", route_replay.PACKAGE + "." + action]
        if text is not None:
            command += ["--es", "situationText", shlex.quote(text)]
        response = self.adb(*command)
        if "Error:" in response or "Exception" in response:
            raise RuntimeError("App rejected demo Intent: " + response)

    def wait_for_enter(self, prompt):
        print(prompt, flush=True)
        # Keep input and signal failures responsive while the publisher holds GPS and P/0.
        import select
        while not select.select([sys.stdin], [], [], 0.3)[0]:
            self.check()
        if not sys.stdin.readline():
            raise RuntimeError("Terminal closed before playback; use --no-wait for unattended replay")
        self.check()

    def run_demo(self):
        args = self.args
        args.output.mkdir(parents=True, exist_ok=False)
        original = None
        original_fix = None
        record = None
        user = None
        journey_changed = False
        vehicle_changed = False
        forwarded = False
        monitor = None
        publisher = None
        result = {"completed": False, "context": args.context, "serial": args.serial,
                  "start_seconds": args.start_seconds, "phases": [], "feed_requests": [],
                  "validation_scope": "emulator input replay; app results require separate review"}
        try:
            forwarded = self.forward_console()
            original = self.console("/vehicle/state")
            (args.output / "console-before.json").write_text(json.dumps(original, indent=2) + "\n")
            if original.get("browser", {}).get("active"):
                raise RuntimeError("Another Virtual Console client is active; close other console/replay sessions first")
            location = self.adb("shell", "dumpsys", "location")
            match = re.search(r"last location=Location\[gps ([-\d.]+),([-\d.]+)([^\n]*)", location)
            if match:
                altitude = re.search(r"\balt=([-\d.]+)", match[3])
                velocity = re.search(r"\bvel=([\d.eE+-]+)", match[3])
                original_fix = (route_replay.Fix(float(match[1]), float(match[2]),
                                                float(altitude[1]) if altitude else 0, 0),
                                float(velocity[1]) * 3.6 if velocity else 0)
            if not args.no_monitor:
                monitor = route_replay.demo_console(args.console_port, args.monitor_port)
                threading.Thread(target=monitor.serve_forever, daemon=True).start()
                print(f"Demo console: http://127.0.0.1:{args.monitor_port}/", flush=True)
            publisher = threading.Thread(target=self.publish, daemon=True)
            vehicle_changed = True
            publisher.start()
            if not self.ready.wait(15):
                raise RuntimeError("Input publisher did not become ready")
            self.check()
            user = self.adb("shell", "am", "get-current-user").strip()
            if not user.isdecimal():
                raise RuntimeError("Could not resolve the emulator user")
            if args.context:
                record = self.recent_journey(user)
                journey_changed = True
                self.app_action(user, "OPEN_JOURNEY_CONTEXT", self.scenario["contexts"][args.context])
                print("Context Intent sent: " + self.scenario["contexts"][args.context], flush=True)
            if args.prepare:
                print("Holding this location and P/0. Ctrl+C stops and restores inputs.", flush=True)
                deadline = None if args.duration is None else time.monotonic() + args.duration
                while deadline is None or time.monotonic() < deadline:
                    self.check()
                    self.stop.wait(0.1)
            else:
                if not args.no_wait:
                    self.wait_for_enter("P/0·GPS 유지 중. 차량/위치 권한과 서울역 안내를 준비한 뒤 Enter로 1X 재생합니다.")
                started = time.monotonic()
                excerpts, schedule = playback_schedule(
                    self.scenario, self.samples, recording=args.recording,
                    start=args.start_seconds, duration=args.duration)
                request_offsets = feed_request_offsets(schedule, args.feed_interval)
                result["excerpts"] = excerpts
                result["playback_seconds"] = schedule[-1][0]
                result["feed_interval_seconds"] = args.feed_interval
                previous_phase = None
                previous_elapsed = None
                for offset, sample in schedule:
                    target = started + offset
                    while time.monotonic() < target:
                        self.check()
                        self.stop.wait(min(0.1, max(0, target - time.monotonic())))
                    self.check()
                    if time.monotonic() - target > 2:
                        raise RuntimeError("Playback fell more than 2 seconds behind; retry without other replay tools")
                    self.set_target(sample)
                    if previous_elapsed is not None and sample.elapsed != previous_elapsed + 1:
                        print(f"  [녹화 발췌 전환] {previous_elapsed}초 → {sample.elapsed}초; 중간 주행 생략", flush=True)
                    previous_elapsed = sample.elapsed
                    phase = next(p for p in self.scenario["phases"] if p["id"] == sample.phase)
                    if sample.phase != previous_phase:
                        print(f"[{sample.elapsed // 60:02}:{sample.elapsed % 60:02}] {phase['label']}", flush=True)
                        if sample.feed:
                            contexts = [args.context] if args.context else ["travel", "commute"]
                            for context in contexts:
                                print(f"  {context}: {phase[context]}", flush=True)
                        result["phases"].append({"id": sample.phase, "elapsed_s": sample.elapsed})
                        previous_phase = sample.phase
                    if args.request_feeds and offset in request_offsets:
                        # This is a host test request, not an app event-triggered recommendation or a voice test.
                        self.app_action(user, "RECOMMEND_CURRENT_JOURNEY")
                        result["feed_requests"].append({"phase": sample.phase, "elapsed_s": sample.elapsed,
                                                        "recording_seconds": offset})
                        print("  정차 중 장소 추천 Intent 요청 (결과·보류는 앱에서 확인)", flush=True)
                # Let the publisher apply the final sample before optional arrival review and cleanup.
                self.stop.wait(0.7)
                self.check()
                result["last_elapsed_s"] = sample.elapsed
                if not args.no_wait:
                    self.set_target(replace(sample, gear="Park", speed=0, feed=False))
                    self.wait_for_enter("구간 재생 완료. P/0 유지 중이며, 화면 확인을 마치면 Enter로 입력을 복원합니다.")
            result["completed"] = True
        except KeyboardInterrupt:
            result["interrupted"] = True
        except Exception as error:
            result["error"] = str(error)
        finally:
            self.stop.set()
            if publisher is not None:
                publisher.join(timeout=30)
            restore_errors = []
            if publisher is not None and publisher.is_alive():
                restore_errors.append("Input publisher did not stop")
            if journey_changed:
                try:
                    self.restore_journey(user, record)
                    result["recent_journey_restored"] = self.recent_journey(user) == record
                    if not result["recent_journey_restored"]:
                        raise RuntimeError("Restored recent journey differs")
                except Exception as error:
                    restore_errors.append("Recent journey: " + str(error))
            if vehicle_changed:
                try:
                    self.console(self.session_path, "POST")
                    self.console("/vehicle/controls?speed=0", "PUT")
                    gear = (original["gear"].get("actual") or {}).get("value") or "Park"
                    self.console("/vehicle/gear?gear=" + gear, "PUT")
                    self.console(f"/vehicle/odometer?remaining_range_m={original['odometer']['remaining_range_m']}", "PUT")
                    self.console(f"/vehicle/ev-battery?field=soc&value={original['ev_battery']['state_of_charge']}", "PUT")
                    controls = original["controls"]
                    self.console(f"/vehicle/controls?speed={controls['speed_kph']}&accelerator={controls['accelerator_pct']}"
                                 f"&brake={controls['brake_pct']}&steering={controls['steering_deg']}", "PUT")
                    after = self.console("/vehicle/state")
                    (args.output / "console-after.json").write_text(json.dumps(after, indent=2) + "\n")
                    if (after["gear"].get("actual") or {}).get("value") != gear or any(
                        abs(after["controls"][key] - controls[key]) > 0.01
                        for key in ("speed_kph", "accelerator_pct", "brake_pct", "steering_deg")
                    ) or abs(after["ev_battery"]["state_of_charge"] - original["ev_battery"]["state_of_charge"]) > 0.01 or (
                        abs(after["odometer"]["remaining_range_m"] - original["odometer"]["remaining_range_m"]) > 0.01
                    ):
                        raise RuntimeError("Restored vehicle values differ")
                    result["vehicle_restored"] = True
                    if original_fix:
                        self.send_gps(*original_fix)
                        result["gps_restored"] = True
                    else:
                        result["gps_restored"] = False
                        result["gps_note"] = "No prior GPS fix was available; final injected coordinates remain"
                except Exception as error:
                    restore_errors.append("Vehicle/GPS inputs: " + str(error))
                finally:
                    try:
                        self.console(self.session_path + "&closing=1", "POST")
                    except Exception as error:
                        restore_errors.append("Console session: " + str(error))
            if monitor is not None:
                monitor.shutdown()
                monitor.server_close()
            if forwarded:
                try:
                    self.adb("forward", "--remove", f"tcp:{args.console_port}")
                except Exception as error:
                    restore_errors.append("Port forward: " + str(error))
            if restore_errors:
                result["restore_errors"] = restore_errors
            (args.output / "result.json").write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")
        print(json.dumps(result, ensure_ascii=False, indent=2), flush=True)
        return 1 if result.get("error") or result.get("restore_errors") else 0


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--inspect", action="store_true", help="Validate GPX/CSV without changing an emulator")
    parser.add_argument("--context", choices=("travel", "commute"), help="Send a debug context Intent; restore recent journey on exit")
    parser.add_argument("--request-feeds", action="store_true", help="Request places repeatedly in parked feed windows (first after 5 seconds)")
    parser.add_argument("--feed-interval", type=int, default=60, help="Real seconds between parked place requests (minimum 30, default 60)")
    parser.add_argument("--recording", action="store_true", help="Play six one-minute 1X excerpts, each starting with at least 45 seconds parked")
    parser.add_argument("--prepare", action="store_true", help="Hold the selected GPS position with P/0, without advancing time")
    parser.add_argument("--start-seconds", type=int, default=0, help="Start a 1X excerpt at this fixture second")
    parser.add_argument("--duration", type=int, help="Limit playback/prepare to this many real seconds")
    parser.add_argument("--no-wait", action="store_true", help="Skip the interactive preparation and final review gates")
    parser.add_argument("--serial", default="emulator-5554")
    parser.add_argument("--console-port", type=int, default=8088)
    parser.add_argument("--monitor-port", type=int, default=8089)
    parser.add_argument("--no-monitor", action="store_true", help="Do not serve the demo console")
    parser.add_argument("--output", type=Path, default=ROOT / "logs/gildongi-demo" / time.strftime("%Y%m%d-%H%M%S"))
    args = parser.parse_args()
    if not 0 <= args.start_seconds <= 3000 or args.duration is not None and args.duration <= 0:
        parser.error("Start must be 0..3000 and duration must be positive")
    if not args.serial.startswith("emulator-"):
        parser.error("Only an Android emulator may receive demo inputs")
    if not 1 <= args.console_port <= 65535 or not 1 <= args.monitor_port <= 65535 or (
        not args.no_monitor and args.console_port == args.monitor_port
    ):
        parser.error("Console/monitor ports must be valid and distinct")
    if args.request_feeds and (not args.context or args.prepare):
        parser.error("--request-feeds requires --context and a moving replay (without --prepare)")
    if args.feed_interval < 30:
        parser.error("Feed interval must be at least 30 seconds")
    if args.recording and (args.prepare or args.start_seconds != 0 or args.duration is not None):
        parser.error("--recording selects its own excerpts; do not combine it with prepare/start/duration")
    if not (args.inspect or args.prepare or args.no_wait) and not sys.stdin.isatty():
        parser.error("Use an interactive terminal or pass --no-wait")
    scenario = read_scenario()
    samples = load_samples(scenario)
    if args.inspect:
        print(json.dumps(describe(scenario, samples, args.feed_interval), ensure_ascii=False, indent=2))
        return 0
    replay = DemoReplay(args, scenario, samples)
    signal.signal(signal.SIGTERM, lambda *_: replay.stop.set())
    return replay.run_demo()


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (ValueError, OSError) as error:
        print(f"Demo error: {error}", file=sys.stderr)
        sys.exit(1)
