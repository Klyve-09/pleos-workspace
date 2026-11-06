# ganeunjung — 가는중 Android 프로젝트

저장소 전체를 체크아웃한 뒤 Android Studio에서 이 폴더를 엽니다. 프로젝트 이름은 `ganeunjung`, 앱 모듈은 `app`, 공통 디자인 모듈은 `pleos:designsystem`, 앱 ID는 `dev.pleosws.ganeunjung`입니다. 공통 모듈은 저장소 루트의 `pleos/designsystem/`에 있으며, 디자인 샘플도 같은 소스를 사용합니다. 가는중은 샘플 앱·실험 코드에 직접 의존하지 않습니다.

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
adb shell am start -n dev.pleosws.ganeunjung/.MainActivity
```

실행 대상은 Pleos Connect v2.1.0(API 34) 에뮬레이터입니다. `compileSdk 37.1`은 A2UI의 빌드 요구사항이며, `minSdk 28`과 `targetSdk 35`는 별도로 유지합니다. APK에 ABI 필터를 두지 않아 arm64와 x86_64 에뮬레이터에서 같은 앱 코드를 사용합니다.

디자인 기반은 가는중과 디자인 카탈로그가 공유하는 `pleos:designsystem`입니다. Compose BOM 2026.09.00과 Material 3 1.5.0-rc01을 사용하며, `MaterialExpressiveTheme`에 원본 팔레트·대비 보정·Asta Sans·모서리·standard 모션을 연결합니다. Material 3 RC는 안정 버전과 구분합니다.

카탈로그에서 확대한 화면용 글자·행간과 문단 간격도 공통 모듈의 `PleosTextStyles`·`PleosSpacing`으로 제공합니다. 앱 제목·설명과 오류 대체 화면에서 사용하며, 역할별 크기와 사용 예는 [모듈 안내](../pleos/designsystem/README.md#화면용-글자와-간격)를 봅니다.

A2UI는 기존 1.0.0-alpha01과 메시지·액션 범위를 유지합니다. 이 라이브러리의 최소 의존성으로 Compose UI·Foundation·Runtime·Animation은 BOM 기본값보다 높은 1.13.0-alpha03이 선택됩니다. Preview·Tooling·UI 테스트도 이 버전에 맞춥니다. 최신 A2UI API로의 전환과 개별 Pleos 컴포넌트 연결은 후속 단계입니다.

디자인 이관의 빌드·테스트·실행 결과는 [검증 기록](docs/verification.md)을 봅니다.

## 언어 리소스

- `app/src/main/res/values/strings.xml`: 영어와 지원하지 않는 언어의 기본 문구
- `app/src/main/res/values-ko/strings.xml`: 한국어 문구
- `app/src/main/res/xml/locales_config.xml`: 지원 언어 `ko`, `en` 선언

시스템 언어에 따라 앱 이름과 시작 화면을 표시합니다. Android 13 이상에서는 시스템의 앱 언어 설정에서도 한국어·영어를 선택할 수 있습니다. A2UI 카드 문구도 언어 변경에 맞춰 갱신하며, 언어를 바꿀 때 기존 카드 surface와 ViewModel 상태를 유지합니다.

## 스플래시 화면

`core-splashscreen` 1.2.0으로 시작 테마와 앱 테마를 연결합니다. 일반 Android 12 이상은 시스템 스플래시에서 가는중 경로 아이콘을 재생하고 페이드 후 메인에 진입합니다. Android 9~11과 차량 기기는 `startup/AppSplashScreen`에서 같은 벡터를 직접 재생합니다. 차량 런처가 시스템 시작 창을 표시하지 않는 경우에도 로고가 보이도록 한 구성입니다. 애니메이션은 900ms이며, 앱 내부 재생의 종료 콜백이 누락되면 2초 후 메인으로 진행합니다.

주간·야간 배경은 앱 테마와 맞춥니다. 화면 재생성 시 스플래시를 다시 재생하지 않으며, 메인의 하늘색 배경 진입 애니메이션은 스플래시가 끝난 뒤 시작합니다. 시작 화면·아이콘은 앱에 두고 샘플 프로젝트를 빌드 의존성으로 사용하지 않습니다.

## 기본 구조

```text
ganeunjung/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/dev/pleosws/ganeunjung/
│       │   ├── MainActivity.kt
│       │   ├── data/pleos/PleosSession.kt
│       │   └── ui/
│       │       ├── GaneunjungApp.kt
│       │       ├── cards/WelcomeCardMessages.kt
│       │       ├── home/HomeViewModel.kt
│       │       └── theme/GaneunjungTheme.kt
│       └── res/
├── gradle/libs.versions.toml
├── gradle/wrapper/
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

이 프로젝트의 `settings.gradle.kts`는 `../pleos/designsystem/`을 `:pleos:designsystem` 모듈로 포함합니다. 공통 소스와 디자인 문서는 해당 폴더에 있으며, `ganeunjung/` 안에 복사본을 두지 않습니다.

공통 모듈의 빌드 산출물은 이 프로젝트의 `build/pleos/designsystem/` 아래에 생성됩니다. Debug AAR 경로는 `build/pleos/designsystem/outputs/aar/designsystem-debug.aar`이며, 디자인 샘플의 빌드 산출물과 분리됩니다. 앱 APK 경로는 기존과 같습니다.

- `MainActivity`: Compose 진입점. 화면이 보일 때 SDK 세션을 시작하고, 가려지면 해제합니다.
- `PleosSession`: Vehicle·NaviHelper 연결과 정리, 권한이 이미 허용된 경우의 FusedLocation 연결을 담당합니다. SDK별 초기화 실패를 따로 처리합니다. 위치 권한 요청, 신호 조회·구독, 차량 제어, 모의 GPS 주입은 하지 않습니다.
- `HomeViewModel`: A2UI 메시지 처리와 카드 상태를 관리합니다. 앱이 조립한 로컬 환영 카드를 렌더링하며, 렌더링 오류 시 기본 Compose 텍스트를 표시합니다.
- `WelcomeCardMessages`: A2UI v0.9.1 메시지를 조립합니다. 모델이 UI를 생성하지 않는 [ADR 0001](../docs/adr/0001-judgment-pipeline.md)을 따릅니다.
- `GaneunjungTheme`: 공통 모듈의 `PleosTheme`을 감쌉니다. 원본 색상과 Material 역할을 분리하고, 주간·야간 색상·기본/강조 Asta Sans·모서리·모션을 공유합니다. 기존 A2UI 텍스트도 이 테마를 상속합니다.
- `pleos:designsystem`: Vehicle·A2UI와 독립적인 Android 라이브러리입니다. 테마·공통 컴포넌트·화면용 글자와 간격을 제공하며, 폰트와 OFL 라이선스를 APK에 포함합니다. [모듈 안내](../pleos/designsystem/README.md)를 봅니다.

현재 화면은 시작한 여정이 없는 상태만 보여 줍니다. 규칙 엔진, Jev 중계 서버, 여정·차량 데이터 모델, 경로 선택, 음성, 주행 중 화면 제한은 이후 기능에서 구현합니다. 주행 허용을 뜻하는 `distractionOptimized`는 선언하지 않았습니다. 기능을 추가할 때는 루트 [GLOSSARY](../GLOSSARY.md)와 [ADR](../docs/adr/)을 따릅니다.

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

내보내기 작업은 서명 설정과 팀명이 있어야 실행됩니다. 결과는 저장소의 `apk/팀명_가는중_release.apk`입니다. API 키를 APK의 `BuildConfig`나 assets에 넣지 않으며, Jev 연동 시 키는 중계 서버에서만 관리합니다.

## 참고한 샘플

| 샘플 | 반영한 부분 |
|---|---|
| `sample/pleos-compose-design-sample` | 색상, 타이포그래피, 주간·야간 테마, Asta Sans와 OFL 라이선스를 검토했으며 현재 `pleos/designsystem`을 함께 사용 |
| `sample/pleos-sample-fusedlocation-app` | FusedLocation 1.1.3, 지원·권한 확인과 초기화·해제 |
| `sample/pleos-sample-navi-app` | NaviHelper 3.0.5, 초기화와 리스너 수명 |
| `sample/pleos-sample-vehicle-app` | Vehicle 2.3.2, SDK 저장소와 앱 구성 |
| `sample/pleos-vehicle-sample` | 최소 Vehicle 연결과 화면 종료 시 정리 |
| `sample/a2ui-compose-sample` | A2UI와 호환되는 빌드 도구, 메시지 처리·Material 카탈로그 연결 |

디자인 샘플은 공통 라이브러리를 사용하는 카탈로그로 연결했습니다. 데모 화면과 샘플 전용 권한·모의 위치 코드는 가는중에 가져오지 않았습니다.

## 검증 — 2026-10-31

- macOS arm64 / JDK 17에서 `:app:assembleDebug`, `:app:assembleRelease`, `:app:lintDebug` 성공. 서명 설정이 없는 Release는 unsigned 빌드입니다.
- Lint 오류 0개. 버전 갱신 권고, targetSdk 35 유지, 백업 규칙 관련 경고 12개는 남아 있습니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a 에뮬레이터에서 설치와 시작 화면, A2UI 환영 카드, 주간·야간 테마를 확인했습니다. x86_64 실행은 이번에 검증하지 않았습니다.
- Vehicle·NaviHelper의 실제 서비스 연결, 테마 전환 시 리스너 제거·서비스 해제 후 재연결을 로그로 확인했습니다. 위치 권한이 없는 기본 실행에서는 FusedLocation을 초기화하지 않습니다.
- 서명 설정 없이 `:app:exportReleaseApk`를 실행하면 실패하며, `apk/`에 unsigned APK를 복사하지 않는 것을 확인했습니다.

빌드·실행 기록과 화면은 git에서 제외된 루트 `logs/ganeunjung-*`에 보관합니다. 소프트웨어 GPU를 사용한 첫 구동에서는 `am start -W`가 시간 초과를 보고했지만, 이후 화면 표시와 재진입을 확인했습니다. 구동 성능을 측정한 결과는 아닙니다.
