# Pleos 차량 위치 공통 모듈

`dev.klyves.pleos.location` · `:pleos:location`
**사용:** 길동이앱 · FusedLocation 샘플 · Kakao 내비게이션 샘플 (같은 소스)
**제공:** FusedLocation SDK 1.1.3 (`api`)

## 책임

`PleosLocationClient`: 지원 확인 · 초기화 · 마지막 위치 조회 · 연속 구독 · 근접 영역 이벤트 · 해제

- 스레드: 호출·소비자 콜백 모두 메인 스레드
- SDK 콜백: 세대 번호로 구분, 해제 이전 결과 무시
- 수명: 화면 소유자가 `startUpdates()`·`getLastKnownLocation()` 호출 → 화면 이탈 시 `release()`
- 재진입: 새 SDK 객체로 다시 초기화

## 빌드·의존성

- 소비 프로젝트 `settings.gradle(.kts)`: 공통 디렉터리 포함 · Pleos Maven 저장소 선언
- 산출물: 소비 프로젝트의 `build/pleos/location/`

## 상태·권한

- 권한: 앱이 `pleos.car.permission.FUSED_LOCATION` 런타임 권한 요청
- `LocationState`: 미지원 · 권한 부족 · 대기 · 유효 위치 · 오래된 위치 · 오류 구분
- `LocationFix`: WGS84 좌표·원본 타임스탬프 검사
- 15초보다 오래된 캐시: 새로 받아도 최신 위치로 취급 안 함
- 신뢰도: 원본 값. 미터 단위 정확도로 변환 안 함

## 경계

- FusedLocation 샘플의 모의 GPS 주입·시험 버튼: 샘플에 유지
- 의존 없음: 지도 · 추천 · 디자인 시스템 · 모의 위치 권한

## 검증

- 단위 테스트: 메인 프로젝트에서 `:pleos:location:testDebugUnitTest`
