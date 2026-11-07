# gildongi-app — 길동이앱 Android 프로젝트

앱 표시명은 한국어 `길동이앱`, 영어 `Gildongi App`이며, Gleo 호출 이름은 `길동이`입니다. 클래스·함수 접두사는 `Gildongi`, 패키지는 `dev.klyves.pleos.gildongi`, 프로젝트·폴더명은 `gildongi-app`으로 맞춥니다.

저장소 전체를 체크아웃한 뒤 Android Studio에서 이 폴더를 엽니다. 프로젝트 이름은 `gildongi-app`, 앱 모듈은 `app`, 공통 디자인 모듈은 `pleos:designsystem`, 앱 ID는 `dev.klyves.pleos.gildongi`입니다. 공통 모듈은 저장소 루트의 `pleos/designsystem/`에 있으며, 디자인 샘플도 같은 소스를 사용합니다. 시작 화면과 홈 배경의 klyve 벡터는 `branding/klyve/export/android/res/`를 리소스 소스로 참조합니다. 길동이앱은 샘플 앱·실험 코드에 직접 의존하지 않습니다.

## 빌드·실행

JDK 17, Android SDK Platform 37.1, Build Tools 36.0.0이 필요합니다. Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 조합이며 AGP의 내장 Kotlin을 사용합니다. `org.jetbrains.kotlin.android` 플러그인은 별도로 추가하지 않습니다.

Android Studio가 SDK 경로를 설정하게 하거나, git에서 제외된 `local.properties`에 다음처럼 자신의 SDK 경로를 적습니다.

```properties
# macOS 예시. Linux 기본 경로는 /home/<사용자>/Android/Sdk입니다.
sdk.dir=/Users/<사용자>/Library/Android/sdk
```

이 폴더에서 실행합니다.

```sh
./gradlew :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.klyves.pleos.gildongi/.MainActivity
```

실행 대상은 Pleos Connect v2.1.0(API 34) 에뮬레이터입니다. `compileSdk 37.1`은 A2UI의 빌드 요구사항이며, `minSdk 28`과 `targetSdk 35`는 별도로 유지합니다. APK에 ABI 필터를 두지 않습니다. Kakao 지도·안내 실행 검증은 arm64 Pleos 에뮬레이터에서 수행하며 x86_64는 별도 검증 대상입니다.

디자인 기반은 길동이앱과 디자인 카탈로그가 공유하는 `pleos:designsystem`입니다. Compose BOM 2026.09.00과 Material 3 1.5.0-rc01을 사용하며, `MaterialExpressiveTheme`에 원본 팔레트·대비 보정·Asta Sans·모서리·standard 모션을 연결합니다. Material 3 RC는 안정 버전과 구분합니다.

카탈로그에서 확대한 화면용 글자·행간과 문단 간격도 공통 모듈의 `PleosTextStyles`·`PleosSpacing`으로 제공합니다. 앱 제목·설명과 오류 대체 화면에서 사용하며, 역할별 크기와 사용 예는 [모듈 안내](../pleos/designsystem/README.md#화면용-글자와-간격)를 봅니다.

A2UI는 공통 `pleos:a2ui`를 통해 AndroidX 1.0.0-alpha02와 프로토콜 v0.9.1을 사용합니다. Compose UI·Foundation·Runtime·Animation은 BOM 기본값보다 높은 1.13.0-alpha03이 선택되며 개발 진단용 Tooling과 UI 테스트도 같은 버전입니다. 공통 카탈로그·렌더링 수명은 [A2UI 모듈](../pleos/a2ui/README.md)이 관리합니다. 추천 미리보기는 앱의 `GildongiRecommendation` 컴포넌트에 지역화한 데이터와 저장/다음 이벤트를 연결합니다. 선택·저장 상태는 기존 ViewModel에 유지하고, Gleo 추천 맥락과 차량 제한은 그대로 적용합니다([ADR 0010](../docs/adr/0010-pleos-a2ui-rendering.md)).

빌드·테스트·이름 변경과 실제 Gleo 음성 진입 결과는 [검증 기록](docs/verification.md)을 봅니다.

## Gleo 이동 상황 진입

앱 표시명은 `길동이앱` / `Gildongi App`, Gleo Schema의 `invokeWord`는 `길동이`, 앱 패키지는 `dev.klyves.pleos.gildongi`입니다. 제출용 debug APK의 `assets/schema.json`은 `app/src/debug/assets/schema.json`에서 포함합니다. diagnostics는 같은 호출 이름으로 중복 등록하지 않습니다.

`OPEN_JOURNEY_CONTEXT` Activity Action의 필수 문자열 `situationText`를 제목과 추천 맥락에 함께 전달합니다. 예: `안양으로 출근중`, `강릉으로 가는중`. 새 입력에서는 기존 미리보기의 강릉 지도·도착 시간·추천 카드를 실제 정보로 표시하지 않습니다. 현재 구현은 맥락 전달까지이며 추천 생성·목적지 추출·경로 변경은 하지 않습니다.

```sh
adb -s emulator-5554 shell 'am start --user current -a dev.klyves.pleos.gildongi.OPEN_JOURNEY_CONTEXT -p dev.klyves.pleos.gildongi --es situationText "안양으로 출근중"'
```

이 명령은 앱 수신부를 검증합니다. 실제 Gleo 발화 해석과 Callback 수락을 검증하지는 않습니다. Gleo에서는 `길동이 앱으로 안양으로 출근중`처럼 호출 이름 `길동이`와 이동 상황을 함께 말합니다. 동작·오류·복원 정책은 [ADR 0007](../docs/adr/0007-gleo-journey-context-entry.md)을 봅니다.

Intent 해석과 Callback은 샘플과 공유하는 `pleos:gleo`를 사용하며, 길동이앱이 샘플 앱에 의존하지 않습니다.

## 로깅·코드 스타일·개발 진단

`GildongiApplication`이 Timber를 초기화합니다. debug와 diagnostics는 Logcat의 `DebugTree`, release는 WARN 이상만 기록하는 Tree를 사용합니다. release에서는 예외 원문·스택을 기록하지 않으며 원격 오류 수집 서비스는 연결하지 않습니다. 차량·위치·경로와 A2UI 원문 대신 고정된 이벤트 설명을 기록하고, 기존 SDK·카드 태그를 유지합니다.

기본 debug는 심사용 빌드입니다. LeakCanary·Compose 검사 도구는 별도 `diagnostics` 빌드에만 들어가며, StrictMode 설치 코드도 해당 소스에만 있습니다. 기본 debug 빌드의 `verifySubmissionDependencies`가 전이 의존성까지 검사해 개발 진단 도구가 포함되면 실패합니다.

| 빌드 | 앱 ID | 진단 도구 | APK |
|---|---|---|---|
| debug | `dev.klyves.pleos.gildongi` | 없음 | `app/build/outputs/apk/debug/app-debug.apk` |
| diagnostics | `dev.klyves.pleos.gildongi.diagnostics` | LeakCanary·StrictMode·Compose Tooling | `app/build/outputs/apk/diagnostics/app-diagnostics.apk` |

로컬 메모리·스레드 진단이 필요할 때만 실행합니다. 두 앱은 함께 설치할 수 있습니다.

```sh
./gradlew :app:assembleDiagnostics
adb -s emulator-5554 install -r app/build/outputs/apk/diagnostics/app-diagnostics.apk
adb -s emulator-5554 shell am start -n dev.klyves.pleos.gildongi.diagnostics/dev.klyves.pleos.gildongi.MainActivity
```

진단 앱은 `길동이앱 진단`이라는 이름으로 표시합니다. LeakCanary는 자동 누수 탐지를 사용하고 StrictMode는 thread·VM 위반을 Logcat에 기록합니다. 심사에는 기본 debug를 사용합니다.

Spotless와 ktlint는 이 프로젝트의 `.editorconfig`를 읽어 앱의 Kotlin과 루트·앱 Gradle Kotlin DSL을 검사합니다. 생성 코드·빌드 산출물·`sample/`·외부 공유 `pleos/` 소스는 포맷 대상에 포함하지 않습니다. 저작권 헤더를 자동 삽입하지 않습니다.

```sh
./gradlew spotlessApply  # 로컬 포맷 수정
./gradlew spotlessCheck # 포맷 검사
```

## SBOM·오픈소스 고지·심사용 산출물

홈 오른쪽 위 소개 버튼 → `오픈소스 라이선스`에서 라이브러리 라이선스 목록과 Asta Sans 폰트의 OFL 원문을 열 수 있습니다. OSS Licenses 플러그인이 의존성 POM·라이브러리에 내장된 고지를 APK에 생성하고, Google OSS v2 화면에 공통 Pleos 주간·야간 색상과 글꼴을 적용합니다. 직접 포함한 폰트의 원문은 공유 디자인 모듈의 `assets/licenses/AstaSans-OFL.txt`를 읽습니다. 새 자산을 직접 포함하면 해당 고지도 함께 관리해야 합니다.

AGP는 debuggable 빌드에 OSS 플러그인이 요구하는 의존성 보고서를 생성하지 않습니다. 그대로 사용하면 실제 고지 대신 `Debug License Info` 안내문만 들어가므로, debug·diagnostics의 실제 런타임 외부 아티팩트 목록을 별도 JSON으로 생성해 OSS 추출 작업에 연결합니다. `verifySubmissionNotices`가 기본 debug 빌드에서 안내문 대체 여부와 각 고지의 본문 범위를 검사합니다.

SPDX 플러그인은 `debugRuntimeClasspath`를 대상으로 SBOM을 생성합니다. `:app:spdxSbomForDebug` 결과는 `app/build/spdx/debug.spdx.json`입니다. SBOM은 의존성 구성 명세이며 취약점 검사나 라이선스 적합성 판정 결과는 아닙니다. 아직 정해지지 않은 공급자·공통 모듈 버전 등의 메타데이터는 `NOASSERTION`으로 남습니다.

```sh
# 포맷·Lint·진단 의존성 검사, 기본 APK와 SBOM 생성·수집
./gradlew :app:prepareSubmissionDebug
```

결과는 `app/build/outputs/submission/debug/`에 모입니다.

- `app-debug.apk`: 기본 debug APK
- `debug.spdx.json`: 같은 debug 런타임의 SPDX SBOM
- `licenses/AstaSans-OFL.txt`: 직접 포함한 폰트 고지
- `licenses/third_party_license_metadata`, `licenses/third_party_licenses`: APK에 포함한 라이브러리 고지 목록·본문

기존 APK 경로 `app/build/outputs/apk/debug/app-debug.apk`도 유지합니다. SBOM은 현재 제출 대상인 debug만 정의하며 release 배포 시 해당 대상을 추가합니다. 현재 Gradle launcher는 JDK 17을 사용하고, `gradle/gradle-daemon-jvm.properties`는 daemon JDK 25를 선택합니다. Java·Kotlin 바이트코드 타깃은 17입니다.

## 언어 리소스

- `app/src/main/res/values/strings.xml`: 영어와 지원하지 않는 언어의 기본 문구
- `app/src/main/res/values-ko/strings.xml`: 한국어 문구
- 각 언어의 `home_strings.xml`: 홈 미리보기의 경로·추천 문구
- `app/src/main/res/xml/locales_config.xml`: 지원 언어 `ko`, `en` 선언

시스템 언어에 따라 앱 이름과 시작 화면·홈·소개 문구를 표시합니다. Android 13 이상에서는 시스템의 앱 언어 설정에서도 한국어·영어를 선택할 수 있습니다. 홈의 추천 선택·저장 상태는 화면별 ViewModel과 SavedStateHandle로 유지합니다.

## 스플래시 화면

`core-splashscreen` 1.2.0으로 시작 테마와 앱 테마를 연결합니다. 시작 테마의 아이콘은 투명 리소스이며 주간·야간 배경색만 표시합니다. 첫 앱 화면을 그릴 준비가 되면 시작 창을 별도 아이콘 애니메이션 대기나 페이드 없이 제거합니다. Android 버전과 차량 런처에 관계없이 `startup/AppSplashScreen`이 마크와 `KLYVE` 글자를 함께 표시하는 유일한 브랜드 화면입니다. 시스템 시작 창의 종료 콜백이 생략되는 차량 런처에서도 앱 로고 재생과 Home 진입이 멈추지 않도록, 종료 콜백을 기다리는 상태를 두지 않습니다. 로고는 900ms 동안 88%→100%로 확대하며 2초 타임아웃으로 시작 화면이 계속 남는 것을 막습니다. 앱 준비 전 같은 색 배경이 잠깐 보일 수 있습니다.

런처는 `app/src/main/res/drawable/ic_launcher.xml`의 길동이앱 경로 로고(흰 경로·초록 출발점)를 사용합니다. 앱 내부 스플래시는 밝은 배경에 `ic_klyve_lockup`(`#131417`), 어두운 배경에 `ic_klyve_lockup_light`(`#FFFFFF`)를 사용합니다. 각각 `branding/klyve/export/lockup.svg`, `lockup-light.svg`에서 생성한 벡터입니다. 가로·세로 비율 58:16을 유지하고 창 크기에 맞춰 최대 580dp 폭으로 표시합니다. klyve 마크를 수정할 때는 저장소 루트에서 `python3 branding/klyve/build.py`로 리소스를 재생성한 뒤 앱을 빌드합니다. 기존 SVG에서 Android 벡터만 다시 만들 때는 `python3 branding/klyve/build_android.py`를 실행합니다.

주간·야간 배경은 앱 테마와 맞춥니다. 화면 재생성 시 스플래시를 다시 재생하지 않으며, 시스템 애니메이션을 끈 경우에는 로고 확대를 기다리지 않고 Home으로 진행합니다. 시작 화면 재생 코드는 앱에 두고 샘플 프로젝트를 빌드 의존성으로 사용하지 않습니다.

## 홈 제목

홈 제목은 `[길동이앱 아이콘] 길동이앱` 순서로 표시합니다. 기존 런처 벡터 `ic_launcher`를 56dp 크기로 재사용하고, 제목과 16dp 간격으로 세로 중앙을 맞춥니다. 아이콘은 원래 색을 유지하며 앱 이름과 중복해서 읽지 않도록 접근성 설명을 생략합니다.

## Home 지도·추천과 화면 이동

Figma의 HomeScreen에서 상단 헤더·32dp 바깥 여백·40dp 구역 간격·좌우 패널 구성을 가져오고, 실제 길동이앱 용도에 맞게 내용을 나눕니다. 넓은 창은 왼쪽 `JourneyContextPanel`과 오른쪽 `RecommendationPanel`, 좁은 창은 스크롤 가능한 세로 구성입니다. 기존 `HomeBackground` 워터마크는 새 홈에 배치하지 않습니다.

- 왼쪽: Pleos 차량 위치를 받는 실제 Kakao 지도와 길안내입니다. 확인된 정차 중 명시적으로 목적지를 선택한 뒤 안내를 시작합니다. 남은 거리·시간·회전 안내는 같은 Kakao 경로에서 가져옵니다.
- 오른쪽: 사진·제목·짧은 설명을 담은 추천 한 장. `다음 추천`으로 세 개의 예시를 순환하고, 카드별 `저장`을 토글합니다. 저장은 현재 작업의 복원 가능한 UI 상태이며 영구 보관 기능은 아닙니다.
- 사진: 이 UI 미리보기를 위해 생성한 `drawable-nodpi/home_recommendation_coast.png`. 특정 실제 업소의 사진이 아니며 세 예시가 같은 이미지를 사용합니다.
- 상단 `추천 미리보기`는 오른쪽 장소 추천이 예시임을 나타냅니다. 지도와 차량 상태 줄의 수치는 실제 SDK 수신값입니다.

Navigation 3는 앱의 화면 이동을 담당합니다. About은 별도 페이지 대신 Home 위에 공통 `PleosPopup`으로 표시하며, 열림 상태를 MainNavigation에서 저장합니다. `GildongiApp`은 화면 조립, `HomeRoute`는 상태 연결, `HomeScreen`은 배치를 담당합니다. Home은 About 뒤에서도 구성과 추천 상태를 유지합니다. 이전 버전에서 저장한 About 목적지는 복원할 때 팝업으로 전환합니다.

About의 앱 아이콘·이름·버전·소개에서 오픈소스 메뉴와 폰트 전문으로 이동해도 Dialog는 한 개만 유지하고 본문만 바꿉니다. `이전`과 시스템 Back은 폰트 → 라이선스 메뉴 → 소개 순서로 돌아가며, 소개에서 Back 또는 어느 페이지에서든 `닫기`를 누르면 팝업 전체를 닫습니다. 긴 본문을 스크롤해도 하단 버튼은 남습니다. 라이브러리 고지 목록·전문은 기존 Google OSS 별도 Activity를 사용합니다. 팝업의 현재 페이지는 Activity 재생성 후에도 복원합니다.

화면과 문장은 앱이 조립합니다. 차량 상태별 카드 제한은 ADR 0008을 따르며, 음성 이동 상황은 Gleo로 받습니다. 직접 STT 명령 경로는 제거했습니다([ADR 0011](../docs/adr/0011-gleo-only-voice-entry.md)).

## 기본 구조

```text
gildongi-app/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/dev/klyves/pleos/gildongi/
│       │   ├── MainActivity.kt
│       │   ├── data/pleos/PleosSession.kt
│       │   └── ui/
│       │       ├── GildongiApp.kt
│       │       ├── navigation/                 # 화면 back stack와 About 열림 상태
│       │       ├── about/AboutDialog.kt
│       │       ├── notices/LicenseNoticeContent.kt
│       │       ├── cards/                     # 앱 전용 A2UI 추천 카드 계약·데이터·이벤트
│       │       ├── home/                      # Route, Screen, ViewModel, 독립 패널
│       │       └── theme/GildongiTheme.kt
│       └── res/
├── gradle/libs.versions.toml
├── gradle/wrapper/
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

이 프로젝트의 `settings.gradle.kts`는 `../pleos/designsystem/`을 `:pleos:designsystem` 모듈로 포함합니다. 공통 소스와 디자인 문서는 해당 폴더에 있으며, `gildongi-app/` 안에 복사본을 두지 않습니다.

공통 모듈의 빌드 산출물은 이 프로젝트의 `build/pleos/designsystem/` 아래에 생성됩니다. Debug AAR 경로는 `build/pleos/designsystem/outputs/aar/designsystem-debug.aar`이며, 디자인 샘플의 빌드 산출물과 분리됩니다. 앱 APK 경로는 기존과 같습니다.

- `MainActivity`: Compose 진입점. 화면이 보일 때 SDK 세션을 시작하고, 가려지면 해제합니다.
- `PleosSession`: Vehicle·NaviHelper 연결과 정리, 권한이 이미 허용된 경우의 FusedLocation 연결을 담당합니다. SDK별 초기화 실패를 따로 처리합니다. 위치 권한 요청, 신호 조회·구독, 차량 제어, 모의 GPS 주입은 하지 않습니다.
- `HomeViewModel`: 샘플 추천 선택과 카드별 저장 상태를 SavedStateHandle로 관리합니다. 실제 SDK나 LLM 요청을 실행하지 않습니다.
- `GildongiRecommendationComponent`: 기존 추천 미리보기의 외형을 렌더링하는 앱 전용 A2UI 계약입니다. 카드 문구·저장 상태·현재 카드 ID를 바인딩하고 저장/다음 이벤트를 내보냅니다.
- `GildongiRecommendationSurface`: 공통 세션에 v0.9.1 메시지를 조립해 전달하고 현재 카드·추천 맥락·차량 상태에 맞는 이벤트만 기존 상태 처리로 전달합니다. 모델이 UI를 생성하지 않는 [ADR 0001](../docs/adr/0001-judgment-pipeline.md)을 따릅니다. 사용되지 않던 환영 카드 렌더러는 이 연결로 대체했습니다.
- `GildongiTheme`: 공통 모듈의 `PleosTheme`을 감쌉니다. 원본 색상과 Material 역할을 분리하고, 주간·야간 색상·기본/강조 Asta Sans·모서리·모션을 공유합니다. 기존 A2UI 텍스트도 이 테마를 상속합니다.
- `pleos:designsystem`: Vehicle·A2UI와 독립적인 Android 라이브러리입니다. 테마·공통 컴포넌트·화면용 글자와 간격을 제공하며, 폰트와 OFL 라이선스를 APK에 포함합니다. [모듈 안내](../pleos/designsystem/README.md)를 봅니다.

차량 데이터와 음성 출력은 `pleos:vehicle`, `pleos:tts`로 연결하고 Gleo 진입은 `pleos:gleo`를 사용합니다. `pleos:stt`는 앱 빌드에 포함하지 않습니다. `distractionOptimized`를 선언하며, 차속·기어·플랫폼 UX 제한이 확인된 P·0km/h에서만 전체 카드와 지도 조작을 제공합니다. D·0km/h는 신호 대기로 구분하고, 이동·권한 부족·수신 오류·오래된 차속은 지도·안내만 읽기 전용으로 유지합니다. 실제 장소 추천·규칙 엔진은 후속 범위입니다. [ADR 0008](../docs/adr/0008-vehicle-signals-and-speech-integration.md), [ADR 0009](../docs/adr/0009-shared-location-and-kakao-navigation.md), [ADR 0011](../docs/adr/0011-gleo-only-voice-entry.md)을 참고하세요.

## 지도 설정과 실행

`pleos:location`과 `pleos:kakaonavi`를 사용합니다. Git 제외 `local.properties`에 `kakao.nativeAppKey=발급받은_네이티브_앱_키`를 설정하고 앱 패키지·APK 서명 키 해시를 Kakao에 등록합니다. 정확한 Android 위치와 Pleos 차량 위치 권한을 **위치 사용 허용**으로 요청합니다. 지도 인증·데이터·경로 요청에는 네트워크가 필요합니다.

확인된 정차 중 **목적지 선택 → 안내 시작** 순서로 사용합니다. 서울역·안목해변 선택 또는 이름·WGS84 위도·경도 입력을 지원합니다. 기본 경로는 없으며 Gleo 문장에서 목적지를 추출하지 않습니다. 새 유효 이동 상황은 이전 목적지·경로·도착 정보를 지우고 현재 위치 지도를 유지합니다.

화면 이탈·Activity 재생성은 안내를 종료하며 재진입 시 현재 위치 지도를 다시 표시합니다. 백그라운드 안내는 이번 범위에 포함하지 않습니다. 위치 모듈은 15초보다 오래된 원본 좌표를 최신이라고 취급하지 않습니다. 속도와 정확도 입력의 데모 추정 한계는 [모듈 안내](../pleos/kakaonavi/README.md)를 봅니다.

## 차량 정보·한국어 음성

직접 STT와 STT → Jev 음성 명령 연결을 제거했습니다. 음성 진입은 **길동이 앱으로 안양으로 출근중**처럼 Gleo를 통해 이동 상황을 전달합니다. 현재 Gleo 계약은 이동 상황 접수까지이며 카드 닫기·요약 읽기 등 별도 음성 명령은 제공하지 않습니다. 시스템 Gleo의 마이크·설정은 변경하지 않습니다. 배경은 [ADR 0011](../docs/adr/0011-gleo-only-voice-entry.md)과 [이전 STT 검증 기록](../docs/research/pleos-emulator-stt-injection-crash.md)을 봅니다.

- **차량 정보 접근 허용**에서 AAOS 차속·에너지 런타임 권한을 요청합니다. 차량 SDK의 잔량 조회 권한과 TTS 서비스 권한은 매니페스트에 포함합니다. 앱의 STT 서비스·녹음 권한은 없습니다.
- **차량 정보 읽기**는 실제 잔량·주행 가능 거리만 한국어로 읽습니다. 값이 없으면 확인 불가로 알립니다. 화면 복귀 시 자동 재생하지 않습니다.
- **다음 추천**·**저장**은 정차 중 터치로 사용합니다. 앱 내부 음성 명령 버튼·인식 상태는 제공하지 않습니다.
- 화면 이탈·새 Intent·**중지**는 TTS 재생을 끝냅니다.
- 사용자가 직접 선택한 읽기는 출발 후 이어서 들을 수 있고 **중지**로 끝낼 수 있습니다. 앱이 먼저 음성으로 추천하지 않습니다.

앱에는 Jev 음성 중계 클라이언트·URL 빌드 설정·중계용 debug HTTP 예외가 없습니다. Gleo 이동 상황 접수와 차량 정보 TTS 읽기에 Jev 중계 서버는 필요하지 않습니다.

설치한 테스트 APK와 부팅된 Pleos 에뮬레이터에서 저장소 루트의 `./scripts/verify-gildongi-sdk.py`를 실행하면 실제 콜백과 P/D/R·주행 화면을 검증하고 콘솔 입력을 복원합니다. 상세 범위와 이전 마이크 오디오 주입 기록은 [검증 기록](docs/verification.md)을 봅니다.

## 릴리스 서명과 제출 APK

저장소 루트의 `keystore.properties`에서 서명 설정을 읽습니다. 이 파일과 키스토어는 git에 포함하지 않습니다. 필요한 항목은 다음과 같습니다.

```properties
storeFile=/절대경로/릴리스키스토어.jks
storePassword=<로컬에서 설정>
keyAlias=<로컬에서 설정>
keyPassword=<로컬에서 설정>
```

`storeFile`은 절대 경로, `~/`로 시작하는 경로, 저장소 루트 기준 상대 경로를 지원합니다.

```sh
# 서명 설정이 없으면 unsigned APK로 빌드 검증만 합니다.
./gradlew :app:assembleRelease

# 서명 설정 후 실제 팀명으로 제출 경로에 복사합니다.
./gradlew :app:exportReleaseApk -PteamName='팀명'
```

내보내기 작업은 서명 설정과 팀명이 있어야 실행됩니다. 결과는 저장소의 `apk/팀명_길동이앱_release.apk`입니다. API 키를 APK의 `BuildConfig`나 assets에 넣지 않으며, Jev 연동 시 키는 중계 서버에서만 관리합니다.

## 참고한 샘플

| 샘플 | 반영한 부분 |
|---|---|
| `sample/pleos-compose-design-sample` | 색상, 타이포그래피, 주간·야간 테마, Asta Sans와 OFL 라이선스를 검토했으며 현재 `pleos/designsystem`을 함께 사용 |
| `sample/pleos-sample-fusedlocation-app` | FusedLocation 1.1.3, 지원·권한 확인과 초기화·해제 |
| `sample/pleos-sample-navi-app` | NaviHelper 3.0.5, 초기화와 리스너 수명 |
| `sample/pleos-sample-vehicle-app` | Vehicle 2.3.2, SDK 저장소와 앱 구성 |
| `sample/pleos-vehicle-sample` | 최소 Vehicle 연결과 화면 종료 시 정리 |
| `sample/a2ui-compose-sample` | A2UI와 호환되는 빌드 도구, 메시지 처리·Material 카탈로그 연결 |

디자인 샘플은 공통 라이브러리를 사용하는 카탈로그로 연결했습니다. 데모 화면과 샘플 전용 권한·모의 위치 코드는 길동이앱에 가져오지 않았습니다.

## 최초 검증 — 2026-10-31

- macOS arm64 / JDK 17에서 `:app:assembleDebug`, `:app:assembleRelease`, `:app:lintDebug` 성공. 서명 설정이 없는 Release는 unsigned 빌드입니다.
- Lint 오류 0개. 버전 갱신 권고, targetSdk 35 유지, 백업 규칙 관련 경고 12개는 남아 있습니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a 에뮬레이터에서 설치와 시작 화면, A2UI 환영 카드, 주간·야간 테마를 확인했습니다. x86_64 실행은 이번에 검증하지 않았습니다.
- Vehicle·NaviHelper의 실제 서비스 연결, 테마 전환 시 리스너 제거·서비스 해제 후 재연결을 로그로 확인했습니다. 위치 권한이 없는 기본 실행에서는 FusedLocation을 초기화하지 않습니다.
- 서명 설정 없이 `:app:exportReleaseApk`를 실행하면 실패하며, `apk/`에 unsigned APK를 복사하지 않는 것을 확인했습니다.

빌드·실행 기록과 화면은 git에서 제외된 루트 `logs/ganeunjung-*`에 보관합니다. 소프트웨어 GPU를 사용한 첫 구동에서는 `am start -W`가 시간 초과를 보고했지만, 이후 화면 표시와 재진입을 확인했습니다. 구동 성능을 측정한 결과는 아닙니다.
