# 길동이앱 검증 기준과 결과

2026-11-09 기준으로 앱 실행 구조와 SDK 연동의 검증 범위를 기록합니다. 이름·아이콘·레이아웃 변경 과정은 Git 이력에서 확인합니다.

## 4단계 공통 A2UI와 장소 사진 — 2026-11-09

[4단계 플랜](step-4-common-a2ui-renderer-plan.md)과 [ADR 0016](../../docs/adr/0016-parked-recommendation-output.md)의 대표 경로를 Pleos Connect v2.1.0 / Android 14 / arm64-v8a / 운전자 사용자 10에서 확인했습니다. 실제 Kakao SDK와 모델 응답을 사용했습니다.

| 시나리오 | 확인한 동작 |
|---|---|
| 군산 관광명소 | Kakao 조회·경로 검증과 Jev 선택을 거친 옛 군산세관 카드에 실제 사진·저작자·사용 조건을 표시. A2UI에서 목적지 후보 선택과 저장을 실행하고 체크리스트·다음 추천·Activity 재생성 뒤 카드와 저장 표시를 확인 |
| 차량 전환 | 정차 P/0 → 신호 대기 D/0 → 정차 P/0 → 주행 D/40. 제한 중 카드 사진과 선택 칩이 사라지고, 정차 복귀 뒤 유효한 카드만 다시 표시 |
| 군산 카페·잠깐 쉬기 | 사진이 없는 카페를 텍스트 카드로 표시하고 실제 추천 읽어주기 완료·새 이동 시 카드 제거 확인. Claude 조회 보조 후 Kakao·Jev 선택 경로 통과 |
| 안양 주차장 | 장소 목록과 이동 요약을 확인. 추천 이후에도 확정 목적지와 활성 경로 갱신 번호가 유지됐으며 내장 안내 중 읽어주기 동작은 표시되지 않음 |
| 빌드와 단위 테스트 | 앱 debug·계측 APK, Lint, Spotless, 단위 테스트 23개와 공통 TTS 소비 샘플의 debug 빌드·Lint 통과 |
| 에뮬레이터 회귀 | 실제 추천 계측 4개와 Home 계측 4개, Speech Service 완료·중지·재시작 계측 1개 통과 |

초기 연속 계측에서 Speech Service가 재생을 마친 뒤 앱 완료 콜백이 한 번 들어오지 않았습니다. 앱의 유휴 SDK 사전 초기화를 제거하고 요청 종료 때 리스너와 포커스를 정리한 빌드에서 추천 읽어주기가 통과했습니다. 전화·미디어·실제 Gleo 호출과의 포커스 전환, 첫 음절과 사전 무음의 실차 청취, 전체 화면 크기·글자 배율 조합은 미검증입니다. 사진 세 곳 중 실제 결과와 함께 표시를 계측한 대상은 옛 군산세관입니다.

캡처와 계측 원본은 Git 제외 `logs/gildongi-step4-20261109/`에 있습니다. 차량·GPS 입력과 최근 이동 기록을 계측 뒤 복원했습니다. [사진 출처와 사용 조건](../app/src/main/assets/place-photos/credits.txt)

## 3단계 앱 내부 추천 — 2026-11-09

[3단계 플랜](step-3-recommendation-agent-plan.md)과 [ADR 0015](../../docs/adr/0015-recommendation-agent.md)의 정차 중 명시 요청 경로를 Pleos Connect v2.1.0 / Android 14 / arm64-v8a / 운전자 사용자 10에서 확인했습니다. 에뮬레이터 경로 재생을 정지하고 P·0km/h와 고정 위치가 일치할 때 실행했습니다.

| 실제 호출 시나리오 | 결과 | 앱 요청 처리 시간 |
|---|---|---|
| 군산 여행 중 카페 | Kakao SDK 검색과 독립 경로 평가에서 후보 3개 검증. Jev HTTP 200과 A2UI 결과, 읽어주기 TTS 완료를 확인 | 1.504초 |
| 안양 출근 중 주차장 | 안양시청을 목적지로 확인. 직행과 후보 경유를 비교하고 후보 1개를 Jev에 전달. 추천 뒤에도 목적지·활성 안내·경로 갱신 번호가 유지됨 | 2.015초 |
| 군산 여행 중 잠깐 쉬기 | Claude HTTP 200의 허용 조회 선택을 앱에서 검증하고 Kakao 조회·경로 평가를 실행. Jev HTTP 200과 A2UI 결과 확인 | 2.535초 |

최종 APK에서 옵트인 계측 3개가 각각 통과했습니다. 앞선 실행에서 Jev 선택 보류와 GPS·차량 불일치 시 진행 요청 폐기도 확인했습니다. 개발용 모델 키는 앱의 Git 제외 `local.properties`에서 앱 전용 저장소로 전달했으며, APK에 두 모델 키 값이 포함되지 않음을 검사했습니다. Kakao 네이티브 SDK로 두 시나리오를 실행했습니다. GPS·차량 입력·최근 이동 기록은 시험 뒤 복원했습니다.

debug·계측 APK 빌드, Lint, 앱 단위 테스트, Spotless가 통과했고 설치 APK와 로컬 APK의 SHA-256이 일치합니다. 위 응답 시간은 각 시나리오 1회의 측정값입니다. 정차 중 명시 요청 경로의 구현과 대표 기능 검증을 완료했습니다. 원본은 Git 제외 `logs/gildongi-step3-20261109/`에 있습니다.

네트워크 지연·단절·복구, 장시간 반복 실행, P95·CPU·메모리는 [5단계 구현 후 통합 검증](step-5-recommendation-map-integration-plan.md#5단계-구현-후-통합-검증)에서 측정할 항목입니다. 사진 표시는 4단계에서 연결하고, 자동 감지 트리거는 관련 여정 시나리오에서 검증합니다.

## 2단계 통합 여정 상태·감지 이벤트 초기 구현 — 2026-11-09

[2단계 플랜](step-2-trip-context-event-detection-plan.md)과 [ADR 0014](../../docs/adr/0014-trip-context-and-event-detection.md)의 첫 구현을 Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 운전자 사용자 10에서 확인했습니다.

| 검증 | 결과 |
|---|---|
| 앱·공통 모듈 | 앱과 계측 APK 빌드, Lint·Spotless 통과. 앱 Lint 오류 0개·경고 52개·힌트 1개. 최종 debug APK의 설치본과 로컬 SHA-256 일치 |
| 단위 테스트 | 앱 19개와 위치·Kakao 모듈 3개 통과. 차량 신선도와 복구, P·비영 차속 불일치, 경로 갱신 번호, 이전 세션 폐기, 이벤트 순서와 버퍼 초과를 포함 |
| 샘플 | Kakao 지도, Pleos FusedLocation, 두 차량 샘플의 debug 빌드·Lint 통과 |
| 차량 단독 | P/0·D/0·D/40km/h·R/0에서 실제 차속·기어·전기 잔량 62%·주행 가능 거리 286km와 화면 표시를 확인했습니다. 네 조건 모두 원본 시각이 다른 같은 차속을 101~299ms 간격으로 관측했습니다. |
| GPX 단독 재생 | P·0km/h 유지 상태에서 FusedLocation 위치가 102.7m 이동했고 Kakao 남은 거리가 220.3km에서 220.0km로 바뀌었습니다. 활성 경로 번호와 안내 수치가 일치했고, 안내 종료는 사용자 요청으로 감지했으며 여정 ID를 유지했습니다. |

차량 화면의 첫 UIAutomator 덤프가 유휴 상태를 기다리다 실패해, 각 시나리오에서 이전 덤프를 지우고 새 덤프를 얻을 때까지 재시도했습니다. 시험 뒤 GPS·차량 입력과 최근 이동 기록을 복원했습니다.

초기 검증 원본은 Git 제외 `logs/gildongi-step2-20261109/`에 있습니다.

## 2단계 차량·GPS 통합 재생과 기준 보정 — 2026-11-09

Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10에서 일산–군산 GPX의 첫 140초와 이후 정지 위치를 215초에 걸쳐 재생했습니다. 같은 시간축에 Virtual Console로 기어·차속·전기 잔량·주행 가능 거리를 각각 입력했습니다.

| 실측 항목 | 관측과 적용 기준 |
|---|---|
| 수신 간격 | 250ms 계측에서 새 FusedLocation 수신 간격은 중앙값 1.002초·최대 1.689초, 주행 가능 거리는 중앙값 1.000초·최대 1.294초였습니다. 원본 위치 수신 지연은 최대 약 0.69초였고, 차량·GPS 비교 시차는 1.5초, 주행 가능 거리 만료는 5초로 잡았습니다. |
| GPS와 차량 | 정지 입력의 변위 속도는 0m/s, P를 유지하고 GPS만 움직인 구간의 변위 속도는 4.08~5.52m/s였습니다. 3~5초 비교 창에서 GPS 정지 0.75m/s 이하·이동 2m/s 이상을 구분하고 2초 동안 새 증거를 확인합니다. |
| ETA | 같은 경로의 정상 주행 구간에서 새 계산 사이 ETA 변화는 95백분위 3.50초·최대 8.99초였습니다. 출발 대기의 28초 지연과 주행 중 34초·35초 단축을 각각 감지했습니다. 변화 폭은 25초, 확인은 3초, 재발생 간격은 30초로 잡았습니다. 정지 중 Kakao가 새 계산을 보내지 않는 구간에서는 감지가 보류됐습니다. |
| 에너지 | 주행 가능 거리 입력별 실제 여유가 약 4.0km·11.9~12.2km·20.3km였습니다. 같은 경로의 남은 거리 갱신 폭은 관측 구간에서 최대 32m였습니다. 부족과 유지·회복 구간을 분리하도록 10km 이하에서 부족, 15km 이상에서 회복을 3초간 확인합니다. |

최종 debug APK로 `--verify-trip`을 실행해 통합 검사 9개를 통과했습니다. 정차 중 GPS 이동과 주행 중 GPS 정지는 각각 한 번 발생하고 해소됐습니다. 에너지 여유 4,000m에서 부족, 20,227m에서 회복을 감지했고, 같은 경로에서 ETA 지연 28초와 단축 37초·28초를 감지했습니다. 차량 기준 정차·신호 대기·주행이 유지됐고, 관련 ETA·에너지 감지는 불일치와 오래된 경로 입력에서 보류됐습니다. 로컬과 설치 APK의 SHA-256은 일치했고 시험 뒤 GPS·차량 입력과 최근 이동 기록을 복원했습니다.

앱·계측 APK 빌드, Lint·Spotless, 앱 단위 테스트 23개와 위치·Kakao 모듈 단위 테스트 3개가 통과했습니다. 새 경로·수집 세션에서 이전 판단 폐기, 차량 데이터 공백과 ETA 정상 카운트다운은 단위 테스트로 대조했습니다.

별도 에뮬레이터의 가상 LTE에서 Kakao SDK가 전화 기능 미지원 장치의 셀 정보를 조회하며 앱이 종료되는 문제를 수정했습니다. 전화 기능이 없는 장치에서 앱이 전화 서비스를 제공하지 않도록 처리한 뒤, 가상 LTE에서 최종 재생을 마쳤습니다. 검증 원본은 Git 제외 `logs/gildongi-step2-integrated-20261109/`에 있습니다. 측정 범위는 위 구간이며 전체 여정·도착·실차에서는 별도 검증이 필요합니다.

## 1단계 앱 실행 구조 — 2026-11-08~09

[1단계 플랜](step-1-app-entry-plan.md)과 [ADR 0013](../../docs/adr/0013-app-entry-and-recent-journey.md)의 실행·최근 이동 확인·Gleo 계속하기·TTS·복귀·복원을 구현했습니다. 최종 debug APK를 Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 운전자 사용자 10에 설치해 확인했습니다. 설치 APK와 로컬 APK의 SHA-256이 같습니다.

```text
537511d9b83803c94c2bf9ec331b9c57d506563913a8949f278bc6159cdebbb5
```

| 검증 | 결과 |
|---|---|
| 빌드·Lint·포맷 | `assembleDebug`, `lintDebug`, `testDebugUnitTest`, `assembleDebugAndroidTest`, `spotlessCheck` 통과. Lint 오류 0개·경고 52개·힌트 1개 |
| 앱 단위 테스트 | 10개 통과: 실행 상태 전이·24시간 경계·종료·같은 이동 계속·같은 문장 새 접수·늦은 조회·오래된 종료 조작과 차량 정책 |
| 실행 모델·저장 계측 | 6개 통과: 실제 파일·손상/미지원 형식·지연 조회·직렬 저장·저장 실패·2초 조회 제한·준비/확인/활성 snapshot·안내 제공 여부 복원 |
| Gleo·실제 Activity 계측 | 10개 통과: Schema, 최초/추가 Intent, 입력 검증, 제목·추천 맥락, 확인 전 비활성, 계속하기·같은 revision 유지, 종료·만료·손상 기록, Callback 중복 방지 |
| 화면·고지·SDK 계측 | Home 4개·고지 4개·차량/TTS 2개 통과. 시작 화면에 예시 카드와 필수 상황 선택 화면이 나오지 않음 |
| 실제 위치·Kakao 회귀 | 1개 통과: 서울역 명시적 안내 시작, 새 Gleo 문장 뒤 이전 경로·도착 정보 제거와 지도 유지, Activity 재생성 뒤 안내 자동 재개 없음 |
| 계측 합계 | **27개 통과**, 실패·건너뜀 0개. 실행 모델·화면 계측은 위치 권한을 해제한 오류 조건에서 분리하고, 위치 권한 복구 후 실제 지도 회귀와 Gleo 음성을 확인 |
| 차량 신호·화면 | P/0·D/0·D/40km/h·R/0에서 신호 계측 4회·화면 4회 통과. 차속 권한을 해제한 미확인 상태에서도 계속하기 Intent 성공, 상세 조작 제한 유지. 별도 SDK 신호 계측과 함께 P/0·D/0·D/40·R/0 각각에서 계속하기 Intent 4회 성공(실제 발화 해석 시험과 구분) |
| 실제 Gleo 음성 해석 | 계속하기·군산 여행·안양 출근·일반 앱 열기 **4종 각 1회 통과**. 계속하기는 `CONTINUE_JOURNEY_CONTEXT`, 여행·출근은 `OPEN_JOURNEY_CONTEXT`로 접수 |
| 음성 Callback·TTS 충돌 | 실제 Gleo가 성공 Callback을 받고 응답함. 계속하기 18ms·여행 8ms·출근 10ms에 앱 Callback 전송. 새 요청이 앱 TTS를 중지하며 Callback 뒤 앱 TTS 재출력 없음 |
| 같은 작업의 프로세스 복원 | 설정 앱으로 전환한 뒤 `am kill`로 프로세스를 종료하고 같은 작업을 복원. PID 변경, 이동 상황 유지, 시작 TTS·기존 Callback 재실행 없음 |
| 새 실행·무응답·복귀 | 강제 종료 후 저장 기록을 확인 후보로 표시하고 TTS 1회 완료. 응답 없이 대기해도 자동 활성화·질문 반복 없음. Home·launcher 복귀에서 확인 상태 유지, 실제 독 아이콘 탭에서 활성 문장 유지 |
| DISPLAY2·구성 변경 | 세로 628×855/160dpi와 가로 1700×1185/200dpi를 각각 새 DISPLAY2로 실행. 야간 전환 시 확인 상태 복원·TTS 중복 없음. 각 새 작업은 안내 1회, 임의 Callback 없음 |

최근 기록은 사용자별 내부 파일 한 건이며 마지막 갱신부터 24시간 미만인 진행 중 기록만 확인 후보로 씁니다. 정차 중 이동 마치기와 오래된 조작의 revision 검사를 연결했습니다. 새 이동 요청이 조회 중 도착하면 새 요청이 우선하며, 이전 계속 요청의 실패 Callback은 새 맥락의 경로를 지우지 않습니다. 이 경합은 실제 Gleo 어댑터와 지연 저장소를 통과하는 계측으로 확인했습니다. 저장 중 상태를 복원해 완료 여부를 알 수 없는 경우와 실제 저장 실패를 구분합니다.

실제 음성 시험은 macOS Yuna 합성 음성의 16kHz·16bit·mono WAV를 인증된 에뮬레이터 `injectAudio`로 전달하고 `cmd voiceinteraction show`로 듣기 세션을 연 결과입니다. 계속하기 때 초기 아이콘 실행 안내가 먼저 한 번 출력됐고, Action 수신 후 중지됐습니다. Gleo의 계속하기 응답은 맥락 활성화와 길안내 미재개를 구분했습니다. 일반 “길동이 앱 열어 줘”는 `MAIN`·`LAUNCHER` Intent로 기존 작업에 전달돼 활성 문장을 유지하고 앱 TTS·Callback을 만들지 않았습니다. Gleo가 정리한 문장의 핵심 정보 보존을 확인했으며 발화 원문 일치를 주장하지 않습니다.

물리 호출어 검출·사람의 마이크 발화·물리 스피커 청취·실차·장시간 반복 인식률·전체 여정 재생은 미검증입니다. `KEYCODE_APP_SWITCH`는 이 HMI에서 최근 앱 화면을 열지 않아 별도 최근 앱 UI 선택은 검증하지 않았습니다. 같은 Android 작업의 launcher·독 복귀와 프로세스 복원은 위 결과로 확인했습니다.

시험 초기에 연속 Activity 전환 중 `system_server` Watchdog 재시작 1회를 관측했습니다. 로그의 정체 지점은 `GnssNative.native_stop_nmea_message_collection`이며 67초 대기 뒤 시스템이 재시작했습니다. Cold boot 후 실행/저장·권한 오류 시험을 분리하고 실제 위치·지도·차량·음성을 다시 검사했습니다. 또한 실행 중 보조 화면의 gRPC 크기 변경은 잘린 화면/검은 프레임이 관측돼, 폼팩터 시험은 환경 안내처럼 DISPLAY2 제거 후 새 프리셋 생성으로 수행했습니다. 이를 실행 중 보조 화면 재배치의 통과 결과로 기록하지 않습니다.

차량 콘솔 값·시험 권한·마이크 상태·주야간 설정을 복구하고 추가 디스플레이를 제거했습니다. 원본 빌드·계측·음원·실행 스크립트·콘솔 전후 값·화면과 APK 식별 값은 Git 제외 `logs/gildongi-step1-20261108/`에 있습니다. `final-validation.json`, `evidence-summary.json`, `lifecycle-results.json`, `display-results.json`과 각 시나리오 로그로 결과를 구분합니다.

![Gleo로 출근 상황을 접수한 1단계 Home](screenshots/step-1-journey-entry.png)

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
