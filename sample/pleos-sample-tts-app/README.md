# Pleos 한국어 TTS 샘플

Pleos Connect 에뮬레이터에서 한국어 음성 출력을 확인하는 최소 Android 앱입니다. Android Studio에서 이 디렉터리를 엽니다.

화면의 **한국어 음성 재생**을 누르면 다음 문장을 읽습니다.

> 안녕하세요. 플레오스 한국어 음성 출력 테스트입니다.

**중지**로 재생을 멈출 수 있습니다. 화면에 준비·합성·재생·완료·오류 상태를 표시하고, Logcat의 `PleosTtsSample` 태그에 이벤트를 남깁니다. 화면을 벗어나면 재생을 중지하고 SDK 연결과 리스너를 해제합니다. 다시 돌아오면 새 연결을 준비하며 자동으로 읽지는 않습니다.

길동이앱과 동일한 [`pleos/tts`](../../pleos/tts/README.md) 모듈을 사용합니다. 샘플은 화면과 사용자 조작만 담당합니다.

## SDK 설정

- `ai.pleos.playground:TextToSpeech:3.3.1`
- `TextToSpeech(applicationContext, Mode.ON_DEVICE)`
- 초기화 성공 후 리스너 등록 → `setLocale(Locale.KOREA)` → 버튼에서 `speak(text, true)`
- 권한: `pleos.car.permission.TTS_SERVICE`

`ON_DEVICE` 모드는 앱 등록, 클라이언트 ID·시크릿, 네트워크 연결이 필요 없습니다. Pleos 음성 서비스와 한국어 음성 모델이 설치된 Pleos Connect 에뮬레이터가 필요합니다. 일반 휴대폰 에뮬레이터는 실행 대상이 아닙니다.

## 빌드·설치·실행

JDK 17, Android SDK Platform 35, Build Tools 36.0.0을 사용합니다. 빌드 구성은 Gradle 9.8.0 / AGP 9.4.1 / AGP 내장 Kotlin이며 minSdk 28, targetSdk 35입니다. SDK 경로는 `ANDROID_HOME` 또는 git에서 제외되는 `local.properties`의 `sdk.dir`로 지정합니다.

저장소 루트에서 실행합니다.

```sh
source scripts/env.sh
./sample/pleos-sample-tts-app/gradlew -p sample/pleos-sample-tts-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r sample/pleos-sample-tts-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start -n dev.pleosws.ttssample/.MainActivity
adb -s emulator-5554 logcat -s PleosTtsSample:I AndroidRuntime:E
```

- 앱 ID: `dev.pleosws.ttssample`
- 앱 런처 이름: **Pleos 한국어 TTS**
- 개발 APK: `app/build/outputs/apk/debug/app-debug.apk`
- 기본 실행 대상: Pleos Connect v2.1.0 / Android 14 / API 34

소리가 들리지 않으면 에뮬레이터와 Mac/Windows의 출력 음량·음소거·출력 장치를 확인합니다. `onDone`은 SDK가 보고한 완료이므로 호스트 스피커에서 들리는지도 별도로 확인해야 합니다. TTS 출력에는 마이크 접근 설정이 필요하지 않습니다.

## 검증 기록 — 2026-11-02

- macOS ARM64 / JDK 17에서 `assembleDebug`, `lintDebug` 성공. Lint 오류 0개, targetSdk·백업 설정 관련 경고 2개입니다.
- Pleos Connect v2.1.0 / API 34 / arm64-v8a / 사용자 10에 설치하고 초기화·재생·중지·화면 복귀 후 재연결을 확인했습니다.
- `onReady` → `onStart` → `onDone` 수신과 `중지` 버튼의 `onStop`을 확인했습니다.
- 에뮬레이터의 인증된 로컬 gRPC 오디오 출력에서 22,050 Hz / 16-bit / mono 음성 파형 약 4초를 녹음했습니다. Mac의 실제 스피커 청취는 별도 확인 대상입니다.
- 로그와 화면, 녹음은 git에서 제외된 루트 `logs/tts-sample-20261102/`에 있습니다.

## 공식 문서

- [TextToSpeech 소개와 모드](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/TextToSpeech/intro)
- [초기화와 해제](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/TextToSpeech/initialization-and-release)
- [한국어 로케일](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/TextToSpeech/set-locale)
- [음성 합성 시작과 중지](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/TextToSpeech/start-and-stop)
