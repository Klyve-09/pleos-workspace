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

아래 시간은 모두 **재생을 시작한 뒤의 경과 시간**입니다. 교차로 정차는 해당 회전 지점 약 15m 전의 도로상에 배치한 가상 신호 대기이며, 실제 신호 위치·주기와 연동하지 않습니다.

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
5. 내비 앱에서 **군산시청**을 목적지로 설정한 뒤 **Play Route**를 누릅니다. 초기 위치가 달라 경로를 잡기 어렵다면 먼저 Single points에서 위 출발 좌표를 설정합니다. 출발 후 30초 동안은 같은 위치에서 대기합니다.
6. 지도 이동과 정차를 확인합니다. 첫 신호 대기는 재생 시작 2분 20초 후입니다.

배속을 올리면 정차 시간도 같은 비율로 줄어듭니다. 예를 들어 3X에서는 전체 58분 56초, 45초 정차는 15초가 됩니다. 정차 판정 테스트에는 1X를 사용합니다.

이 파일은 GPS 위치·이동 속도의 입력입니다. 앱에서 차량 차속(VHAL/Vehicle SDK)을 별도로 사용한다면 해당 차량 신호는 Virtual Console에서 따로 설정해야 합니다. 내비 앱의 탐색 결과는 지도 데이터와 경로 옵션에 따라 이 파일의 경로와 달라져 재탐색이 발생할 수 있습니다.

Pleos 기본 내비에서 GPS를 보내도 위치가 바뀌지 않는 경우, 저장소의 [기존 NMEA 체크섬 문제 검증 기록](../../../docs/research/voice-location-gleo-emulator.md)도 확인합니다. 해당 기록은 2026-10-31 환경에 관한 것으로, 현재 테스트 앱의 결과를 의미하지는 않습니다.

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
