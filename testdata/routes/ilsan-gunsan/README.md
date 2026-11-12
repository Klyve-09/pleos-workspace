# 일산역 → 군산시청 GPS 주행 파일

Android Emulator / Pleos Extended Controls의 **Location → Routes → Import GPX/KML**에서 사용하는 합성 주행 데이터입니다. 도로 형상은 OpenStreetMap 기반 OSRM 자동차 경로이며, 실제 주행 기록이나 실시간 교통 상황은 아닙니다.

## 사용할 파일

- **`ilsan-station-to-gunsan-city-hall-stops.gpx`**: 정차 시간을 포함한 주행 테스트용 기본 파일입니다. 1초 간격의 타임스탬프와 좌표 10,609개가 들어 있습니다.
- `ilsan-station-to-gunsan-city-hall-stops.kml`: 같은 좌표와 시간을 담은 `gx:Track`입니다. 지도에서 경로를 확인하는 용도입니다. 일부 에뮬레이터의 KML 파서는 시간 정보를 읽지 않으므로, **정차 시간·속도를 검사할 때는 GPX를 사용합니다.**
- `stops.csv`: 각 정차 지점의 좌표, 출발 후 경과 시간, 정차 시간입니다. UTF-8 BOM을 넣어 한글 스프레드시트에서도 열 수 있습니다.
- `source/osrm-route.json`: 생성에 사용한 OSRM 응답 원본입니다.
- `generate.py`: 저장된 원본으로 파일을 다시 만드는 Python 3 스크립트입니다. 추가 패키지나 API 키가 필요하지 않습니다.

## 경로와 정차 상황

| 항목 | 값 |
| --- | --- |
| 출발 | 일산역 앞 차량 접근로, 위도 `37.682464`, 경도 `126.769984` |
| 도착 | 군산시청 구내 진입로, 위도 `35.967371`, 경도 `126.736846` |
| 주요 도로 | 고봉로 → 호수로 → 백마로 → 자유로 → 수도권제1순환고속도로 → 서해안고속도로 → 익산평택고속도로 구간 → 서천공주고속도로 → 서해안고속도로 → 구암로 → 조촌로 → 시청로 |
| 거리 | 좌표 사이 구면거리 합계 약 **220.7km**; OSRM 반환 거리 약 220.5km |
| 전체 재생 시간 | Speed 1X에서 **2시간 56분 48초** |
| 정차 | 총 **6회 / 240초** |
| 속도 | OSRM 구간별 추정 속도를 사용하고 시내·진입로에 상한을 적용; 생성 좌표 기준 최대 약 90.7km/h |
| 고도 | 전 구간 0m인 테스트 값이며, 지형 고도를 재현하지 않음 |

아래 시간은 모두 **재생을 시작한 뒤의 경과 시간**입니다. 교차로 정차는 해당 회전 지점 약 15m 전의 도로상에 배치한 가상 신호 대기이며, 실제 신호 위치·주기와 연동하지 않습니다. 앱은 정차·신호 대기를 차량 기어·차속으로 판단합니다. [데모 연동](#gps와-차량-차속을-함께-재생하는-데모)을 사용하면 정지 구간을 D·0 km/h로 재현할 수 있습니다.

| 정차 상황 | 정차 시작 | 다시 이동 | 정차 시간 |
| --- | --- | --- | --- |
| 일산역 앞 출발 대기 | 00:00:00 | 00:00:30 | 30초 |
| 고봉로 진입 전 신호 대기 | 00:02:20 | 00:03:05 | 45초 |
| 호수로 진입 전 신호 대기 | 00:06:35 | 00:07:05 | 30초 |
| 군산 조촌로 진입 전 신호 대기 | 02:51:03 | 02:51:48 | 45초 |
| 시청로 진입 전 신호 대기 | 02:54:29 | 02:54:59 | 30초 |
| 군산시청 도착 후 정차 | 02:55:48 | 02:56:48에 재생 종료 | 60초 |

정차 구간에는 동일 좌표를 매초 반복합니다. 정차 전후에는 감속·가속을 적용했습니다. 도로를 따라 이동한 거리 기준으로 가속 1.2m/s², 감속 1.8m/s²를 적용했습니다. 두 GPS 좌표의 직선거리로 계산하는 값은 도로 굴곡과 반올림의 영향을 받으며, 이 파일의 1초 간격 좌표에서 계산한 최대 가속은 약 1.61m/s², 최대 감속은 약 1.81m/s²입니다.

## 재생 방법

1. 에뮬레이터의 **Extended Controls → Location → Routes**를 엽니다.
2. **Enable GPS signal**을 켜고 **Import GPX/KML**을 누릅니다.
3. 이 폴더의 **`ilsan-station-to-gunsan-city-hall-stops.gpx`**를 선택합니다.
4. **Saved routes**에서 가져온 경로를 선택합니다. **Repeat playback**은 끄고 **Playback speed → Speed 1X**로 설정합니다.
5. **길동이앱**에서 **목적지 선택 → 군산시청 → 안내 시작**을 누른 뒤 **Play Route**를 누릅니다. 초기 위치가 달라 경로를 잡기 어렵다면 먼저 Single points에서 위 출발 좌표를 설정합니다. 출발 후 30초 동안은 같은 위치에서 대기합니다. 목적지 선택에는 Virtual Console의 P·0km/h 입력이 필요합니다.
6. 지도 이동과 위치 정지를 확인합니다. 첫 신호 대기 구간은 재생 시작 2분 20초 후입니다.

배속을 올리면 정차 시간도 같은 비율로 줄어듭니다. 예를 들어 3X에서는 전체 58분 56초, 45초 정차는 15초가 됩니다. 차량 신호를 정지 구간에 맞춰 바꾸는 시험에는 1X를 사용합니다.

Extended Controls는 GPS를 재생합니다. 차량 SDK의 차속도 함께 시험하려면 아래 데모 연동을 사용합니다. 내비 앱의 탐색 결과는 지도 데이터와 경로 옵션에 따라 이 파일의 경로와 달라져 재탐색이 발생할 수 있습니다.

2026-11-08 사용자 확인에서는 이 GPX로 Pleos 기본 Navigation 앱·NaviHelper의 GPS 연동 문제가 관찰됐습니다. 길동이앱은 [ADR 0012](../../../docs/adr/0012-embedded-kakao-navigation-for-emulator.md)에 따라 Pleos FusedLocation 좌표를 Kakao 내장형 SDK의 외부 GPS로 전달합니다. NaviHelper의 경로 조회 성공을 GPS 이동 성공으로 취급하지 않습니다. [이전 NMEA 조사](../../../docs/research/voice-location-gleo-emulator.md)는 별도 환경의 관측 기록입니다.

## 터미널 재생·내장형 길안내 검증

저장소 루트에서 실행합니다. GPX 파일 검사에는 기기가 필요하지 않습니다.

```sh
./scripts/replay-gildongi-route.py --inspect
```

부팅한 Pleos 에뮬레이터에서 처음 120초를 재생하려면 다음 명령을 사용합니다. 기본 배속은 1X이며, `--start-seconds`로 구간을 고르고 `--duration`을 생략하면 전체 경로를 재생합니다. Extended Controls의 경로 재생은 먼저 중지해 두어 두 입력이 경쟁하지 않게 합니다.

```sh
source scripts/env.sh
./scripts/replay-gildongi-route.py --duration 120
```

이 명령은 GPS만 전달합니다. 차량 차속·기어는 콘솔에서 별도로 설정합니다. 정상 종료·중단 시 시작 전에 조회한 GPS 좌표를 복원하며, 초기 위치가 없었다면 복원하지 않습니다. GPX의 과거 절대 시각을 기기에 보내지 않고 점 사이 간격으로 재생해 에뮬레이터가 현재 시각의 위치를 생성합니다.

### GPS와 차량 차속을 함께 재생하는 데모

길안내를 보여줄 경우 일반 Virtual Console에서 P·0 km/h를 설정한 뒤 길동이앱에서 안내를 먼저 시작합니다. Extended Controls로 GPX를 재생하면서 차속만 연동하려면 다음 명령을 실행합니다.

```sh
./scripts/replay-gildongi-route.py --follow-gps
```

우측 브라우저에서 기존 8088 콘솔 탭을 [데모 Virtual Console](http://127.0.0.1:8089/)로 바꾼 뒤 **Play Route**를 누릅니다. 다른 일반 콘솔 탭도 닫아야 차속 입력이 겹치지 않습니다. 데모 콘솔은 읽기 전용이며 차량 입력은 재생 도구가 보냅니다. 기어는 D를 유지하며, GPS 속도가 0이거나 최근 3초 내 유효한 속도를 받지 못하면 0 km/h를 보냅니다. 길동이앱은 차량 SDK를 통해 이동 중에는 **주행 중**, D·0 km/h에서는 **신호 대기**를 표시합니다. `Ctrl+C`로 종료하면 이전 기어·차속을 복원합니다.

경로 선택과 차속을 터미널에서 함께 제어하려면 Extended Controls의 재생을 중지하고 다음 명령을 사용합니다. 이 모드는 GPX 좌표 간 거리와 재생 시간으로 차속을 계산하며 종료 시 초기 GPS 좌표도 복원합니다.

```sh
./scripts/replay-gildongi-route.py --sync-vehicle --start-seconds 10428 --duration 180
```

### 1차 제출 데모의 대표 구간

[1차 제출 플랜](../../../gildongi-app/docs/first-submission-plan.md#데모-gps차량-입력-기준)은 원본 **10428~10608초(02:53:48~02:56:48)**를 여행·출근 두 상황의 공통 GPS 입력으로 사용합니다. 1X 180초·181점·좌표 간 거리 합 약 623m의 군산 도심 구간입니다. 상대 41~71초에 30초 신호 대기 위치, 120~180초에 군산시청의 60초 정지가 있습니다. 파일 수준 계산이며 해당 입력의 새 앱 검증 통과를 뜻하지 않습니다.

```sh
source scripts/env.sh
python3 scripts/replay-gildongi-route.py \
  --gpx testdata/routes/ilsan-gunsan/ilsan-station-to-gunsan-city-hall-stops.gpx \
  --start-seconds 10428 --duration 180 --rate 1
```

준비 중에는 시작점(위도 `35.97062231`, 경도 `126.73775410`)의 신선한 고정 위치와 P/0을 유지하고, 재생할 때 GPS 입력기를 하나만 사용하며 Virtual Console에서 이동/D·양수 차속, 신호 대기/D·0, 마지막 정차/P·0을 별도로 적용합니다. raw 재생기는 원래 GPS로 돌아가므로 마지막 정차 장면은 종료 전에 확인하고, 차량·최근 이동·준비 전 GPS는 운영자가 복원합니다.

출근 데모는 군산시청 안내·유효 ETA를 먼저 준비하고 출발 전 정차에서 추천을 확인합니다. 추천 장소로 목적지를 바꾸면 원본 GPX와 달라지므로 군산시청 안내 유지/재선택과 분리합니다. 이 파일의 군산 구간으로 서울 전시·안양 주차장 시험을 대체한 것으로 기록하지 않습니다.

아래 `--verify-navigation`·`--verify-trip`·`--measure-trip`은 처음 구간과 고정 차량 시험 입력을 사용하는 검증 모드입니다. 대표 구간의 일반 데모 재생과 구분합니다.

### 기존 내장형 길안내·통합 검증

앱·테스트 APK를 빌드·설치하고 위치·차량 런타임 권한을 부여한 뒤 실제 내장형 길안내 시험을 실행할 수 있습니다. 설치 명령은 [환경 안내](../../../docs/setup.md#길동이앱-차량음성-연동-검증)를 봅니다.

```sh
./scripts/replay-gildongi-route.py --verify-navigation
```

이 시험은 P·0km/h 콘솔 세션을 유지하고 일산역 위치에서 앱의 **군산시청** 경로를 시작합니다. 경로 준비 후 GPX를 재생해 실제 Pleos 위치가 100m 이상 이동하고 Kakao 남은 거리가 달라지는지 확인합니다. 종료 시 차량 입력·GPS 좌표를 복원합니다. 결과·계측 로그·대표 화면은 Git 제외 `logs/gildongi-gpx/실행시각/`에 생성합니다. P를 유지하므로 주행 중 카드 제한 시험과 구분합니다.

같은 경로의 첫 140초와 이후 정지 위치를 차량 입력과 함께 시험하려면 앱과 계측 APK를 설치한 뒤 통합 재생을 실행합니다.

```sh
./scripts/replay-gildongi-route.py --verify-trip
```

215초 동안 GPX와 Virtual Console의 기어·차속·잔량·주행 가능 거리를 각각 입력합니다. 정차 중 GPS 이동, 주행 중 GPS 정지, 일치 구간, 에너지 부족·회복과 같은 경로의 ETA 지연을 통합 여정 상태·감지 이벤트와 대조합니다. `--measure-trip`은 같은 입력으로 관측값을 기록합니다. 별도 에뮬레이터에서는 `--serial`과 `--console-port`를 함께 지정합니다. Extended Controls 경로 재생은 시험 전에 중지합니다.

## 재생성 및 확인 범위

저장소 루트에서 실행합니다.

```sh
python3 testdata/routes/ilsan-gunsan/generate.py
```

`generate.py`의 `stops` 목록에서 `seconds`를 변경하면 정차 시간을 조절할 수 있습니다. 원본 OSRM 응답의 좌표·구간별 소요시간을 바꾸지 않는 한 네트워크 요청 없이 같은 경로를 생성합니다. GPX의 기준 시각은 `2026-11-03T00:00:00Z`이며, 재생 시에는 점 사이 시간 차이를 사용하므로 특정 날짜에 맞춰 실행할 필요가 없습니다.

XML 구조, GPX 스키마, 1초 간격, 좌표 연속성, 정차 6회의 위치 유지와 GPX/KML 좌표·시각 일치를 파일 수준에서 확인했습니다. 실제 Pleos 에뮬레이터에서 전체 경로 재생과 내비 앱의 도착 판정은 별도 확인이 필요합니다.

## 출처

- 도로 데이터: **© [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), ODbL 1.0**. 이 데이터에서 생성한 경로 좌표를 함께 배포합니다.
- 경로 엔진: [OSRM Route API](https://project-osrm.org/docs/v5.22.0/api/#route-service). 2026-11-03에 공개 데모 서버에서 조회한 응답을 저장했습니다. 데모 서버 지도 데이터의 갱신 시각은 확인하지 않았습니다.
- 출발 지점 확인: [OpenStreetMap 일산역](https://www.openstreetmap.org/node/368636257).
- 도착 지점 확인: [OpenStreetMap 군산시청](https://www.openstreetmap.org/way/94665856). 출발·도착 좌표는 건물 중심에서 인접 자동차 경로로 보정했습니다.
- 사용법: [Android Emulator Extended Controls 공식 안내](https://developer.android.com/studio/run/emulator-extended-controls#location).
- KML 시간 처리 참고: [AOSP KmlParser.cpp](https://android.googlesource.com/platform/external/qemu/+/31777795c7b4eee01e0451bae8ac6196d31df280/android/android-emu/android/gps/KmlParser.cpp). 이 구현은 `gx:coord`를 읽지만 `when`을 읽지 않습니다.

원본 API 요청:

```text
https://router.project-osrm.org/route/v1/driving/126.7695472,37.6823417;126.73684,35.967467?overview=full&geometries=geojson&steps=true&annotations=duration,distance,speed&alternatives=false
```
