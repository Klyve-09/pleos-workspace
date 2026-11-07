# 길동이앱 · Gildongi App

길동이앱은 여행이나 출근처럼 지금 이동 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱입니다.

현대자동차그룹 차량용 앱 개발 공모전 출품작입니다. Pleos Connect에서 동작합니다.

메인 Android 프로젝트는 **`gildongi-app/`**, 앱 모듈은 **`gildongi-app/app/`**입니다. 앱 ID는 `dev.klyves.pleos.gildongi`, Gleo 호출 이름은 **길동이**입니다. 현재 Home은 왼쪽 지도·차량 정보와 오른쪽 사진 중심 추천 카드를 샘플 데이터로 보여 주는 UI 미리보기입니다. 소개 팝업과 오픈소스 라이선스, 추천 카드 전환·저장을 사용할 수 있습니다. Gleo가 전달한 이동 상황 문장을 제목과 추천 맥락에 반영하며, 지도 SDK 표시·실제 차량 데이터 기반 추천·여정 판단·경로 선택·앱 내부 음성 명령은 아직 연결하지 않았습니다.

## APK

현재는 debug APK로만 빌드합니다. 빌드 결과는 `gildongi-app/app/build/outputs/apk/debug/app-debug.apk`에 생성되며 git에는 포함되지 않습니다.

release APK는 아직 없습니다. 서명 설정과 빌드 방법은 [메인 프로젝트 안내](gildongi-app/README.md)를 봅니다.

## 실행 방법

1. Pleos Connect v2.1.0 에뮬레이터(Android 14, API 34)를 Cold boot로 실행합니다.
2. 아래 명령으로 debug APK를 빌드하고 설치한 뒤 실행합니다. 앱 런처에서 **길동이앱**을 눌러 실행할 수도 있습니다.

```bash
cd gildongi-app
./gradlew :app:assembleDebug :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.klyves.pleos.gildongi/.MainActivity
```

## 테스트 환경

- 실행 대상: Pleos Connect v2.1.0 에뮬레이터, Android 14 / API 34
- SDK: Vehicle 2.3.2, NaviHelper 3.0.5, FusedLocation 1.1.3
- UI: Jetpack Compose, AndroidX A2UI 1.0.0-alpha01, Pleos 가이드 기반 주간·야간 테마
- 빌드: Gradle 9.8.0, AGP 9.4.1, Kotlin 2.4.20, JDK 17
- minSdk 28, compileSdk 37.1, targetSdk 35

2026-11-07에 새 이름·패키지로 Debug·Diagnostics·테스트 APK 빌드, Lint·Spotless·제출 산출물 생성을 통과했습니다. Pleos API 34 / arm64-v8a 에뮬레이터 계측 테스트 14개와 공통 색상 단위 테스트 5개가 통과했고, 한국어·영어 표시명과 실제 Gleo 음성 진입을 확인했습니다. 음성 진입은 Yuna TTS 1회이며 `글레오` 호출어 감지는 제외했습니다. 자세한 범위와 이전 검증은 [검증 기록](gildongi-app/docs/verification.md)을 봅니다.

## 필요한 설정

저장소 전체를 체크아웃한 뒤 Android Studio에서 `gildongi-app/`을 열고 Android SDK Platform 37.1과 Build Tools 36.0.0을 설치합니다. 공통 UI를 제공하는 루트 `pleos/designsystem/`도 빌드에 필요합니다. 터미널 빌드에는 `ANDROID_HOME`을 설정하거나 `gildongi-app/local.properties`에 `sdk.dir`을 지정합니다. 현재 시작 화면은 외부 API 키 없이 실행됩니다. 위치 권한은 위치 기능을 구현할 때 요청하며, 기본 화면에서 요청하지 않습니다.

차량 상태는 Virtual Console(`http://127.0.0.1:8088/`)에서 바꿉니다. 에뮬레이터 실행 후 `adb forward tcp:8088 tcp:8088`로 포트를 연결합니다. 현재 골격은 차량 상태를 읽거나 변경하지 않습니다.

개발 환경 설치와 에뮬레이터 스크립트 설명은 `docs/setup.md`를 봅니다.
