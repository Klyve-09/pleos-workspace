#!/usr/bin/env python3
"""Verify Gildongi SDK callbacks and driving UI on a running Pleos emulator; restore console inputs."""
import argparse
import json
import os
from pathlib import Path
import shlex
import shutil
import subprocess
import threading
import time
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = 'dev.klyves.pleos.gildongi'
RUNNER = PACKAGE + '.test/androidx.test.runner.AndroidJUnitRunner'
JOURNEY = '군산으로 여행 중'
RECENT_JOURNEY = 'files/recent-journey.json'
CONSOLE_SESSION = '/browser/session?client=gildongi-sdk-verification'


def console(path, method='GET'):
    request = urllib.request.Request('http://127.0.0.1:8088' + path, method=method)
    with urllib.request.urlopen(request, timeout=10) as response:
        return json.load(response)


class Verification:
    def __init__(self, serial, output):
        sdk = Path(os.environ.get('ANDROID_HOME', Path.home() / 'Library/Android/sdk'))
        self.adb_path = shutil.which('adb') or str(sdk / 'platform-tools/adb')
        self.serial = serial
        self.output = output
        output.mkdir(parents=True, exist_ok=True)
        self.user = self.adb('shell', 'am', 'get-current-user').strip()
        self.desired_speed = 0
        self.stop = threading.Event()
        self.thread = threading.Thread(target=self.publish)
        self.results = []

    def adb(self, *args):
        return subprocess.check_output([self.adb_path, '-s', self.serial, *args], text=True)

    def publish(self):
        while not self.stop.is_set():
            try:
                console(CONSOLE_SESSION, 'POST')
                console('/vehicle/controls?speed=' + str(self.desired_speed), 'PUT')
            except Exception:
                pass
            self.stop.wait(0.3)

    def instrument(self, name, **arguments):
        # Finish the previous UI task before starting instrumentation. On Reverse, the
        # platform may otherwise remove that task after the new test process starts.
        self.adb('shell', 'am', 'force-stop', '--user', self.user, PACKAGE)
        time.sleep(0.8)
        args = ['shell', 'am', 'instrument', '--user', self.user, '-w', '-r', '-e', 'class',
                PACKAGE + '.SdkIntegrationTest#' + name]
        for key, value in arguments.items():
            args += ['-e', key, str(value)]
        text = self.adb(*args, RUNNER)
        (self.output / (name + '-' + str(len(self.results)) + '.log')).write_text(text)
        if 'FAILURES!!!' in text or 'OK (1 test)' not in text:
            raise RuntimeError('Instrumentation failed: ' + text[-2000:])
        self.results.append({'test': name, 'arguments': arguments, 'passed': True})

    def ui(self, name, expected):
        parked_actions = {'더보기', '추천 받기', '추천 옵션'}
        required = {JOURNEY, expected, '62%', '286 km'}
        hidden = {'차량 정보 읽기', '카페', '주차장'}
        if name == 'parked':
            required.update(parked_actions)
        else:
            required.add('추천 · 정차 시')
            hidden.update(parked_actions | {'목적지 선택', '안내 옵션'})
        self.adb('shell', 'am', 'start', '-W', '--user', self.user, '-n', PACKAGE + '/.MainActivity',
                 '-a', PACKAGE + '.OPEN_JOURNEY_CONTEXT', '--es', 'situationText', shlex.quote(JOURNEY))
        deadline = time.monotonic() + 15
        while True:
            self.adb('shell', 'uiautomator', 'dump', '/sdcard/gildongi-sdk-ui.xml')
            xml = self.adb('shell', 'cat', '/sdcard/gildongi-sdk-ui.xml')
            texts = {node.get('text', '') for node in ET.fromstring(xml).iter('node')}
            missing, unexpected = required - texts, hidden & texts
            if (not missing and not unexpected) or time.monotonic() >= deadline:
                break
        (self.output / (name + '.xml')).write_text(xml)
        if missing or unexpected:
            raise AssertionError(f'{name}: missing {missing}, unexpected {unexpected}')
        image = subprocess.check_output([self.adb_path, '-s', self.serial, 'exec-out', 'screencap', '-p'])
        (self.output / (name + '.png')).write_bytes(image)
        self.results.append({'test': 'ui-' + name, 'passed': True})

    def run(self):
        self.adb('forward', 'tcp:8088', 'tcp:8088')
        initial = console('/vehicle/state')
        (self.output / 'console-before.json').write_text(json.dumps(initial, indent=2))
        original_gear = (initial['gear'].get('actual') or {}).get('value')
        # A cold-boot console may not have received a selected gear yet. In that
        # test-only case, finish in Park rather than leaving the Reverse fixture active.
        restore_gear = original_gear or 'Park'
        # A Gleo request updates the latest journey. Preserve the emulator user's original record.
        self.adb('shell', 'am', 'force-stop', '--user', self.user, PACKAGE)
        app_shell = ['shell', 'run-as', PACKAGE, '--user', self.user]
        backup = self.adb(*app_shell, 'sh', '-c', shlex.quote(
            f'if [ -f {RECENT_JOURNEY} ]; then '
            'backup=$(mktemp files/.sdk-journey-XXXXXX) && '
            f'cp {RECENT_JOURNEY} "$backup" && printf "%s" "$backup"; fi',
        )).strip()
        self.thread.start()
        try:
            console(CONSOLE_SESSION, 'POST')
            self.desired_speed = 0
            console('/vehicle/gear?gear=Park', 'PUT')
            console('/vehicle/odometer?remaining_range_m=286000', 'PUT')
            console('/vehicle/ev-battery?field=soc&value=62', 'PUT')
            time.sleep(1)
            for gear, speed, name, label in [
                ('Park', 0, 'parked', '정차'),
                ('Drive', 0, 'signal-wait', '신호 대기'),
                ('Drive', 40, 'moving', '주행 중'),
                ('Reverse', 0, 'reverse', '차량 화면 사용 제한'),
            ]:
                self.desired_speed = 0
                console('/vehicle/controls?speed=0', 'PUT')
                console('/vehicle/gear?gear=' + gear, 'PUT')
                self.desired_speed = speed
                time.sleep(2)
                self.instrument('vehicleSignalsMatchConsole', gear={
                    'Park': 'PARK', 'Drive': 'DRIVE', 'Reverse': 'REVERSE',
                }[gear], speed=speed / 3.6, range=286000, battery=62)
                self.ui(name, label)
        finally:
            self.stop.set()
            self.thread.join(timeout=12)
            self.adb('shell', 'am', 'force-stop', '--user', self.user, PACKAGE)
            if backup:
                self.adb(*app_shell, 'mv', backup, RECENT_JOURNEY)
            else:
                self.adb(*app_shell, 'rm', '-f', RECENT_JOURNEY)
            console(CONSOLE_SESSION, 'POST')
            console('/vehicle/controls?speed=0', 'PUT')
            console('/vehicle/gear?gear=' + restore_gear, 'PUT')
            console('/vehicle/odometer?remaining_range_m=' + str(initial['odometer']['remaining_range_m']), 'PUT')
            console('/vehicle/ev-battery?field=soc&value=' + str(initial['ev_battery']['state_of_charge']), 'PUT')
            console('/vehicle/controls?speed=' + str(initial['controls']['speed_kph']), 'PUT')
            console(CONSOLE_SESSION + '&closing=1', 'POST')
            self.adb('shell', 'rm', '-f', '/sdcard/gildongi-sdk-ui.xml')
            (self.output / 'results.json').write_text(json.dumps(self.results, ensure_ascii=False, indent=2))
            (self.output / 'console-after.json').write_text(json.dumps(console('/vehicle/state'), indent=2))
        self.adb('shell', 'am', 'start', '--user', self.user, '-n', PACKAGE + '/.MainActivity')
        print(json.dumps(self.results, ensure_ascii=False, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', default='emulator-5554')
    parser.add_argument('--output', type=Path, default=ROOT / 'logs/gildongi-sdk-verification')
    args = parser.parse_args()
    Verification(args.serial, args.output).run()


if __name__ == '__main__':
    main()
