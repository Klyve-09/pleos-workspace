"""Small ADB helpers; remote shell arguments are quoted independently."""
import json
import os
from pathlib import Path
import shlex
import shutil
import subprocess
import time

PACKAGE = "dev.pleosws.gleosample"
ROOT = Path(__file__).resolve().parents[1]


def find_sdk():
    candidates = [
        os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT"),
        str(Path.home() / "Library/Android/sdk"), str(Path.home() / "Android/Sdk"),
    ]
    return next((Path(value) for value in candidates if value and (Path(value) / "platform-tools/adb").is_file()), None)


class Device:
    def __init__(self, serial=None, user="current"):
        sdk = find_sdk()
        self.adb = shutil.which("adb") or (str(sdk / "platform-tools/adb") if sdk else None)
        if not self.adb:
            raise RuntimeError("ADB was not found. Set ANDROID_HOME or add platform-tools to PATH.")
        if not serial:
            result = subprocess.run([self.adb, "devices"], capture_output=True, text=True, check=True)
            devices = [line.split()[0] for line in result.stdout.splitlines()[1:]
                       if len(line.split()) > 1 and line.split()[1] == "device"]
            if len(devices) != 1:
                raise RuntimeError("Specify --serial when there is not exactly one connected device.")
            serial = devices[0]
        self.serial = serial
        self.user = user
        if user == "current":
            self.user = self.shell("am", "get-current-user").strip()
        if not str(self.user).isdigit():
            raise RuntimeError("The Android user ID must be numeric or 'current'.")

    def command(self, *args, **kwargs):
        return subprocess.run([self.adb, "-s", self.serial, *map(str, args)], check=True, **kwargs)

    def shell(self, *args, check=True, timeout=20):
        # adb shell joins its arguments before invoking the Android shell.
        # Passing one shlex-quoted command preserves JSON and search text safely.
        return subprocess.run(
            [self.adb, "-s", self.serial, "shell", shlex.join(list(map(str, args)))],
            capture_output=True, text=True, check=check, timeout=timeout,
        ).stdout

    def snapshot(self):
        result = self.shell("run-as", PACKAGE, "--user", self.user, "cat", "files/diagnostics.json", check=False)
        try:
            return json.loads(result)
        except (ValueError, TypeError):
            return {"sequence": 0, "lastEvent": None}

    def wait_for_event(self, after):
        deadline = time.monotonic() + 6
        while time.monotonic() < deadline:
            snapshot = self.snapshot()
            if snapshot.get("sequence", 0) > after:
                return snapshot
            time.sleep(.1)
        raise RuntimeError("No Action result arrived. Install and open Sample Radio for the current Android user first.")

    def screenshot(self, path):
        with Path(path).open("wb") as image:
            self.command("exec-out", "screencap", "-p", stdout=image)


def schema_functions():
    schema = json.loads((ROOT / "app/src/main/assets/schema.json").read_text())
    return {item["function"]["name"]: item["function"] for item in schema["actionCalls"]}
