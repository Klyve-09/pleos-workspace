#!/usr/bin/env python3
"""Inject a known Korean WAV into the emulator microphone and verify the real STT or command UI."""
import argparse
import glob
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import threading
import time
import wave

ROOT = Path(__file__).resolve().parents[1]


def varint(value):
    result = bytearray()
    while value > 127:
        result.append((value & 127) | 128)
        value >>= 7
    return bytes(result + bytes([value]))


def field(number, data):
    return varint((number << 3) | 2) + varint(len(data)) + data


def inject(audio, port):
    import grpc
    endpoint = None
    for root in (Path(tempfile.gettempdir()), Path.home() / 'Library/Caches/TemporaryItems'):
        for filename in glob.glob(str(root / 'avd/running/pid_*.ini')):
            values = dict(line.strip().split('=', 1) for line in Path(filename).read_text().splitlines() if '=' in line)
            if values.get('grpc.port') == str(port) and values.get('grpc.token'):
                endpoint = values
    if endpoint is None:
        raise RuntimeError('Authenticated emulator discovery file not found')
    with wave.open(str(audio)) as recording:
        if (recording.getnchannels(), recording.getsampwidth(), recording.getframerate()) != (1, 2, 16000):
            raise ValueError('Use a mono 16-bit 16000 Hz PCM WAV')
        samples = recording.readframes(recording.getnframes())
    samples = b'\0' * 64000 + samples + b'\0' * 64000
    audio_format = b'\x08' + varint(16000) + b'\x18\x01'

    def packets():
        deadline = time.monotonic()
        for offset in range(0, len(samples), 3200):
            yield field(1, audio_format) + field(3, samples[offset:offset + 3200])
            deadline += 0.1
            time.sleep(max(0, deadline - time.monotonic()))

    # Default delivery is supported by this image; MODE_REAL_TIME is not used.
    with grpc.insecure_channel('127.0.0.1:' + str(port)) as channel:
        channel.stream_unary('/android.emulation.control.EmulatorController/injectAudio')(
            packets(), metadata=[('authorization', 'Bearer ' + endpoint['grpc.token'])], timeout=15,
        )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--audio', type=Path, required=True)
    parser.add_argument('--run-microphone-repro', action='store_true')
    parser.add_argument('--sdk-only', action='store_true', help='Verify final STT text without a Jev relay')
    parser.add_argument('--serial', default='emulator-5554')
    parser.add_argument('--grpc-port', type=int, default=8554)
    parser.add_argument('--output', type=Path, default=ROOT / 'logs/gildongi-voice-verification.log')
    args = parser.parse_args()
    if not args.run_microphone_repro:
        parser.error('Direct STT tests are deferred after an emulator microphone crash; see docs/research/pleos-emulator-stt-injection-crash.md')
    # Import before launching instrumentation so a missing optional dependency cannot leave a test listening.
    import grpc  # noqa: F401
    sdk = Path(os.environ.get('ANDROID_HOME', Path.home() / 'Library/Android/sdk'))
    adb = shutil.which('adb') or str(sdk / 'platform-tools/adb')
    user = subprocess.check_output([adb, '-s', args.serial, 'shell', 'am', 'get-current-user'], text=True).strip()
    test = ('SdkIntegrationTest#recognizesInjectedMicrophoneAudio' if args.sdk_only else
            'HomeScreenTest#injectedVoiceCommandClosesTheRecommendationCard')
    flag = 'injectAudio' if args.sdk_only else 'voiceAudio'
    command = [adb, '-s', args.serial, 'shell', 'am', 'instrument', '--user', user, '-w', '-r',
               '-e', 'class', 'dev.klyves.pleos.gildongi.' + test, '-e', flag, 'true', '-e', 'testDirectStt', 'true',
               'dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner']
    process = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, bufsize=1)
    timer = threading.Timer(45, process.kill)
    timer.start()
    lines, errors = [], []
    thread = None

    def run_injector():
        try:
            inject(args.audio, args.grpc_port)
        except Exception as error:
            errors.append(type(error).__name__)

    try:
        for line in process.stdout:
            lines.append(line)
            if 'microphone=READY' in line and thread is None:
                thread = threading.Thread(target=run_injector)
                thread.start()
        process.wait()
    finally:
        timer.cancel()
        if thread:
            thread.join(timeout=16)
    text = ''.join(lines)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(text)
    print(text[-2500:])
    if errors or thread is None or 'OK (1 test)' not in text or 'FAILURES!!!' in text:
        raise SystemExit('Voice verification failed; injector errors: ' + str(errors))


if __name__ == '__main__':
    main()
