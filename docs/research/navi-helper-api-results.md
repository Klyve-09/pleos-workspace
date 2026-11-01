# NaviHelper API 실행 결과 요약

검증일: 2026-11-01. 대상: `sample/pleos-sample-navi-app`.

**샘플 앱의 주요 기능은 현재 에뮬레이터에서 동작한다.** UI에서 API 17개를 실행했으며, 15개는 콜백 또는 화면으로 동작을 확인했다. 경로 옵션 변경·재탐색 2개는 요청 전달까지만 확인했다.

## 검증 환경

- 기기: `emulator-5554`, Android 14 / API 34, 활성 사용자 10
- 샘플: `ai.pleos.playground.sdk.navidevapp` 2.5.0, NaviHelper SDK 3.0.5
- NaviService: 3.0.4
- 기본 내비 앱: `ai.umos.maps.android.navigation.app` 3.3.2-rc5-hotfix.3
- 앱 소스 수정 없이 debug APK 빌드·설치·실행 성공. SDK 초기화, 서비스 연결, 선언된 내비 권한 5개 부여 확인

## API별 결과

‘확인’은 이번 실행에서 응답이나 화면을 관찰했다는 뜻이며, 모든 조건과 반환 필드의 정확성까지 검증한 것은 아니다.

| API | 결과 | 관찰한 응답·동작 |
|---|---|---|
| `requestRoute` | 확인 | `42dot` 경로의 `onRouteStarted`, `ROUTE_GUIDING` 상태 확인 |
| `requestRouteWithWaypoints` | 확인 | 경유지 포함 안내 시작, `소프트웨어드림센터` 경유지 조회 확인 |
| `changeRouteOption` | 완료 미확인 | `FREE` 옵션 요청이 기본 내비 앱에 도착. `onRouteOptionChanged`는 관찰하지 못함 |
| `cancelRoute` | 확인 | `onRouteCancelled` 수신, `SAFE_GUIDING` 상태로 복귀 |
| `addWaypoint` | 확인 | `onWaypointChanged`의 `cmdType=ADD` 수신 |
| `requestReRoute` | 완료 미확인 | 기본 내비 앱의 재탐색 요청 수신 확인. `onReRouteEnded`는 관찰하지 못함 |
| `removeWaypoint` | 확인 | `onWaypointChanged`의 `cmdType=REMOVE` 수신 |
| `getCurrentLocationInfo` | 확인 | 좌표 `37.4127212, 127.094681`, 주소 `수정구 시흥동` 응답 |
| `getRouteStateInfo` | 확인 | 안내 전·중·취소 후 경로 상태 응답 |
| `getBookmarkInfo` | 확인 | `HOME`·`OFFICE` 항목 응답. 이름·좌표는 미설정 값 |
| `getRecentDestinationInfo` | 확인 | 빈 목록 `[]` 응답 |
| `getDestinationInfo` | 확인 | 안내 중 목적지 `42dot`, 남은 거리·시간 응답 |
| `getWaypointInfo` | 확인 | 초기 빈 목록 및 설정 후 경유지 목록 응답 |
| `getTBTInfo` | 확인 | 안내 전 빈 목록 `[]` 응답 |
| `getChargerOperatorInfo` | 확인 | 현대자동차(E-pit) 등 충전 사업자 목록 응답 |
| `requestNavigationScreen` | 확인 | 기본 내비 앱의 경로 화면 표시 |
| `requestTrip` | 확인 | 거리·도착 예상 시간·도착 시 예상 잔량 등을 담은 `onTripInfo` 수신 |

## 확인 범위와 제한

- 경로 옵션 변경·재탐색은 완료 콜백을 확인하지 못했으므로 실패나 미지원으로 단정하지 않는다.
- 기본 내비 화면의 지도 배경이 비어 보였다. 지도 타일 표시와 실제 주행 중 회전 안내는 추가 검증이 필요하다.
- 수집한 샘플 로그에서 앱 크래시, `SecurityException`, API 실행 예외는 관찰되지 않았다.
- 테스트 경로는 종료했다. 최종 조회는 `naviMode=SAFE_GUIDING`, `isRouting=false`였으며 샘플 앱은 설치된 상태로 열어두었다.

## 검증 기록

원본 기록은 git에서 제외된 로컬 `logs/navi-runtime-test/`에 보관한다.

- [상세 결과 JSON](../../logs/navi-runtime-test/report.json)
- [앱 로그](../../logs/navi-runtime-test/app-logcat.txt), [NaviService 로그](../../logs/navi-runtime-test/navi-service.log)
- [경로 안내 화면](../../logs/navi-runtime-test/route-started.png), [경유지 포함 화면](../../logs/navi-runtime-test/with-waypoint.png)
- [검증 종료 후 샘플 화면](../../logs/navi-runtime-test/final.png)
