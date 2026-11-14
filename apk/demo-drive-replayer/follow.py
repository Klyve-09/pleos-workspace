#!/usr/bin/env python3
"""Follow Extended Controls GPX playback and publish the matching gear, speed and range.

Extended Controls only moves the emulator GPS. The app decides parked/driving screens from the
vehicle gear and speed, so this tool finds the current point of ilsan-seoul-50min.gpx and sends
the same second of vehicle.csv to the Pleos Virtual Console. --situation selects a short
vehicle-signal scene from source/scenario.json so new advice can be heard while driving.
"""
import argparse
import csv
from dataclasses import dataclass
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import math
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
GPX = HERE / "ilsan-seoul-50min.gpx"
VEHICLE = HERE / "vehicle.csv"
SCENARIO = HERE / "source" / "scenario.json"

# The emulator repeats its last position about once a second even without route playback,
# so a fix older than this means the GPS itself stopped reporting.
STALE_SECONDS = 2.5
# Reported coordinates have six decimals; anything farther is off this GPX.
MATCH_METERS = 25.0
# Six-decimal rounding moves a fix by under 0.1 m; closer points are the same place.
SAME_PLACE_METERS = 0.3
# A position held this long past its GPX duration is a paused or stopped route.
STALL_SECONDS = 2.5


def find_adb(explicit=None):
    """Find Android platform-tools without a repository environment script."""
    if explicit:
        found = shutil.which(os.path.expanduser(explicit))
        if found:
            return found
        raise FileNotFoundError(f"ADB 실행 파일을 찾을 수 없습니다: {explicit}")
    found = shutil.which("adb")
    if found:
        return found
    sdk_paths = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"),
                 Path.home() / "Library/Android/sdk", Path.home() / "Android/Sdk"]
    if os.environ.get("LOCALAPPDATA"):
        sdk_paths.append(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk")
    for sdk in sdk_paths:
        if sdk:
            candidate = Path(sdk).expanduser() / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")
            if candidate.is_file() and os.access(candidate, os.X_OK):
                return str(candidate)
    raise FileNotFoundError("ADB를 찾을 수 없습니다. Android SDK platform-tools를 설치하고 --adb 경로를 지정하세요.")


@dataclass(frozen=True)
class Fix:
    latitude: float
    longitude: float
    altitude: float
    elapsed: float


def read_track(path):
    points = []
    origin = None
    for node in ET.parse(path).getroot().iter():
        if node.tag.rsplit('}', 1)[-1] != 'trkpt':
            continue
        fields = {child.tag.rsplit('}', 1)[-1]: child.text for child in node}
        stamp = datetime.fromisoformat(fields['time'].replace('Z', '+00:00'))
        if stamp.tzinfo is None:
            raise ValueError('GPX timestamps must include a timezone')
        origin = origin or stamp
        fix = Fix(float(node.attrib['lat']), float(node.attrib['lon']),
                  float(fields.get('ele', '0')), (stamp - origin).total_seconds())
        if not all(math.isfinite(value) for value in (fix.latitude, fix.longitude, fix.altitude)):
            raise ValueError('GPX coordinates must be finite')
        if abs(fix.latitude) > 90 or abs(fix.longitude) > 180:
            raise ValueError('GPX coordinates must be WGS84')
        if points and fix.elapsed <= points[-1].elapsed:
            raise ValueError('GPX timestamps must increase')
        points.append(fix)
    if len(points) < 2:
        raise ValueError('GPX must contain at least two timestamped track points')
    return points


def demo_console(console_port, monitor_port):
    upstream = f'http://127.0.0.1:{console_port}'
    with urllib.request.urlopen(upstream + '/', timeout=5) as response:
        page = response.read()
    physics_loop = b'requestAnimationFrame(physicsTick);\nrequestAnimationFrame(roadTick);'
    local_controls_guard = (
        b'if(applyDrive&&s.controls&&Date.now()>localControlUntil'
        b'&&!pedals.accelerator&&!pedals.brake&&!pedalControl.accelerator&&!pedalControl.brake)'
    )
    if page.count(physics_loop) != 1 or page.count(local_controls_guard) != 1:
        raise RuntimeError('This Virtual Console version does not support the demo monitor')
    # The monitor always displays the published values, even after a local pedal event.
    page = page.replace(physics_loop, b'requestAnimationFrame(roadTick);')
    page = page.replace(local_controls_guard, b'if(s.controls)')
    page = page.replace(b'<title>Pleos Connect Virtual Console</title>',
                        b'<title>Pleos Connect Virtual Console - GPX Demo</title>')

    class MonitorHandler(BaseHTTPRequestHandler):
        def do_POST(self):
            if self.path.startswith('/browser/session?'):
                self.send_response(204)
                self.end_headers()
            else:
                self.send_error(405)

        def do_GET(self):
            if self.path == '/':
                self.send_response(200)
                self.send_header('Content-Type', 'text/html; charset=utf-8')
                self.send_header('Cache-Control', 'no-store')
                self.end_headers()
                self.wfile.write(page)
                return
            if not self.path.startswith('/'):
                self.send_error(400)
                return
            try:
                response = urllib.request.urlopen(upstream + self.path, timeout=5)
            except urllib.error.HTTPError as error:
                self.send_error(error.code)
                return
            except OSError:
                self.send_error(502)
                return
            with response:
                self.send_response(response.status)
                self.send_header('Content-Type', response.headers.get('Content-Type', 'application/octet-stream'))
                self.send_header('Cache-Control', 'no-store')
                self.end_headers()
                shutil.copyfileobj(response, self.wfile)

        def log_message(self, format, *args):
            pass

    return ThreadingHTTPServer(('127.0.0.1', monitor_port), MonitorHandler)


@dataclass(frozen=True)
class Sample:
    elapsed: int
    phase: str
    gear: str
    speed: float
    battery: float
    range_m: int
    latitude: float
    longitude: float


@dataclass(frozen=True)
class GpsFix:
    latitude: float
    longitude: float
    time: float  # Android elapsed realtime of the fix, in seconds
    fresh: bool


def distance_m(lat1, lon1, lat2, lon2):
    p1, p2 = math.radians(lat1), math.radians(lat2)
    h = math.sin((p2 - p1) / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(math.radians(lon2 - lon1) / 2) ** 2
    return 12_742_000 * math.asin(math.sqrt(min(1, h)))


def load_samples():
    fixes = read_track(GPX)
    with VEHICLE.open() as handle:
        rows = list(csv.DictReader(handle))
    if len(rows) != len(fixes):
        raise ValueError("GPX and vehicle.csv must contain the same samples")
    samples = []
    for index, (row, fix) in enumerate(zip(rows, fixes)):
        sample = Sample(int(row["elapsed_s"]), row["phase"], row["gear"], float(row["speed_kph"]),
                        float(row["battery_percent"]), int(row["range_m"]), fix.latitude, fix.longitude)
        if sample.elapsed != index or fix.elapsed != index:
            raise ValueError(f"GPX and vehicle.csv must be 1 Hz from 0 s (sample {index})")
        if sample.gear not in ("Park", "Drive") or (sample.gear == "Park" and sample.speed != 0):
            raise ValueError(f"Invalid gear/speed at sample {index}")
        if not (0 <= sample.speed <= 240 and 0 <= sample.battery <= 100 and sample.range_m >= 0):
            raise ValueError(f"Invalid vehicle values at sample {index}")
        samples.append(sample)
    return samples


def phase_labels():
    try:
        return {p["id"]: p["label"] for p in json.loads(SCENARIO.read_text())["phases"]}
    except (OSError, ValueError, KeyError):
        return {}


def load_voice_scenes(situation, samples):
    scenes = json.loads(SCENARIO.read_text())["voice_scenes"][situation]
    previous_end = 0
    ids = set()
    for scene in scenes:
        start, end = scene["start_seconds"], scene["end_seconds"]
        if (type(start) is not int or type(end) is not int or
                not previous_end <= start < end <= samples[-1].elapsed):
            raise ValueError("Voice scenes must be ordered, disjoint and within the GPX")
        if any(s.gear != "Drive" or round(s.speed) == 0 for s in samples[start:end]):
            raise ValueError("Voice scenes must stay inside a moving Drive section")
        if not scene["id"] or scene["id"] in ids or not scene["label"]:
            raise ValueError("Voice scenes need unique IDs and a label")
        if set(scene) - {"id", "label", "start_seconds", "end_seconds", "battery_percent", "front_wiper"}:
            raise ValueError("Unsupported voice scene field")
        if not ({"battery_percent", "front_wiper"} & scene.keys()):
            raise ValueError("Voice scenes must change a vehicle input")
        battery = scene.get("battery_percent", 62)
        if type(battery) not in (int, float) or not math.isfinite(battery) or not 0 <= battery <= 100:
            raise ValueError("Invalid voice scene battery value")
        if scene.get("front_wiper", "Off") not in ("Off", "Low", "High", "Auto"):
            raise ValueError("Invalid voice scene wiper mode")
        previous_end = end
        ids.add(scene["id"])
    return scenes


def parse_fix(report, user):
    """Read the current user's last GPS fix from `dumpsys location; cat /proc/uptime`."""
    report, uptime = report.rstrip().rsplit("\n", 1)
    provider = re.search(r"^    gps provider:\n((?: {6,}[^\n]*(?:\n|$))+)", report, re.MULTILINE)
    if provider is None:
        return None
    fix = re.search(rf"^      user {user}:\n        last location=Location\[gps ([-\d.]+),([-\d.]+) (.*)$",
                    provider[1], re.MULTILINE)
    if fix is None:
        return None
    elapsed = re.search(r"\bet=\+(?:(\d+)d)?(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?(\d+)ms\b", fix[3])
    if elapsed is None:
        return None
    fix_time = sum(int(value or 0) * unit for value, unit in
                   zip(elapsed.groups(), (86400, 3600, 60, 1, 0.001)))
    now = float(uptime.split()[0])
    return GpsFix(float(fix[1]), float(fix[2]), fix_time, 0 <= now - fix_time <= STALE_SECONDS)


class Tracker:
    """Map live GPS fixes to a GPX second.

    Moving points are unique, so the position identifies the second. Parked and D/0 seconds share
    one coordinate, and the emulator repeats the last position even when no route is playing.
    A stop reached by driving therefore advances with elapsed time (P, then D/0). A stop reached
    without driving (before Play, or after a reset) holds its first second until the GPS moves.
    """

    def __init__(self, samples, rate=1.0):
        self.samples = samples
        self.rate = rate
        self.group_start = []
        self.group_end = [0] * len(samples)
        for index, sample in enumerate(samples):
            # Slow ramp points next to a stop are indistinguishable from it once rounded.
            same = index and distance_m(sample.latitude, sample.longitude, samples[index - 1].latitude,
                                        samples[index - 1].longitude) < SAME_PLACE_METERS
            self.group_start.append(self.group_start[-1] if same else index)
        for index in range(len(samples) - 1, -1, -1):
            nxt = index + 1
            self.group_end[index] = (self.group_end[nxt] if nxt < len(samples)
                                     and self.group_start[nxt] == self.group_start[index] else index)
        self.group = 0
        self.position = 0.0
        self.holding = True
        self.entered = None
        self.last_time = None
        self.off_route = False
        self.stalled = True

    @property
    def index(self):
        return int(self.position)

    def update(self, fix):
        if fix is None:
            self.stalled = True
            return self.index
        distances = [distance_m(fix.latitude, fix.longitude, s.latitude, s.longitude) for s in self.samples]
        nearest = min(distances)
        self.off_route = nearest > MATCH_METERS
        if self.off_route:
            self.stalled = True
            self.last_time = fix.time
            return self.index
        candidates = [i for i, d in enumerate(distances) if d <= nearest + SAME_PLACE_METERS]
        ahead = [i for i in candidates if i >= self.index]
        # Forward: the first matching second. Backward (reset/rewind): the closest earlier second.
        match = min(ahead) if ahead else max(candidates)
        group = self.group_start[match]
        if group != self.group or self.entered is None:
            # Only forward movement proves that the route is playing.
            self.holding = self.entered is None or group < self.group
            self.group, self.position, self.entered = group, float(group), fix.time
        elif not self.holding and self.last_time is not None and fix.time > self.last_time:
            step = (fix.time - self.last_time) * self.rate
            self.position = min(float(self.group_end[group]), self.position + step)
        self.last_time = fix.time
        duration = self.group_end[group] - group + 1
        self.stalled = (self.holding or not fix.fresh or
                        (fix.time - self.entered) * self.rate > duration + STALL_SECONDS * self.rate)
        return self.index


@dataclass(frozen=True)
class Target:
    index: int
    gear: str
    speed: int
    battery: float
    range_m: int
    front_wiper: str = "Off"
    voice_scene: str = ""


def feed_windows(samples, rate):
    """Project the CSV's actual parked windows to wall time at the selected GPX speed."""
    windows = []
    start = None
    for sample in samples:
        if sample.gear == "Park" and start is None:
            start = sample.elapsed
        if start is not None and (sample.gear != "Park" or sample is samples[-1]):
            windows.append({"from": clock(start), "to": clock(sample.elapsed),
                            "playback_start_seconds": start / rate,
                            "playback_duration_seconds": (sample.elapsed - start) / rate})
            start = None
    return windows


def target_for(sample, playing, scenes=()):
    # A paused or stopped route holds the current gear at 0 km/h (D/0 is shown as signal wait).
    scene = next((s for s in scenes if s["start_seconds"] <= sample.elapsed < s["end_seconds"]), {})
    return Target(sample.elapsed, sample.gear, round(sample.speed) if playing else 0,
                  scene.get("battery_percent", sample.battery), sample.range_m,
                  scene.get("front_wiper", "Off"), scene.get("id", ""))


def clock(seconds):
    return f"{seconds // 60:02d}:{seconds % 60:02d}"


class Follower:
    def __init__(self, args, samples, scenes):
        self.args = args
        self.adb_path = args.adb
        self.stop = threading.Event()
        self.fixture_errors = []
        self.samples = samples
        self.scenes = scenes
        self.labels = phase_labels()
        self.lock = threading.Lock()
        self.target = target_for(samples[0], False, scenes)
        self.ready = threading.Event()
        self.session_path = f"/browser/session?client=gildongi-follow-{os.getpid()}"

    def adb(self, *args):
        return subprocess.check_output([self.adb_path, "-s", self.args.serial, *args],
                                       text=True, timeout=20)

    def console(self, path, method="GET"):
        request = urllib.request.Request(f"http://127.0.0.1:{self.args.console_port}" + path, method=method)
        with urllib.request.urlopen(request, timeout=5) as response:
            return json.load(response)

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

    def publish(self):
        previous = None
        try:
            with (self.args.output / "observations.jsonl").open("w") as trace:
                while not self.stop.is_set():
                    with self.lock:
                        target = self.target
                    self.console(self.session_path, "POST")
                    if previous is None or target.gear != previous.gear:
                        self.console("/vehicle/controls?speed=0", "PUT")
                        self.console("/vehicle/gear?gear=" + target.gear, "PUT")
                    if previous is None or target.battery != previous.battery:
                        self.console(f"/vehicle/ev-battery?field=soc&value={target.battery}", "PUT")
                    if previous is None or target.range_m != previous.range_m:
                        self.console(f"/vehicle/odometer?remaining_range_m={target.range_m}", "PUT")
                    if previous is None or target.front_wiper != previous.front_wiper:
                        self.console("/vehicle/body?front_wiper=" + target.front_wiper, "PUT")
                    # This Virtual Console accepts integer km/h only.
                    self.console(f"/vehicle/controls?speed={target.speed}", "PUT")
                    if target != previous:
                        trace.write(json.dumps({"wall_time": time.time(), **target.__dict__}) + "\n")
                        trace.flush()
                    previous = target
                    self.ready.set()
                    self.stop.wait(0.3)
        except Exception as error:
            self.fixture_errors.append(str(error))
            self.stop.set()
            self.ready.set()

    def describe(self, sample, target, playing, tracker):
        label = self.labels.get(sample.phase, sample.phase)
        if target.voice_scene:
            label += " · " + next(s["label"] for s in self.scenes if s["id"] == target.voice_scene)
        state = "P·0" if target.gear == "Park" else "D·0" if target.speed == 0 else "D·주행"
        note = ""
        if tracker.off_route:
            note = " (GPX 경로 밖 위치: 마지막 시점 유지)"
        elif tracker.holding:
            note = " (재생 대기: GPS가 움직이면 따라감)"
        elif not playing:
            note = " (GPS 멈춤: 일시정지·정지)"
        return f"[{clock(sample.elapsed)}] {label} → {state}{note}"

    def run(self):
        args = self.args
        args.output.mkdir(parents=True, exist_ok=False)
        tracker = Tracker(self.samples, args.rate)
        original = None
        forwarded = False
        monitor = None
        publisher = None
        result = {"serial": args.serial, "rate": args.rate, "situation": args.situation}
        try:
            forwarded = self.forward_console()
            original = self.console("/vehicle/state")
            (args.output / "console-before.json").write_text(json.dumps(original, indent=2) + "\n")
            if original.get("browser", {}).get("active"):
                raise RuntimeError("다른 Virtual Console 화면/재생기가 열려 있습니다. "
                                   f"브라우저의 127.0.0.1:{args.console_port} 탭과 다른 재생기를 닫고 다시 실행하세요.")
            user = self.adb("shell", "am", "get-current-user").strip()
            if not user.isdecimal():
                raise RuntimeError("Could not resolve the emulator user")
            if not args.no_monitor:
                monitor = demo_console(args.console_port, args.monitor_port)
                threading.Thread(target=monitor.serve_forever, daemon=True).start()
                print(f"차량 상태 보기: http://127.0.0.1:{args.monitor_port}/", flush=True)
            publisher = threading.Thread(target=self.publish, daemon=True)
            publisher.start()
            if not self.ready.wait(15):
                raise RuntimeError("Virtual Console did not accept vehicle inputs")
            print("Extended Controls의 GPS를 따라갑니다. Ctrl+C로 끝내면 차량값을 되돌립니다.", flush=True)
            windows = feed_windows(self.samples, args.rate)
            interval = windows[1]["playback_start_seconds"] - windows[0]["playback_start_seconds"]
            print(f"{args.rate:g}X 기준: {interval:g}초마다 정차 · "
                  f"회당 {windows[0]['playback_duration_seconds']:g}초 피드 확인 "
                  f"(도착 {windows[-1]['playback_duration_seconds']:g}초).", flush=True)
            last_line = None
            stale_seen = False
            while not self.stop.is_set():
                if self.fixture_errors:
                    raise RuntimeError("Virtual Console input failed: " + self.fixture_errors[0])
                fix = parse_fix(self.adb("shell", "dumpsys location; cat /proc/uptime"), user)
                index = tracker.update(fix)
                playing = not tracker.stalled
                sample = self.samples[index]
                target = target_for(sample, playing, self.scenes)
                with self.lock:
                    self.target = target
                line = self.describe(sample, target, playing, tracker)
                # Print scene/state changes only; the per-second detail goes to observations.jsonl.
                key = (sample.phase, target.voice_scene, target.gear, target.speed == 0,
                       tracker.holding, playing, tracker.off_route)
                if key != last_line:
                    print(line, flush=True)
                    last_line = key
                if fix is None and not stale_seen:
                    print("에뮬레이터 GPS 위치가 없습니다. 시작 위치를 geo fix로 넣으세요.", flush=True)
                stale_seen = fix is None
                self.stop.wait(0.5)
            if self.fixture_errors:
                raise RuntimeError("Virtual Console input failed: " + self.fixture_errors[0])
        except KeyboardInterrupt:
            pass
        except Exception as error:
            result["error"] = str(error)
            print("오류: " + str(error), file=sys.stderr, flush=True)
        finally:
            self.stop.set()
            if publisher is not None:
                publisher.join(timeout=5)
            restore_errors = []
            if original is not None and publisher is not None:
                try:
                    self.console(self.session_path, "POST")
                    gear = (original["gear"].get("actual") or {}).get("value") or "Park"
                    self.console("/vehicle/controls?speed=0", "PUT")
                    self.console("/vehicle/gear?gear=" + gear, "PUT")
                    self.console(f"/vehicle/odometer?remaining_range_m={original['odometer']['remaining_range_m']}", "PUT")
                    self.console(f"/vehicle/ev-battery?field=soc&value={original['ev_battery']['state_of_charge']}", "PUT")
                    self.console("/vehicle/body?front_wiper=" + original["body"]["wipers"]["front"]["mode"], "PUT")
                    self.console(f"/vehicle/controls?speed={original['controls']['speed_kph']}", "PUT")
                    result["vehicle_restored"] = True
                except Exception as error:
                    restore_errors.append("Vehicle inputs: " + str(error))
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
            if publisher is not None or restore_errors:
                print("차량값 복원 " + ("실패: " + "; ".join(restore_errors) if restore_errors else "완료"), flush=True)
        return 1 if result.get("error") or restore_errors else 0


def check(samples, situation, scenes, rate=1):
    tracker = Tracker(samples)
    stops = []
    index = 0
    while index < len(samples):
        end = tracker.group_end[index]
        if end > index:
            gears = sorted({s.gear for s in samples[index:end + 1]})
            stops.append({"from": clock(index), "to": clock(end + 1), "gears": gears})
        index = end + 1
    print(json.dumps({"samples": len(samples), "duration": clock(samples[-1].elapsed),
                      "playback_rate": rate, "feed_windows": feed_windows(samples, rate),
                      "situation": situation, "voice_scenes": scenes,
                      "stops": stops}, ensure_ascii=False, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--adb", help="ADB executable; otherwise use PATH or Android SDK locations")
    parser.add_argument("--serial", default="emulator-5554")
    parser.add_argument("--console-port", type=int, default=8088)
    parser.add_argument("--monitor-port", type=int, default=8089, help="Read-only console view")
    parser.add_argument("--no-monitor", action="store_true")
    parser.add_argument("--rate", type=float, default=1, help="Extended Controls playback speed")
    parser.add_argument("--situation", choices=("commute", "travel"), default="commute",
                        help="Voice scene: commute (default) or travel")
    parser.add_argument("--check", action="store_true", help="Validate the files and list stops; no emulator")
    parser.add_argument("--output", type=Path,
                        default=HERE / "logs" / (time.strftime("%Y%m%d-%H%M%S") + "-follow"))
    args = parser.parse_args()
    if not math.isfinite(args.rate) or not 0.1 <= args.rate <= 20:
        parser.error("--rate must be between 0.1 and 20")
    if args.monitor_port == args.console_port:
        parser.error("Monitor port must differ from the console port")
    samples = load_samples()
    scenes = load_voice_scenes(args.situation, samples)
    if args.check:
        check(samples, args.situation, scenes, args.rate)
        return 0
    if not args.serial.startswith("emulator-"):
        parser.error("This tool only changes an Android emulator")
    try:
        args.adb = find_adb(args.adb)
    except FileNotFoundError as error:
        parser.error(str(error))
    signal.signal(signal.SIGTERM, lambda *_: (_ for _ in ()).throw(KeyboardInterrupt()))
    return Follower(args, samples, scenes).run()


if __name__ == "__main__":
    sys.exit(main())
