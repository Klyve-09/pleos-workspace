#!/usr/bin/env python3
"""Build deterministic emulator tracks from the saved OSRM road geometry."""

import bisect
import csv
import json
import math
from datetime import datetime, timedelta, timezone
from pathlib import Path
from xml.sax.saxutils import escape


ROOT = Path(__file__).resolve().parent
STEM = "ilsan-station-to-gunsan-city-hall-stops"
START = datetime(2026, 11, 3, 0, 0, 0, tzinfo=timezone.utc)
ACCELERATION = 1.2  # m/s²
DECELERATION = 1.8  # m/s²


def distance(a, b):
    lon1, lat1, lon2, lat2 = map(math.radians, (*a, *b))
    h = math.sin((lat2 - lat1) / 2) ** 2
    h += math.cos(lat1) * math.cos(lat2) * math.sin((lon2 - lon1) / 2) ** 2
    return 2 * 6371008.8 * math.asin(min(1.0, math.sqrt(h)))


def timestamp(seconds):
    return (START + timedelta(seconds=seconds)).strftime("%Y-%m-%dT%H:%M:%SZ")


def main():
    source = json.loads((ROOT / "source" / "osrm-route.json").read_text())
    assert source["code"] == "Ok"
    route = source["routes"][0]
    coordinates = route["geometry"]["coordinates"]
    annotations = route["legs"][0]["annotation"]
    steps = route["legs"][0]["steps"]
    assert len(coordinates) == len(annotations["duration"]) + 1

    cumulative = [0.0]
    for a, b in zip(coordinates, coordinates[1:]):
        cumulative.append(cumulative[-1] + distance(a, b))
    total = cumulative[-1]

    def at_position(position):
        if position >= total:
            return tuple(coordinates[-1])
        i = min(bisect.bisect_right(cumulative, position) - 1, len(coordinates) - 2)
        span = cumulative[i + 1] - cumulative[i]
        ratio = (position - cumulative[i]) / span if span else 0.0
        return tuple(a + (b - a) * ratio for a, b in zip(coordinates[i], coordinates[i + 1]))

    def step_position(step):
        point = step["maneuver"]["location"]
        return cumulative[min(range(len(coordinates)), key=lambda i: distance(coordinates[i], point))]

    step_positions = [step_position(step) for step in steps]
    # Synthetic traffic-light stops, 15 m before urban maneuvers; no motorway stops.
    stops = [
        {"label": "일산역 앞 출발 대기", "position": 0.0, "seconds": 30},
        {"label": "고봉로 진입 전 신호 대기", "position": step_positions[4] - 15, "seconds": 45},
        {"label": "호수로 진입 전 신호 대기", "position": step_positions[5] - 15, "seconds": 30},
        {"label": "군산 조촌로 진입 전 신호 대기", "position": step_positions[28] - 15, "seconds": 45},
        {"label": "시청로 진입 전 신호 대기", "position": step_positions[29] - 15, "seconds": 30},
        {"label": "군산시청 도착 후 정차", "position": total, "seconds": 60},
    ]

    # Preserve every road vertex, with at most 10 m between model nodes.
    positions = set(cumulative)
    positions.update(stop["position"] for stop in stops)
    for a, b in zip(cumulative, cumulative[1:]):
        divisions = max(1, math.ceil((b - a) / 10))
        positions.update(a + (b - a) * j / divisions for j in range(1, divisions))
    positions = sorted(positions)

    motorway_steps = {11, 12, 13, 16, 18, 20, 23}
    ramp_steps = {7, 9, 10, 14, 15, 17, 19, 21, 22, 24}

    def target_speed(position):
        i = min(bisect.bisect_right(cumulative, position) - 1, len(coordinates) - 2)
        duration = annotations["duration"][i]
        estimate = annotations["distance"][i] / duration if duration > 0 else 5 / 3.6
        step_index = min(bisect.bisect_right(step_positions, position) - 1, len(steps) - 2)
        cap = 100 if step_index in motorway_steps else 50
        if step_index == 8:
            cap = 80
        elif step_index in ramp_steps:
            cap = 40
        elif step_index in {0, 1, 30}:
            cap = 20
        for step, where in zip(steps, step_positions):
            maneuver = step["maneuver"]
            if (maneuver["type"] in {"turn", "end of road"}
                    and maneuver.get("modifier") in {"left", "right", "sharp left", "sharp right"}
                    and abs(position - where) < 25):
                cap = min(cap, 20)
        return min(max(estimate, 5 / 3.6), cap / 3.6)

    # The smaller adjacent road speed also applies at a shared vertex.
    edges = [target_speed((a + b) / 2) for a, b in zip(positions, positions[1:])]
    velocities = [edges[0]] + [min(a, b) for a, b in zip(edges, edges[1:])] + [edges[-1]]
    for stop in stops:
        stop["node"] = bisect.bisect_left(positions, stop["position"])
        velocities[stop["node"]] = 0.0
    for i in range(1, len(positions)):
        ds = positions[i] - positions[i - 1]
        velocities[i] = min(velocities[i], math.sqrt(velocities[i - 1] ** 2 + 2 * ACCELERATION * ds))
    for i in range(len(positions) - 2, -1, -1):
        ds = positions[i + 1] - positions[i]
        velocities[i] = min(velocities[i], math.sqrt(velocities[i + 1] ** 2 + 2 * DECELERATION * ds))

    samples = [at_position(0)]
    for stop_index, stop in enumerate(stops):
        stop["arrival_s"] = len(samples) - 1
        samples.extend([at_position(stop["position"])] * stop["seconds"])
        stop["departure_s"] = len(samples) - 1
        if stop_index == len(stops) - 1:
            break
        following = stops[stop_index + 1]
        first, last = stop["node"], following["node"]
        times = [0.0]
        for i in range(first, last):
            ds = positions[i + 1] - positions[i]
            times.append(times[-1] + 2 * ds / (velocities[i] + velocities[i + 1]))
        leg_seconds = math.ceil(times[-1])
        # Stretch by < 1 second so every stop starts at an integer timestamp.
        scale = times[-1] / leg_seconds
        for second in range(1, leg_seconds):
            model_time = second * scale
            edge = min(bisect.bisect_right(times, model_time) - 1, len(times) - 2)
            i = first + edge
            dt = model_time - times[edge]
            edge_time = times[edge + 1] - times[edge]
            acceleration = (velocities[i + 1] - velocities[i]) / edge_time
            position = positions[i] + velocities[i] * dt + 0.5 * acceleration * dt * dt
            samples.append(at_position(position))
        samples.append(at_position(following["position"]))

    name = "일산역 → 군산시청 (정차 포함)"
    description = "OSRM/OpenStreetMap 도로 경로를 이용한 합성 주행. 정차 6회, 1초 간격. 실제 주행 기록 및 실시간 교통 정보가 아님."
    gpx = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<gpx version="1.1" creator="Pleos workspace route fixture" xmlns="http://www.topografix.com/GPX/1/1">',
        f'  <metadata><name>{escape(name)}</name><desc>{escape(description)}</desc><link href="https://www.openstreetmap.org/copyright"><text>© OpenStreetMap contributors, ODbL</text></link></metadata>',
        f'  <trk><name>{escape(name)}</name><trkseg>',
    ]
    for second, (lon, lat) in enumerate(samples):
        gpx.append(f'    <trkpt lat="{lat:.8f}" lon="{lon:.8f}"><ele>0</ele><time>{timestamp(second)}</time></trkpt>')
    gpx.extend(['  </trkseg></trk>', '</gpx>', ''])
    (ROOT / f"{STEM}.gpx").write_text("\n".join(gpx), encoding="utf-8")

    # gx:Track is timestamped KML. Some emulator versions ignore its times;
    # use GPX for replay timing. No extra Placemarks that could become route points.
    kml = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<kml xmlns="http://www.opengis.net/kml/2.2" xmlns:gx="http://www.google.com/kml/ext/2.2">',
        f'  <Document><name>{escape(name)}</name><description>{escape(description)} © OpenStreetMap contributors, https://www.openstreetmap.org/copyright</description>',
        f'  <Placemark><name>{escape(name)}</name><gx:Track><altitudeMode>clampToGround</altitudeMode>',
    ]
    kml.extend(f'    <when>{timestamp(second)}</when>' for second in range(len(samples)))
    kml.extend(f'    <gx:coord>{lon:.8f} {lat:.8f} 0</gx:coord>' for lon, lat in samples)
    kml.extend(['  </gx:Track></Placemark></Document>', '</kml>', ''])
    (ROOT / f"{STEM}.kml").write_text("\n".join(kml), encoding="utf-8")

    with (ROOT / "stops.csv").open("w", encoding="utf-8-sig", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["상황", "출발지부터_km", "정차시작_경과초", "재출발_경과초", "정차시간_초", "위도", "경도"])
        for stop in stops:
            lon, lat = at_position(stop["position"])
            writer.writerow([stop["label"], f'{stop["position"] / 1000:.3f}', stop["arrival_s"], stop["departure_s"], stop["seconds"], f"{lat:.8f}", f"{lon:.8f}"])

    summary = {
        "distance_km": round(total / 1000, 3),
        "duration_s": len(samples) - 1,
        "track_points": len(samples),
        "stop_count": len(stops),
        "stationary_s": sum(stop["seconds"] for stop in stops),
        "max_sample_speed_kmh": round(max(distance(a, b) * 3.6 for a, b in zip(samples, samples[1:])), 2),
        "stops": [{key: value for key, value in stop.items() if key != "node"} for stop in stops],
    }
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
