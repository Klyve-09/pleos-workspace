#!/usr/bin/env python3
"""Use the official Host Display Bridge and FormFactorConsole HTTP APIs."""
import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.request

# DP sizes and DPI from the v2.1.0 FormFactorConsole window-policy.js.
PRESETS = {
    "connect-s-17": ((1700, 1184), (840, 1184), 160),
    "connect-s-14-6": ((1360, 948), (672, 948), 200),
    "connect-s-12-9": ((1274, 855), (628, 855), 160),
    "connect-ws-24-6": ((1640, 810), (800, 810), 160),
    "connect-we-24-6": ((1640, 1400), (800, 1400), 160),
    "connect-wf-18-7": ((1256, 800), (648, 800), 200),
}
BRIDGE = "http://127.0.0.1:8096"
CONSOLE = "http://127.0.0.1:8095"


def request(origin, path, body=None):
    req = urllib.request.Request(
        origin + path,
        data=json.dumps(body).encode() if body is not None else None,
        headers={"Content-Type": "application/json"},
        method="PUT" if body is not None else "GET",
    )
    try:
        with urllib.request.urlopen(req, timeout=15) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        raise RuntimeError(error.read().decode()) from error


def hypr_json(command):
    return json.loads(subprocess.check_output(["hyprctl", command, "-j"], text=True))


def center_window(width, height):
    """Qt may place DISPLAY2 beyond the right edge of a Hyprland laptop."""
    if not os.environ.get("HYPRLAND_INSTANCE_SIGNATURE") or not shutil.which("hyprctl"):
        return None
    for _ in range(20):
        clients = hypr_json("clients")
        parents = [c for c in clients if c["class"] == "Emulator" and
                   c["title"].startswith("Android Emulator - Pleos_Connect_v2_1:5554")]
        windows = [c for c in clients if c["title"] == "Display 2" and
                   any(c["pid"] == parent["pid"] for parent in parents)]
        if windows:
            break
        time.sleep(0.1)
    if not windows:
        return None
    address = windows[0]["address"]
    if not re.fullmatch(r"0x[0-9a-fA-F]+", address):
        raise RuntimeError("Unexpected Hyprland window address")
    monitors = hypr_json("monitors")
    monitor = next((m for m in monitors if m["focused"]), monitors[0])
    screen_w = monitor["width"] / monitor["scale"]
    screen_h = monitor["height"] / monitor["scale"]
    factor = min(1, screen_w * 0.75 / width, screen_h * 0.8 / height)
    window_w, window_h = round(width * factor), round(height * factor)
    left = round(monitor["x"] + (screen_w - window_w) / 2)
    top = round(monitor["y"] + (screen_h - window_h) / 2)
    # Resize first: Hyprland keeps the floating window's center when resizing.
    for action, x, y in [("resize", window_w, window_h), ("move", left, top)]:
        code = (f'hl.dsp.window.{action}({{ window = "address:{address}", '
                f'x = {x}, y = {y} }})')
        result = subprocess.check_output(["hyprctl", "dispatch", code], text=True)
        if result.strip() != "ok":
            raise RuntimeError(result.strip())
    subprocess.run(["hyprctl", "dispatch",
                    f'hl.dsp.focus({{ window = "address:{address}" }})'],
                   check=True, stdout=subprocess.DEVNULL)
    return {"title": "Display 2", "width": window_w, "height": window_h}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["status", "create", "open-apps", "remove"])
    parser.add_argument("--preset", choices=PRESETS, default="connect-s-12-9")
    parser.add_argument("--orientation", choices=["portrait", "landscape"], default="portrait")
    args = parser.parse_args()
    if args.action == "status":
        result = request(BRIDGE, "/api/window-policy/display")
    elif args.action == "remove":
        result = request(BRIDGE, "/api/window-policy/display")
        if result["created"]:
            # Match the official UI: stop apps on DISPLAY2 before deleting it.
            request(CONSOLE, "/api/window-policy/display/apps/force-stop", {
                "width": result["width"], "height": result["height"],
            })
            result = request(BRIDGE, "/api/window-policy/display/remove", {})
    else:
        if args.action == "create":
            landscape, portrait, dpi = PRESETS[args.preset]
            dp_width, dp_height = portrait if args.orientation == "portrait" else landscape
            result = request(BRIDGE, "/api/window-policy/display/create", {
                "width": (dp_width * dpi + 80) // 160,
                "height": (dp_height * dpi + 80) // 160,
                "dpi": dpi, "orientation": args.orientation,
            })
            time.sleep(0.5)
        else:
            result = request(BRIDGE, "/api/window-policy/display")
            if not result["created"]:
                raise RuntimeError("Create DISPLAY2 before opening its app list")
        result["app_launcher"] = request(CONSOLE, "/api/window-policy/display/app-launcher", {
            "width": result["width"], "height": result["height"],
        })
        result["host_window"] = center_window(result["width"], result["height"])
    print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, urllib.error.URLError, OSError) as error:
        print(f"Form factor error: {error}", file=sys.stderr)
        sys.exit(1)
