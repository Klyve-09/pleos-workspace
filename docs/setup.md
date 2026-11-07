# 개발 환경 설정

## 메인 앱 — gildongi-app

제출용 메인 프로젝트는 `gildongi-app/`, 앱 모듈은 `gildongi-app/app/`입니다. Android Studio에서 `gildongi-app/`을 엽니다. 프로젝트 구조와 릴리스 서명·APK 내보내기는 [메인 프로젝트 안내](../gildongi-app/README.md)를 봅니다.

Home 지도를 사용하려면 Git 제외 `gildongi-app/local.properties`에 `kakao.nativeAppKey=발급받은_네이티브_앱_키`를 설정하고 앱 패키지·서명의 키 해시를 Kakao에 등록합니다. 앱의 **위치 사용 허용**에서 정확한 Android 위치와 Pleos 위치 권한을 허용합니다. 지도·길안내 실행 확인은 arm64 Pleos Connect 에뮬레이터에서 진행했습니다. 실제 위치 재생을 위한 GPS 시연 설정은 별도이며, 국내 좌표를 사용해야 합니다.

```sh
# 저장소 루트에서 실행
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.klyves.pleos.gildongi/.MainActivity
```

메인 앱은 A2UI와 함께 빌드하기 위해 Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 / compileSdk 37.1을 사용합니다. JDK 17과 Android SDK Platform 37.1, Build Tools 36.0.0이 필요하며, 실행 대상은 Pleos Connect API 34입니다. SDK 경로는 `ANDROID_HOME` 또는 `gildongi-app/local.properties`의 `sdk.dir`로 설정합니다. macOS 기본 SDK 경로는 `~/Library/Android/sdk`, Linux는 `~/Android/Sdk`입니다.

길동이앱과 디자인 카탈로그는 `pleos/a2ui`의 AndroidX 1.0.0-alpha02·프로토콜 v0.9.1을 공유합니다. Compose Runtime·UI·Foundation·Animation과 개발용 Tooling·UI 테스트는 1.13.0-alpha03으로 정렬하며, Material 3 1.5.0-rc01과 Pleos Connect v2.1.0 이미지는 유지합니다. 공통 모듈은 API 28 이상에서 실행되며 compileSdk 37.1을 실행 기기의 API로 요구하지 않습니다.

공통 디자인 라이브러리는 저장소 루트의 `pleos/designsystem`에 있습니다. 길동이앱과 Compose 디자인 샘플의 Gradle 프로젝트가 모두 `:pleos:designsystem`으로 같은 소스를 포함합니다. 테마·컴포넌트·폰트의 수정은 이곳에서 관리하며, 길동이앱은 샘플 앱이나 실험 코드에 직접 의존하지 않습니다. `gildongi-app/`만 복사하지 말고 `pleos/`가 함께 있는 저장소 전체를 체크아웃해야 합니다. 모듈 사용법은 [공통 디자인 안내](../pleos/designsystem/README.md), 검증 결과는 [길동이앱 검증 기록](../gildongi-app/docs/verification.md)을 봅니다.

공식 Vehicle 샘플과 Compose 디자인 샘플도 Gradle 9.8.0 / AGP 9.4.1 / Kotlin Compose plugin 2.4.20 / compileSdk 37.1 / JDK 17로 정렬했습니다. Pleos 문서가 요구하는 minSdk 28 이상을 적용하고, targetSdk 35와 실행 대상 API 34는 별도로 유지합니다. Vehicle SDK는 공식 문서의 2.3.2입니다. Compose BOM 2026.09.00을 공통으로 사용하며 Vehicle 샘플은 안정 Material 3 1.4.0, 디자인 샘플은 Expressive API를 위한 Material 3 1.5.0-rc01을 사용합니다. 각 샘플의 `docs/verification.md`에 검증 결과가 있습니다.

아래는 공식 샘플의 실행 방법과 기존 검증 기록입니다. `scripts/run-sample.sh`는 샘플용이며, 메인 앱에는 위 명령을 사용합니다.

## 실행

에뮬레이터를 종료했다면 저장소 루트의 별도 터미널에서 실행합니다.

```bash
./scripts/start-emulator.sh
```

스크립트는 macOS에서 `~/Library/Android/sdk`와 `~/.android/avd`, Linux에서 `~/Android/Sdk`와 `${XDG_CONFIG_HOME:-~/.config}/.android/avd`를 기본으로 사용합니다. 기존 `ANDROID_HOME`(또는 `ANDROID_SDK_ROOT`), `ANDROID_USER_HOME`, `ANDROID_AVD_HOME`, `JAVA_HOME` 설정이 있으면 유지합니다. macOS의 JDK는 설정이 없을 때 `/usr/libexec/java_home -v 17`로 찾습니다.

설치된 AVD 중 `Pleos_Connect_v2_1` 또는 `Pleos_Connect_v2.1.0`을 자동으로 선택합니다. 다른 이름으로 만들었다면 `PLEOS_AVD_NAME="AVD 이름" ./scripts/start-emulator.sh`로 지정합니다. Pleos VHAL을 위해 항상 Cold boot로 실행합니다.

부팅이 끝난 뒤 저장소 루트에서 샘플을 빌드·설치·실행합니다.

```bash
./scripts/run-sample.sh
```

Virtual Console: <http://127.0.0.1:8088/>. 위 실행 스크립트가 ADB 포트 전달도 설정합니다. 에뮬레이터 연결을 다시 시작했다면 저장소 루트에서 아래 명령으로 복구합니다.

```bash
source scripts/env.sh
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

터미널에서 Android 도구를 직접 사용할 때는 저장소 루트에서 먼저 `source scripts/env.sh`를 실행합니다. SDK·JDK·AVD 경로가 일치하도록 설정됩니다.

Android Studio의 실행 대상은 **Pleos Connect v2.1.0** 또는 **Pleos_Connect_v2_1** 을 선택합니다. 일반 휴대폰 에뮬레이터에는 Pleos Vehicle Service가 없습니다.

## 설정 시 주의할 점

검증한 Gradle 실행 환경은 JDK 17입니다. IDE 자체는 기본 런타임으로 실행하고, **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**는 `temurin-17`을 사용합니다.

Pleos VHAL을 사용하려면 Cold boot가 필요합니다. 제공한 실행 스크립트는 Quick Boot 스냅샷 복원을 사용하지 않습니다.

시작 가이드와 샘플의 일부 설정에는 Vehicle SDK 2.3.1이 남아 있지만, 상세 SDK 문서와 Maven 저장소에서 확인한 2.3.2로 맞췄습니다. UI와 차량 API 구현은 공식 샘플 그대로입니다.

Playground 계정으로 프로젝트를 등록하면 팀과 SDK 접근 권한을 관리할 수 있습니다.

## 폼팩터 테스트

공식 Host Display Bridge 1.0.0 소스는 `tools/host-display-bridge`에 있습니다. 실행 파일이 없으면 `scripts/start-display-bridge.sh`가 `go build`로 만듭니다. 제공된 Go 테스트를 통과했고, 원본 ZIP의 Nexus SHA-1도 확인했습니다.

기존 에뮬레이터를 종료한 뒤 저장소 루트에서 폼팩터 테스트 전용 명령으로 실행합니다.

```bash
./scripts/start-form-factor-emulator.sh
```

부팅이 끝나면 저장소 루트의 별도 터미널에서 브리지를 실행하고, 테스트가 끝날 때까지 터미널을 유지합니다.

```bash
./scripts/start-display-bridge.sh
```

에뮬레이터의 FormFactorConsole이 열리고, PC 브라우저에서도 <http://127.0.0.1:8095/window-policy>로 사용할 수 있습니다. 브리지 주소는 `127.0.0.1:8096`, 인증된 에뮬레이터 gRPC 포트는 `8554`입니다. 토큰은 에뮬레이터의 로컬 발견 파일에서 자동으로 읽으며 출력하지 않습니다.

저장소 루트의 세 번째 터미널에서 다음 명령으로 테스트 화면을 만들 수 있습니다.

```bash
./scripts/form-factor.py create --preset connect-s-12-9 --orientation portrait
# DISPLAY2의 앱 목록에서 Vehicle SDK Sample 선택
./scripts/form-factor.py remove
./scripts/form-factor.py create --preset connect-s-14-6 --orientation landscape
# DISPLAY2의 앱 목록에서 Vehicle SDK Sample 선택
./scripts/form-factor.py remove
```

`remove`는 해당 화면에서 실행 중인 앱을 종료한 뒤 화면을 제거합니다. `status`로 연결 상태를 확인하고, `open-apps`로 앱 목록을 다시 열 수 있습니다.

DISPLAY2는 에뮬레이터의 슬롯 이름입니다. Android의 논리 디스플레이 ID는 재생성할 때 바뀌므로, ADB로 앱을 실행할 때는 CLI 출력의 `app_launcher.display_id`를 사용하세요.

검증한 프리셋은 세로 **628×855 / 160 DPI**와 가로 **1700×1185 / 200 DPI**입니다. 샘플의 화면 전환·터치 이동·조회 결과를 확인했으며, 세로 화면의 상세 제어는 스크롤해서 사용합니다. Android 화면의 입력 검증은 ADB 터치 입력으로 진행했습니다.

Linux NVIDIA 기기의 615.78.08 드라이버와 Emulator 37.2.12의 GPU 렌더링 경로에서 보조 화면 전환 중 SIGSEGV가 확인되어, 폼팩터 전용 명령에는 SwiftShader를 적용했습니다. 이 모드에서 두 프리셋의 생성·앱 실행·제거가 통과했습니다. 그래픽 성능은 GPU 모드보다 낮을 수 있으며, KVM CPU 가속은 계속 사용합니다. 일반 `start-emulator.sh`는 기존 GPU 모드를 유지합니다.

테스트가 끝나면 DISPLAY2를 제거하고 브리지 터미널에서 `Ctrl+C`를 누른 뒤 저장소 루트에서 포트 전달을 정리합니다.

```bash
source scripts/env.sh
adb -s emulator-5554 forward --remove tcp:8095
```

## 차량 상태 조회·실시간 구독 검증

부팅된 전용 에뮬레이터에 공식 샘플이 설치되어 있을 때 저장소 루트에서 실행합니다.

```bash
./scripts/verify-vehicle.py
```

검증 도구는 다음 동작을 실제 샘플 UI와 SDK 콜백으로 확인합니다.

1. 앞좌석 왼쪽 도어의 초기 상태를 저장합니다.
2. Virtual Console에서 상태를 바꾸고, 앱의 Refresh로 SDK 조회 결과를 확인합니다.
3. Start updates 후 상태를 두 차례 바꾸고, Refresh 없이 도착한 `Door update` 콜백을 확인합니다.
4. 구독을 해제하고 초기 도어 상태로 복원한 뒤 다시 조회합니다.

콘솔의 실제 신호 발행에는 활성 클라이언트가 필요합니다. 자동 검증은 실행 중 콘솔 세션을 유지하고 종료 시 정리합니다. 검증 과정에서 샘플 앱을 다시 시작하므로 샘플에서 편집 중인 값이 있다면 먼저 마무리하세요.

직접 신호를 바꾸려면 다음 명령을 사용합니다. 기본 대상은 `front_left`이며 `--area`로 다른 도어를 지정할 수 있습니다.

```bash
./scripts/vehicle-state.py status
./scripts/vehicle-state.py open
./scripts/vehicle-state.py close
```

열기·닫기 명령은 짧은 콘솔 세션으로 신호를 발행하고 콘솔의 상태를 다시 읽습니다. 앱의 SDK 반영까지 확인하려면 샘플의 Refresh 또는 실시간 구독을 사용하세요.

검증 결과는 `logs/vehicle-api-results.json`, 단계별 UI와 화면은 `logs/vehicle-*.xml`, `logs/vehicle-*.png`에 기록됩니다.

2026-10-26 검증에서는 콘솔에서 앞좌석 왼쪽 도어를 연 후 SDK 조회 값 `1`을 확인했고, 구독 중에는 Refresh 없이 `Door update: 0`, `Door update: 1` 콜백을 받았습니다. 구독 해제 후 초기 닫힘 상태 `0`으로 복원하고 다시 조회하는 과정까지 통과했습니다. 검증용 에뮬레이터와 브리지는 테스트 후 종료했습니다.

## 공식 자료

- [시작 가이드](https://document.pleos.ai/en/docs/pleos-only/getting-started)
- [에뮬레이터 설치](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator)
- [SDK 의존성 설정](https://document.pleos.ai/en/docs/pleos-only/connect-sdk-pleos/Vehicle/project-setup)
- [Virtual Console 설정](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/use-vehicle-emulator)
- [폼팩터 테스트](https://document.pleos.ai/en/docs/pleos-only/app-test-guide/form-factor-test-guide)
- [공식 Vehicle SDK 샘플](https://github.com/Pleos-Playground/pleos-sample-vehicle-app)
- [Playground 프로젝트 등록](https://document.pleos.ai/en/docs/pleos-only/create-my-project)


## 길동이앱 차량·음성 연동 검증

먼저 앱과 테스트 APK를 설치합니다. 아래 `-g`는 계측 시험에 필요한 차속·에너지 권한을 미리 부여합니다. 일반 설치에서는 앱의 **차량 정보 접근 허용**을 누릅니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
adb -s emulator-5554 install -r -g gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install -r -g gildongi-app/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 shell am instrument --user current -w -r dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
./scripts/verify-gildongi-sdk.py
```

계측 시험은 실제 차량 신호·TTS 완료/중지 후 재생과 기존 화면·Gleo 동작을 확인합니다. 직접 STT 계측 시험과 전용 마이크 주입 스크립트는 제거했습니다. 차량 검증 도구는 콘솔 세션을 유지하면서 P·D·0km/h·40km/h·R, 잔량 62%, 주행 가능 거리 286km를 앱 콜백과 화면으로 확인하고 원래 입력을 복원합니다. `logs/gildongi-sdk-verification/`에 결과를 남깁니다.

길동이앱은 직접 STT를 사용하지 않으며 Gleo로 음성 이동 상황을 받습니다([ADR 0011](adr/0011-gleo-only-voice-entry.md)). 시스템 Gleo의 마이크·설정은 변경하지 않습니다. 개발 시나리오는 Gleo 이동 상황 Intent와 차량 정보·TTS로 확인합니다. Intent 시험은 실제 Gleo 발화 인식 검증과 구분하며 물리 마이크 발화·실제 스피커 청취·실차 검증은 별도입니다. 제거 배경의 이전 재현 환경은 [에뮬레이터 STT 주입 기록](research/pleos-emulator-stt-injection-crash.md)을 봅니다.
