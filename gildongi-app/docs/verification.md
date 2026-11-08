# 길동이앱 검증 기준과 결과

기준일: 2026-11-08. 기본 프로젝트 골격의 검증 결과를 요약합니다. 여행·출근 추천 시나리오 전체를 완료한 결과는 아닙니다. 이름·아이콘·레이아웃 변경 과정은 Git 이력에서 확인합니다.

## 공통 STT 모듈 제거 — 2026-11-08

공통 STT 모듈을 삭제하고 인식기·인식 상태는 STT 샘플 내부로 옮겼습니다. 샘플은 SpeechToText SDK를 직접 참조하며 공통 모듈은 일곱 개입니다. 길동이앱의 직접 STT 실행 코드·의존성·권한은 이미 제거된 상태였으며 이번에는 앱 실행 코드를 변경하지 않았습니다([ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)).

길동이앱의 `assembleDebug`, `lintDebug`, `testDebugUnitTest`, `assembleDebugAndroidTest`, `spotlessCheck`와 STT 샘플의 `assembleDebug`, `lintDebug`가 통과했습니다. 앱 단위 테스트 4개 작업은 기존 산출물을 재사용했습니다. Lint 오류는 양쪽 모두 0개이며 경고는 앱 50개·샘플 10개입니다. 앱의 debug 런타임 의존성에 STT 모듈·SDK가 없고, APK 매니페스트에 STT·녹음 권한, DEX에 직접 STT SDK·인식기·인식 상태 클래스가 없음을 확인했습니다.

Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10에서 Gleo 최초·추가 Intent·입력 검증·상태 복원·Callback 계측 5개와 실제 TTS 완료·중지 후 재생 계측 1개가 통과했습니다. 직접 STT 마이크 주입과 실제 Gleo 발화 인식은 이번에 실행하지 않았습니다. 원본 빌드·계측·APK 검사 결과는 Git 제외 `logs/gildongi-stt-module-removal-20261108/`에 있습니다.

## Kakao 내장형 단일 경로·GPX 연결 — 2026-11-08

[ADR 0012](../../docs/adr/0012-embedded-kakao-navigation-for-emulator.md)에 따라 앱의 NaviHelper SDK·NAVI_ROUTE 권한·서비스 바인딩을 제거했습니다. 지도·길안내는 기존 `pleos/kakaonavi`의 Kakao 내장형 SDK를 사용하고, Pleos FusedLocation 좌표를 외부 GPS로 전달합니다. 기본 Navigation 앱을 실행하거나 경로를 동기화하지 않습니다. 목적지 선택에 군산시청을 추가하고 지도·안내 조작은 앱 소유자에서 차량 제한을 다시 검사합니다.

환경: Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10, Kakao SDK 1.12.8-hotfix05. 앱·테스트 APK 빌드, Lint·Spotless·심사용 APK·SBOM 생성을 통과했습니다. 앱 Lint 오류 0개·경고 50개·Hint 1개이며, 앱·위치·목적지 단위 테스트 총 7개가 통과했습니다. debug 런타임 의존성·SPDX SBOM에 NaviHelper가 없고 APK에 NAVI_ROUTE 권한이 없음을 확인했습니다. 심사용 APK와 기본 debug APK는 동일합니다.

`./scripts/replay-gildongi-route.py --verify-navigation`으로 지정 GPX의 1X 재생을 확인했습니다. 앱에서 일산역 위치와 군산시청 목적지로 실제 Kakao 경로를 만든 뒤 GPX를 재생했습니다. **55초 구간에서 Pleos 위치 약 102.7m 이동과 Kakao 남은 거리 219.8 → 220.5km 갱신을 함께 확인했고 계측 1개가 통과**했습니다. 이는 같은 SDK의 안내 수치 갱신 확인이며 거리의 단조 감소·경로 정확도·도착 판정 검증은 아닙니다. OSRM GPX와 Kakao 선택 경로는 다를 수 있습니다.

GPX 시험은 GPS와 안내 연결을 확인하기 위해 Vehicle 입력을 P·0km/h로 유지했습니다. 차량 상태와 GPS를 동일 신호로 취급하지 않습니다. Home·Gleo·고지·실제 차량/TTS·Navigation 회귀 계측 17개도 통과했습니다. Navigation 회귀는 새 Gleo 맥락과 Activity 재생성 뒤 이전 경로 제거·지도 유지까지 확인했습니다.

별도 `verify-gildongi-sdk.py`의 실제 차량 신호 계측 4회·화면 4회도 통과했습니다. P/0·D/0·D/40km/h·R/0에서 카드·지도 조작 제한을 확인하고 기어·차속·잔량·주행 가능 거리 입력을 복원했습니다.

AAOS 사용자 10의 화면은 앱 내부 저장소에 캡처하고 debug `run-as --user`로 수집했습니다. 재생 도구는 차량 입력·조회한 초기 GPS 좌표를 복원하며, GPS 전송 오류 때도 복원을 시도하는 것을 별도 도구 점검으로 확인했습니다. 원본 계측·캡처·콘솔 전후 상태·빌드 로그는 Git 제외 `logs/gildongi-embedded-navi-20261108/`에 있습니다.

전체 220.7km·2시간 56분 여정, 모든 신호 대기·도착, 배속·실차·내비 음성 안내는 이번 실행 검증 범위에 포함하지 않습니다. 앱의 차량 정보 TTS는 기존 경로를 유지합니다.

![일산–군산 GPX 위치를 수신하는 Kakao 내장형 지도와 길안내](screenshots/embedded-kakao-gpx.png)

## 문서 정리 시 기반 점검 — 2026-11-08

저장소 루트에서 다음 명령을 실행했습니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
```

APK·테스트 APK 빌드, Lint, 기존 단위 테스트 작업, Spotless가 통과했습니다. 변경되지 않은 작업은 Gradle의 기존 산출물을 재사용했습니다. 이 점검에서 에뮬레이터 계측·지도·음성 시연은 다시 실행하지 않았습니다.

빌드 로그는 Git 제외 `logs/gildongi-baseline-20261108/build.log`입니다. 앱 APK는 `gildongi-app/app/build/outputs/apk/debug/app-debug.apk`입니다.

중복 로그·재생성 가능한 가상환경·과거 UI 캡처 1,843개(약 174MB)를 정리했습니다. 이 중 문서용 캡처는 29개이며 최신 대표 화면 2개를 남겼습니다. 최신 차량·Gleo·지도 검증 원본과 Gleo 재현 스크립트가 참조하는 생성 gRPC 바인딩은 보존했습니다. 삭제 목록은 Git 제외 `logs/gildongi-baseline-20261108/cleanup.json`에 있습니다. 정리한 문서의 로컬 링크와 삭제 파일 참조도 확인했습니다.

## 직접 STT 제거·Gleo 음성 진입 유지 — 2026-11-08

환경: macOS arm64, Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10. [ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)을 적용한 기존 검증 결과입니다.

| 검증 | 결과 |
|---|---|
| 앱·테스트 APK, Lint·Spotless, 심사용 산출물 생성 | 통과. 당시 앱 Lint 오류 0개·경고 50개 |
| 차량 표시 정책 단위 테스트 | 4개 통과 |
| Home·Gleo·오픈소스 고지·SDK 계측 | 16개 통과, 실패·건너뜀 0개 |
| 차량 신호 계측·화면 | 각각 4회 통과: P/0, D/0, D/40km/h, R/0 |
| TTS 실제 서비스 | 완료, 중지 후 재생 콜백 확인 |
| APK·런타임 의존성 | 직접 STT SDK·클래스·녹음/STT 권한·Jev 음성 클라이언트 제거 확인 |

Home 계측은 A2UI 미리보기의 저장·다음 선택·Activity 재생성·좁은 창을 확인했습니다. Gleo 계측은 최초·추가 Intent, Schema, 제목·추천 맥락, Callback, 입력 오류 시 상태 보존, revision·재생성을 확인했습니다.

차량 시험에서는 잔량 62%·주행 가능 거리 286km와 기어·차속을 SDK 콜백으로 대조했습니다. P/0에서 카드·조작 표시, D/0·D/40·R/0에서 제한 화면을 확인한 뒤 콘솔 입력을 원래 값으로 복원했습니다.

원본 결과·APK 식별 값·의존성·콘솔 전후 상태는 Git 제외 `logs/gildongi-stt-removal-20261108/`에 남깁니다.

![직접 STT 제거 후 정차 화면](screenshots/gleo-only-home.png)

## STT 제거 APK의 실제 Gleo 음성 진입 — 2026-11-08

동일 APK에 **길동이 앱으로 안양으로 출근중**을 macOS Yuna 한국어 합성 음성으로 전달한 기존 검증입니다. 인증된 에뮬레이터 `injectAudio`에 16kHz·16bit·mono WAV를 넣었으며 듣기 세션은 `cmd voiceinteraction show`로 열었습니다.

음성 인식 → Gleo의 `OPEN_JOURNEY_CONTEXT` 선택 → 앱 최초 실행 → `안양으로 출근 중`의 제목·추천 맥락 표시 → Gleo의 성공 Callback 수신을 **1회 통과**했습니다. Callback은 `recommendationState="context_received"`이며 추천 생성 완료를 뜻하지 않습니다.

호출어 감지, 사람의 물리 마이크 발화, 주행 소음·반복 인식률, 물리 스피커 청취는 검증하지 않았습니다. 호스트 마이크·차량 콘솔 값은 시험 후 복원했습니다.

원본 음원·실행 스크립트·결과·APK 식별 값은 Git 제외 `logs/gildongi-gleo-voice-20261108/`에 남깁니다.

![Gleo 음성으로 접수한 이동 상황](screenshots/gleo-only-live-voice-entry.png)

## 위치·지도·길안내 — 2026-11-07

같은 Pleos arm64 환경에서 실제 Kakao 지도·Pleos 현재 위치를 확인했습니다. `NavigationIntegrationTest` 1개로 서울역 경로·안내 수치 수신, 새 Gleo Intent 뒤 이전 목적지·경로 제거와 지도 유지, Activity 재생성 뒤 지도·이동 상황 복원을 확인했습니다.

길동이앱·Kakao 샘플·FusedLocation 샘플의 빌드·Lint, 앱 포맷 검사, 차량 정책 4개·위치 2개·목적지 1개의 단위 테스트를 통과했습니다. 결과는 Git 제외 `logs/gildongi-navigation/`에 있습니다.

에뮬레이터 GPS 여정 재생, x86_64, 실차 측위, 백그라운드 안내는 미검증입니다. 수명·목적지 선택 정책은 [ADR 0009](../../docs/adr/0009-shared-location-and-kakao-navigation.md)를 따릅니다.

## 다음 검증

[개발 진행 순서](development.md)에 따라 여행·출근 추천을 구현한 뒤 각각 출발 전 → 주행 중 → 정차·신호 대기 → 도착 순서를 확인합니다. 현재 미리보기·이동 상황 접수를 실제 추천 완료로 기록하지 않습니다.

새 결과는 실행 날짜·대상 APK·환경·통과 범위·미검증 범위와 함께 이 문서에 요약합니다. 원본 로그·UI XML·녹화·음원은 Git 제외 `logs/`에 두고 문서에는 대표 화면만 유지합니다.
