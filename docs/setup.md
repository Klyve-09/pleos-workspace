# 개발 환경 설정

이 노트북에서 공식 Vehicle SDK 샘플을 빌드하고 Pleos Connect 전용 에뮬레이터에서 실행할 수 있도록 설정했습니다.

## 메인 앱 — ganeunjung

제출용 메인 프로젝트는 `ganeunjung/`, 앱 모듈은 `ganeunjung/app/`입니다. Android Studio에서 `ganeunjung/`을 엽니다. 프로젝트 구조와 릴리스 서명·APK 내보내기는 [메인 프로젝트 안내](../ganeunjung/README.md)를 봅니다.

```sh
# 저장소 루트에서 실행
./ganeunjung/gradlew -p ganeunjung :app:assembleDebug :app:lintDebug
adb install -r ganeunjung/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.pleosws.ganeunjung/.MainActivity
```

메인 앱은 A2UI와 함께 빌드하기 위해 Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 / compileSdk 37.1을 사용합니다. JDK 17과 Android SDK Platform 37.1, Build Tools 36.0.0이 필요하며, 실행 대상은 Pleos Connect API 34입니다. SDK 경로는 `ANDROID_HOME` 또는 `ganeunjung/local.properties`의 `sdk.dir`로 설정합니다. macOS 기본 SDK 경로는 `~/Library/Android/sdk`, Linux는 `~/Android/Sdk`입니다.

아래는 기존 공식 샘플의 환경과 검증 기록입니다. `scripts/run-sample.sh`는 샘플용이며, 메인 앱에는 위 명령을 사용합니다.

## 실행

앱 런처에서 **Android Studio (Pleos)** 를 실행하면 샘플 프로젝트가 열립니다. 터미널에서는 다음 명령을 사용합니다.

```bash
cd ~/pleos-workspace
./scripts/open-studio.sh
```

에뮬레이터를 종료했다면 저장소 루트의 별도 터미널에서 실행합니다.

```bash
./scripts/start-emulator.sh
```

스크립트는 macOS에서 `~/Library/Android/sdk`와 `~/.android/avd`, Linux에서 `~/Android/Sdk`와 `${XDG_CONFIG_HOME:-~/.config}/.android/avd`를 기본으로 사용합니다. 기존 `ANDROID_HOME`(또는 `ANDROID_SDK_ROOT`), `ANDROID_USER_HOME`, `ANDROID_AVD_HOME`, `JAVA_HOME` 설정이 있으면 유지합니다. macOS의 JDK는 설정이 없을 때 `/usr/libexec/java_home -v 17`로 찾습니다.

설치된 AVD 중 `Pleos_Connect_v2_1` 또는 `Pleos_Connect_v2.1.0`을 자동으로 선택합니다. 다른 이름으로 만들었다면 `PLEOS_AVD_NAME="AVD 이름" ./scripts/start-emulator.sh`로 지정합니다. Pleos VHAL을 위해 항상 Cold boot로 실행합니다.

부팅이 끝난 뒤 샘플을 빌드·설치·실행합니다.

```bash
cd ~/pleos-workspace
./scripts/run-sample.sh
```

Virtual Console: <http://127.0.0.1:8088/>. 위 실행 스크립트가 ADB 포트 전달도 설정합니다. 에뮬레이터 연결을 다시 시작했다면 아래 명령으로 복구합니다.

```bash
source ~/pleos-workspace/scripts/env.sh
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

Android Studio의 실행 대상은 **Pleos Connect v2.1.0** 또는 **Pleos_Connect_v2_1** 을 선택합니다. 일반 휴대폰 에뮬레이터에는 Pleos Vehicle Service가 없습니다.

## 기존 Linux 설치 구성

- Android Studio Rabbit 1, 2026.2.1.8: `~/.local/share/pleos/android-studio`
- 빌드 JDK: Eclipse Temurin 17.0.21, `~/.local/share/pleos/jdk-17`
- Android SDK: `~/Android/Sdk`, Platform 34·35, Build Tools 35.0.0
- Android Emulator 37.2.12, KVM 하드웨어 가속
- Pleos Connect v2.1.0 전용 이미지: Android 14 / API 34 / x86_64, 저장소 revision 2
- AVD: `~/.config/.android/avd/Pleos_Connect_v2_1.avd`
- AVD 설정: 2560×1440, RAM 4GB, CPU 4개, GPU host, Cold boot
- 공식 샘플: `samples/vehicle-sdk`
- 샘플 구성: Vehicle SDK 2.3.2, Gradle 8.10.2, AGP 8.8.2, Kotlin 2.0.0, compile/target SDK 35, minSdk 28

터미널에서 Android 도구를 직접 사용할 때는 먼저 `source ~/pleos-workspace/scripts/env.sh` 를 실행합니다. SDK·JDK·AVD 경로가 일치하도록 설정됩니다. 기존 Quest/Unreal 개발용 SDK와 별도로 설치했습니다.

## 확인 결과 — 2026-10-25

- `assembleDebug` 성공, APK 설치 및 실행 성공
- Android Studio Gradle JDK를 `temurin-17`로 지정하고 Gradle sync 성공
- 전용 에뮬레이터 부팅 완료, Vehicle Service 2.3.22 확인
- Door Position capability 조회 성공, ROW_1_LEFT 범위 0..1 확인
- `getCurrentDoorPosition` 성공: 현재 값 0
- Virtual Console 포트 8088 HTTP 200 응답
- 설치 파일의 공식 SHA-256 또는 SHA-1 체크섬 검증 완료

APK: `samples/vehicle-sdk/app/build/outputs/apk/debug/app-debug.apk`

빌드·실행 기록과 확인 화면은 `logs/`에 있습니다. `logs/door-position.png`는 에뮬레이터의 실제 화면입니다.

## 설정 시 주의할 점

Android Studio에 포함된 Java 25는 이 샘플의 Gradle 8.10.2와 호환되지 않습니다. IDE 자체는 기본 런타임으로 실행하고, **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**는 `temurin-17`을 사용합니다.

Pleos VHAL을 사용하려면 Cold boot가 필요합니다. 제공한 실행 스크립트는 Quick Boot 스냅샷 복원을 사용하지 않습니다.

시작 가이드와 샘플의 일부 설정에는 Vehicle SDK 2.3.1이 남아 있지만, 상세 SDK 문서와 Maven 저장소에서 확인한 2.3.2로 맞췄습니다. 샘플의 minSdk도 배포 요건에 맞게 23에서 28로 올렸습니다. UI와 차량 API 구현은 공식 샘플 그대로입니다.

공모전 앱 개발을 시작할 때는 앱 이름·applicationId를 정하고 필요한 차량 권한을 선택하세요. Playground 계정으로 프로젝트를 등록하면 팀과 SDK 접근 권한을 관리할 수 있습니다.

## 폼팩터 테스트

공식 Host Display Bridge 1.0.0 소스와 빌드된 실행 파일은 `tools/host-display-bridge`에 있습니다. 제공된 Go 테스트를 통과했고, 원본 ZIP의 Nexus SHA-1도 확인했습니다.

기존 에뮬레이터를 종료한 뒤 폼팩터 테스트 전용 명령으로 실행합니다.

```bash
cd ~/pleos-workspace
./scripts/start-form-factor-emulator.sh
```

부팅이 끝나면 별도 터미널에서 브리지를 실행하고, 테스트가 끝날 때까지 터미널을 유지합니다.

```bash
cd ~/pleos-workspace
./scripts/start-display-bridge.sh
```

에뮬레이터의 FormFactorConsole이 열리고, PC 브라우저에서도 <http://127.0.0.1:8095/window-policy>로 사용할 수 있습니다. 브리지 주소는 `127.0.0.1:8096`, 인증된 에뮬레이터 gRPC 포트는 `8554`입니다. 토큰은 에뮬레이터의 로컬 발견 파일에서 자동으로 읽으며 출력하지 않습니다.

세 번째 터미널에서 다음 명령으로 테스트 화면을 만들 수 있습니다.

```bash
cd ~/pleos-workspace
./scripts/form-factor.py create --preset connect-s-12-9 --orientation portrait
# DISPLAY2의 앱 목록에서 Vehicle SDK Sample 선택
./scripts/form-factor.py remove
./scripts/form-factor.py create --preset connect-s-14-6 --orientation landscape
# DISPLAY2의 앱 목록에서 Vehicle SDK Sample 선택
./scripts/form-factor.py remove
```

`remove`는 해당 화면에서 실행 중인 앱을 종료한 뒤 화면을 제거합니다. `status`로 연결 상태를 확인하고, `open-apps`로 앱 목록을 다시 열 수 있습니다. Hyprland에서는 DISPLAY2 창을 화면 안으로 옮기고 크기를 조정합니다.

DISPLAY2는 에뮬레이터의 슬롯 이름입니다. Android의 논리 디스플레이 ID는 재생성할 때 바뀌므로, ADB로 앱을 실행할 때는 CLI 출력의 `app_launcher.display_id`를 사용하세요.

검증한 프리셋은 세로 **628×855 / 160 DPI**와 가로 **1700×1185 / 200 DPI**입니다. 샘플의 화면 전환·터치 이동·조회 결과를 확인했으며, 세로 화면의 상세 제어는 스크롤해서 사용합니다. 기록은 `logs/formfactor-results.json`, 화면은 `logs/formfactor-portrait.png`, `logs/formfactor-landscape.png`에 있습니다. Android 화면의 입력 검증은 ADB 터치 입력으로 진행했습니다.

이 노트북의 NVIDIA 615.78.08 드라이버와 Emulator 37.2.12의 GPU 렌더링 경로에서 보조 화면 전환 중 SIGSEGV가 확인되어, 폼팩터 전용 명령에는 SwiftShader를 적용했습니다. 이 모드에서 두 프리셋의 생성·앱 실행·제거가 통과했습니다. 그래픽 성능은 GPU 모드보다 낮을 수 있으며, KVM CPU 가속은 계속 사용합니다. 일반 `start-emulator.sh`는 기존 GPU 모드를 유지합니다.

테스트가 끝나면 DISPLAY2를 제거하고 브리지 터미널에서 `Ctrl+C`를 누른 뒤 포트 전달을 정리합니다.

```bash
source ~/pleos-workspace/scripts/env.sh
adb -s emulator-5554 forward --remove tcp:8095
```

## 차량 상태 조회·실시간 구독 검증

부팅된 전용 에뮬레이터에 공식 샘플이 설치되어 있을 때 실행합니다.

```bash
cd ~/pleos-workspace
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
