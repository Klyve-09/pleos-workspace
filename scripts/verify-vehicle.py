#!/usr/bin/env python3
"""Check real Vehicle SDK reads and listener callbacks in the official sample."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import threading
import time
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
LOGS = ROOT / "logs"
ADB = str(Path.home() / "Android/Sdk/platform-tools/adb")
DEVICE = os.environ.get("PLEOS_DEVICE", "emulator-5554")
PACKAGE = "ai.pleos.playground.sample.vehicle"
ORIGIN = "http://127.0.0.1:8088"


def adb(*args):
    return subprocess.check_output([ADB, "-s", DEVICE, *args], text=True, timeout=30)


def request(path, method="GET"):
    with urllib.request.urlopen(urllib.request.Request(ORIGIN + path, method=method), timeout=10) as response:
        return json.load(response)


def ui():
    # During an activity transition UI Automator can return success without
    # creating an XML file. Wait for a valid hierarchy before inspecting it.
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/pleos-vehicle-check.xml")
        data = adb("exec-out", "cat", "/sdcard/pleos-vehicle-check.xml")
        try:
            return ET.fromstring(data)
        except ET.ParseError:
            time.sleep(0.5)
    raise RuntimeError("Android UI hierarchy is not ready")


def texts(view):
    return [n.attrib.get("text", "") for n in view.iter("node")]


def bounds(node):
    return list(map(int, re.findall(r"\d+", node.attrib["bounds"])))


def wait_text(fragment, name):
    deadline = time.monotonic() + 25
    while True:
        view = ui()
        if any(fragment in text for text in texts(view)):
            (LOGS / f"vehicle-{name}.xml").write_bytes(ET.tostring(view))
            return view
        if time.monotonic() > deadline:
            (LOGS / "vehicle-unexpected-ui.xml").write_bytes(ET.tostring(view))
            raise RuntimeError(f"Expected SDK UI result not received: {fragment}")
        time.sleep(0.3)


def tap_text(label, upward=False):
    for _ in range(5):
        view = ui()
        nodes = [n for n in view.iter("node") if n.attrib.get("text") == label]
        if nodes:
            x1, y1, x2, y2 = bounds(nodes[0])
            adb("shell", "input", "-d", "0", "tap", str((x1+x2)//2), str((y1+y2)//2))
            return
        scrolls = [n for n in view.iter("node") if n.attrib.get("scrollable") == "true"]
        if not scrolls:
            break
        node = max(scrolls, key=lambda n: (bounds(n)[2]-bounds(n)[0]) * (bounds(n)[3]-bounds(n)[1]))
        x1, y1, x2, y2 = bounds(node)
        start, end = (y1+80, y2-80) if upward else (y2-80, y1+80)
        adb("shell", "input", "-d", "0", "swipe", str((x1+x2)//2), str(start),
            str((x1+x2)//2), str(end), "350")
        time.sleep(0.2)
    raise RuntimeError(f"Sample control is not visible: {label}")


def set_door(opened):
    action = "open" if opened else "close"
    result = subprocess.check_output([sys.executable, str(ROOT / "scripts/vehicle-state.py"), action], text=True)
    return json.loads(result)


def screenshot(name):
    data = subprocess.check_output([ADB, "-s", DEVICE, "exec-out", "screencap", "-p"], timeout=20)
    (LOGS / f"vehicle-{name}.png").write_bytes(data)


def main():
    LOGS.mkdir(exist_ok=True)
    adb("forward", "tcp:8088", "tcp:8088")
    baseline = request("/vehicle/state")["body"]["doors"]["front_left"]
    client = f"pleos-sdk-verification-{os.getpid()}"
    stopped = threading.Event()
    subscribed = False
    report = {"device": DEVICE, "area": "ROW_1_LEFT", "initial_open": baseline, "steps": []}

    def heartbeat():
        while not stopped.is_set():
            try:
                request("/browser/session?client=" + client, "POST")
            except OSError:
                pass
            stopped.wait(0.8)

    thread = threading.Thread(target=heartbeat, daemon=True)
    thread.start()
    try:
        print("Launching official sample on display 0", flush=True)
        adb("shell", "am", "start", "-S", "--display", "0", "-n", PACKAGE + "/.MainActivity")
        wait_text("Door Position", "home")
        tap_text("Door Position")
        wait_text("Door position read:", "initial-read")

        changed = not baseline
        print("Checking console change followed by an explicit SDK read", flush=True)
        control = set_door(changed)
        tap_text("Refresh", upward=True)
        wait_text(f"Door position read: {int(changed)}", "explicit-read")
        screenshot("explicit-read")
        report["steps"].append({"check": "explicit_read", "console": control,
                                "sdk_value": int(changed), "passed": True})

        print("Registering listener and checking two actual update callbacks", flush=True)
        tap_text("Start updates")
        subscribed = True
        wait_text("Receiving vehicle updates", "subscribed")
        for name, value in [("listener-first", baseline), ("listener-second", changed)]:
            control = set_door(value)
            wait_text(f"Door update: {int(value)}", name)
            screenshot(name)
            report["steps"].append({"check": name, "console": control,
                                    "sdk_callback_value": int(value), "passed": True})

        print("Stopping updates and restoring the initial door state", flush=True)
        tap_text("Stop updates")
        subscribed = False
        wait_text("Updates are stopped", "unsubscribed")
        set_door(baseline)
        tap_text("Refresh", upward=True)
        wait_text(f"Door position read: {int(baseline)}", "restored")
        screenshot("restored")
        report.update(passed=True, initial_state_restored=True, subscriptions_stopped=True)
        print("VEHICLE SDK READ AND LISTENER CHECKS PASSED", flush=True)
    except Exception as error:
        report.update(passed=False, error=str(error))
        raise
    finally:
        try:
            if subscribed:
                try:
                    tap_text("Stop updates")
                except Exception:
                    adb("shell", "am", "force-stop", "--user", "current", PACKAGE)
            set_door(baseline)
        finally:
            stopped.set()
            thread.join(timeout=2)
            try:
                request("/browser/session?client=" + client + "&closing=1", "POST")
            finally:
                (LOGS / "vehicle-api-results.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")


if __name__ == "__main__":
    main()
