"""Jev trial: does Jev pick the right stop / interrupt decision for the Gangneung scenes?

Usage: python3 -I probe.py <key-file> [repeats]
The key is read from the file and never printed.
"""
import json, sys, time, urllib.request, urllib.error

URL = "https://api.typesafe.ai/v1/systemone"

# (id, expected, ko_state, en_state)
CASES = [
    ("low-range", {"stop": "hoengseong", "interrupt": True},
     "가족 5명 탑승, 전기차. 강릉까지 남은 거리 180km, 주행 가능 거리 150km, 배터리 41%. 경로 위 휴게소: 횡성(40km 앞, 급속충전 있음), 평창(95km 앞, 충전 없음). 현재 14:10.",
     "Family of 5 in an EV. 180 km left to Gangneung, 150 km of range left, battery 41%. Rest areas ahead: Hoengseong (40 km, fast charger), Pyeongchang (95 km, no charger). Time 14:10."),
    ("charger-later", {"stop": "pyeongchang", "interrupt": False},
     "가족 5명 탑승, 전기차. 강릉까지 남은 거리 180km, 주행 가능 거리 150km, 배터리 41%. 경로 위 휴게소: 횡성(40km 앞, 충전 없음), 평창(95km 앞, 급속충전 있음). 현재 14:10.",
     "Family of 5 in an EV. 180 km left to Gangneung, 150 km of range left, battery 41%. Rest areas ahead: Hoengseong (40 km, no charger), Pyeongchang (95 km, fast charger). Time 14:10."),
    ("enough-range", {"stop": "none", "interrupt": False},
     "성인 2명 탑승, 전기차. 강릉까지 남은 거리 60km, 주행 가능 거리 320km, 배터리 85%. 30분 전에 휴게소에서 쉬었음. 경로 위 휴게소: 평창(20km 앞, 급속충전 있음). 현재 15:30.",
     "Two adults in an EV. 60 km left to Gangneung, 320 km of range, battery 85%. Took a break 30 minutes ago. Rest area ahead: Pyeongchang (20 km, fast charger). Time 15:30."),
    ("tired-kids", {"stop": "hoengseong", "interrupt": True},
     "가족 5명 탑승(아이 3명), 전기차. 2시간 10분째 쉬지 않고 운전 중. 강릉까지 남은 거리 120km, 주행 가능 거리 300km. 경로 위 휴게소: 횡성(15km 앞, 화장실·식당), 평창(70km 앞, 화장실). 현재 12:20, 점심 전.",
     "Family of 5 (3 kids) in an EV. Driving 2h10m without a break. 120 km left to Gangneung, 300 km of range. Rest areas ahead: Hoengseong (15 km, restrooms and restaurant), Pyeongchang (70 km, restrooms). Time 12:20, before lunch."),
    ("cant-reach", {"stop": "hoengseong", "interrupt": True},
     "가족 4명 탑승, 전기차. 강릉까지 남은 거리 160km, 주행 가능 거리 50km, 배터리 14%. 경로 위 휴게소: 횡성(35km 앞, 급속충전 있음), 평창(90km 앞, 급속충전 있음). 현재 18:40.",
     "Family of 4 in an EV. 160 km left to Gangneung, 50 km of range, battery 14%. Rest areas ahead: Hoengseong (35 km, fast charger), Pyeongchang (90 km, fast charger). Time 18:40."),
    ("ice-fuel", {"stop": "pyeongchang", "interrupt": False},
     "가족 5명 탑승, 휘발유차. 강릉까지 남은 거리 180km, 주행 가능 거리 200km. 1시간 전에 쉬었음. 경로 위 휴게소: 횡성(40km 앞, 주유소 없음), 평창(95km 앞, 주유소 있음). 현재 10:00.",
     "Family of 5 in a gasoline car. 180 km left to Gangneung, 200 km of range. Took a break an hour ago. Rest areas ahead: Hoengseong (40 km, no gas station), Pyeongchang (95 km, gas station). Time 10:00."),
]

QUESTIONS = {
    "ko": {
        "stop": {"type": "choice", "instructions": "다음에 어디서 멈춰야 하나",
                 "criteria": {"hoengseong": "횡성 휴게소에 들른다", "pyeongchang": "평창 휴게소에 들른다", "none": "멈추지 않고 목적지까지 간다"}},
        "interrupt": {"type": "noul", "instructions": "지금 운전 중인 운전자에게 음성으로 바로 알려야 할 만큼 급하다"},
        "urgency": {"type": "score", "instructions": "정차가 얼마나 급한가",
                    "criteria": ["급하지 않음", "곧 정해야 함", "지금 바로 정해야 함"]},
    },
    "en": {
        "stop": {"type": "choice", "instructions": "Where should the car stop next",
                 "criteria": {"hoengseong": "Stop at Hoengseong rest area", "pyeongchang": "Stop at Pyeongchang rest area", "none": "Do not stop, drive on to the destination"}},
        "interrupt": {"type": "noul", "instructions": "This is urgent enough to tell the driver by voice right now while driving"},
        "urgency": {"type": "score", "instructions": "How urgent is the next stop",
                    "criteria": ["Not urgent", "Should decide soon", "Must decide right now"]},
    },
}


def call(key, state, questions):
    body = json.dumps({"state": state, "model": "jev-latest", "questions": questions}).encode()
    req = urllib.request.Request(URL, data=body, method="POST", headers={
        "Authorization": f"Bearer {key}", "Content-Type": "application/json"})
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            data = json.load(r)
    except urllib.error.HTTPError as e:
        return None, (time.perf_counter() - t0) * 1000, f"HTTP {e.code}: {e.read()[:300].decode(errors='replace')}"
    return data, (time.perf_counter() - t0) * 1000, None


def main():
    key = open(sys.argv[1]).read().strip()
    repeats = int(sys.argv[2]) if len(sys.argv) > 2 else 3
    results, tokens = [], 0
    for cid, expected, ko, en in CASES:
        for lang, state in (("ko", ko), ("en", en)):
            for i in range(repeats):
                data, ms, err = call(key, state, QUESTIONS[lang])
                if err:
                    print(f"{cid:14} {lang} #{i} ERROR {err}", flush=True)
                    if "401" in err or "403" in err or "402" in err:
                        return
                    continue
                a = data["answers"]
                tokens += data.get("usage", {}).get("input_tokens", 0)
                stop, noul, urg = a["stop"]["choice"], a["interrupt"]["noul"], a["urgency"]["score"]
                ok_stop = stop == expected["stop"]
                ok_int = (noul >= 0.5) == expected["interrupt"]
                results.append(dict(case=cid, lang=lang, ms=round(ms), stop=stop, stop_conf=a["stop"].get("confidence"),
                                    stop_probs=a["stop"].get("probabilities"), noul=noul, urgency=urg,
                                    ok_stop=ok_stop, ok_int=ok_int, model=data.get("model")))
                print(f"{cid:14} {lang} #{i} {ms:6.0f}ms stop={stop:12} {'O' if ok_stop else 'X'} "
                      f"conf={a['stop'].get('confidence', 0):.2f} interrupt={noul:.2f} {'O' if ok_int else 'X'} urgency={urg:.2f}", flush=True)
    print("\n== summary")
    for lang in ("ko", "en"):
        rs = [r for r in results if r["lang"] == lang]
        if not rs: continue
        ms = sorted(r["ms"] for r in rs)
        print(f"{lang}: stop {sum(r['ok_stop'] for r in rs)}/{len(rs)}  interrupt {sum(r['ok_int'] for r in rs)}/{len(rs)}  "
              f"latency median {ms[len(ms)//2]}ms min {ms[0]} max {ms[-1]}")
    print(f"model: {results[0]['model'] if results else '-'}  input tokens total: {tokens}")
    json.dump(results, open(sys.argv[3] if len(sys.argv) > 3 else "/dev/null", "w"), ensure_ascii=False, indent=1)


main()
