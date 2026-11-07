# 신호 대기 중 화면과 TTS의 허용 범위 확인

현재 앱 이름은 `길동이앱` / `Gildongi App`이며 프로젝트는 `gildongi-app/`입니다. 아래 기획·실측 기록의 이전 이름은 작성 당시 값을 보존합니다.

2026-11-07 정리: 시험용 소스가 있던 `prototypes/`를 삭제했습니다. 이 문서의 probe 소스 경로·실행 명령은 당시 실험 기록이며 현재 실행 안내가 아닙니다. 측정 결과와 로그 참조는 근거로 남깁니다.

조사일: 2026-11-04. 대상은 Pleos Connect Emulator v2.1.0(AVD `Pleos_Connect_v2.1.0`, arm64-v8a, macOS), 가는중 debug 빌드, `prototypes/voice-probe`입니다. 이 결과로 정한 내용은 [ADR 0005](../adr/0005-recommendations-by-travel-situation.md)에 있습니다.

근거는 두 종류로 나눕니다.

| 표시 | 뜻 |
|---|---|
| **[문서]** | document.pleos.ai 원문 |
| **[실측]** | 에뮬레이터를 켜서 `adb`로 확인한 결과 |

스크린샷, `dumpsys` 원본, 측정 스크립트는 git에서 제외된 `logs/driving-restriction-20261104/`에 있습니다.

## 결론

- **화면:** DO(`distractionOptimized`)를 선언하면 신호 대기 중에 카드를 보여 줄 수 있습니다. 선언하지 않으면 가려집니다.
- **시스템 제한:** 신호 대기에도 풀리지 않습니다. `CarUxRestrictions` 값은 공회전과 주행이 같아서, 이 값으로 둘을 구분할 수 없습니다.
- **DO의 책임:** DO를 선언하면 40km/h에서도 시스템이 화면을 가리지 않습니다. 카드를 닫는 일은 앱이 맡아야 합니다.
- **TTS:** 화면이 가려진 앱에서도 주행 중과 신호 대기 중 모두 끝까지 읽었습니다.
- **규정:** Pleos 문서에는 신호 대기와 TTS에 관한 규정이 없습니다.

## 측정 방법

Virtual Console의 HTTP API로 차량 상태를 바꿨습니다. 콘솔이 신호를 발행하도록 `POST /browser/session?client=pleos-cli`를 1초마다 보냈습니다.

| 조작 | 호출 |
|---|---|
| 기어 | `PUT /vehicle/gear?gear=Drive` (`Park`로 복원) |
| 속도 | `PUT /vehicle/controls?speed=40` |
| 브레이크 | `PUT /vehicle/controls?brake=100` |

상태마다 4초 이상 기다린 뒤 `dumpsys car_service --services CarDrivingStateService`, `dumpsys car_service --services CarUxRestrictionsManagerService`, 스크린샷을 남겼습니다.

DO를 넣은 앱은 저장소 밖 임시 복사본의 `MainActivity`에 `distractionOptimized` 메타데이터만 추가해 빌드했습니다. 저장소의 매니페스트는 고치지 않았고, 측정 뒤 에뮬레이터의 앱도 저장소 빌드로 되돌렸습니다.

## 1. 시스템 상태와 제한

[실측] `CarUxRestrictionsManagerService`의 설정은 다음과 같습니다.

| 상태 | DO 필요 | 제한 값 |
|---|---|---|
| parked | 아니요 | `0x0` |
| idling | 예 | `0x50` |
| moving | 예 | `0x50` |

`0x50`은 `UX_RESTRICTIONS_NO_VIDEO`(16)와 `UX_RESTRICTIONS_NO_SETUP`(64)을 합친 값입니다(`android.car.jar` 상수).

[실측] 차량 상태별 결과입니다.

| 기어 | 속도 | 브레이크 | 주행 상태 | 제한 | DO 없는 앱 | DO를 넣은 앱 |
|---|---|---|---|---|---|---|
| P | 0 | 0 | 0 (정차) | 없음 | 표시 | 표시 |
| D | 0 | 0 | 1 (공회전) | 있음 | 가려짐 | 표시 |
| D | 40 | 0 | 2 (주행) | 있음 | 가려짐 | 표시 |
| D | 0 | 0 | 1 (공회전) | 있음 | 가려짐 | 표시 |
| D | 0 | 100 | 1 (공회전) | 있음 | 가려짐 | 시험 안 함 |
| D | 3 | 0 | 2 (주행) | 있음 | 가려짐 | 시험 안 함 |

- 40km/h 뒤 다시 0km/h로 멈춘 경우도 처음 D로 넣은 경우와 결과가 같았습니다.
- 가려진 화면에는 "주행 중에는 사용할 수 없습니다."가 나옵니다.
- 제한은 기어를 D로 넣을 때 걸리고(`No DO -> DO changed from 0 to 80`), P로 돌아올 때만 풀렸습니다(`DO -> No DO changed from 80 to 0`).

## 2. TTS

[실측] DO가 없는 `voice-probe`를 `am start --es cmd tts`로 새로 시작했습니다. 화면은 가려졌지만 ON_DEVICE 모드의 `speak()`가 끝까지 진행됐습니다.

| 상태 | `speak()` | `onStart` | `onDone` | 걸린 시간 |
|---|---|---|---|---|
| D, 40km/h | 01:16:26.774 | 01:16:26.875 | 01:16:32.005 | 약 5.2초 |
| D, 0km/h | 01:16:42.298 | 01:16:42.308 | 01:16:46.285 | 약 4.0초 |

콜백만 확인했고, 소리를 녹음하거나 듣지는 않았습니다.

## 3. 앱이 쓸 수 있는 API

- `CarDrivingStateManager`는 `android.car.jar`에 없어 앱이 주행 상태 값을 직접 받을 수 없습니다.
- `VehiclePropertyIds.PERF_VEHICLE_SPEED`와 `GEAR_SELECTION`은 있습니다. [문서] Pleos 문서도 차속과 기어를 `CarPropertyManager`로 읽으라고 안내합니다(`pleos-sdk-gaps.md` 1절).
- 앱에서 이 값을 실제로 받는지는 이번에 확인하지 않았습니다.

## 4. 문서 확인

- [문서] `vehicle-app-planning-guide/driving-restiction-policy`: 주행 상황을 Parking, Idling, Driving으로 나누지만 Idling의 정의와 허용 범위는 없습니다. DO를 선언하지 않은 앱은 Parking에서 사용할 수 있고 Drive에서는 사용할 수 없습니다. "플랫폼 버전과 양산 차량에 따라 주행 규제 정책이 다를 수 있습니다."
- [문서] `vehicle-app-developer-guide/driving-restriction-development-guide`: `CarUxRestrictionsManager`로 변경을 받아 반영하라고 안내합니다. Idling, 신호 대기, TTS에 관한 내용은 없습니다.
- [문서] `vehicle-app-planning-guide/driver-distraction-guideline`: "운전에 필요한 정보는 운전자가 짧은 시간 안에 이해할 수 있도록 간결하고 명확하게 표시합니다." TTS 제한과 시선 시간 수치는 없습니다.
- [문서] `distribute/app-review-guide/review-driver-distraction-elements`: "심사 단계에서 운전자 주의 분산 관련 추가 위험 요소가 있다고 판단될 경우 앱 등록이 거부될 수 있습니다." 일반 앱의 카드, TTS, 신호 대기에 관한 규정은 없습니다.
- [문서] InfoLINK 전용 페이지에는 5km/h 이하에서 기어 P, Parking Brake, Auto Hold 중 하나를 충족하면 규제가 해제된다고 나옵니다(`pleos-sdk-gaps.md` 5절). Pleos Connect 페이지에는 이 조건이 없습니다.

## 확인하지 못한 것

- 실차 동작과 앱 심사 결과는 에뮬레이터와 다를 수 있습니다.
- Auto Hold와 주차 브레이크는 Virtual Console 카탈로그에 항목이 없어 시험하지 못했습니다.
- DO는 debug 빌드를 `adb`로 설치해 시험했습니다. 다른 설치 경로에서도 같게 적용되는지는 모릅니다.
