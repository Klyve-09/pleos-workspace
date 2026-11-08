#!/usr/bin/env python3
"""Replay timestamped GPX fixes on a Pleos emulator; optionally verify embedded Kakao guidance."""
import argparse
from dataclasses import dataclass
from datetime import datetime
import json
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import threading
import time
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_GPX = ROOT / 'testdata/routes/ilsan-gunsan/ilsan-station-to-gunsan-city-hall-stops.gpx'
PACKAGE = 'dev.klyves.pleos.gildongi'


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


def console(path, method='GET'):
    request = urllib.request.Request('http://127.0.0.1:8088' + path, method=method)
    with urllib.request.urlopen(request, timeout=5) as response:
        return json.load(response)


class Replay:
    def __init__(self, args):
        self.args = args
        sdk = Path(os.environ.get('ANDROID_HOME', Path.home() / 'Library/Android/sdk'))
        self.adb_path = shutil.which('adb') or str(sdk / 'platform-tools/adb')
        self.stop = threading.Event()
        self.guiding = threading.Event()
        self.fixture_errors = []
        self.process = None
        self.publisher = None
        self.reader = None

    def adb(self, *args):
        return subprocess.check_output([self.adb_path, '-s', self.args.serial, *args],
                                       text=True, timeout=20)

    def gps(self, fix):
        result = self.adb('emu', 'geo', 'fix', str(fix.longitude), str(fix.latitude), str(fix.altitude))
        if 'OK' not in result or 'KO:' in result:
            raise RuntimeError('Emulator rejected GPS fix: ' + result)

    def park_fixture(self):
        try:
            while not self.stop.is_set():
                console('/browser/session?client=gildongi-gpx-verification', 'POST')
                console('/vehicle/controls?speed=0', 'PUT')
                self.stop.wait(0.3)
        except Exception as error:
            self.fixture_errors.append(str(error))
            self.stop.set()

    def instrumentation_output(self, output):
        with (output / 'instrumentation.log').open('w') as log:
            for line in self.process.stdout:
                log.write(line)
                log.flush()
                if 'gpxPhase=guiding' in line:
                    self.guiding.set()
                if 'gpxPhase=' in line:
                    print(line.strip(), flush=True)

    def run(self, points):
        if not self.args.serial.startswith('emulator-'):
            raise ValueError('This tool only changes an Android emulator')
        output = self.args.output
        output.mkdir(parents=True, exist_ok=True)
        result = {'gpx': str(self.args.gpx.resolve()), 'serial': self.args.serial,
                  'rate': self.args.rate, 'points_sent': 0, 'passed': False,
                  'vehicle_fixture': 'Park / 0 km/h' if self.args.verify_navigation else None}
        original_console = None
        original_fix = None
        try:
            location = self.adb('shell', 'dumpsys', 'location')
            match = re.search(r'last location=Location\[gps ([-\d.]+),([-\d.]+)', location)
            if match:
                altitude = re.search(r'alt=([-\d.]+)', location[match.start():].splitlines()[0])
                original_fix = Fix(float(match[1]), float(match[2]), float(altitude[1]) if altitude else 0, 0)
                result['original_gps'] = original_fix.__dict__
            selected = [fix for fix in points if fix.elapsed >= self.args.start_seconds and
                        (self.args.duration is None or fix.elapsed <= self.args.start_seconds + self.args.duration)]
            if len(selected) < 2:
                raise ValueError('Selected GPX interval must contain at least two points')
            if self.args.verify_navigation:
                self.adb('forward', 'tcp:8088', 'tcp:8088')
                original_console = console('/vehicle/state')
                (output / 'console-before.json').write_text(json.dumps(original_console, indent=2))
                self.publisher = threading.Thread(target=self.park_fixture)
                self.publisher.start()
                console('/vehicle/gear?gear=Park', 'PUT')
            self.gps(selected[0])
            if self.args.verify_navigation:
                self.adb('shell', 'am', 'force-stop', '--user', 'current', PACKAGE)
                command = [self.adb_path, '-s', self.args.serial, 'shell', 'am', 'instrument',
                           '--user', 'current', '-w', '-r', '-e', 'gpxReplay', 'true', '-e', 'class',
                           PACKAGE + '.GpxNavigationIntegrationTest',
                           PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner']
                self.process = subprocess.Popen(command, stdout=subprocess.PIPE,
                                                stderr=subprocess.STDOUT, text=True)
                self.reader = threading.Thread(target=self.instrumentation_output, args=(output,))
                self.reader.start()
                deadline = time.monotonic() + 100
                while not self.guiding.wait(0.5):
                    if self.process.poll() is not None or time.monotonic() >= deadline or self.fixture_errors:
                        raise RuntimeError('Embedded guidance did not become ready; see instrumentation.log')
                print('Kakao guidance ready; starting GPX playback.', flush=True)
            started = time.monotonic()
            for fix in selected:
                target = started + (fix.elapsed - selected[0].elapsed) / self.args.rate
                while time.monotonic() < target:
                    if self.fixture_errors:
                        raise RuntimeError('Vehicle fixture failed: ' + self.fixture_errors[0])
                    if self.process is not None and self.process.poll() is not None:
                        break
                    time.sleep(min(0.1, max(0, target - time.monotonic())))
                if self.process is not None and self.process.poll() is not None:
                    break
                self.gps(fix)
                result['points_sent'] += 1
                result['last_elapsed_seconds'] = fix.elapsed
            if self.process is not None:
                self.process.wait(timeout=30)
                self.reader.join(timeout=5)
                log = (output / 'instrumentation.log').read_text()
                if 'OK (1 test)' not in log or 'gpxPhase=movement_verified' not in log:
                    raise RuntimeError('GPX guidance verification failed; see instrumentation.log')
                for name in ['gpsDisplacementMeters', 'remainingKilometersBefore', 'remainingKilometersAfter']:
                    match = re.search(r'INSTRUMENTATION_STATUS: ' + name + r'=([^\n]+)', log)
                    if match:
                        result[name] = float(match[1])
                user = self.adb('shell', 'am', 'get-current-user').strip()
                screenshot = subprocess.check_output(
                    [self.adb_path, '-s', self.args.serial, 'exec-out', 'run-as', PACKAGE,
                     '--user', user, 'cat', 'files/gpx-navigation.png'], timeout=20)
                if not screenshot.startswith(b'\x89PNG\r\n\x1a\n'):
                    raise RuntimeError('Instrumentation did not produce a PNG screenshot')
                (output / 'guiding.png').write_bytes(screenshot)
            result['passed'] = True
        finally:
            if self.process is not None and self.process.poll() is None:
                self.process.terminate()
                try:
                    self.process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    self.process.kill()
                    self.process.wait(timeout=5)
                try:
                    self.adb('shell', 'am', 'force-stop', '--user', 'current', PACKAGE)
                except subprocess.SubprocessError as error:
                    result['stop_error'] = str(error)
            if self.reader is not None:
                self.reader.join(timeout=5)
            self.stop.set()
            if self.publisher is not None:
                self.publisher.join(timeout=12)
            restore_errors = []
            try:
                if original_console is not None:
                    gear = (original_console['gear'].get('actual') or {}).get('value') or 'Park'
                    console('/vehicle/controls?speed=0', 'PUT')
                    console('/vehicle/gear?gear=' + gear, 'PUT')
                    console('/vehicle/controls?speed=' + str(original_console['controls']['speed_kph']), 'PUT')
                    (output / 'console-after.json').write_text(json.dumps(console('/vehicle/state'), indent=2))
            except Exception as error:
                restore_errors.append('Vehicle inputs: ' + str(error))
            try:
                if original_fix is not None:
                    self.gps(original_fix)
                    result['restored_gps'] = True
            except Exception as error:
                restore_errors.append('GPS coordinates: ' + str(error))
            if restore_errors:
                result['passed'] = False
                result['restore_errors'] = restore_errors
            (output / 'result.json').write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
            if restore_errors:
                raise RuntimeError('Could not restore emulator inputs: ' + '; '.join(restore_errors))
        print(json.dumps(result, ensure_ascii=False, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gpx', type=Path, default=DEFAULT_GPX)
    parser.add_argument('--serial', default='emulator-5554')
    parser.add_argument('--start-seconds', type=float, default=0)
    parser.add_argument('--duration', type=float, help='GPX seconds to replay; omit for the full track')
    parser.add_argument('--rate', type=float, default=1, help='Playback speed; verification requires 1X')
    parser.add_argument('--inspect', action='store_true', help='Validate and describe GPX without changing the emulator')
    parser.add_argument('--verify-navigation', action='store_true', help='Run the real Kakao guidance integration test with Park inputs')
    parser.add_argument('--output', type=Path, default=ROOT / 'logs/gildongi-gpx' / time.strftime('%Y%m%d-%H%M%S'))
    args = parser.parse_args()
    if not math.isfinite(args.rate) or args.rate <= 0 or not math.isfinite(args.start_seconds) or args.start_seconds < 0:
        parser.error('Rate must be positive and start time must be nonnegative')
    if args.duration is not None and (not math.isfinite(args.duration) or args.duration <= 0):
        parser.error('Duration must be positive')
    points = read_track(args.gpx)
    if args.inspect:
        print(json.dumps({'points': len(points), 'duration_seconds': points[-1].elapsed,
                          'first': points[0].__dict__, 'last': points[-1].__dict__}, indent=2))
        return
    if args.verify_navigation:
        if args.gpx.resolve() != DEFAULT_GPX.resolve() or args.start_seconds != 0 or args.rate != 1:
            parser.error('Guidance verification uses the default Ilsan–Gunsan GPX from the start at 1X')
        if args.duration is None:
            args.duration = 120
        if args.duration < 90:
            parser.error('Guidance verification needs at least 90 GPX seconds')
    Replay(args).run(points)


if __name__ == '__main__':
    main()
