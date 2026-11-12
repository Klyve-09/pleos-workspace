# Pleos 에뮬레이터의 길안내는 Kakao 내장형 SDK로 통일한다

2026-11-08. 사용자 요청에 따라 길동이앱의 지도·경로·길안내를 Kakao 길찾기 SDK 내장형으로 통일한다. ADR 0009의 위치·Kakao 공통 모듈과 명시적인 목적지 선택을 유지하고, 초기 골격에 남아 있던 NaviHelper 연결을 제거한다.

## 근거

사용자는 `testdata/routes/ilsan-gunsan/ilsan-station-to-gunsan-city-hall-stops.gpx` 재생에서 Pleos 기본 Navigation 앱과 NaviHelper의 GPS 연동이 정상 동작하지 않는 것을 확인했다. 기존 샘플의 경로 조회·요청 응답 성공은 GPS 이동·실제 안내 갱신의 성공을 뜻하지 않는다. 이전 NMEA 관측은 [위치·음성 조사](../research/voice-location-gleo-emulator.md), API별 응답 범위는 [NaviHelper 검증](../research/navi-helper-api-results.md)에 있다.

이번 실행 대상은 Pleos Connect v2.1.0 / Android 14 / arm64 에뮬레이터다. 에뮬레이터와 기본 내비 앱의 GPS 경로 자체를 수정하지 않고, 앱의 검증 가능한 내장형 경로를 사용한다. 이 결정은 NaviHelper SDK 전체나 실차 동작의 미지원 판정이 아니다.

## 데이터 흐름

```text
GPX 주행 재생기 / Extended Controls
  → Android Emulator GPS
  → Pleos FusedLocation (pleos/location)
  → 검증한 LocationFix
  → PleosGpsAdapter → KNGPSManager.setExternalGps
  → Kakao 길찾기 SDK (pleos/kakaonavi)
  → 지도·맵매칭·경로·남은 거리/시간·회전 안내
  → GildongiNavigationState → Home

Pleos Vehicle → 앱의 차량 상태별 조작·카드 제한
Gleo 이동 상황 → 앱의 제목·추천 맥락
```

- `GildongiNavigation`이 화면의 위치 구독과 내장형 길안내 수명을 소유한다. 지도와 길안내는 같은 위치 스트림과 Kakao 경로를 사용한다.
- 길동이앱에서 NaviHelper 의존성·NAVI_ROUTE 권한·`PleosSession` 바인딩을 제거한다. 기본 Navigation 앱을 실행하거나 경로를 동기화하지 않는다. 독립 NaviHelper 샘플과 조사 기록은 보존한다.
- 사용자가 확인한 목적지로만 안내를 시작한다. GPX를 가져오거나 Gleo 문장을 받는 것만으로 안내하지 않는다. 일산–군산 데모의 군산시청 좌표는 선택 가능한 장소로 제공한다.
- 표시·조작 제한은 실제 Vehicle 신호를 사용한다. GPX 이동·정차만으로 차속·기어를 확정하지 않는다. 지도 조작·목적지 선택·안내 종료 이벤트는 앱 소유자에서 차량 제한을 다시 검사한다.
- 추천 정책은 앱이 소유한다. 향후 추천에 전달할 남은 거리·시간은 `GildongiNavigationState.navigation`의 동일 Kakao 경로 스냅샷에서 가져온다.
- 권한·위치 신선도·이전 세대 콜백 무효화·화면 이탈 시 안내 종료는 ADR 0009를 유지한다. 백그라운드 안내와 실차 측위는 후속 범위다.

## 재생과 검증

호스트의 `scripts/replay-gildongi-route.py`는 GPX의 시간 차이와 좌표를 에뮬레이터에 전달하며 앱은 GPX를 직접 읽지 않는다. `--inspect`는 기기를 변경하지 않는다. 일반 재생은 차량 신호를 변경하지 않으며, 종료·중단 시 조회 가능한 초기 GPS 좌표를 복원한다.

에뮬레이터 데모에는 호스트에서 차속을 별도로 입력하는 두 모드가 있다. `--follow-gps`는 Extended Controls 재생 중 에뮬레이터 GPS 속도를 읽고, `--sync-vehicle`은 재생할 GPX의 구간별 차속을 계산한다. 두 모드 모두 Virtual Console의 차량 입력을 사용하며 길동이앱은 Vehicle SDK로 신호를 받는다. 데모용 콘솔 화면은 해당 상태를 읽기만 한다.

`--verify-navigation`은 지정 GPX의 시작점과 P·0km/h 입력을 준비하고 실제 앱에서 군산시청 경로를 시작한다. 실제 FusedLocation 좌표 이동과 Kakao 남은 거리의 변화가 함께 관찰되는지 계측하고 차량 입력·GPS 좌표를 복원한다. 이 시험은 GPS와 안내 연결을 분리 검증하기 위해 P를 유지한다. 주행 중 화면 제한은 별도 차량 신호 시험으로 확인한다.

재생 좌표는 OSRM에서 만든 합성 데이터다. Kakao 경로와 일치하지 않아 재탐색할 수 있고, 배속은 위치로 추정한 속도에 영향을 준다. 기본 검증은 1X의 일부 구간이며, 전체 220.7km·도착·모든 신호 대기를 확인한 결과와 구분한다. 결과는 [앱 검증 기록](../../gildongi-app/docs/verification.md)에 남긴다.
