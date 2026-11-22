# Kakao 길안내 공통 모듈

`dev.klyves.pleos.kakaonavi` · `:pleos:kakaonavi`
**사용:** 길동이앱 Home · Kakao 샘플의 Navigation Custom (같은 `KakaoNavigator`)
**제공:** Kakao 지도·경로·안내 · 외부 GPS 변환

## 책임

| 구성 | 책임 |
|---|---|
| `KakaoNavigator` | SDK 설치·인증 · KNMapView 바인딩 · 명시적으로 선택한 WGS84 목적지의 경로 탐색 · KNGuidance 이벤트 · 남은 거리·시간 · 현재 위치 추적·전체 경로·종료 |
| `MapMotion` | 지도의 차량 아이콘·추적 카메라 표시 완충 (아래) |
| `PleosGpsAdapter` | Pleos 위치 → `setExternalGps` 전달. 위치 구독은 소유 안 함. `pleos/location`에서 받은 유효한 위치 소비 |
| `NavigationState` | 지도 준비·경로 요청·안내·오류를 구분하는 불변 스냅샷. 거리·시간이 없으면 -1. 0이나 예시 값으로 대체 금지 |

**`MapMotion`**
- 위치 시각 기준으로 화면 표시만 1,200ms 완충
- `Choreographer`의 같은 프레임 위치·방향으로 차량 아이콘·추적 카메라 갱신. 별도 SDK 애니메이션 매초 재시작 안 함
- 이동 구간 제외: 중복 시각 · 역순 · 짧은 동일 좌표 반복. 실제 정차의 마지막 관측 시각은 재출발 때 보존
- 즉시 반영: 첫 위치 · 3초 초과 공백 · 비연속 좌표. 마지막 관측 위치를 넘어 예측 안 함
- 프레임 콜백 해제: 지도 교체 · 안내 전환 · 화면 이탈. 시스템 애니메이션 해제 설정 준수
- 표시 지연 미적용: 위치 · 차량 신호 · 남은 거리/시간

**같은 좌표 반복** (Extended Controls)
- 1Hz 이동 좌표 사이에 같은 좌표 재입력 시: 750ms 미만의 정확히 같은 좌표는 Kakao GPS 입력에서 건너뜀
- 목적: 짧은 반복이 GPS 속도 0 + 다음 구간의 과도한 좌표 기반 속도 추정으로 바뀌는 것 방지
- 1초 간격의 실제 정차 위치 갱신은 유지

## 빌드·의존성

- 모듈: `knsdk:1.12.8-hotfix05`를 `compileOnly`로 참조
- 실행 앱: 아래 중 **하나만** 제공

| 실행 앱 | 의존성 |
|---|---|
| 길동이앱 | `com.kakaomobility.knsdk:knsdk:1.12.8-hotfix05` |
| with UI 비교 예제를 포함하는 Kakao 샘플 | `com.kakaomobility.knsdk:knsdk_ui:1.12.8-hotfix05` |

- 두 AAR 함께 포함 금지 (같은 클래스 존재)
- 제외: KMLocation의 전이 시험 의존성 `androidx.test.ext:junit-ktx`
- 소비 프로젝트 저장소: `https://devrepo.kakaomobility.com/repository/kakao-mobility-android-knsdk-public/` · Pleos Maven 추가
- 산출물: 소비 프로젝트의 `build/pleos/kakaonavi/`

## 사용

- 호출 (메인 스레드): `start()` · `attachMap(view, night)` · `updateLocation(fix)` · `navigate(destination)`
- 화면 이탈 시 `stop()`. 네이티브 뷰 해제 시 `detachMap(view)` · 뷰 수명 정리
- `navigate()`: 진행 중인 안내 먼저 종료 → 새 경로 요청. 사용자가 확정한 목적지에만 사용. 장소 미리보기·후보 평가에 사용 안 함
- `setMarkers()`: 호스트가 WGS84 마커·선택 ID 전달 → 모듈은 자체 마커만 갱신. 탭 콜백에 마커 ID·지도 세대 포함
- `showMarker()`: 현재 위치·핀을 화면에 맞춤
- `navigate(destination, allowed)`: 경로 결과 적용·SDK 안내 시작 콜백에서 허용 여부 재확인
- `recheckPendingRoute()`: 호스트가 상태 변경 때 미완료 요청을 즉시 무효화 가능
- 계약: [ADR 0016](../../../docs/adr.md#adr-0016)

## 실행 조건

- 키: 호스트가 Git 제외 `local.properties`의 `kakao.nativeAppKey`를 읽어 생성자에 전달. 키 값 저장소 기록 금지
- 클라이언트용 네이티브 앱 키: 최종 APK에 포함. 서버 비밀키와 다름
- Kakao 등록 필수: 앱 패키지 · APK 서명의 키 해시
- 권한: 정확한 Android 위치 · Pleos 위치 허용
- 좌표: 국내 GPS 좌표 사용

## 경계

- 소유 안 함: 위치 권한 창 · 목적지 선택 UI · 이동 상황 해석 · 추천 · 차량 상태 정책
- 지도 표시·경로 수치: 같은 Kakao 엔진에서 가져옴. NaviHelper 경로와 합치지 않음
- Kakao 샘플의 with UI 비교 화면: 별도 SDK UI 어댑터 유지. 위치·GPS 변환은 공통 모듈 사용
- 길동이앱 에뮬레이터 기준: GPX → Android Emulator GPS → `pleos/location` → `PleosGpsAdapter` → Kakao 내장형 지도·안내
- NaviHelper·기본 내비 앱의 GPS 파이프라인 경유 안 함 ([ADR 0009](../../../docs/adr.md#adr-0009) · [GPX 재생 안내](../../../apk/데모_주행_매뉴얼.md))
- 제공 안 함: 지도 SDK의 별도 음성·차로·안전 운행·C-ITS UI

## 검증

- 위치에 속도·미터 정확도 필드 없음 → 좌표 간 속도 추정 · 명시적인 데모 정확도(수평 30m · 수직 10m · 방향 45도) 사용
- 실제 차량의 측위·맵매칭 정확도: 추가 검증 대상
- arm64 Pleos 에뮬레이터 실행 결과·범위: 길동이앱 검증 기록 참고
