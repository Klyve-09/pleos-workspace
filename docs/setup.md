# 개발 환경 설정

제출용 프로젝트는 `gildongi-app/`입니다. Android Studio에서 이 폴더를 열되 공통 모듈·브랜드 리소스를 포함한 저장소 전체를 체크아웃합니다. 기능·구조·산출물은 [프로젝트 안내](../gildongi-app/README.md), 다음 개발 순서는 [진행 문서](../gildongi-app/docs/development.md)를 봅니다.

설계 기준은 [설계 결정 요약](adr/README.md), 기술 검토의 결론·한계는 [조사 요약](research/README.md)을 봅니다.

## SDK·JDK

Android SDK Platform 37.1, Build Tools 36.0.0, JDK 17을 준비합니다. Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20을 사용하며 저장소의 `gradle-daemon-jvm.properties`는 daemon JDK 25를 선택합니다. Java·Kotlin 바이트코드 타깃은 17입니다. Android Studio의 Gradle JDK는 `temurin-17`로 설정합니다.

저장소 루트의 터미널에서 도구 경로를 설정합니다.

```sh
source scripts/env.sh
```

이 스크립트는 기존 환경 변수를 유지하며 기본 SDK 경로로 macOS의 `~/Library/Android/sdk`, Linux의 `~/Android/Sdk`를 사용합니다. SDK 경로는 `ANDROID_HOME` 또는 Git 제외 `gildongi-app/local.properties`의 `sdk.dir`로 지정할 수 있습니다. macOS에서는 설정이 없으면 JDK 17을 자동으로 찾습니다.

## 실행

전용 터미널에서 Pleos 에뮬레이터를 실행하고 부팅이 끝날 때까지 기다립니다.

```sh
./scripts/start-emulator.sh
```

AVD 이름은 `Pleos_Connect_v2_1` 또는 `Pleos_Connect_v2.1.0`을 자동 선택합니다. 다른 이름이면 `PLEOS_AVD_NAME="AVD 이름" ./scripts/start-emulator.sh`로 지정합니다. VHAL을 위해 항상 Cold boot하며 Quick Boot 스냅샷을 복원하지 않습니다. 실행 대상은 Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a입니다. 일반 휴대폰 에뮬레이터에는 Pleos Vehicle Service가 없습니다.

별도 터미널에서 빌드·설치·실행합니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

Virtual Console은 <http://127.0.0.1:8088/>입니다. 차량 상태 입력은 콘솔이나 별도 검증 도구로 변경하며 길동이앱은 차량 정보를 읽기만 합니다. 에뮬레이터를 다시 연결하면 포트 전달도 다시 설정합니다.

GPS 경로와 차량 차속을 함께 보여주는 데모는 `./scripts/replay-gildongi-route.py --follow-gps`를 실행하고 브라우저에서 <http://127.0.0.1:8089/>를 엽니다. 에뮬레이터의 **Extended Controls → Location → Routes → Play Route**에서 경로를 재생하면 데모 콘솔과 길동이앱이 같은 차량 차속을 받습니다. 재생 중에는 일반 콘솔 탭을 닫거나 데모 콘솔로 바꿉니다. 터미널에서 GPX도 함께 재생하려면 [경로 데이터 안내](../testdata/routes/ilsan-gunsan/README.md#gps와-차량-차속을-함께-재생하는-데모)를 봅니다. `--follow-gps`는 GPS 속도만 따라가며 기어를 D로 유지합니다. 일산역 → 서울역 시연 녹화는 정차 P·0과 신호 대기 D·0까지 맞추는 [데모 `follow.py`](../gildongi-app/demo/README.md)를 사용합니다.

## 앱 권한·지도 설정

앱의 **차량 정보 접근 허용**에서 차속·에너지 권한을, **위치 사용 허용**에서 정확한 Android 위치·Pleos 위치 권한을 허용합니다.

Git 제외 `gildongi-app/local.properties`에 `kakao.nativeAppKey=발급받은_네이티브_앱_키`를 추가하고 Kakao에 앱 패키지·APK 서명의 키 해시를 등록합니다. 지도·경로 요청에는 네트워크와 국내의 유효한 위치가 필요합니다. 확인된 P·0km/h 상태에서 **목적지 선택 → 안내 시작**으로 실행합니다.

앱의 지도·길안내는 Kakao 내장형 SDK가 담당하며 NaviHelper·Pleos 기본 Navigation 앱을 사용하지 않습니다. GPX는 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS로 전달합니다. 일산–군산 재생은 `./scripts/replay-gildongi-route.py --duration 120` 또는 Extended Controls의 GPX 가져오기를 사용합니다. 차량 차속·기어는 별도 콘솔 입력입니다. 자세한 절차는 [경로 데이터 안내](../testdata/routes/ilsan-gunsan/README.md)에 있습니다.

받은 debug APK에는 기간 제한 추천 데모 설정이 포함되어 별도 주입 명령이 필요 없습니다. 직접 빌드할 때만 담당자에게 별도 전달받은 추천 키를 Git 제외 `gildongi-app/local.properties`에 설정합니다. 항목은 [추천 시연 안내](../gildongi-app/README.md#정차-중-추천-시연)를 봅니다. 키를 갱신하면 APK를 다시 빌드합니다.

Gleo 이동 상황 접수와 차량 정보 TTS에는 Jev 설정이 필요하지 않습니다. 직접 STT는 앱에서 사용하지 않습니다([ADR 0011](adr/README.md#adr-0011)).

## 길동이앱 차량·음성 연동 검증

먼저 앱과 테스트 APK를 빌드·설치합니다. 아래 `-g`는 계측에 필요한 런타임 권한을 미리 부여하는 시험용 설치 옵션입니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
adb -s emulator-5554 install -r -g gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r -g gildongi-app/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

기본 계측 전에는 Virtual Console에서 P·0km/h 입력과 활성 콘솔 세션을 유지합니다. Home·Gleo·실행 상태·저장·오픈소스 고지·실제 차량·TTS 서비스의 27개 시험을 실행합니다.

```sh
adb -s emulator-5554 shell am instrument --user current -w -r -e class dev.klyves.pleos.gildongi.HomeScreenTest,dev.klyves.pleos.gildongi.JourneyContextIntegrationTest,dev.klyves.pleos.gildongi.app.entry.JourneyEntryModelTest,dev.klyves.pleos.gildongi.OpenSourceNoticesTest,dev.klyves.pleos.gildongi.SdkIntegrationTest dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
```

`NavigationIntegrationTest`는 지도 키·위치 권한·유효한 GPS·정차 입력이 필요한 별도 시험입니다. 이 조건을 준비한 뒤 같은 명령의 class를 `dev.klyves.pleos.gildongi.NavigationIntegrationTest`로 지정합니다.

앱·테스트 APK를 위 명령으로 설치한 뒤 `./scripts/replay-gildongi-route.py --verify-navigation`을 실행하면 GPX 시작 위치와 P·0km/h를 자동 준비해 `GpxNavigationIntegrationTest`를 실행합니다. 실제 GPS 이동·Kakao 남은 거리 갱신을 확인하고 입력을 복원합니다. 이 시험은 기본 계측에서 건너뛰며 전용 재생 도구로 실행합니다.

차량 상태별 검증은 다음 명령을 사용합니다. 이 도구는 콘솔 세션을 직접 유지하면서 P/0·D/0·D/40km/h·R/0, 잔량 62%·주행 가능 거리 286km를 실제 콜백·화면과 대조하고 입력을 복원합니다.

```sh
./scripts/verify-gildongi-sdk.py
```

결과는 Git 제외 `logs/gildongi-sdk-verification/`에 생성합니다. 계측·Intent 시험과 실제 Gleo 발화 인식·물리 마이크·스피커·실차 검증은 구분합니다. 확인한 결과는 [검증 기록](../gildongi-app/docs/verification.md)에 요약합니다.

## 샘플 실행·차량 API 확인

`scripts/run-sample.sh`는 공식 Vehicle 샘플용입니다. 메인 앱은 위 실행 명령을 사용합니다.

```sh
./scripts/run-sample.sh
./scripts/verify-vehicle.py
```

샘플 검증은 도어 초기 상태 저장 → 콘솔 입력 변경·Refresh 조회 → 구독 중 콜백 확인 → 구독 해제·입력 복원 순서입니다. 실행 중 샘플 앱을 다시 시작하며 콘솔 세션을 유지합니다. 결과는 `logs/vehicle-api-results.json`, `logs/vehicle-*.xml`, `logs/vehicle-*.png`에 생성합니다.

직접 도어 입력을 바꾸려면 `./scripts/vehicle-state.py status`, `open`, `close`를 사용합니다. 기본 도어는 `front_left`이며 `--area`로 변경합니다. 앱 SDK 반영은 샘플의 Refresh 또는 구독으로 확인합니다.

## 폼팩터 테스트

기존 에뮬레이터를 종료한 뒤 전용 터미널에서 실행합니다.

```sh
./scripts/start-form-factor-emulator.sh
```

부팅 후 별도 터미널에서 `./scripts/start-display-bridge.sh`를 실행하고 테스트가 끝날 때까지 유지합니다. 브리지 소스는 `tools/host-display-bridge/`이며 실행 파일이 없으면 Go로 빌드합니다. PC 콘솔은 <http://127.0.0.1:8095/window-policy>, 브리지는 `127.0.0.1:8096`, 인증된 에뮬레이터 gRPC 포트는 `8554`입니다. 토큰은 로컬 발견 파일에서 읽습니다.

세 번째 터미널에서 테스트 화면을 만듭니다.

```sh
./scripts/form-factor.py create --preset connect-s-12-9 --orientation portrait
./scripts/form-factor.py remove
./scripts/form-factor.py create --preset connect-s-14-6 --orientation landscape
./scripts/form-factor.py remove
```

DISPLAY2 앱 목록에서 테스트할 앱을 선택합니다. `status`로 상태를 확인하고 `open-apps`로 앱 목록을 다시 엽니다. DISPLAY2는 슬롯 이름이며 Android 논리 디스플레이 ID는 재생성할 때 바뀝니다. ADB 실행에는 CLI의 `app_launcher.display_id`를 사용합니다. `remove`는 해당 화면의 앱을 종료한 뒤 화면을 제거합니다.

기존 확인 프리셋은 세로 628×855 / 160 DPI와 가로 1700×1185 / 200 DPI입니다. 폼팩터 전용 실행은 Linux NVIDIA의 보조 화면 전환 크래시를 피하기 위해 SwiftShader를 사용합니다. 일반 실행은 기존 GPU 모드를 유지합니다.

종료할 때 DISPLAY2를 제거하고 브리지 터미널에서 `Ctrl+C`를 누른 뒤 포트 전달을 정리합니다.

```sh
source scripts/env.sh
adb -s emulator-5554 forward --remove tcp:8095
```

## 공식 자료

- [에뮬레이터 설치](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator)
- [Vehicle SDK 설정](https://document.pleos.ai/en/docs/pleos-only/connect-sdk-pleos/Vehicle/project-setup)
- [Virtual Console](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/use-vehicle-emulator)
- [폼팩터 테스트](https://document.pleos.ai/en/docs/pleos-only/app-test-guide/form-factor-test-guide)
- [공식 Vehicle 샘플](https://github.com/Pleos-Playground/pleos-sample-vehicle-app)
