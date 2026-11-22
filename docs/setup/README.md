# 개발 환경 설정

저장소 전체를 체크아웃한 뒤 Android Studio에서 `gildongi-app/`을 엽니다. 명령은 저장소 루트에서 실행합니다. 기능·구조는 [앱 안내](../../gildongi-app/README.md)를 봅니다.

## SDK·JDK

| 항목 | 설정 |
|---|---|
| Android SDK | Platform 37.1 · Build Tools 36.0.0 |
| 빌드 | Gradle 9.8.0 · AGP 9.4.1 · Kotlin 2.4.20 |
| JDK | Launcher 17 · Daemon 25 · 바이트코드 타깃 17 |
| Android Studio | Gradle JDK `temurin-17` |

저장소 루트의 터미널에서 도구 경로를 설정합니다.

```sh
source scripts/env.sh
```

SDK 경로는 `ANDROID_HOME` 또는 Git 제외 `gildongi-app/local.properties`의 `sdk.dir`로 지정합니다. 기본값은 macOS `~/Library/Android/sdk`, Linux `~/Android/Sdk`입니다. `env.sh`는 기존 설정을 유지하고 macOS의 JDK 17을 자동 탐색합니다.

## 실행

전용 터미널에서 Pleos 에뮬레이터를 실행하고 부팅이 끝날 때까지 기다립니다.

```sh
./scripts/start-emulator.sh
```

대상은 Pleos Connect v2.1.0·Android 14/API 34·arm64-v8a입니다. 차량 서비스는 Pleos 에뮬레이터가 필요합니다. VHAL을 위해 항상 Cold boot합니다.

기본 AVD는 `Pleos_Connect_v2_1` 또는 `Pleos_Connect_v2.1.0`입니다. 다른 이름은 `PLEOS_AVD_NAME="AVD 이름" ./scripts/start-emulator.sh`로 지정합니다.

별도 터미널에서 빌드·설치·실행합니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

Virtual Console은 <http://127.0.0.1:8088/>입니다. 차량 상태 입력은 콘솔이나 별도 검증 도구로 변경하며 길동이앱은 차량 정보를 읽기만 합니다. 에뮬레이터를 다시 연결하면 포트 전달도 다시 설정합니다.

GPS·차량 신호를 함께 재생하는 현재 절차는 [데모 안내](../../apk/데모_주행_매뉴얼.md)를 따릅니다. Extended Controls는 GPS를, `follow.py`는 기어·차속 등 차량값을 입력합니다.

## 앱 권한·지도 설정

길동이앱 첫 실행에서 기어 P와 플랫폼 제한 해제가 확인되면 차속·에너지와 지도에 필요한 Android 위치·Pleos 위치 권한을 함께 요청합니다. 시스템 권한창에서 앱 사용 중 정확한 위치와 차량 정보 접근을 허용합니다. 거절한 권한은 시스템의 길동이앱 권한 설정에서 다시 허용할 수 있습니다.

Pleos Connect v2.1.0은 Pleos 위치 권한을 **알 수 없는 작업**으로 표시합니다.

- Git 제외 `gildongi-app/local.properties`에 `kakao.nativeAppKey`를 설정합니다.
- Kakao에 앱 패키지·APK 서명 키 해시를 등록합니다.
- 네트워크·유효한 국내 위치를 준비합니다.
- P·0km/h·UX 제한 없음에서 **목적지 선택 → 안내 시작**을 누릅니다.

지도·길안내는 Kakao 내장형 SDK를 사용합니다. GPX → 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS로 전달하며 차량 차속·기어와 별개입니다.

받은 debug·공모전 release APK는 추천 설정이 포함돼 있습니다. 직접 빌드할 때는 받은 키를 `local.properties`에 넣습니다. 키를 바꾸면 다시 빌드합니다. 항목은 [추천 설정](../../gildongi-app/README.md#정차-중-추천-시연)을 봅니다.

Gleo 이동 상황 접수와 차량 정보 TTS에는 Jev 설정이 필요하지 않습니다. 직접 STT는 앱에서 사용하지 않습니다([ADR 0011](../adr/README.md#adr-0011)).

## 길동이앱 차량·음성 연동 검증

앱과 테스트 APK를 빌드한 뒤 현재 운전자 프로필에 설치합니다. 아래 `-g`는 계측에 필요한 런타임 권한을 미리 부여하는 시험용 설치 옵션입니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
adb -s emulator-5554 install --user current -r -g gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install --user current -r -g gildongi-app/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

기본 계측 전에는 Virtual Console에서 P·0km/h 입력과 활성 콘솔 세션을 유지합니다. Home·Gleo·실행 상태·저장·고지·차량·TTS 계측을 실행합니다.

```sh
adb -s emulator-5554 shell am instrument --user current -w -r -e class dev.klyves.pleos.gildongi.HomeScreenTest,dev.klyves.pleos.gildongi.JourneyContextIntegrationTest,dev.klyves.pleos.gildongi.app.entry.JourneyEntryModelTest,dev.klyves.pleos.gildongi.OpenSourceNoticesTest,dev.klyves.pleos.gildongi.SdkIntegrationTest,dev.klyves.pleos.gildongi.SpeechCaptionIntegrationTest dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
```

`NavigationIntegrationTest`는 지도 키·위치 권한·유효한 GPS·정차 입력이 필요한 별도 시험입니다. 조건을 준비한 뒤 같은 명령에 `-e class dev.klyves.pleos.gildongi.NavigationIntegrationTest -e liveNavigation true`를 지정합니다.

공모전 release를 시험할 때는 별도 빌드 명령으로 대상 변형을 지정합니다. `-PtestBuildType=release`는 계측·단위 테스트 대상을 release로 바꾸며 앱을 debuggable로 만들지 않습니다. 서명 설정은 Git 제외 `keystore/keystore.properties`에서 읽고 키스토어 상대 경로는 그 폴더를 기준으로 합니다.

```sh
./gildongi-app/gradlew -p gildongi-app :app:exportReleaseApk :app:lintRelease :app:testReleaseUnitTest :app:assembleReleaseAndroidTest -PteamName=klyve -PtestBuildType=release
adb -s emulator-5554 install --user current -r -g apk/klyve_gildongi_release.apk
adb -s emulator-5554 install --user current -r -g gildongi-app/app/build/outputs/apk/androidTest/release/app-release-androidTest.apk
adb -s emulator-5554 shell am instrument --user current -w -r -e class dev.klyves.pleos.gildongi.data.config.RecommendationSettingsTest,dev.klyves.pleos.gildongi.HomeScreenTest,dev.klyves.pleos.gildongi.JourneyContextIntegrationTest,dev.klyves.pleos.gildongi.SdkIntegrationTest,dev.klyves.pleos.gildongi.SpeechCaptionIntegrationTest dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
```

debug와 release의 서명이 다르면 덮어 설치할 수 없습니다. 기존 에뮬레이터 앱 데이터를 백업한 뒤 앱·계측 APK를 교체합니다. 실제 장소 추천은 앞서 설명한 GPS·차량 입력·권한·Kakao 서명 키 해시 등록을 준비한 뒤 별도 실서비스 시험으로 확인합니다.

차량값은 Virtual Console에서 직접 변경합니다. P/0·D/0·D/40·R/0에서 화면 제한을 확인하고 원래 값으로 복원합니다. 결과는 [검증 기록](../verification/README.md)에 남깁니다.

GPX·차량 입력은 [독립 데모 도구](../../apk/데모_주행_매뉴얼.md)를 사용합니다. 폼팩터 검증은 아래 공식 안내를 따릅니다.

## 공식 자료

- [에뮬레이터 설치](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator)
- [Vehicle SDK 설정](https://document.pleos.ai/en/docs/pleos-only/connect-sdk-pleos/Vehicle/project-setup)
- [Virtual Console](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/use-vehicle-emulator)
- [폼팩터 테스트](https://document.pleos.ai/en/docs/pleos-only/app-test-guide/form-factor-test-guide)
- [공식 Vehicle 샘플](https://github.com/Pleos-Playground/pleos-sample-vehicle-app)
