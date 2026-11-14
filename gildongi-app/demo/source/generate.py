#!/usr/bin/env python3
"""Generate a matched 1 Hz GPX and vehicle CSV from the checked-in route and scenes."""
import bisect
import csv
from datetime import datetime, timedelta, timezone
import json
import math
from pathlib import Path
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
# Outputs live one level up, next to follow.py and the README.
GPX = HERE.parent / "ilsan-seoul-50min.gpx"
VEHICLE = HERE.parent / "vehicle.csv"
FIELDS = ["elapsed_s", "phase", "gear", "speed_kph", "battery_percent", "range_m", "feed_window"]


def distance_m(a, b):
    """Great-circle distance for [longitude, latitude] pairs."""
    lat1, lat2 = math.radians(a[1]), math.radians(b[1])
    h = math.sin((lat2 - lat1) / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin(
        math.radians(b[0] - a[0]) / 2
    ) ** 2
    return 12_742_000 * math.asin(math.sqrt(min(1, h)))


def read_scenario():
    scenario = json.loads((HERE / "scenario.json").read_text())
    end = 0
    for phase in scenario["phases"]:
        assert phase["start_seconds"] == end, "Phases must be contiguous"
        end = phase["end_seconds"]
        assert end > phase["start_seconds"]
        assert phase["gear"] in ("Park", "Drive")
        assert phase["distance_fraction"] >= 0
        assert not phase["feed_window"] or phase["gear"] == "Park"
        assert phase["gear"] != "Park" or phase["distance_fraction"] == 0
    assert end == scenario["duration_seconds"] == 3000
    assert scenario["sample_interval_seconds"] == 1
    assert math.isclose(sum(p["distance_fraction"] for p in scenario["phases"]), 1)
    cadence = scenario["feed_cadence"]
    interval, parked = cadence["interval_seconds"], cadence["park_seconds"]
    assert 0 < parked < interval and cadence["reference_rate"] > 0
    stops = [p for p in scenario["phases"] if p["feed_window"]]
    assert [p["start_seconds"] for p in stops] == list(range(0, end, interval))
    assert all(p["end_seconds"] - p["start_seconds"] == parked for p in stops[:-1])
    assert stops[-1]["end_seconds"] == end
    return scenario


def build_samples():
    scenario = read_scenario()
    route = json.loads((HERE / "route.geojson").read_text())["geometry"]["coordinates"]
    cumulative = [0.0]
    for a, b in zip(route, route[1:]):
        cumulative.append(cumulative[-1] + distance_m(a, b))

    def coordinate(meters):
        index = min(len(route) - 1, bisect.bisect_right(cumulative, meters))
        start, finish = cumulative[index - 1:index + 1]
        ratio = (meters - start) / (finish - start) if finish > start else 0
        return tuple(round(a + (b - a) * ratio, 8) for a, b in zip(route[index - 1], route[index]))

    samples = []
    traveled = 0.0
    for phase in scenario["phases"]:
        count = phase["end_seconds"] - phase["start_seconds"]
        # Ten-second ramps avoid jumping from a parked scene straight to cruising speed.
        weights = [0.5 - 0.5 * math.cos(math.pi * min(1, (i + 0.5) / 10, (count - i - 0.5) / 10))
                   for i in range(count)]
        total_weight = sum(weights)
        distance = cumulative[-1] * phase["distance_fraction"]
        for index, weight in enumerate(weights):
            samples.append({"elapsed_s": phase["start_seconds"] + index,
                            "phase": phase["id"], "gear": phase["gear"],
                            "coordinate": coordinate(traveled), "traveled_m": traveled,
                            "feed_window": int(phase["feed_window"])})
            traveled += distance * weight / total_weight
    samples.append({**samples[-1], "elapsed_s": scenario["duration_seconds"],
                    "coordinate": tuple(route[-1]), "traveled_m": cumulative[-1]})
    for index, sample in enumerate(samples):
        after = samples[min(index + 1, len(samples) - 1)]
        sample["speed_kph"] = round(distance_m(sample["coordinate"], after["coordinate"]) * 3.6, 3)
        ratio = sample["traveled_m"] / cumulative[-1]
        sample["battery_percent"] = round(scenario["initial_battery_percent"] + ratio * (
            scenario["final_battery_percent"] - scenario["initial_battery_percent"]), 2)
        sample["range_m"] = round(scenario["initial_range_m"] - sample["traveled_m"])
    return scenario, samples


def main():
    scenario, samples = build_samples()
    namespace = "http://www.topografix.com/GPX/1/1"
    ET.register_namespace("", namespace)
    root = ET.Element(f"{{{namespace}}}gpx", {"version": "1.1", "creator": "Gildongi demo/source/generate.py"})
    metadata = ET.SubElement(root, "metadata")
    ET.SubElement(metadata, "name").text = scenario["name"]
    ET.SubElement(metadata, "desc").text = (
        "OpenStreetMap/OSRM geometry; synthetic 50-minute timing, stops and vehicle inputs. "
        "Data © OpenStreetMap contributors, ODbL 1.0. https://www.openstreetmap.org/copyright"
    )
    track = ET.SubElement(root, "trk")
    ET.SubElement(track, "name").text = scenario["name"]
    segment = ET.SubElement(track, "trkseg")
    origin = datetime.fromisoformat(scenario["gpx_start_time"])
    with VEHICLE.open("w", newline="") as handle:
        writer = csv.DictWriter(handle, FIELDS, extrasaction="ignore", lineterminator="\n")
        writer.writeheader()
        for sample in samples:
            longitude, latitude = sample["coordinate"]
            point = ET.SubElement(segment, "trkpt", {"lat": f"{latitude:.8f}", "lon": f"{longitude:.8f}"})
            stamp = (origin + timedelta(seconds=sample["elapsed_s"])).astimezone(timezone.utc)
            ET.SubElement(point, "time").text = stamp.isoformat().replace("+00:00", "Z")
            writer.writerow(sample)
    ET.indent(root, space="  ")
    ET.ElementTree(root).write(GPX, encoding="utf-8", xml_declaration=True)
    print(f"Generated {len(samples)} matched points: {GPX.name}, {VEHICLE.name}")


if __name__ == "__main__":
    main()
