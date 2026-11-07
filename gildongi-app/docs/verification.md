# 공통 디자인 기반 검증

## Pleos 위치·카카오 지도 공통 모듈 — 2026-11-07

`pleos/location`과 `pleos/kakaonavi`를 추가하고 길동이앱과 FusedLocation·Kakao 샘플에 연결했습니다. Home 좌측의 Canvas 예시를 실제 KNMapView로 교체했습니다. 목적지 선택·좌표 입력, 경로 탐색·회전 안내·남은 거리와 시간·전체 경로·현재 위치·종료를 연결했습니다. 새 유효 Gleo 이동 상황은 이전 경로를 지우고 현재 위치 지도를 유지합니다. 화면 이탈은 안내와 위치 구독을 종료합니다. 범위는 [ADR 0009](../../docs/adr/0009-shared-location-and-kakao-navigation.md)를 봅니다.

검증 결과:

- 길동이앱, Kakao 샘플, FusedLocation 샘플의 `assembleDebug`·`lintDebug` 통과. 길동이앱 `spotlessCheck` 통과.
- 차량 화면 판단 단위 테스트 4개, 위치 유효성·캐시 신선도 테스트 2개, 목적지 좌표 검증 테스트 1개 통과.
- Pleos Connect v2.1.0 / Android 14 / arm64 / 사용자 10에서 실제 카카오 지도와 Pleos 현재 위치 표시를 확인했습니다.
- `NavigationIntegrationTest` 1개 통과: 서울역 선택 후 실제 Kakao 경로·안내 수치 수신, 새 Gleo Intent 뒤 이전 목적지·경로 제거와 지도 유지, Activity 재생성 뒤 지도·이동 상황 복원. 실제 Gleo 음성 해석 시험과 구분합니다.
- 최초 화면의 고정 지도 높이로 목적지 버튼이 밀리는 문제를 수정했습니다. 재생성 테스트의 최초 실행 Intent와 Gleo Intent 불일치로 ActivityScenario가 이벤트를 무시한 문제는 동일 Intent 필터로 시험해 해결했습니다.

실행 로그는 Git 제외 `logs/gildongi-navigation/`, 빌드 로그는 로컬 `/tmp/gildongi-*-build.log`에 있습니다. 키는 Git 제외 local.properties에 설정했으며 커밋하지 않습니다. 사용자 요청에 따라 에뮬레이터 GPS 추가 시연 설정과 두 샘플의 추가 실행 시험은 후속으로 남기고 구현·빌드 결과를 main에 커밋합니다. x86_64·실차 측위·백그라운드 안내·Kakao 음성/차로/안전 운행 UI는 이번 실행 검증 범위 밖입니다.

현재 앱은 `길동이앱` / `Gildongi App`, 패키지는 `dev.klyves.pleos.gildongi`, 프로젝트·폴더는 `gildongi-app`, Gleo 호출 이름은 `길동이`입니다. 이름 변경 이전의 검증 기록에 나오는 앱 이름·패키지·로그·명령·화면은 당시 값을 보존합니다. 현재 실행 명령은 [앱 안내](../README.md)를 봅니다.

## 길동이앱 이름·프로젝트 변경 — 2026-11-07

프로젝트를 `gildongi-app/`으로 옮기고 Gradle 이름도 `gildongi-app`으로 맞췄습니다. 앱 패키지·namespace·applicationId는 `dev.klyves.pleos.gildongi`, 표시명은 한국어 `길동이앱` / 영어 `Gildongi App`, Gleo Schema의 `invokeWord`는 `길동이`입니다. `GildongiApplication`·`GildongiApp`·`GildongiTheme`, 소스 경로·테마 리소스·로그 태그·문서·AGENTS·APK 내보내기 이름을 함께 갱신했습니다. 앱 Kotlin 소스 30개는 이름과 호출 이름 검증값 외의 로직이 변경 전과 같습니다.

저장소 루트에서 다음 빌드를 실행했습니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app \
  :app:clean :app:prepareSubmissionDebug \
  :app:assembleDiagnostics :app:assembleDebugAndroidTest \
  :pleos:designsystem:testDebugUnitTest
```

- **BUILD SUCCESSFUL**. `prepareSubmissionDebug`가 Debug APK·Lint·Spotless·제출 의존성·라이선스 고지 검사와 SPDX SBOM 생성·수집을 완료했습니다. 앱 Lint 오류 0개·기존 경고 33개·Hint 1개이며, 공통 색상 단위 테스트 **5개 통과**입니다.
- Pleos Connect v2.1.0 / Android 14(API 34) / 운전자 사용자 10에서 새 패키지의 계측 테스트 **14개 통과**. Schema·Action·Callback·이동 상황 상태·Home·소개·라이선스 동작을 확인했습니다.
- 새 debug·diagnostics APK를 설치하고 실행했습니다. APK의 기본/한국어 표시명과 실제 앱 화면에서 `Gildongi App` / `길동이앱`을 확인했으며, 진단 앱 표시명은 `Gildongi App Diagnostics` / `길동이앱 진단`입니다. 앱 언어를 영어·한국어로 바꿔 확인한 뒤 기존 기본 언어 설정으로 복원했습니다.
- 기존 `dev.klyves.pleos.ganeunjung`·`.diagnostics`·`.test` 설치본을 제거했습니다. 새 debug APK의 Schema는 패키지·호출 이름과 일치하고, diagnostics APK는 Schema를 포함하지 않습니다. 제출 폴더의 APK와 기본 Debug APK가 바이트 단위로 같음을 확인했습니다.

실제 음성 진입도 Yuna 한국어 TTS 1회로 확인했습니다. 앱을 force-stop한 뒤 `길동이 앱으로 안양으로 출근중`을 16kHz·16bit·mono WAV로 `injectAudio`에 주입했습니다. Gleo SERVER STT는 `길동이 앱으로 안양으로 출근 중.`을 반환했고, 새 패키지의 `OPEN_JOURNEY_CONTEXT`를 선택해 `situationText="안양으로 출근 중"`을 전달했습니다. 새 프로세스 실행, 제목·추천 맥락 두 곳의 동일 문장 표시, Gleo의 `success` Callback 수신과 후속 결과 처리를 확인했습니다.

듣기 세션은 `cmd voiceinteraction show`로 열어 `글레오` 호출어 감지는 제외했습니다. 조용한 조건·단일 음성·문장 1회 결과이며, 반복 인식률이나 실제 사람·주행 소음 조건의 성능을 뜻하지 않습니다. 호스트 마이크 설정은 시험 후 복원했습니다. 빌드·계측·음성 로그, 원본 음원·구조화 결과와 두 언어 화면은 git에서 제외되는 `logs/gildongi-rename-20261107/`에 있습니다.

![길동이 호출로 실행된 새 패키지 앱과 전달된 이동 상황](screenshots/gildongi-gleo-voice-entry.png)

## 패키지 접두사 정리 — 2026-11-07

가는중의 패키지·namespace·applicationId를 `dev.klyves.pleos.ganeunjung`으로, 공통 모듈을 `dev.klyves.pleos.designsystem`과 `dev.klyves.pleos.gleo`로 맞췄습니다. main·diagnostics·테스트의 소스 폴더도 패키지와 일치하도록 옮겼고, Gleo Schema·샘플의 공통 모듈 import·문서의 소스 링크와 실행 명령을 갱신했습니다. 이동한 소스 47개는 패키지 접두사 외의 내용이 이전과 같습니다.

- 가는중 `:app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest :app:assembleDiagnostics :spotlessCheck` 성공. 앱 Lint 오류 0개·경고 33개·Hint 1개.
- 공통 디자인 `:pleos:designsystem:testDebugUnitTest` **5개 통과**, Lint 오류·경고 0개. 공통 Gleo Lint 오류 0개·경고 1개.
- 디자인 카탈로그와 Gleo 샘플의 Debug·AndroidTest APK 빌드와 Lint 성공. 카탈로그 Lint 오류 0개·경고 2개·Hint 5개, Gleo 샘플 오류 0개·경고 9개. Gleo 샘플 단위 테스트 **13개 통과**.
- Pleos Connect v2.1.0 / API 34 / 운전자 사용자 10에서 새 패키지의 계측 테스트 **14개 통과**. Schema와 앱 ID 일치, 패키지를 붙인 Action과 짧은 Action, Callback, 제목·추천 맥락, 기존 Home·소개·고지를 확인했습니다.
- debug·diagnostics를 새 앱 ID로 설치해 각각 실행했습니다. 새 패키지의 `OPEN_JOURNEY_CONTEXT` Intent로 `안양으로 출근중`을 전달하고 제목과 추천 맥락 두 곳에 같은 문장이 표시되는 것을 UI 계층과 화면으로 확인했습니다.
- 최종 debug APK의 Schema 패키지는 앱 ID와 일치하며, diagnostics APK는 `.diagnostics` 앱 ID를 사용하고 Schema를 포함하지 않습니다.

이번 실행 검증은 ADB·Activity·Callback·Compose 계측 범위이며, 패키지 변경 후의 실제 Gleo 음성 해석은 재검증하지 않았습니다. 앱 ID가 바뀌므로 기존 설치본과 별도 앱으로 설치됩니다. 빌드·계측 로그와 실행 화면은 git에서 제외되는 `logs/package-namespace-20261107/`에 있습니다.

## 실제 Gleo 음성 진입 — injectAudio, 2026-11-07

Yuna 한국어 TTS로 `가는중 앱으로 안양으로 출근중`을 만들고, 16kHz·16bit·mono WAV를 에뮬레이터 `injectAudio`에 주입했습니다. 듣기 세션은 `cmd voiceinteraction show`로 열었으며, "글레오" 호출어 감지는 이 시험에 포함하지 않았습니다. 조용한 조건의 단일 음성·문장 1회 검증입니다.

1. 앱을 force-stop해 실행 전 PID가 없는 것을 확인했습니다. 앱을 여는 ADB Intent나 `situationText` extra는 전송하지 않았습니다.
2. Gleo SERVER STT 최종 결과는 `가는 중 앱으로 안양으로 출근 중.`입니다. 공백·문장부호를 정리하면 입력과 일치합니다.
3. Gleo가 `dev.pleosws.ganeunjung`의 `OPEN_JOURNEY_CONTEXT`를 `component=activity`로 선택하고 `{"situationText":"안양으로 출근 중."}`을 전달했습니다.
4. 앱이 새 프로세스로 실행되어 문장을 적용하고 성공 Callback을 보냈습니다. 앱 처리 구간은 7ms이며 전체 음성 응답 시간이 아닙니다.
5. Gleo가 `Thinking` 상태에서 성공 Callback을 수신했고 이후 `appAction.result`를 처리한 로그를 확인했습니다.
6. UI 계층과 화면에서 제목·추천 맥락 두 곳에 `안양으로 출근 중.`이 같은 값으로 표시된 것을 확인했습니다. 시험 후 호스트 마이크 설정을 원래 값으로 복원했습니다.

코드·Schema·앱 이름을 바꾸지 않고 실제 음성 → Gleo 기능 선택 → Activity 실행 → Callback 수신 → 화면 반영을 확인했습니다. 단일 성공 결과로 다른 음성·표현·소음 조건의 성공률을 보장하지 않습니다. 원본 음원·실행 스크립트·로그·구조화 결과·UI 계층은 git에서 제외되는 `logs/gleo-live-entry-20261107-k5grcclv/`에 있습니다.

![Gleo가 실제 음성으로 실행하고 이동 상황을 전달한 화면](screenshots/gleo-live-voice-entry.png)

## Gleo 이동 상황 수신·제목·추천 맥락 — 2026-11-07

앱 이름·패키지·프로젝트 경로는 유지했습니다. debug Schema의 호출 이름은 `가는중`이며 `OPEN_JOURNEY_CONTEXT`의 `situationText`를 받습니다. 샘플의 전송부를 독립 `pleos/gleo` 모듈로 추출해 가는중과 샘플이 공유합니다.

- 메인 `:app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug :spotlessCheck` 성공. Lint 오류 0개·경고 33개.
- Pleos Connect v2.1.0 / Android 14(API 34) / 운전자 사용자 10에서 메인 계측 테스트 **14개 통과**: 신규 연동 5개와 기존 Home·소개·고지 9개. 최종 로깅 정리 후 신규 5개를 다시 통과했습니다.
- 샘플 Debug·AndroidTest APK 빌드, 단위 **13개**, 에뮬레이터 계측 **11개** 통과. 샘플 Lint 오류 0개·경고 9개.
- Schema와 실제 Activity 수신 필터, JSON·이중 JSON·개별 extra, 최초 실행·실행 중 추가 요청, 제목과 추천 맥락 일치, 입력 오류 시 이전 상태 유지, 회전 시 Callback 중복 방지, 동일 문장 재요청을 확인했습니다.
- Gleo 시스템 로그의 `[Schema] Loaded schema.json from dev.pleosws.ganeunjung`으로 설치한 앱의 Schema 로딩도 확인했습니다.
- 외부 Intent extra가 SavedStateHandle의 기본값으로 쓰이지 않도록 차단했습니다. 개별 extra의 잘못된 타입·길이 초과가 검증 전에 초기 상태를 오염시키지 않는지 확인했습니다.
- 마지막 ADB 실행에서 `강릉으로 가는중` → `출근중` → `안양으로 출근중`을 차례로 전달했습니다. 접수 revision 1→2→3, Callback 전송, 앱 처리 시간 4/3/1ms를 확인했습니다. 이는 앱 처리 구간 측정이며 전체 음성 응답 시간은 아닙니다.
- 유효 문장을 받은 화면은 동일 문장을 제목과 추천 맥락에 표시합니다. 기존 미리보기의 강릉 경로·목적지·도착 시간·카드를 실제 추천으로 보여 주지 않습니다. 추천 생성·목적지 추출·내비 경로 변경은 연결하지 않았습니다.

이번 검증은 ADB와 실제 Activity/Callback·Compose 계측 범위입니다. 실제 Gleo 발화의 신규 함수 선택, Callback 최종 수락, 주행 중 화면 동작은 검증하지 않았으며 TTS 반복 측정도 재개하지 않았습니다. 원본 로그·세 문장의 화면은 git에서 제외되는 `logs/gleo-context-20261107/`에 있습니다. 구현 범위와 기존 음성 정책의 관계는 [ADR 0007](../../docs/adr/0007-gleo-journey-context-entry.md)을 봅니다.

![안양으로 출근중을 제목과 추천 맥락에 반영한 화면](screenshots/gleo-journey-context.png)

현재 공통 디자인 소스는 저장소 루트의 `pleos/designsystem/`에 있으며, 가는중과 디자인 카탈로그가 `:pleos:designsystem`으로 함께 사용합니다. [공통 모듈 안내](../../pleos/designsystem/README.md)와 [ADR 0006](../../docs/adr/0006-shared-pleos-modules.md)을 봅니다. 아래의 이전 검증 기록에 나오는 `core:designsystem`과 AAR 경로는 당시 구조입니다.

## About 공통 팝업·라이선스 전환 — 2026-11-07

별도 About 페이지를 Home 위의 `AboutDialog`로 바꿨습니다. [Pleos System Popup 가이드](https://document.pleos.ai/en/docs/connect/guide/docs-design/components/popups/system-popup)를 바탕으로 `pleos/designsystem`에 `PleosPopup`을 추가하고, 제목·스크롤 본문·고정 하단 버튼을 공통으로 구성했습니다. Medium 최대 폭 760dp, Large 1200dp는 공식 SVG의 크기 표기를 Android dp로 해석한 값이며, 실제 앱 창보다 커지지 않습니다. 전체 가이드 구현 여부와 근거는 [컴포넌트 출처](../../pleos/designsystem/docs/component-sources.md)를 봅니다.

소개 → 라이선스 목록 → 폰트 전문은 Dialog 한 개에서 본문만 교체합니다. `이전`·시스템 Back은 한 단계 돌아가고, `닫기`는 어느 단계에서도 팝업 전체를 닫습니다. 바깥 영역 터치로는 닫히지 않습니다. 라이브러리 고지 목록·전문은 기존 Google OSS Activity를 사용합니다. Home 추천 선택·저장 상태, Activity 재생성 후 팝업 열림·현재 단계 복원을 유지하며, 이전 버전 About 목적지도 복원 시 팝업으로 전환합니다.

- 가는중 `:app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest :spotlessCheck` 성공. Lint 오류 0개, 기존 경고 33개입니다.
- 디자인 카탈로그 `:app:assembleDebug :app:lintDebug` 성공. Lint 오류 0개, 기존 경고 2개·Hint 5개입니다. 공통 팝업의 크기·버튼 배치·긴 본문을 조작하는 예제를 추가했습니다.
- Pleos Connect v2.1.0 / Android 14(API 34) 에뮬레이터에서 UI 테스트 **9개 통과**. Home 추천 상태·작은 창·재생성 복원, 폰트 원문 전체와 끝까지 스크롤, 단일 Dialog 유지, 단계별 Back·닫기·재열기, 실제 라이브러리 고지 표시를 검증했습니다.
- 에뮬레이터의 한국어·영어 표시와 앱 영역 안의 팝업 배치를 확인했습니다. 팝업과 배경 어둡게 처리가 왼쪽 Driving view나 차량 시스템 바를 덮지 않습니다.
- Galaxy Tab SM-T725N / Android 11(API 30)에 최종 Debug APK를 다시 설치했습니다. 가로·세로와 주간·야간 표시를 확인했고, 세로 야간의 긴 폰트 고지에서도 본문 스크롤과 하단 버튼을 사용할 수 있습니다. 검증 후 가로·주간 설정과 에뮬레이터 기본 앱 언어를 복원했습니다.

검증은 두 기기의 기본 글꼴 배율에서 수행했습니다. 로그·원본 캡처는 `/tmp/ganeunjung-about-popup/`에 있습니다.

![태블릿 About 공통 팝업 주간](screenshots/about-dialog-light.png)

![태블릿 About 공통 팝업 야간](screenshots/about-dialog-dark.png)

![태블릿 세로 야간 폰트 라이선스](screenshots/about-font-portrait-dark.png)

## 시작 아이콘 제거·KLYVE 로고 통합 — 2026-11-07

`Theme.Ganeunjung.Starting`의 아이콘을 `splash_transparent`로 바꾸고, 시작 창은 앱과 같은 주간·야간 배경색만 표시하도록 했습니다. 시스템 시작 창이 종료될 준비가 되면 즉시 제거합니다. 이전 아이콘 애니메이션 잔여 시간 대기·180ms 페이드·시스템 종료 콜백 대기 상태와 사용하지 않는 `SystemSplashExit.kt`, `splash_ganeunjung.xml`은 제거했습니다.

브랜드 연출은 `AppSplashScreen`의 마크+KLYVE 가로 로고로 통일합니다. 기존 900ms 확대·2초 타임아웃·Activity 재생성 시 재생 방지·애니메이션 비활성화 시 Home 진입을 유지합니다. 앱이 준비되기 전 같은 색 배경이 잠깐 보일 수 있으며, 로고 표시와 Home 진입은 차량 런처의 시스템 시작 창 종료 콜백을 기다리지 않습니다.

- `:app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest :spotlessCheck` 성공. Lint 오류 0개, 경고 33개입니다. 이전 32개 외에 시작 화면에서 사용하지 않게 된 생성 브랜드 리소스 `ic_klyve_splash`의 미사용 경고가 추가됐습니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a 에뮬레이터에서 기존 UI 테스트 **7개 통과**. Home·About·Activity 재생성과 추천 상태 복원·작은 창·라이선스 동작을 확인했습니다.
- Galaxy Tab SM-T725N / Android 11(API 30)과 Pleos 에뮬레이터에서 Cold start를 주간·야간으로 녹화해 확인했습니다. 아이콘만 나오는 화면 없이 배경색 → 마크+KLYVE → Home으로 진행합니다. 태블릿은 변경 전 녹화와 비교했습니다.
- 두 기기에서 `animator_duration_scale=0`으로 시작해 Home에 도달하는 것을 확인했습니다. 검증 중 앱 크래시 로그가 없었고, 주간 테마·애니메이션 배율 1.0을 복원한 뒤 최종 APK를 실행했습니다.
- 최종 Debug APK를 태블릿에 다시 설치했습니다. 녹화·프레임·실행 로그는 `/tmp/ganeunjung-splash-single/`에 있습니다. 아래 이미지는 태블릿 녹화에서 추출한 전체 로고 화면입니다.

검증 대상은 위 태블릿과 차량 에뮬레이터입니다. 일반 Android 12 이상 기기의 시스템 시작 창 전환을 별도 실기에서 검증한 결과는 아닙니다.

![통합 KLYVE 시작 화면 주간](screenshots/single-splash-light.png)

![통합 KLYVE 시작 화면 야간](screenshots/single-splash-dark.png)

## Home UI 미리보기·Navigation — 2026-11-07

Home을 왼쪽 지도·차량 정보 패널과 오른쪽 사진 중심 추천 카드로 재구성했습니다. Figma의 1682×1210 프레임에 있는 헤더, 바깥 여백 32dp와 구역 간격 40dp, Pleos 색상·글꼴·모서리를 사용합니다. 넓고 높은 가로 창은 2단, 작은 창과 세로 창은 스크롤 가능한 세로 구성입니다. 소개 버튼은 Navigation 3으로 About을 열고, 라이선스는 About에서 기존 창으로 진입합니다.

이번 범위는 UI/UX입니다. 지도는 실제 지리 데이터 없이 Compose로 그린 예시이며 경로·차량 수치·추천 세 개는 샘플입니다. 추천 사진은 이 미리보기를 위해 생성한 이미지 한 장을 공유합니다. SDK 세션 연결 수명은 유지하지만 화면 데이터로 연결하지 않았습니다. LLM 요청·실제 지도 SDK·추천 판단·주행 상태별 노출 정책은 구현하지 않았고 ADR 0001·0005도 변경하지 않았습니다.

`GaneunjungApp`은 Navigation 연결, `HomeRoute`는 상태 수집, `HomeScreen`은 패널 배치를 담당합니다. `HomeViewModel`은 추천 선택과 카드별 저장 상태를 단일 상태로 갱신하고 SavedStateHandle에 복원 값을 보관합니다. 기존 A2UI 환영 카드 처리기는 `ui/cards/WelcomeCardViewModel.kt`로 옮겨 보존했습니다. 소개용 공통 `PleosIconButton`과 디자인 카탈로그 예제도 추가했습니다.

- `:app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest :spotlessCheck` 성공. Lint 오류 0개, 경고 32개입니다. 유지한 SDK·라이브러리 버전 안내, 공유 브랜드 미사용 리소스와 기존 설정 관련 경고가 포함됩니다.
- 디자인 카탈로그 `:app:assembleDebug :app:lintDebug` 성공. Lint 오류 0개, 경고 2개와 힌트 5개입니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a 에뮬레이터에서 UI 테스트 **7개 통과**: 홈 패널·공통 Asta Sans, 추천 전환과 카드별 저장, 시스템 Back, About에서 Activity 재생성 후 복원, 628×855dp 구성의 스크롤·조작, 폰트 고지 원문·스크롤과 라이브러리 고지 접근을 검증했습니다.
- 처음에는 빠르게 다음 추천·저장을 누르면 분리된 Flow의 조합 시점 때문에 저장 표시 검증이 실패했습니다. 샘플 상태를 단일 StateFlow로 동기 갱신하도록 바꾸고 같은 검증을 통과했습니다.
- 실제 1682×1210dp 앱 창에서 한국어 주간·야간과 영어 배치를 확인했습니다. 추천 변경 시 카드 내부 스크롤은 위로 돌아가며, About 왕복 시 기존 선택·저장 상태가 유지됩니다. 검증 후 에뮬레이터의 주간 테마와 기본 앱 언어를 복원했습니다.

작은 창 검증은 같은 에뮬레이터 안에서 Compose 콘텐츠를 628×855dp로 제한해 수행했습니다. 별도 물리 디스플레이·실차·모든 글꼴 배율을 확인한 결과는 아닙니다. APK는 `app/build/outputs/apk/debug/app-debug.apk`, 로그는 `/tmp/ganeunjung-home-final-build.log`, `/tmp/ganeunjung-home-final-tests.log`, `/tmp/ganeunjung-home-catalog-build.log`에 있습니다.

![Home 미리보기 주간](screenshots/home-preview-light.png)

![Home 미리보기 야간](screenshots/home-preview-dark.png)

## 가로형 klyve 스플래시 — 2026-11-07

`AppSplashScreen`을 마크와 `KLYVE` 글자가 함께 있는 가로형 로고로 변경했습니다. `lockup.svg`·`lockup-light.svg`에서 생성한 공유 VectorDrawable을 사용하고, 밝은 배경에는 `#131417`, 어두운 배경에는 `#FFFFFF`로 표시합니다. 58:16 비율과 창 크기에 맞춘 최대 580dp 폭을 적용합니다.

앱 내부 재생은 Compose `Image`와 `Animatable`로 처리해 가로형 로고 전체가 잘리지 않도록 했습니다. 900ms 동안 88%→100%로 확대하고, 완료 후 메인으로 진행합니다. 2초 타임아웃과 시스템 스플래시가 재생될 때의 종료 처리를 유지합니다.

- `:app:assembleDebug :app:lintDebug :spotlessCheck :app:assembleDebugAndroidTest` 성공. **Lint 오류 0개, 경고 27개**입니다. 기존 호환성·버전 안내와 미사용 브랜드 변형 경고가 남습니다.
- Pleos Connect v2.1.0 / API 34 에뮬레이터에서 기존 `WelcomeThemeTest` **2개 통과**: 시작 완료와 Activity 재생성 후 환영 카드, 공통 폰트·간격을 확인했습니다.
- Galaxy Tab SM-T725N / Android 11(API 30)과 Pleos 에뮬레이터에서 주간·야간 진입 녹화를 확인했습니다. 마크와 `KLYVE` 글자가 함께 표시되고 이후 메인 화면으로 진행하며, 앱 크래시·A2UI 오류 로그가 없습니다.
- 두 기기 모두 `animator_duration_scale=0`에서 메인으로 진행했습니다. 확인 후 원래 주간 테마와 애니메이션 배율 1.0으로 복원했습니다.

이번 실행 검증은 `AppSplashScreen`을 사용하는 앱 내부 경로입니다. 일반 Android 12 이상 시스템 스플래시는 원형 안전 영역에 맞춘 기존 마크를 사용하며 이번 변경의 실행 검증 대상에 포함하지 않았습니다. 녹화·오류 로그는 `/tmp/ganeunjung-lockup-splash/`에 있습니다. 주간 이미지는 태블릿 직접 캡처이며, 야간 이미지는 녹화에서 추출해 녹화 여백만 제거했습니다.

![가로형 스플래시 주간](screenshots/lockup-splash-light.png)

![가로형 스플래시 야간](screenshots/lockup-splash-dark.png)

## 홈 제목 아이콘 — 2026-11-07

홈 제목 왼쪽에 기존 가는중 경로 아이콘을 추가했습니다. `ic_launcher` 벡터를 56dp로 표시하고 제목과 16dp 간격·세로 중앙 정렬을 적용합니다. 아이콘은 원래 흰 경로·초록 출발점 색을 유지하며 앱 이름을 중복해서 읽지 않도록 접근성 설명을 생략했습니다.

- `:app:assembleDebug :app:lintDebug :spotlessCheck :app:assembleDebugAndroidTest` 성공. **Lint 오류 0개, 기존 경고 29개**입니다.
- Pleos Connect v2.1.0 / API 34 에뮬레이터에서 기존 `WelcomeThemeTest` **2개 통과**. 제목·설명 간격과 폰트, 환영 카드 표시·Activity 재생성을 확인했습니다.
- Galaxy Tab SM-T725N / Android 11에 설치해 주간·야간 모두 아이콘과 제목의 정렬·색상, 카드 표시를 확인했습니다. 앱 크래시·A2UI 오류가 없으며, 원래 주간 테마로 복원해 실행해 두었습니다.

검증은 현재 기본 글자 배율과 앱 창 범위입니다. 원본 화면과 로그는 `/tmp/ganeunjung-title-icon/`에 있습니다.

![제목 아이콘 주간](screenshots/home-title-icon-light.png)

![제목 아이콘 야간](screenshots/home-title-icon-dark.png)

## 홈 배경 klyve 마크·진입 모션 — 2026-11-07

마름모 배경을 제거하고 `HomeBackground`에서 공유 벡터 `ic_klyve_mark`를 재사용합니다. 화면의 짧은 변의 80% 크기로 오른쪽 아래에 배치하고, 테마의 `informativePositive`를 12% 불투명도로 적용합니다. 카드 아래에 마크의 꼭짓점과 갈라진 부분이 보이도록 위치를 맞췄습니다.

모션은 **1.1초 페이드인 + 24dp 상승 + 크기 94%→100%**를 한 번 적용합니다. 픽셀 윤곽을 유지하고 카드 읽기에 집중할 수 있도록 큰 회전·스프링 반동·반복 효과 대신 작은 이동과 확대를 선택했습니다. 블러를 제거하고, `rememberSaveable`로 진입 완료 상태를 보존합니다.

```sh
source scripts/env.sh
./ganeunjung/gradlew -p ganeunjung --no-daemon --max-workers=2 \
  :app:assembleDebug :app:lintDebug :spotlessCheck :app:assembleDebugAndroidTest
```

- 빌드·Lint·Spotless 성공. **Lint 오류 0개, 경고 29개**입니다. 기존 호환성·버전 안내와 공유 브랜드 리소스의 미사용 변형 경고가 남습니다.
- Pleos 에뮬레이터에서 기존 `WelcomeThemeTest` **2개 통과**: Activity 재생성 후 환영 카드 표시와 공통 폰트·글자 크기·간격을 확인했습니다.
- Galaxy Tab SM-T725N / Android 11(API 30), Pleos Connect v2.1.0 / Android 14(API 34)에 설치했습니다. 주간·야간 화면에서 픽셀 윤곽과 중앙 갈라짐이 보이며, 카드·글자에 겹침·잘림이 없습니다.
- 두 기기의 진입 녹화에서 스플래시 이후 워터마크가 나타나고 모션이 멈추는 것을 확인했습니다. `animator_duration_scale=0`에서도 최종 위치·불투명도로 표시되고 메인 화면을 사용할 수 있습니다.
- 확인 후 두 기기의 원래 주간 테마와 애니메이션 배율 1.0을 복원했습니다. 태블릿에는 최종 APK를 실행해 두었습니다.

현재 기본 글자 배율과 앱 창 범위를 검증했습니다. 모든 폼팩터와 접근성 배율을 확인한 의미는 아닙니다. 녹화·단계별 화면·오류 로그는 `/tmp/ganeunjung-klyve-home/`에 있습니다.

![klyve 홈 배경 주간](screenshots/klyve-home-light.png)

![klyve 홈 배경 야간](screenshots/klyve-home-dark.png)

## 가는중 런처 아이콘 복원 — 2026-11-07

앱 목록의 아이콘을 기존 가는중 경로 로고(흰 경로·초록 출발점)로 복원했습니다. `res/drawable/ic_launcher.xml`과 Manifest의 아이콘 설정은 klyve 적용 전과 같습니다. 시작 화면은 klyve 배지를 사용합니다.

- `:app:assembleDebug :app:lintDebug :spotlessCheck` 성공. **Lint 오류 0개, 경고 30개**입니다. 공유 브랜드 리소스의 미사용 변형과 기존 호환성·버전 안내가 남습니다.
- Galaxy Tab SM-T725N에 갱신 설치하고, 앱 목록의 가는중 아이콘이 경로 로고로 표시되는 것을 확인했습니다.
- Pleos Connect v2.1.0 / API 34 에뮬레이터에 설치·실행해 시작 화면 이후 환영 카드가 표시되는 것을 확인했습니다. 앱 프로세스의 크래시·A2UI 오류 로그는 없었습니다.

아이콘 확인 화면과 실행 로그는 `/tmp/ganeunjung-icon-restore/`에 있습니다.

## klyve 런처·스플래시 벡터 적용 — 2026-11-07

런처 아이콘과 시작 화면을 klyve의 짙은 배지·흰 마크로 교체했습니다. `branding/klyve/export/android/res/`를 앱의 리소스 소스로 연결하므로 브랜드 벡터를 재생성하면 다음 앱 빌드에 반영됩니다. 스플래시는 중앙 안전 영역에 여백을 두고 900ms 동안 88%→100%로 확대하며, 기존 종료 콜백과 타임아웃을 유지합니다.

```sh
source scripts/env.sh
./ganeunjung/gradlew -p ganeunjung --no-daemon --max-workers=2 \
  :app:assembleDebug :app:lintDebug :spotlessCheck :app:assembleDebugAndroidTest
adb -s emulator-5554 install -r ganeunjung/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument -w \
  -e class dev.pleosws.ganeunjung.WelcomeThemeTest \
  dev.pleosws.ganeunjung.test/androidx.test.runner.AndroidJUnitRunner
```

- 빌드·Lint·Spotless 성공. **Lint 오류 0개, 경고 28개**입니다. 기존 14개에 공유 로고의 미사용 변형 11개, 288dp 스플래시 크기·v26 리소스 폴더·선택적 단색 런처 아이콘 권고가 추가됐습니다.
- 기존 `WelcomeThemeTest` **2개 통과**: 시작 화면 완료·Activity 재생성 후 환영 카드 표시와 공통 폰트·글자 크기·간격을 확인했습니다.
- Pleos Connect v2.1.0 / API 34 / arm64 / 2560×1440 / density 160 에뮬레이터에서 APK 설치와 주간·야간 시작 화면, 900ms 재생 후 메인 진입을 확인했습니다. 배지·마크 색은 두 테마에서 같습니다.
- `animator_duration_scale=0`에서도 메인으로 진행하고 앱 크래시·A2UI 오류가 없었습니다. 확인 후 원래 주간 테마와 애니메이션 배율 1.0을 복원했습니다.

실행 검증은 차량 기기의 앱 내부 스플래시 경로입니다. 일반 Android 12 이상 기기의 시스템 스플래시와 다른 기기·폼팩터는 이번에 실행하지 않았습니다. 녹화와 오류 로그는 `/tmp/ganeunjung-klyve/`에 있습니다.

![klyve 주간 스플래시](screenshots/klyve-splash-light.png)

![klyve 야간 스플래시](screenshots/klyve-splash-dark.png)

## 로깅·개발 진단·SBOM·오픈소스 고지 — 2026-11-07

Timber 5.0.1, Spotless 8.6.0 / ktlint 1.5.0, SPDX 0.12.0, OSS Licenses plugin 0.13.0 / SDK 17.5.3을 적용했습니다. 기본 debug는 제출용으로 유지하고, LeakCanary 2.14·Compose Tooling·StrictMode를 별도 `diagnostics` 빌드로 분리했습니다. 공통 디자인 모듈과 샘플 소스는 변경하지 않았습니다. 기존 앱 파일의 포맷 변경은 새 Spotless 규칙에 따른 것입니다.

```sh
source scripts/env.sh
./ganeunjung/gradlew -p ganeunjung --max-workers=2 \
  spotlessCheck :app:prepareSubmissionDebug :app:assembleDiagnostics
ANDROID_SERIAL=emulator-5554 ./ganeunjung/gradlew -p ganeunjung --max-workers=2 \
  :app:connectedDebugAndroidTest
```

- 빌드·Spotless·Lint·제출 산출물 수집 성공. **Lint 오류 0개, 경고 14개**입니다. 기존 호환성·버전 안내·백업 설정 경고와 Spotless의 새 버전 안내가 남습니다.
- Pleos Connect v2.1.0 / API 34 / arm64 에뮬레이터에서 **UI 테스트 4개 통과**: 기존 환영 카드·폰트·Activity 재생성, OFL 원문 일치·끝까지 스크롤, 실제 라이브러리 이름을 찾아 해당 고지 전문 열기를 확인했습니다.
- 기본 APK의 DEX와 Manifest에서 LeakCanary·Shark·`DiagnosticsApplication`·Compose inspection tooling이 없음을 확인했습니다. 전이 의존성 검사와 SBOM에도 진단 도구가 없습니다.
- diagnostics APK는 `.diagnostics` 앱 ID와 `DiagnosticsApplication`을 사용하며 진단 도구를 포함합니다. 설치·실행 후 Logcat의 `Runtime diagnostics are enabled`와 `LeakCanary is running and ready to detect memory leaks`를 확인했습니다.
- 임시 Gradle init script로 기본 debug에 LeakCanary를 넣은 실패 조건 검증에서 `verifySubmissionDependencies`가 의도대로 실패했습니다. 저장소 의존성 설정은 변경하지 않았습니다.
- OSS 플러그인의 기본 debug placeholder를 실제 런타임 아티팩트 입력으로 교체했습니다. 기본 debug는 **라이브러리 고지 141개**, SBOM은 **구성품 128개**입니다. 고지 offset·length가 실제 본문 범위 안에 있고 placeholder가 없음을 검사했습니다.
- APK의 OFL이 공유 모듈 원문과 바이트 단위로 같고, `outputs/submission/debug/`의 APK·SBOM이 원래 생성 파일과 같은 것을 확인했습니다. 해당 폴더에는 고지 목록·본문과 OFL도 수집합니다.
- 주간 라이브러리 목록과 야간 폰트 고지 화면에서 잘림·겹침 없이 표시됩니다. 확인 후 에뮬레이터를 기존 주간 설정과 기본 앱으로 복원했습니다. 차량 상태는 변경하지 않았습니다.

실행 검증은 현재 Pleos 앱 창과 기본 글자 배율에 한정합니다. release 실행·실차·모든 폼팩터·실제 메모리 누수 재현은 이번 범위에 포함하지 않습니다. SBOM의 공급자·공통 모듈 버전 등 미정 메타데이터는 `NOASSERTION`입니다. Gradle launcher는 JDK 17, 실제 daemon은 로컬 JDK 25를 사용했고 바이트코드 타깃은 17입니다. 로그·APK 구성 검사·UI 원본 화면은 `/tmp/ganeunjung-tooling/`에 보관했습니다.

![주간 오픈소스 목록](screenshots/oss-licenses-light.png)

![야간 폰트 고지](screenshots/font-license-dark.png)

## 스플래시 화면 — 2026-11-07

Gallery·Androidify의 시스템 스플래시/앱 내부 벡터 재생 구조를 참고해 가는중 전용 시작 화면을 추가했습니다. `core-splashscreen` 1.2.0, `Theme.Ganeunjung.Starting`, 경로를 그리고 출발점을 표시하는 900ms 벡터를 사용합니다. 코드와 리소스는 앱의 `startup/`과 `res/`에 두며 샘플 프로젝트에 의존하지 않습니다.

- 일반 Android 12 이상은 시스템 재생 후 180ms 페이드로 종료합니다. 시스템 재생이 시작되면 그 아래 앱 재생을 끝내 반복을 피합니다. 종료 리스너가 생략되면 1.5초 후 앱 화면으로 진행합니다.
- Android 9~11과 차량 기기는 `AppSplashScreen`에서 같은 벡터를 직접 재생합니다. 차량 런처의 시작 창 표시 여부에 의존하지 않습니다. 완료 콜백과 2초 타임아웃을 사용하고 화면 해제 시 콜백과 애니메이션을 정리합니다.
- `StartupViewModel`로 화면 재생성과 새 프로세스의 태스크 복원을 구분합니다. 화면 회전에는 반복하지 않고, 프로세스를 종료했다 다시 실행하면 스플래시를 재생합니다.
- 스플래시가 끝난 뒤 메인을 조립하므로 기존 하늘색 배경 진입 효과가 이어집니다. 시스템 애니메이션이 꺼져 있으면 앱 스플래시를 생략합니다. 주간·야간 배경은 앱 테마와 같습니다.

```sh
source scripts/env.sh
ANDROID_SERIAL=emulator-5554 ./ganeunjung/gradlew -p ganeunjung --no-daemon --max-workers=2 \
  :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest
```

- **BUILD SUCCESSFUL**. Lint 오류 0개, 기존 경고 13개입니다.
- Pleos 에뮬레이터 UI 테스트 **2개 통과**: 기존 A2UI 표시·폰트·간격 검증과 Activity 재생성 후 메인 표시를 확인했습니다.
- Galaxy Tab SM-T725N / Android 11(API 30), Pleos Connect v2.1.0 / Android 14(API 34)에서 최종 APK를 설치했습니다. 강제 종료 후 주간·야간 실행 녹화에서 경로 애니메이션과 메인 배경 효과가 순서대로 보이는 것을 확인했습니다.
- 두 기기 모두 `animator_duration_scale=0`에서 메인으로 진행하며 앱 크래시와 A2UI 오류 로그가 없었습니다. 검증 후 주간·기본 애니메이션 배율 1.0으로 두고 최종 APK를 실행했습니다.

실행 검증은 앱 내부 재생 경로입니다. 일반 Android 12 이상 기기의 네이티브 스플래시 재생과 API 28~29는 이번 실행 범위에 포함하지 않았습니다. 로그·녹화·원본 화면은 `/tmp/ganeunjung-splash/`에 보관했습니다.

![주간 스플래시](screenshots/splash-light.png)

![야간 스플래시](screenshots/splash-dark.png)

## 메인 배경 진입 애니메이션 — 2026-11-07

메인 화면의 카드 뒤에 둥근 마름모 벡터 배경을 추가했습니다. `ui/home/HomeBackground.kt`에서 진입 시 2초 동안 회전 40°→0°, 크기 40%→100%, 투명도 0→100%를 적용하고 멈춥니다. 공통 테마의 파란색(`informativePositive`)을 12% 불투명도로 사용하며 35dp 블러를 적용합니다.

배경은 스크롤 콘텐츠와 분리하고 창의 짧은 변을 기준으로 크기를 계산합니다. 벡터와 화면 조립은 앱에 두며, 샘플 프로젝트 의존성과 공통 디자인 모듈 변경은 없습니다. 장식 이미지는 접근성 읽기 대상에서 제외했습니다.

```sh
source scripts/env.sh
ANDROID_SERIAL=emulator-5554 ./ganeunjung/gradlew -p ganeunjung --no-daemon --max-workers=2 \
  :app:assembleDebug :app:lintDebug :app:connectedDebugAndroidTest
```

- **BUILD SUCCESSFUL**. 기존 메인 화면 UI 테스트 1개 통과: A2UI 카드 표시, 공통 폰트·글자 크기·제목 간격을 확인했습니다.
- Lint 오류 0개, 기존 경고 13개입니다.
- Pleos Connect v2.1.0 / API 34 / 2560×1440 / density 160에서 설치·실행했습니다. 앱 창 1682×1210에서 주간·야간 배경과 카드·글자의 표시를 확인했습니다.
- 진입 녹화에서 회전·확대·등장 후 배경이 멈추는 것을 확인했습니다. 테마 확인 후 에뮬레이터는 원래 주간 설정으로 복원했습니다.

다른 창 크기와 API 28~30의 블러 대체 표시는 이번 실행 검증 범위에 포함하지 않았습니다. 빌드 로그·진입 녹화·원본 화면은 `/tmp/ganeunjung-home-background/`에 보관했습니다.

![주간 메인 배경](screenshots/home-background-light.png)

![야간 메인 배경](screenshots/home-background-dark.png)

## 공통 라이브러리 통합 — 2026-11-07

`pleos/designsystem` 통합 후 가는중의 debug 빌드·Lint, 공통 색상 단위 테스트 5개와 Pleos 에뮬레이터 UI 테스트 1개가 통과했습니다. Lint 오류는 0개이며 앱 경고 13개, 공통 모듈 경고 0개입니다. 디자인 샘플도 같은 소스로 빌드·검증했습니다. 명령과 두 소비자의 결과, 실제 실행·폰트 번들 확인은 [공통 모듈 검증 기록](../../pleos/designsystem/docs/verification.md)을 봅니다.

## 화면용 글자·간격 공통화 — 2026-11-07

디자인 카탈로그에서 Pleos 설정 앱과 비교해 보완한 글자·행간과 문단 간격을 `core:designsystem`의 `PleosPresentation.kt`로 옮겼습니다.

- 공개 API: `PleosTextStyles.heading/section/body/supporting/caption/code`, `PleosSpacing.heading/paragraph/panel/section`. 크기와 사용 예는 [모듈 안내](../../pleos/designsystem/README.md#화면용-글자와-간격)에 있습니다.
- 가는중의 화면 제목·설명, 큰 구역 사이 간격, 카드 안쪽 여백과 오류 대체 화면에 연결했습니다. 기존 A2UI 카드의 내부 Text/Column 스타일·간격은 SDK 기본 구현을 유지합니다.
- 라이브러리 AAR의 `classes.jar`에 두 공개 API 클래스가 포함된 것을 확인했습니다. 카탈로그 전용 메뉴 폭과 반응형 분기점, Vehicle·A2UI 의존성은 공통 모듈에 추가하지 않았습니다.

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew --no-daemon --max-workers=2 \
  :app:assembleDebug :app:lintDebug \
  :core:designsystem:assembleDebug :core:designsystem:testDebugUnitTest \
  :core:designsystem:lintDebug :app:connectedDebugAndroidTest
```

- **BUILD SUCCESSFUL**. 공통 테마 단위 테스트 **5개**, 실제 앱 UI 테스트 **1개** 통과.
- UI 테스트에서 A2UI 카드 표시·Asta Sans 상속을 확인하고, 화면 제목과 설명의 실제 TextLayoutResult 및 제목–설명 사이 간격을 검증했습니다.
- Lint 오류 0. 앱 경고 13개와 공통 모듈 경고 0개로 이전 결과와 같습니다.
- Pleos Connect v2.1.0 / API 34 / 2560×1440 / density 160 에뮬레이터에 최종 APK를 설치·실행했습니다. 실제 화면의 제목·설명과 기존 카드에 겹침·잘림이 없음을 확인했습니다. 다른 창 크기와 글꼴 배율은 이번 검증 범위에 포함하지 않았습니다.

로그·UI 계층·원본 화면: `/tmp/pleos-shared-presentation-20261107/`.

![공통 글자와 간격을 적용한 가는중 화면](screenshots/shared-presentation-home.png)

## 공통 Expressive 테마 적용 — 2026-11-06

검증한 Pleos 디자인 샘플의 테마 기반을 앱 내부 `core:designsystem`으로 옮겼습니다. 샘플과 패키지·R 참조를 제외한 테마 소스가 같으며, `sample/` 빌드 참조는 없습니다. 앱의 `GaneunjungTheme`이 공통 `PleosTheme`을 감쌉니다.

- 원본 팔레트·Material 역할·콘텐츠 대비·고정 색상 역할·기본/강조 Asta Sans·모서리·standard 모션을 공유합니다.
- 기존 A2UI 환영 카드의 메시지와 액션 범위를 유지했습니다. 새 컴포넌트·카드·차량 제어·주행 제한 연동은 이번 적용 범위에 포함하지 않습니다.
- 앱에 있던 동일한 Asta Sans와 OFL 원문을 공통 모듈로 옮겼습니다. APK에서 폰트·라이선스가 각각 한 번 포함되고 원본 폰트 SHA-256이 같은 것을 확인했습니다.
- Material 3 1.5.0-rc01 / Compose BOM 2026.09.00 / Core 1.19.1을 사용합니다. A2UI 1.0.0-alpha01의 최소 의존성에 따라 UI·Foundation·Runtime·Animation·Tooling은 1.13.0-alpha03을 선택합니다. RC·알파 사용과 최신 버전 알림을 안정 버전 적용 완료로 해석하지 않습니다.
- Vehicle 2.3.2 / NaviHelper 3.0.5 / FusedLocation 1.1.3, Gradle 9.8.0 / AGP 9.4.1 / Kotlin Compose plugin 2.4.20 / JDK·JVM 17, compileSdk 37.1 / targetSdk 35 / minSdk 28을 유지합니다.

### 검증

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew --no-daemon --max-workers=2 \
  :app:assembleDebug :app:connectedDebugAndroidTest :app:lintDebug \
  :core:designsystem:assembleDebug :core:designsystem:testDebugUnitTest :core:designsystem:lintDebug
```

- 최종 전체 작업 **BUILD SUCCESSFUL**.
- 공통 테마 단위 테스트 **5개 통과**: 주간·야간 색상 대비와 고정 색상 역할을 검증했습니다.
- 실제 앱 UI 테스트 **1개 통과**: A2UI 렌더링 경로에서 환영 카드가 표시되고, 제목의 실제 TextLayoutResult가 공통 Asta Sans와 차량용 글자 크기를 상속하는 것을 확인했습니다.
- Lint 오류 0. 앱 경고 13개는 target/속성 호환성·유지한 빌드 도구 및 A2UI/Compose 버전 안내·기존 백업 설정입니다. 공통 모듈 경고는 0입니다.
- Pleos Connect v2.1.0 / API 34 (`emulator-5554`)에서 debug APK 설치·실행과 실제 화면을 확인했습니다. 확인한 앱 창에서 겹침·잘림이 없습니다. 차량 상태는 변경하지 않았습니다.
- A2UI 렌더링 테스트와 별도 실행에서 오류가 없었으며, 실제 콘텐츠가 기본 Compose 대체 화면이 아닌 A2UI 경로로 표시되는 것을 검사했습니다.

검증은 현재 기본 글꼴 배율·앱 창 범위입니다. 모든 창 크기·접근성 배율·실차·전체 A2UI 컴포넌트·주행 중 동작을 검증한 의미는 아닙니다. 로그·의존성 보고서·화면은 `/tmp/pleos-alignment-20261106/ganeunjung-*`에 있습니다.

APK: `app/build/outputs/apk/debug/app-debug.apk`. 공통 모듈 AAR: `core/designsystem/build/outputs/aar/designsystem-debug.aar`.

![Pleos 에뮬레이터 실행 화면](screenshots/expressive-home.png)


## 차량·음성 공통 모듈 연결 — 2026-11-07

`pleos/vehicle`, `pleos/tts`, `pleos/stt`를 추가하고 길동이앱과 네 샘플이 공통 소스를 사용하도록 연결했습니다. 차량 모듈은 AAOS 차속·기어·주행 가능 거리·UX 제한과 Vehicle SDK 잔량을 구분합니다. 실제 수신값과 조회 불가를 분리하고, 차량 상태가 확인된 정차 때만 전체 카드를 표시합니다. 예시 차량 수치를 제거했습니다.

- 기본 debug `:app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest`, Spotless 통과. Lint 오류 0개, 경고 37개와 참고 1개가 남습니다.
- 차량 화면 정책 단위 테스트 **4개 통과**: P/0·플랫폼 제한, 전진·후진·미세한 이동, D/0·R/0, 오래된 값·권한 부족·오류·NaN을 확인했습니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a / 사용자 10의 기본 계측에서 **16개 통과, 직접 STT 시험 4개 보류**. 원본 JUnit 표시는 총 20개입니다. 기존 홈·소개·폰트·OSS 고지·Gleo Intent 동작과 실제 SDK 차량 수신, TTS 완료·중지 후 재생을 확인했습니다.
- 네 샘플의 `assembleDebug`, `lintDebug` 통과. STT·TTS 샘플은 AGP 내장 Kotlin을 사용하는 Gradle 9.8.0 / AGP 9.4.1로 정렬했고, 최소 Vehicle 샘플은 공통 모듈 소비에 필요한 compileSdk 35를 적용했습니다.
- 홈의 **차량 정보 읽기**를 실제로 눌러 `읽고 있어요` → `읽기를 마쳤어요`를 확인했습니다. 화면 복귀 시 자동 재생하지 않습니다. 물리 스피커의 청취를 검증한 결과는 아닙니다.

Virtual Console에서 잔량 62%, 주행 가능 거리 286000m를 발행하고 실제 SDK·AAOS 콜백과 앱 화면을 **8회 확인**했습니다.

| 입력 | 실제 선택 기어 | 실제 차속 | 앱 화면 |
|---|---|---|---|
| P / 0km/h | PARK | 0m/s | 실제 차량 정보와 예시 카드 표시 |
| D / 0km/h | DRIVE | 0m/s | 신호 대기, 전체 카드 숨김 |
| D / 40km/h | DRIVE | 약 11.11m/s | 주행 중, 전체 카드 숨김 |
| R / 0km/h | REVERSE | 0m/s | 제한 화면, 전체 카드 숨김 |

테스트마다 잔량 62%와 주행 가능 거리 286000m도 콜백에서 확인했습니다. 종료 후 P·0km/h, 원래 잔량 100%와 주행 가능 거리 0m로 복원했습니다. 검증 도구는 이전 화면 작업을 정리한 뒤 계측을 시작해, 후진 전환 시 시스템 작업 제거와 시험 시작이 겹치지 않게 합니다. Cold boot 직후 콘솔에 기어가 아직 기록되지 않은 경우에는 P로 마칩니다.

소개·폰트 고지 페이지의 복원 상태는 차량 SDK 재연결 중에도 보존하되, 차량 상태가 확인되기 전에는 화면에 노출하지 않도록 보완했습니다. 실제 이동이 확인되면 팝업을 닫습니다.

직접 STT 마이크 주입에서는 에뮬레이터 프로세스의 `my_microphone_avail()` native 종료를 확인했습니다. 사용자 요청으로 **직접 STT → Jev → 카드 닫기 전체 검증을 보류**했으며 통과로 기록하지 않습니다. 기기 마이크·Gleo 입력이나 앱 기능 기본값을 끄는 변경은 적용하지 않았습니다. 이번 Gleo 검증은 기존 Intent·맥락·Callback 수신 테스트이며 Gleo 발화 인식 자체를 다시 검증한 것은 아닙니다. 상세 환경과 재현 기록은 [보류 기록](../../docs/research/pleos-emulator-stt-injection-crash.md)을 봅니다.

Jev 로컬 중계의 세 명령 Choice 응답은 별도 확인했습니다. 키는 git에서 제외된 서버 파일에만 저장했고, 변경 소스와 APK에 포함되지 않은 것을 검사했습니다. 운영 서버는 배포하지 않았습니다. 기본 debug에는 중계 URL이 없으며, 선택적으로 설정하는 방법은 [중계 안내](../../tools/jev-relay/README.md)에 있습니다.

원본 계측 로그, 콘솔 전후 상태, TTS 버튼 결과와 화면은 git에서 제외된 `logs/sdk-integration-20261107/`에 있습니다. 반복 실행은 [개발 환경 안내](../../docs/setup.md#길동이앱-차량음성-연동-검증)를 봅니다.

![정차 중 실제 차량 정보와 예시 카드](screenshots/sdk-parked.png)

![40km/h에서 상태 줄과 제한 화면](screenshots/sdk-moving.png)

## A2UI 공통 라이브러리 연결 — 2026-11-08

`pleos/a2ui`를 추가하고 길동이앱과 컴포넌트 카탈로그가 AndroidX **1.0.0-alpha02**, JSON **v0.9.1**을 사용하도록 연결했습니다. 사용되지 않던 환영 카드 코드는 제거했습니다. 앱 전용 `GildongiRecommendation`이 기존 추천 미리보기의 외형을 유지하며, 앱이 조립한 지역화 데이터·현재 카드 ID·저장 상태와 A2UI 저장/다음 이벤트를 연결합니다. [ADR 0010](../../docs/adr/0010-pleos-a2ui-rendering.md)에 소유 범위와 계약을 기록했습니다.

### 빌드와 버전

```sh
./gildongi-app/gradlew -p gildongi-app \
  :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest \
  :app:testDebugUnitTest :pleos:designsystem:testDebugUnitTest \
  :pleos:a2ui:assembleDebug :pleos:a2ui:lintDebug :spotlessCheck
```

- 앱·테스트 APK와 공통 AAR 빌드, 앱·공통 A2UI Lint, Spotless **통과**. 앱 Lint 오류 0개·경고 51개, 공통 A2UI 오류·경고 0개입니다. 앱 경고는 리소스·targetSdk·의존성 갱신 등으로 구분하며 무경고 빌드로 표시하지 않습니다.
- 차량 표시 정책 단위 테스트 **4개**, 공통 색상 단위 테스트 **5개 통과**.
- 두 소비자의 실제 runtime 의존성에서 A2UI Runtime·UI·Model·Engine·Material3 A2UI는 alpha02, Compose Runtime·UI·Foundation·Animation은 1.13.0-alpha03, Material 3는 1.5.0-rc01임을 확인했습니다. AGP 9.4.1 / Gradle 9.8.0 / JDK 17 / Kotlin Compose 플러그인 2.4.20 / compileSdk 37.1 / minSdk 28 / targetSdk 35를 유지합니다.

### Pleos 실행

환경: **Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10**.

- `HomeScreenTest`, `JourneyContextIntegrationTest`, `OpenSourceNoticesTest`: **14개 통과, 직접 음성 주입 시험 1개 건너뜀, 실패 0개**. JUnit 출력은 `OK (15 tests)`이며 통과 수와 건너뜀을 구분했습니다.
- 실제 A2UI Surface 표시, 저장/해제·다음 선택, 628×855dp Compose 제약 창에서 스크롤과 조작, Activity 재생성과 소개 팝업 복귀 후 선택·저장 상태 복원을 확인했습니다.
- Gleo 문장의 제목·추천 맥락 반영, Callback·잘못된 입력 보존·revision·재생성 동작을 재확인했습니다. Gleo 맥락이 있으면 추천 미리보기 Surface를 만들지 않고 기존 수신 화면을 유지합니다. Gleo 음성 발화 자체나 추천 생성은 이번에 시험하지 않았습니다.
- 기존 `scripts/verify-gildongi-sdk.py`로 Vehicle 신호 계측 **4회**, 앱 화면 **4회 통과**. P/0km/h에서 카드 표시, D/0 신호 대기·D/40km/h 주행·R/0에서 카드와 저장/다음 동작 숨김을 확인했습니다. 기어·차속·잔량·주행 가능 거리를 실제 SDK 콜백과 대조했습니다.
- 콘솔 입력은 종료 후 원래 P·0km/h·잔량 100%·주행 가능 거리 0m로 복원했습니다. 직접 STT 오디오 주입은 기존 보류 결정을 유지했습니다. x86_64·실차 검증 결과가 아닙니다.

카탈로그의 공통 렌더러·네이티브 컴포넌트 회귀 **15개**까지 포함하면 이번 통합에서 계측 **33회 통과**, 음성 주입 1개 건너뜀입니다. 카탈로그 상세는 [별도 검증 기록](../../sample/pleos-compose-design-sample/docs/verification.md#a2ui-공통-렌더러와-카탈로그--2026-11-08)을 봅니다.

로그·콘솔 전후 상태·실제 해석된 의존성·APK SHA-256은 git 제외 `logs/a2ui-verification/`에 보관합니다. 앱 APK는 `app/build/outputs/apk/debug/app-debug.apk`, 공통 AAR는 `build/pleos/a2ui/outputs/aar/a2ui-debug.aar`입니다.

![A2UI로 표시하는 앱 전용 추천 미리보기와 저장·다음 선택](screenshots/a2ui-home.png)

## 직접 STT 제거·Gleo 음성 진입 유지 — 2026-11-08

사용자 요청에 따라 앱의 직접 STT와 STT → Jev 명령 경로를 제거했습니다. `pleos:stt`의 프로젝트 포함·의존성, 인식기·상태·버튼·문구, Jev 음성 중계 클라이언트·URL 설정·debug loopback HTTP 예외를 제거했습니다. 음성 명령에서만 사용하던 카드 닫기 상태·이벤트, 직접 STT 계측 시험 4개와 전용 마이크 주입 스크립트도 제거했습니다. `pleos/stt`와 STT 샘플·Jev 중계 도구는 앱과 연결하지 않은 검토용으로 남깁니다([ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)).

### 빌드·APK

```sh
./gildongi-app/gradlew -p gildongi-app \
  :app:assembleDebug :app:lintDebug :app:testDebugUnitTest \
  :app:assembleDebugAndroidTest :spotlessCheck
./gildongi-app/gradlew -p gildongi-app :app:prepareSubmissionDebug
```

- 앱·테스트 APK, Lint·Spotless·제출 산출물 생성 **통과**. 앱 Lint는 오류 **0개**, 경고 **50개**입니다.
- 차량 표시 정책 단위 테스트 **4개 통과**, 실패·건너뜀 0개입니다.
- `debugRuntimeClasspath`에 `SpeechToText` 의존성이 없음을 확인했습니다. APK DEX에도 공통 STT·Pleos STT SDK·앱 Jev 음성 클라이언트 클래스와 `JEV_RELAY_URL`이 없습니다.
- APK 매니페스트에 `pleos.car.permission.STT_SERVICE`·`android.permission.RECORD_AUDIO`가 없습니다. TTS 서비스 권한과 `PleosSpeechPlayer`, Gleo 통신 클래스·debug Schema는 유지됩니다.
- 기본 APK와 `outputs/submission/debug/`의 APK·SPDX SBOM을 갱신했습니다.

### Pleos 실행

환경: **Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10**. 앱·테스트 APK를 설치하고 정차·차속 콘솔 세션을 유지해 실행했습니다.

- `HomeScreenTest` 5개, `JourneyContextIntegrationTest` 5개, `OpenSourceNoticesTest` 4개, `SdkIntegrationTest` 2개: **16개 통과**, 실패·건너뜀 **0개**.
- 정차 화면의 **차량 정보 읽기** 유지와 직접 **음성 명령** 버튼 제거, 추천 미리보기의 A2UI 저장·다음·화면 복원·좁은 창 스크롤을 확인했습니다.
- Gleo 최초·추가 Intent, Schema 계약, 제목·추천 맥락의 같은 문장, Callback, 잘못된 입력 시 이전 상태 보존, 재생성·동일 문장 재요청을 확인했습니다. 실제 Gleo 발화 인식·호출어 감지는 이번에 재시험하지 않았습니다.
- 실제 TTS 서비스의 완료·중지 후 재생과 차량 SDK 신호를 확인했습니다. 물리 스피커 청취 검증을 뜻하지 않습니다.
- `scripts/verify-gildongi-sdk.py`의 차량 신호 계측 **4회**, 화면 **4회 통과**. P/0km/h의 카드·조작 표시와 D/0·D/40km/h·R/0의 제한 화면을 확인했습니다. 종료 후 콘솔 입력은 원래 P·0km/h·잔량 100%·주행 가능 거리 0m로 복원했습니다.

현재 Gleo 기능은 `길동이 앱으로 …`의 이동 상황 전달까지입니다. 기존 STT 명령인 카드 닫기·건너뛰기·요약 읽기를 Gleo Action으로 추가한 변경은 아닙니다. 시스템 Gleo의 마이크·설정은 변경하지 않았습니다.

로그·의존성 확인·APK SHA-256·콘솔 전후 상태는 git 제외 `logs/gildongi-stt-removal-20261108/`에 있습니다. APK는 `app/build/outputs/apk/debug/app-debug.apk`입니다.

![직접 음성 명령 버튼을 제거하고 차량 정보 TTS 읽기를 유지한 정차 화면](screenshots/gleo-only-home.png)

## STT 제거 APK의 실제 Gleo 음성 진입 — 2026-11-08

사용자 요청 문장 **길동이 앱으로 안양으로 출근중**을 Gleo의 실제 음성 인식 경로에 전달해 앱 실행과 이동 상황 전달을 확인했습니다. 앱 코드·Schema를 바꾸지 않았고, 설치된 APK의 SHA-256이 앞서 직접 STT를 제거하고 빌드한 debug APK와 같은지 먼저 대조했습니다.

환경은 **Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10**입니다. macOS Yuna 한국어 합성 음성(170wpm, 약 2.151초)을 16kHz·16bit·mono WAV로 만들어 인증된 에뮬레이터 `injectAudio`에 전달했습니다. 정차 화면의 제목과 추천 맥락을 함께 확인하도록 콘솔의 P·0km/h 입력을 유지했습니다. 듣기 세션은 `cmd voiceinteraction show`로 열었으며 **글레오 호출어 감지는 제외**했습니다.

1. 길동이앱을 force-stop하고 실행 전 PID가 없음을 확인했습니다. 앱 실행 Intent나 `situationText` extra는 시험 도구에서 보내지 않았습니다.
2. Gleo SERVER 음성 인식의 최종 결과는 **길동이 앱으로 안양으로 출근 중.**입니다. 입력과 공백·문장부호를 제외한 내용이 일치했습니다.
3. Gleo가 `dev.klyves.pleos.gildongi`의 `OPEN_JOURNEY_CONTEXT`, `component=activity`를 선택하고 `{"situationText":"안양으로 출근 중"}`을 전달했습니다.
4. 앱이 새 PID `28480`으로 실행되어 MainActivity를 표시했습니다. 앱의 Callback은 `status="success"`, `contextRevision=1`, `recommendationState="context_received"`였습니다. 앱 수신 처리 구간은 2ms이며 전체 음성 처리 시간이 아닙니다.
5. Gleo의 `processAppActionResponse`에서 성공 Callback 수신을 확인하고 후속 `appAction.result` 처리도 확인했습니다.
6. 실제 화면과 UI 계층에서 **안양으로 출근 중**이 제목·추천 맥락 두 곳에 같은 값으로 표시됐습니다. 새 이동 상황에 추천이 아직 없다는 문구와 현재 위치 지도를 표시하며 목적지·경로를 자동으로 만들지 않았습니다.
7. 오디오 주입이 정상 종료됐고 호스트 마이크 입력 설정과 차량 콘솔 값을 시험 전 상태로 복원했습니다.

**실제 음성 인식 → Gleo Action 선택 → 앱 최초 실행 → 이동 상황 반영 → Gleo Callback 수신을 1회 통과**했습니다. 합성 음성 한 문장의 조용한 조건이며 실제 사람의 물리 마이크 발화, 호출어 감지, 주행 소음·반복 인식률 시험은 아닙니다. 앱의 직접 STT를 다시 추가하거나 사용하지 않았습니다.

원본 음원·실행 스크립트·Gleo/App 로그·구조화 결과·UI 계층·콘솔 전후 상태·APK 식별 값은 git 제외 `logs/gildongi-gleo-voice-20261108/`에 있습니다. 핵심 결과는 `result.json`, 통과 항목은 `checks.json`, APK 일치는 `build-identity.json`에 기록했습니다.

![직접 STT를 제거한 APK를 Gleo 음성으로 실행하고 이동 상황을 전달한 화면](screenshots/gleo-only-live-voice-entry.png)
