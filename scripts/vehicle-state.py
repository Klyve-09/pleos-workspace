#!/usr/bin/env python3
"""Read or simulate a door signal through the local Pleos Virtual Console."""
import argparse
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

ORIGIN = "http://127.0.0.1:8088"


def request(path, method="GET"):
    req = urllib.request.Request(ORIGIN + path, method=method)
    with urllib.request.urlopen(req, timeout=10) as response:
        return json.load(response)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["status", "open", "close"])
    parser.add_argument("--area", choices=["front_left", "front_right", "rear_left", "rear_right"],
                        default="front_left")
    args = parser.parse_args()
    if args.action == "status":
        body = request("/vehicle/state")["body"]
        result = {key: body[key] for key in ["doors", "emulator_active", "source", "timestamp_ms"]}
        result["door_signal_ready"] = body["dds_ready"]["door_position"]
    else:
        # The official web UI also sends this heartbeat. The guest only
        # publishes simulated signals while a console client is active.
        request("/browser/session?client=pleos-cli", "POST")
        for _ in range(20):
            body = request("/vehicle/state")["body"]
            if body["emulator_active"] and body["dds_ready"]["door_position"]:
                break
            time.sleep(0.1)
        else:
            raise RuntimeError("The console's door signal publisher is not ready")
        catalog = request("/vehicle/catalog")
        feature = next(f for f in catalog["features"] if f["id"] == "door-pos")
        field = feature["control"]["field_by_area"][args.area]
        opened = args.action == "open"
        query = urllib.parse.urlencode({field: str(opened).lower()})
        response = request(feature["write_endpoint"] + "?" + query, "PUT")
        for _ in range(20):
            actual = request("/vehicle/state")["body"]["doors"][args.area]
            if actual == opened:
                break
            time.sleep(0.1)
        if actual != opened:
            raise RuntimeError(f"Console readback for {args.area} is {actual}, expected {opened}")
        result = {"area": args.area, "requested_open": opened,
                  "console_readback": actual, "signal_publisher_ready": True,
                  "accepted": response.get("ok", True)}
    print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, urllib.error.URLError, KeyError, StopIteration) as error:
        print(f"Vehicle console error: {error}", file=sys.stderr)
        sys.exit(1)
