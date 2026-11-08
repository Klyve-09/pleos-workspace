# Pleos 한국어 STT 샘플

Pleos Connect 에뮬레이터에서 한국어 마이크 음성을 텍스트로 변환하는 최소 Android 앱입니다. Android Studio에서 이 디렉터리를 엽니다.

1. 화면에 준비 완료가 표시되면 **음성 인식 시작**을 누릅니다.
2. 한국어로 한 문장을 말합니다. 예: “안녕하세요. 음성 인식 테스트입니다.”
3. 화면에서 중간·최종 인식 결과와 입력 크기(RMS)를 확인합니다.
4. **중지**로 마이크 입력을 끝낼 수 있습니다. 최대 15초가 지나면 자동으로 중지합니다.

화면을 벗어나면 인식과 마이크 사용을 중지하고 리스너·SDK 연결을 해제합니다. 다시 돌아와도 자동으로 듣지 않습니다. 인식 결과는 명령을 실행하지 않고 화면에 표시합니다.

인식기와 인식 상태는 이 샘플 내부의 `dev.pleosws.sttsample.PleosSpeechRecognizer`에서 관리하고 SpeechToText SDK를 직접 참조합니다. 공통 STT 모듈은 제거했으며 길동이앱은 Gleo로 이동 상황을 받습니다([ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)).

인식기는 메인 스레드에서 사용하며 초기화는 8초, 인식 요청은 15초 제한을 둡니다. 인식 종료 이벤트 뒤에도 최종 결과를 기다리고 `COMPLETE`만 최종 결과로 소비합니다. 새 요청마다 SDK 객체를 교체해 이전 요청과 해제 후 콜백을 무시합니다.

## SDK 설정

- `ai.pleos.playground:SpeechToText:3.3.1`
- `SpeechToText(applicationContext, Mode.ON_DEVICE)`
- 초기화 성공 후 리스너 등록 → `setLocale(Locale.KOREA)` → 시작 버튼에서 `request()`
- 권한: `pleos.car.permission.STT_SERVICE`

앱이 직접 `AudioRecord`로 녹음하지 않고 Pleos Speech Service에 차량 마이크 인식을 요청합니다. `ON_DEVICE` 모드는 앱 등록, 클라이언트 ID·시크릿, 네트워크 연결이 필요 없습니다. Pleos 음성 서비스와 한국어 인식 모델이 설치된 Pleos Connect 에뮬레이터가 필요합니다.

## 에뮬레이터 마이크 설정

- Extended Controls → **Microphone**에서 호스트 오디오 입력을 켭니다. 에뮬레이터 버전에 따라 `Virtual microphone uses host audio input` 또는 `Enable Host Microphone Access`로 표시됩니다.
- Mac/Windows가 에뮬레이터의 마이크 접근을 요청하면 허용하고, 사용할 입력 장치를 확인합니다.
- 명령줄 실행 시 `-allow-host-audio` 옵션을 사용할 수 있습니다. 실행 중인 에뮬레이터를 종료한 뒤 저장소 루트에서 `./scripts/start-emulator.sh -allow-host-audio`로 시작합니다.
- 입력 크기가 거의 변하지 않고 결과가 없다면 호스트 마이크 입력과 에뮬레이터의 마이크 음소거 설정을 확인합니다. RMS는 dB 단위가 아닙니다.

## 빌드·설치·실행

JDK 17, Android SDK Platform 35, Build Tools 36.0.0을 사용합니다. 빌드 구성은 Gradle 9.8.0 / AGP 9.4.1 / AGP 내장 Kotlin이며 minSdk 28, targetSdk 35입니다. SDK 경로는 `ANDROID_HOME` 또는 git에서 제외되는 `local.properties`의 `sdk.dir`로 지정합니다.

저장소 루트에서 실행합니다.

```sh
source scripts/env.sh
./sample/pleos-sample-stt-app/gradlew -p sample/pleos-sample-stt-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r sample/pleos-sample-stt-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n dev.pleosws.sttsample/.MainActivity
adb -s emulator-5554 logcat -s PleosSttSample:I AndroidRuntime:E
```

- 앱 ID: `dev.pleosws.sttsample`
- 앱 런처 이름: **Pleos 한국어 STT**
- 개발 APK: `app/build/outputs/apk/debug/app-debug.apk`
- 기본 실행 대상: Pleos Connect v2.1.0 / Android 14 / API 34

## 공통 모듈 제거 후 빌드 확인 — 2026-11-08

인식기·인식 상태를 이 샘플 내부로 옮기고 SDK를 직접 참조한 뒤 `assembleDebug`, `lintDebug`가 통과했습니다. Lint 오류 0개·경고 10개이며 직접 STT 마이크 주입은 다시 실행하지 않았습니다. 빌드 로그는 Git 제외 `logs/gildongi-stt-module-removal-20261108/sample-build.log`에 있습니다.

## 음성 인식 검증 기록 — 2026-11-02

- macOS ARM64 / JDK 17에서 `assembleDebug`, `lintDebug` 성공. Lint 오류 0개, targetSdk·백업 설정 관련 경고 2개입니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a / 사용자 10에서 설치·SDK 초기화·`request()`의 `onReady`를 확인했습니다. 앱의 `STT_SERVICE` 권한만으로 동작하며, 앱에 별도의 Android 마이크 권한을 부여하지 않았습니다.
- TTS 샘플이 출력한 한국어 녹음을 16 kHz / 16-bit / mono로 변환하여 에뮬레이터의 인증된 로컬 gRPC 마이크 입력에 주입했습니다. 앱의 실제 `request()` 마이크 경로에서 중간 결과, `onEndedRecognition`, 최종 결과(`completed=true`)를 받았습니다.
- 최종 결과: `안녕하세요 플레우스 한국어 음성 출력 테스트입니다`. 시험 문장의 고유명사 `플레오스`는 `플레우스`로 인식했습니다.
- 입력이 없는 경우 15초 후 자동 중지 요청과 시작 버튼 복귀를 확인했습니다.
- Mac의 물리 마이크로 직접 말하는 경로는 이번 자동 검증에 포함하지 않았습니다. 위 마이크 설정을 적용한 뒤 직접 발화해 확인합니다.
- 로그와 화면은 git에서 제외된 루트 `logs/stt-sample-20261102/`에 있습니다.

## 공식 문서

- [SpeechToText 소개와 모드](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/SpeechToText/intro)
- [권한 선언](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/SpeechToText/declaring-permissions)
- [인식 결과 리스너](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/SpeechToText/result-listeners)
- [인식 시작과 중지](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/SpeechToText/start-and-stop)
- [에뮬레이터 마이크 설정](https://document.pleos.ai/docs/connect/guide/getting-started/application-development/configure-pleos-connect-emulator)
