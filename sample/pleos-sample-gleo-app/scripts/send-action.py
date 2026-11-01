#!/usr/bin/env python3
"""Send a sample Action through its real Activity/BroadcastReceiver entry point."""
import argparse
import json
import sys
from adb_helpers import Device, PACKAGE, schema_functions


def main():
    functions = schema_functions()
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=functions)
    parser.add_argument("--params", default="{}", help="A JSON object containing the Action parameters.")
    parser.add_argument("--serial")
    parser.add_argument("--user", default="current")
    parser.add_argument("--bare", action="store_true", help="Send the unprefixed Action name from the guide examples.")
    parser.add_argument("--transport", choices=["json", "quoted-json", "extras"], default="json")
    args = parser.parse_args()
    parameters = json.loads(args.params)
    if not isinstance(parameters, dict):
        raise RuntimeError("--params must be a JSON object.")
    device = Device(args.serial, args.user)
    before = device.snapshot().get("sequence", 0)
    function = functions[args.action]
    component = "start" if function["component"] == "activity" else "broadcast"
    command = ["am", component, "--user", device.user, "-a",
               args.action if args.bare else PACKAGE + "." + args.action, "-p", PACKAGE]
    if args.transport == "extras":
        for key, value in parameters.items():
            if value is None:
                command += ["--esn", key]
            elif isinstance(value, bool):
                command += ["--ez", key, str(value).lower()]
            elif isinstance(value, (int, float)):
                command += ["--ed", key, str(value)]
            elif isinstance(value, str):
                command += ["--es", key, value]
            else:
                raise RuntimeError("Individual extras support only scalar values.")
    else:
        payload = json.dumps(parameters, ensure_ascii=False)
        if args.transport == "quoted-json":
            payload = json.dumps(payload, ensure_ascii=False)
        command += ["--es", "ACTION_PARAM", payload]
    device.shell(*command)
    snapshot = device.wait_for_event(before)
    print(json.dumps(snapshot["lastEvent"], ensure_ascii=False, indent=2))
    print("Callback dispatch is recorded above; this ADB request does not verify a live Gleo conversation.")


if __name__ == "__main__":
    try:
        main()
    except (RuntimeError, ValueError) as error:
        print(str(error), file=sys.stderr)
        sys.exit(1)
