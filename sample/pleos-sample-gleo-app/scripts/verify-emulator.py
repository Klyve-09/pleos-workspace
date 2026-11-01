#!/usr/bin/env python3
"""Build, install, and run protocol + UI tests on the active Android user."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import time
from adb_helpers import Device, PACKAGE, ROOT, find_sdk


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial")
    parser.add_argument("--user", default="current")
    parser.add_argument("--skip-build", action="store_true")
    args = parser.parse_args()
    evidence = ROOT / "build/verification"
    evidence.mkdir(parents=True, exist_ok=True)
    environment = dict(os.environ)
    sdk = find_sdk()
    if sdk:
        environment.setdefault("ANDROID_HOME", str(sdk))
        environment.setdefault("ANDROID_SDK_ROOT", str(sdk))
    if not args.skip_build:
        command = [str(ROOT / "gradlew"), "-p", str(ROOT), "--console=plain", "--max-workers=2",
                   ":app:assembleDebug", ":app:testDebugUnitTest", ":app:lintDebug", ":app:assembleDebugAndroidTest"]
        with (evidence / "build.txt").open("w") as log:
            subprocess.run(command, env=environment, stdout=log, stderr=subprocess.STDOUT, check=True)
    device = Device(args.serial, args.user)
    apk = ROOT / "app/build/outputs/apk/debug/app-debug.apk"
    test_apk = ROOT / "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
    device.command("install", "--user", device.user, "-r", str(apk))
    device.command("install", "--user", device.user, "-r", "-t", str(test_apk))
    device.shell("cmd", "voiceinteraction", "hide", check=False)
    result = device.shell("am", "instrument", "--user", device.user, "-w", "-r",
                          PACKAGE + ".test/androidx.test.runner.AndroidJUnitRunner", timeout=240)
    (evidence / "instrumentation.txt").write_text(result)
    print(result)
    passed = "OK (" in result and "FAILURES!!!" not in result and "INSTRUMENTATION_FAILED" not in result
    report = {
        "device": device.serial, "androidUser": device.user,
        "androidApi": device.shell("getprop", "ro.build.version.sdk").strip(),
        "instrumentationPassed": passed,
        "apk": str(apk), "apkSha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "scope": "Real Activity/Receiver IPC, validation, Callback JSON, lifecycle and Espresso screen interactions.",
        "liveGleoConversationVerified": False,
    }
    device.shell("am", "start", "--user", device.user, "-n", PACKAGE + "/.MainActivity")
    time.sleep(1)
    device.screenshot(evidence / "screen.png")
    report["screenshot"] = str(evidence / "screen.png")
    report["finalSnapshot"] = device.snapshot()
    (evidence / "results.json").write_text(json.dumps(report, ensure_ascii=False, indent=2))
    print("Evidence:", evidence)
    if not passed:
        raise RuntimeError("Instrumentation tests failed. See build/verification/instrumentation.txt.")


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, subprocess.SubprocessError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
