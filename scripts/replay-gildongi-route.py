#!/usr/bin/env python3
"""Replay timestamped GPX fixes on a Pleos emulator; optionally verify embedded Kakao guidance."""
import argparse
from dataclasses import dataclass
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import math
import os
from pathlib import Path
import re
import shutil
import subprocess
import threading
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_GPX = ROOT / 'testdata/routes/ilsan-gunsan/ilsan-station-to-gunsan-city-hall-stops.gpx'
PACKAGE = 'dev.klyves.pleos.gildongi'
RECENT_JOURNEY = 'files/recent-journey.json'
CONSOLE_SESSION_PATH = '/browser/session?client=gildongi-gpx-verification'
TRIP_DURATION = 215
# Clocked console fixtures are independent of the GPX coordinate stream.
TRIP_PHASES = {
    0: ('parked', 0, 'Park', 260000, 62),
    8: ('signal_wait', 0, 'Drive', None, None),
    26: ('park_before_motion', 0, 'Park', None, None),
    33: ('park_gps_moving', 0, None, None, None),
    55: ('aligned_urban', 18, 'Drive', None, None),
    68: ('energy_approach', 18, None, 232000, 58),
    77: ('energy_short', 18, None, 224000, 55),
    87: ('energy_hold', 18, None, 232000, None),
    92: ('energy_hold_faster', 40, None, None, None),
    103: ('energy_recover', 40, None, 240000, 60),
    136: ('deceleration', 15, None, None, None),
    140: ('aligned_stop', 0, None, None, None),
    148: ('drive_gps_still', 40, None, None, None),
    164: ('aligned_wait', 0, None, None, None),
    206: ('parked_again', 0, 'Park', None, None),
}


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


def segment_speed_kph(start, end, rate):
    lat1, lat2 = map(math.radians, (start.latitude, end.latitude))
    delta_lon = math.radians(end.longitude - start.longitude)
    haversine = math.sin((lat2 - lat1) / 2) ** 2 + (
        math.cos(lat1) * math.cos(lat2) * math.sin(delta_lon / 2) ** 2
    )
    meters = 2 * 6_371_000 * math.asin(math.sqrt(min(1, haversine)))
    return min(240, round(meters * 3.6 * rate / (end.elapsed - start.elapsed)))


def gps_speed_kph(location, user):
    report, uptime = location.rstrip().rsplit('\n', 1)
    provider = re.search(r'^    gps provider:\n((?: {6,}[^\n]*(?:\n|$))+)', report, re.MULTILINE)
    if provider is None:
        return 0
    fix = re.search(rf'^      user {user}:\n        last location=Location\[gps (.*)$',
                    provider[1], re.MULTILINE)
    if fix is None:
        return 0
    elapsed = re.search(r'\bet=\+(?:(\d+)d)?(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?(\d+)ms\b', fix[1])
    velocity = re.search(r'\bvel=([0-9.eE+-]+)\b', fix[1])
    if elapsed is None or velocity is None:
        return 0
    fix_time = sum(int(value or 0) * unit for value, unit in
                   zip(elapsed.groups(), (86400, 3600, 60, 1, 0.001)))
    speed = float(velocity[1])
    if not 0 <= float(uptime.split()[0]) - fix_time <= 3 or not math.isfinite(speed):
        return 0
    return min(240, max(0, round(speed * 3.6)))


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


def verify_trip_trace(rows, phases):
    phase_ms = {phase['phase']: phase['tMs'] for phase in phases}

    def window(start, end, settle=0):
        return [row for row in rows if phase_ms[start] + settle <= row['tMs'] < phase_ms[end]]

    def has(rows_in_window, **fields):
        return any(all(row.get(key) == value for key, value in fields.items()) for row in rows_in_window)

    events = [(row['tMs'], event) for row in rows for event in row['events']]

    def changes(kind):
        return [(time_ms, event) for time_ms, event in events if event['change'].startswith(kind + '(')]

    moving_gps = 'GPS_MOVING_WHILE_STOPPED'
    still_gps = 'GPS_STILL_WHILE_MOVING'
    conflicts = changes('VehicleGpsConflictChanged')
    energy = changes('EnergyReserveChanged')
    eta = changes('EtaChanged')
    sequences = [event['sequence'] for _, event in events]
    checks = {
        'ordered_events': bool(sequences) and all(b == a + 1 for a, b in zip(sequences, sequences[1:])),
        'signal_wait': has(window('signal_wait', 'park_before_motion', 2000), motion='SIGNAL_WAIT', speed=0),
        'parked_with_moving_gps': has(window('park_gps_moving', 'aligned_urban', 3000),
                                     motion='PARKED', speed=0, gpsMismatch=moving_gps,
                                     etaStatus='HELD', energyStatus='HELD'),
        'aligned_driving': has(window('aligned_urban', 'energy_approach', 7000),
                               motion='MOVING', gpsComparison='CLEAR'),
        'driving_with_still_gps': has(window('drive_gps_still', 'aligned_wait', 5000),
                                      motion='MOVING', gpsMismatch=still_gps,
                                      etaStatus='HELD', energyStatus='HELD'),
        'conflicts_confirm_and_clear_once': [event['change'] for _, event in conflicts] == [
            f'VehicleGpsConflictChanged(from=null, to={moving_gps})',
            f'VehicleGpsConflictChanged(from={moving_gps}, to=null)',
            f'VehicleGpsConflictChanged(from=null, to={still_gps})',
            f'VehicleGpsConflictChanged(from={still_gps}, to=null)',
        ],
        'energy_low_and_recovered': (
            len(energy) == 2 and 'low=true' in energy[0][1]['change'] and 'low=false' in energy[1][1]['change']
            and phase_ms['energy_short'] <= energy[0][0] < phase_ms['energy_hold']
            and phase_ms['energy_recover'] <= energy[1][0] < phase_ms['deceleration']
            and has(window('energy_short', 'energy_hold', 4000), energyStatus='LOW', range=224000, battery=55)
            and has(window('energy_hold_faster', 'energy_recover', 2000), energyStatus='LOW')
        ),
        'eta_delay_on_same_route': any(
            phase_ms['signal_wait'] <= time_ms < phase_ms['park_gps_moving'] and event.get('route')
            and 'deltaSeconds=-' not in event['change'] for time_ms, event in eta
        ),
        'stale_guidance_is_held': any(
            row['quality'].get('ROUTE_PROGRESS') == 'STALE'
            and row['etaStatus'] == row['energyStatus'] == 'HELD'
            for row in window('aligned_wait', 'parked_again', 7000)
        ),
    }
    return checks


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
        self.speed_kph = 0
        self.session_path = CONSOLE_SESSION_PATH

    def adb(self, *args):
        return subprocess.check_output([self.adb_path, '-s', self.args.serial, *args],
                                       text=True, timeout=20)

    def console(self, path, method='GET'):
        request = urllib.request.Request(f'http://127.0.0.1:{self.args.console_port}' + path, method=method)
        with urllib.request.urlopen(request, timeout=5) as response:
            return json.load(response)

    def forward_console(self):
        local = f'tcp:{self.args.console_port}'
        for binding in self.adb('forward', '--list').splitlines():
            serial, forwarded, remote = binding.split()
            if forwarded == local:
                if serial != self.args.serial or remote != 'tcp:8088':
                    raise RuntimeError(f'{local} is forwarded to another endpoint')
                return False
        self.adb('forward', '--no-rebind', local, 'tcp:8088')
        return True

    def gps(self, fix):
        result = self.adb('emu', 'geo', 'fix', str(fix.longitude), str(fix.latitude), str(fix.altitude))
        if 'OK' not in result or 'KO:' in result:
            raise RuntimeError('Emulator rejected GPS fix: ' + result)

    def follow_gps(self, result):
        user = self.adb('shell', 'am', 'get-current-user').strip()
        if not user.isdecimal():
            raise RuntimeError('Could not resolve the emulator user')
        result['gps_samples'] = 0
        deadline = None if self.args.duration is None else time.monotonic() + self.args.duration
        while not self.stop.is_set() and (deadline is None or time.monotonic() < deadline):
            location = self.adb('shell', 'dumpsys location; cat /proc/uptime')
            self.speed_kph = gps_speed_kph(location, user)
            result['gps_samples'] += 1
            self.stop.wait(0.5)

    def recent_journey(self, user):
        args = [self.adb_path, '-s', self.args.serial, 'shell', '-T',
                'run-as', PACKAGE, '--user', user]
        found = subprocess.run(args + ['test', '-e', RECENT_JOURNEY], timeout=20)
        if found.returncode == 1:
            return None
        found.check_returncode()
        return subprocess.check_output(args + ['cat', RECENT_JOURNEY], timeout=20)

    def restore_journey(self, user, record):
        self.adb('shell', 'am', 'force-stop', '--user', user, PACKAGE)
        if record is None:
            self.adb('shell', 'run-as', PACKAGE, '--user', user,
                     'rm', '-f', RECENT_JOURNEY, RECENT_JOURNEY + '.new')
        else:
            command = (
                f"run-as {PACKAGE} --user {user} sh -c 'cat > {RECENT_JOURNEY}.new"
                f" && mv {RECENT_JOURNEY}.new {RECENT_JOURNEY}'"
            )
            subprocess.run([self.adb_path, '-s', self.args.serial, 'shell', '-T', command],
                           input=record, timeout=20, check=True)

    def vehicle_fixture(self):
        try:
            while not self.stop.is_set():
                self.console(self.session_path, 'POST')
                self.console('/vehicle/controls?speed=' + str(self.speed_kph), 'PUT')
                self.stop.wait(0.3)
        except Exception as error:
            self.fixture_errors.append(str(error))
            self.stop.set()

    def apply_trip_phase(self, phase):
        _, speed, gear, distance, battery = phase
        if gear is not None:
            self.console('/vehicle/gear?gear=' + gear, 'PUT')
        if distance is not None:
            self.console('/vehicle/odometer?remaining_range_m=' + str(distance), 'PUT')
        if battery is not None:
            self.console('/vehicle/ev-battery?field=soc&value=' + str(battery), 'PUT')
        self.speed_kph = speed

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
        integrated = self.args.verify_trip or self.args.measure_trip
        verify = self.args.verify_navigation or integrated
        follow_gps = self.args.follow_gps
        sync_vehicle = self.args.sync_vehicle or follow_gps
        output.mkdir(parents=True, exist_ok=True)
        result = {'gpx': str(self.args.gpx.resolve()), 'serial': self.args.serial,
                  'rate': self.args.rate, 'points_sent': 0, 'passed': False,
                  'vehicle_fixture': 'synchronized trip' if integrated else 'Park / 0 km/h' if verify else None}
        if sync_vehicle:
            result['vehicle_fixture'] = 'GPX speed / Drive'
            self.session_path = f'/browser/session?client=gildongi-gpx-demo-{os.getpid()}'
        if follow_gps:
            result.update(gpx=None, vehicle_fixture='Emulator GPS speed / Drive')
        original_console = None
        original_fix = None
        journey_user = None
        original_record = None
        console_forward_created = False
        monitor = None
        phases = []
        try:
            selected = [fix for fix in points if fix.elapsed >= self.args.start_seconds and
                        (self.args.duration is None or fix.elapsed <= self.args.start_seconds + self.args.duration)]
            if not follow_gps:
                if len(selected) < 2:
                    raise ValueError('Selected GPX interval must contain at least two points')
                location = self.adb('shell', 'dumpsys', 'location')
                match = re.search(r'last location=Location\[gps ([-\d.]+),([-\d.]+)', location)
                if match:
                    altitude = re.search(r'alt=([-\d.]+)', location[match.start():].splitlines()[0])
                    original_fix = Fix(float(match[1]), float(match[2]), float(altitude[1]) if altitude else 0, 0)
                    result['original_gps'] = original_fix.__dict__
            if verify or sync_vehicle:
                console_forward_created = self.forward_console()
                if sync_vehicle:
                    monitor = demo_console(self.args.console_port, self.args.monitor_port)
                    threading.Thread(target=monitor.serve_forever, daemon=True).start()
                    print(f'Demo Virtual Console: http://127.0.0.1:{self.args.monitor_port}/', flush=True)
                original_console = self.console('/vehicle/state')
                (output / 'console-before.json').write_text(json.dumps(original_console, indent=2))
                self.console(self.session_path, 'POST')
                if sync_vehicle:
                    self.console('/vehicle/controls?speed=0', 'PUT')
                    self.console('/vehicle/gear?gear=Drive', 'PUT')
                self.publisher = threading.Thread(target=self.vehicle_fixture)
                self.publisher.start()
                if integrated:
                    self.apply_trip_phase(TRIP_PHASES[0])
                elif verify:
                    self.console('/vehicle/gear?gear=Park', 'PUT')
            if follow_gps:
                self.follow_gps(result)
            else:
                self.gps(selected[0])
            if verify:
                user = self.adb('shell', 'am', 'get-current-user').strip()
                if not user.isdecimal():
                    raise RuntimeError('Could not resolve the emulator user')
                self.adb('shell', 'am', 'force-stop', '--user', user, PACKAGE)
                original_record = self.recent_journey(user)
                journey_user = user
                command = [self.adb_path, '-s', self.args.serial, 'shell', 'am', 'instrument',
                           '--user', 'current', '-w', '-r', '-e', 'gpxReplay', 'true', '-e', 'class',
                           PACKAGE + '.GpxNavigationIntegrationTest']
                if integrated:
                    command += ['-e', 'tripTraceSeconds', str(TRIP_DURATION + 3)]
                command += [PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner']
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
            for index, fix in enumerate(selected):
                target = started + (fix.elapsed - selected[0].elapsed) / self.args.rate
                while time.monotonic() < target:
                    if self.fixture_errors:
                        raise RuntimeError('Vehicle fixture failed: ' + self.fixture_errors[0])
                    if self.process is not None and self.process.poll() is not None:
                        break
                    time.sleep(min(0.1, max(0, target - time.monotonic())))
                if self.process is not None and self.process.poll() is not None:
                    break
                if integrated and fix.elapsed in TRIP_PHASES:
                    phase = TRIP_PHASES[fix.elapsed]
                    self.apply_trip_phase(phase)
                    phases.append({'phase': phase[0], 'tMs': round((time.monotonic() - started) * 1000)})
                self.gps(points[140] if integrated and fix.elapsed > 140 else fix)
                if sync_vehicle:
                    self.speed_kph = (
                        segment_speed_kph(fix, selected[index + 1], self.args.rate)
                        if index + 1 < len(selected) else 0
                    )
                result['points_sent'] += 1
                result['last_elapsed_seconds'] = fix.elapsed
            if self.process is not None:
                self.process.wait(timeout=30)
                self.reader.join(timeout=5)
                log = (output / 'instrumentation.log').read_text()
                done = 'trip_recorded' if integrated else 'movement_verified'
                if 'OK (1 test)' not in log or 'gpxPhase=' + done not in log:
                    raise RuntimeError('GPX guidance verification failed; see instrumentation.log')
            if integrated:
                rows = [json.loads(line.split('tripTrace=', 1)[1]) for line in log.splitlines()
                        if line.startswith('INSTRUMENTATION_STATUS: tripTrace=')]
                (output / 'trip-trace.json').write_text(json.dumps(rows, indent=2))
                result['trace_samples'] = len(rows)
                result['phases'] = phases
                if not rows:
                    raise RuntimeError('No trip trace samples were collected')
                if self.args.verify_trip:
                    result['checks'] = verify_trip_trace(rows, phases)
                    failed = [name for name, passed in result['checks'].items() if not passed]
                    if failed:
                        raise RuntimeError('Trip trace failed checks: ' + ', '.join(failed))
            elif verify:
                for name in ['gpsDisplacementMeters', 'remainingKilometersBefore', 'remainingKilometersAfter']:
                    match = re.search(r'INSTRUMENTATION_STATUS: ' + name + r'=([^\n]+)', log)
                    if match:
                        result[name] = float(match[1])
                screenshot = subprocess.check_output(
                    [self.adb_path, '-s', self.args.serial, 'exec-out', 'run-as', PACKAGE,
                     '--user', user, 'cat', 'files/gpx-navigation.png'], timeout=20)
                if not screenshot.startswith(b'\x89PNG\r\n\x1a\n'):
                    raise RuntimeError('Instrumentation did not produce a PNG screenshot')
                (output / 'guiding.png').write_bytes(screenshot)
            if self.fixture_errors:
                raise RuntimeError('Vehicle fixture failed: ' + self.fixture_errors[0])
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
                    self.console('/vehicle/controls?speed=0', 'PUT')
                    self.console('/vehicle/gear?gear=' + gear, 'PUT')
                    if integrated:
                        self.console('/vehicle/odometer?remaining_range_m=' + str(
                            original_console['odometer']['remaining_range_m']), 'PUT')
                        self.console('/vehicle/ev-battery?field=soc&value=' + str(
                            original_console['ev_battery']['state_of_charge']), 'PUT')
                    self.console('/vehicle/controls?speed=' + str(original_console['controls']['speed_kph']), 'PUT')
                    (output / 'console-after.json').write_text(json.dumps(self.console('/vehicle/state'), indent=2))
            except Exception as error:
                restore_errors.append('Vehicle inputs: ' + str(error))
            if monitor is not None:
                monitor.shutdown()
                monitor.server_close()
            if sync_vehicle and original_console is not None:
                try:
                    self.console(self.session_path + '&closing=1', 'POST')
                except Exception as error:
                    restore_errors.append('Vehicle session: ' + str(error))
            try:
                if original_fix is not None:
                    self.gps(original_fix)
                    result['restored_gps'] = True
            except Exception as error:
                restore_errors.append('GPS coordinates: ' + str(error))
            try:
                if journey_user is not None:
                    self.restore_journey(journey_user, original_record)
                    result['restored_recent_journey'] = self.recent_journey(journey_user) == original_record
                    if not result['restored_recent_journey']:
                        restore_errors.append('Recent journey: restored bytes differ')
            except Exception as error:
                restore_errors.append('Recent journey: ' + str(error))
            try:
                if console_forward_created:
                    self.adb('forward', '--remove', f'tcp:{self.args.console_port}')
            except Exception as error:
                restore_errors.append('Virtual Console forwarding: ' + str(error))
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
    parser.add_argument('--console-port', type=int, default=8088, help='Local forwarding port for the Virtual Console')
    parser.add_argument('--monitor-port', type=int, default=8089, help='Read-only Virtual Console port for demo modes')
    parser.add_argument('--start-seconds', type=float, default=0)
    parser.add_argument('--duration', type=float, help='GPX seconds to replay, or wall-clock seconds with --follow-gps')
    parser.add_argument('--rate', type=float, default=1, help='Playback speed; verification requires 1X')
    parser.add_argument('--inspect', action='store_true', help='Validate and describe GPX without changing the emulator')
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument('--sync-vehicle', action='store_true', help='Replay GPX with Drive and matching vehicle speed')
    modes.add_argument('--follow-gps', action='store_true', help='Mirror live emulator GPS speed while Extended Controls plays a route')
    modes.add_argument('--verify-navigation', action='store_true', help='Verify Kakao guidance with Park inputs')
    modes.add_argument('--verify-trip', action='store_true', help='Run the synchronized GPS and vehicle fixture')
    modes.add_argument('--measure-trip', action='store_true', help='Record the synchronized fixture before checking events')
    parser.add_argument('--output', type=Path, default=ROOT / 'logs/gildongi-gpx' / time.strftime('%Y%m%d-%H%M%S'))
    args = parser.parse_args()
    if not 1 <= args.console_port <= 65535:
        parser.error('Console port must be between 1 and 65535')
    if (args.sync_vehicle or args.follow_gps) and (
        not 1 <= args.monitor_port <= 65535 or args.monitor_port == args.console_port
    ):
        parser.error('Monitor port must be between 1 and 65535 and differ from the console port')
    if not math.isfinite(args.rate) or args.rate <= 0 or not math.isfinite(args.start_seconds) or args.start_seconds < 0:
        parser.error('Rate must be positive and start time must be nonnegative')
    if args.duration is not None and (not math.isfinite(args.duration) or args.duration <= 0):
        parser.error('Duration must be positive')
    if args.follow_gps:
        if args.inspect or args.start_seconds != 0 or args.rate != 1 or args.gpx != DEFAULT_GPX:
            parser.error('--follow-gps uses the emulator playback controls for GPX selection, start time and rate')
        Replay(args).run([])
        return
    points = read_track(args.gpx)
    if args.inspect:
        print(json.dumps({'points': len(points), 'duration_seconds': points[-1].elapsed,
                          'first': points[0].__dict__, 'last': points[-1].__dict__}, indent=2))
        return
    if args.verify_navigation or args.verify_trip or args.measure_trip:
        if args.gpx.resolve() != DEFAULT_GPX.resolve() or args.start_seconds != 0 or args.rate != 1:
            parser.error('Guidance verification uses the default Ilsan–Gunsan GPX from the start at 1X')
        if args.verify_trip or args.measure_trip:
            if args.duration is not None:
                parser.error('Trip verification has a fixed duration')
            if len(points) <= TRIP_DURATION or any(
                fix.elapsed != index for index, fix in enumerate(points[:TRIP_DURATION + 1])
            ):
                parser.error('Trip verification requires the 1 Hz GPX fixture')
            args.duration = TRIP_DURATION
        elif args.duration is None:
            args.duration = 120
        if args.duration < 90:
            parser.error('Guidance verification needs at least 90 GPX seconds')
    Replay(args).run(points)


if __name__ == '__main__':
    try:
        main()
    except KeyboardInterrupt:
        raise SystemExit(130) from None
