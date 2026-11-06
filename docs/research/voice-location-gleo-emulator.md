# 음성(TTS·STT)·위치·Gleo Interface의 에뮬레이터 동작 사실 확인

2026-11-07 정리: 시험용 소스가 있던 `prototypes/`를 삭제했습니다. 이 문서의 probe 소스 경로·실행 명령은 당시 실험 기록이며 현재 실행 안내가 아닙니다. 측정 결과와 로그 참조는 근거로 남깁니다.

조사일: 2026-10-30. 대상은 Pleos Connect Emulator v2.1.0(이미지 `release_connect_v2.1.0`, user 빌드), TextToSpeech·SpeechToText SDK 3.3.1, FusedLocation SDK 1.1.3, NaviHelper SDK 3.0.5입니다.

`docs/research/pleos-sdk-gaps.md` 3절에서 이미 확인한 내용(Playground의 "준비 중" 표시, TTS·STT 문서와의 모순, STT가 명령을 실행하지 않는다는 점)은 다시 적지 않습니다.

질문마다 첫 줄에 결론을 **동작함 / 조건부 / 안 됨 / 불명** 중 하나로 적습니다. 근거는 세 종류로 나눕니다.

| 표시 | 뜻 |
|---|---|
| **[문서]** | document.pleos.ai 원문 |
| **[실측]** | 에뮬레이터를 켜서 `adb`로 확인한 결과 |
| **[정적]** | 에뮬레이터 이미지에서 꺼낸 APK를 `aapt2`·`dexdump`로 읽은 결과. 코드를 실행해 본 것은 아닙니다. |

출처 약어는 다음과 같습니다.

| 약어 | 가리키는 곳 |
|---|---|
| `DOC` | `https://document.pleos.ai/docs/pleos-only/` |
| `EMU` | `https://document.pleos.ai/docs/connect/guide/getting-started/application-development/` |
| `M` | `logs/voice-location-gleo-20261030.txt` (실측 출력 발췌. `logs/`는 git 제외) |

## 조사 방법과 한계

- 문서는 curl로 HTML을 받아 `<article>` 본문만 텍스트로 바꿔 읽었습니다. TTS·STT·FusedLocation·NaviHelper의 가이드 페이지, Gleo Interface 5개 페이지, 에뮬레이터 설치·설정·Virtual Console 3개 페이지, 릴리스 노트 3개를 읽었습니다.
- 각 SDK의 **API Reference 하위 페이지는 서버 렌더링 HTML에 본문이 비어 있었습니다**(브라우저에서 그려지는 페이지). 그래서 API별 `@RequiresPermission` 같은 세부 명세는 확인하지 못했습니다.
- 에뮬레이터는 `./scripts/start-emulator.sh -no-window`로 켰습니다. 저장소 스크립트에 `-no-window`만 덧붙였고, 이 때문에 에뮬레이터는 헤드리스 바이너리(`qemu-system-x86_64-headless`)로 떴습니다. **이 모드에는 Extended Controls 창이 없어서** 문서의 "마이크 접근 설정" 단계를 실행할 수 없었습니다. 부팅까지 약 20초 걸렸고, 조사 후 `adb emu kill`로 껐습니다(`adb devices` 빈 목록 확인).
- 앱을 새로 만들어 설치하지 않았습니다. 그래서 SDK 호출 결과(소리가 실제로 나는지, 인식 결과가 오는지)는 직접 보지 못했습니다. 그 대신 시스템 서비스 상태, 로그, APK 구조를 확인했습니다.
- 시스템 설정과 AVD 설정은 바꾸지 않았습니다.

---

## 1. TTS: 에뮬레이터에서 소리가 나는가

**결론: 불명.** 앱을 설치해 `speak()`를 호출하지 않았기 때문에 소리가 나는지는 확인하지 못했습니다(미실측). 다만 On-device 엔진과 음성 모델은 이미지에 들어 있고, 시스템 앱들이 실제로 ON_DEVICE·HYBRID 모드로 연결해 쓰고 있습니다. 표준 `android.speech.tts.TextToSpeech`로 대신 소리를 내는 것은 **안 됨**(정적 분석)입니다.

### 모드별 필요 조건

| 모드 | 엔진 | 앱 등록 (클라이언트 ID·시크릿) | 네트워크 | 근거 |
|---|---|---|---|---|
| `ON_DEVICE` | 차량 On-device 엔진 | 필요 없음 | 필요 없음 | [문서] "네트워크 연결이 필요하지 않으며, 서버 기반 합성을 사용하지 않으므로 앱 등록이 필요하지 않습니다." (`DOC`connect-sdk-pleos/TextToSpeech/intro) |
| `HYBRID` (기본값) | 서버 우선, 네트워크 실패 시 On-device로 자동 전환 | 서버 합성에 필요 | 서버 합성에 필요 | [문서] 같은 페이지 |
| `SERVER` | 서버만 | 필요 | 필요. 실패 시 On-device로 넘어가지 않고 오류 | [문서] 같은 페이지 |

- 공통: manifest에 `pleos.car.permission.TTS_SERVICE`를 선언합니다(`DOC`connect-sdk-pleos/TextToSpeech/declaring-permissions). [실측] 이 권한은 `ai.pleos.playground.caas`가 정의하고 보호 수준은 **normal**입니다(`M`:30-32). 런타임 승인이 필요 없습니다.
- 서버 모드: `registerApp(clientId, clientSecret, OnServerConnectionListener)`를 호출하고 `onConnected()` 뒤에 `speak()`합니다(`DOC`connect-sdk-pleos/TextToSpeech/app-registration). 클라이언트 ID·시크릿은 Playground 프로젝트 정보의 "SDK > 클라이언트 ID / 클라이언트 시크릿 … (TextToSpeech, SpeechToText)"에 나옵니다. 그런데 같은 페이지가 TTS·STT를 "준비 중"으로 표시합니다(`DOC`create-my-project). 즉 **서버 모드에 필요한 자격 증명을 지금 발급받을 수 있는지는 불명**입니다.
- 지원 locale: ko-KR, en-US, fr-CA, es-US, es-MX (`DOC`connect-sdk-pleos/TextToSpeech/set-locale).

### 엔진이 에뮬레이터 이미지에 있는가: 있음

- [실측] TTS·STT를 처리하는 서비스는 `ai.pleos.playground.caas`(`/system_ext/app/AmbientAiService/`, versionName `4.2.10-coral-aosp`, Speech SDK 1.17.1)입니다(`M`:7, 41-42, 49).
- [정적] 이 APK에는 `lib/x86_64/libairspeech_tts.so`, `libairspeech_stt.so`, `libbackend-onnxruntime.so`가 들어 있습니다. 음성 모델은 별도 시스템 앱 `ai.pleos.gleoai.model.provider`(APK 약 1.4GB)의 `assets/libairspeech-sdk-connect-cas-android-1.17.1-release-assets.zip`(약 758MB)과 `…-connect-vr-spokesman-…zip`(약 669MB)에 있습니다.
- [실측] 부팅 시 모델 제공 앱이 `SHARE_SPEECH_FILE`을 보내고, 음성 서비스는 "version downgrade detected. skip model update"를 남깁니다(`M`:62-64). 모델이 이미 내부 저장소에 있다는 뜻으로 읽히지만, 앱 데이터 디렉터리는 user 빌드라 열어 보지 못했습니다.
- [실측] 시스템 앱이 SDK로 연결하는 로그가 있습니다. `ai.umos.drivingview`는 `initialize - ON_DEVICE`로 On-device TTS 바인더에 등록하고(`M`:47, 50), 내비 앱 `ai.umos.maps.android.navigation.app`은 `initialize - HYBRID`로 연결합니다(`M`:61). Gleo AI 앱은 SERVER 모드로 연결하며 서버 주소는 `connect-gw-coral.umos.ai`입니다(`M`:44, 48).

### 소리가 호스트 스피커로 나오는가: 불명

- AVD 설정은 `hw.audioOutput=yes`입니다(`~/.config/.android/avd/Pleos_Connect_v2_1.avd/config.ini:20`).
- [실측] 이번 실행의 에뮬레이터 출력에 `Could not init 'pa' audio driver`, 종료 시 `pulseaudio: Failed to initialize PA context`가 찍혔습니다(`M`:3-4). 호스트에는 PipeWire의 PulseAudio 호환 서버가 떠 있고 `pactl info`는 정상 응답했습니다. 이 실패가 헤드리스 실행이나 도구 실행 환경 때문인지, 평소 창 모드(`start-emulator.sh` 그대로)에서도 생기는지는 확인하지 않았습니다. 예전 `logs/emulator*.log`에는 같은 문구가 없지만, 그 로그가 걸러진 것일 수도 있습니다.
- 따라서 SDK가 오디오를 재생하더라도 노트북 스피커로 들리는지는 **불명**입니다.

### 표준 `android.speech.tts.TextToSpeech`로 대신할 수 있는가: 안 됨 [정적]

- [실측] 에뮬레이터의 표준 TTS 엔진은 하나뿐입니다. `cmd package query-services -a android.intent.action.TTS_SERVICE`의 결과는 `ai.pleos.playground.caas/.service.speech.SpeechService` 1개이고, `settings get secure tts_default_synth`는 `null`입니다(`M`:34, 38). Pico나 Google TTS 같은 다른 엔진은 없습니다.
- [정적] `SpeechService`는 `BaseAndroidSpeechService`를 거쳐 `android.speech.tts.TextToSpeechService`를 상속합니다. 그러나 `onSynthesizeText()`는 로그 한 줄을 남기고 바로 반환하며, `SynthesisCallback`의 `start()`·`audioAvailable()`·`done()`을 호출하지 않습니다. `onIsLanguageAvailable()`은 언어와 상관없이 0(`LANG_AVAILABLE`)을 반환합니다. 표준 API로 연결은 되지만 합성 음성은 나오지 않는 구조입니다. 실제로 실행해 보지는 않았습니다.
- 참고: targetSdk 30 이상 앱이 표준 TTS 엔진을 찾으려면 manifest `<queries>`에 `android.intent.action.TTS_SERVICE`를 넣어야 합니다(Android 패키지 공개 범위 규칙).
- 표준 API로 대신하는 것이 정책상 허용되는지는 `pleos-sdk-gaps.md` 3절대로 불명입니다.

---

## 2. STT: 노트북 마이크가 에뮬레이터로 들어가는가

**결론: 조건부.** 에뮬레이터 실행 옵션 `-allow-host-audio`나 Extended Controls의 마이크 토글을 켜야 호스트 마이크 소리가 들어갑니다. 저장소의 `start-emulator.sh`는 둘 다 하지 않습니다. 마이크 대신 PCM 파일을 넣는 SDK 기능(`sendAudio`, ON_DEVICE 전용)이 있습니다. 실제 인식 결과는 미실측입니다. 표준 `SpeechRecognizer`로 대신하는 것은 **안 됨**(정적 분석)입니다.

### 마이크 입력 조건

| 단계 | 상태 | 근거 |
|---|---|---|
| AVD 오디오 입력 | 켜져 있음 | `config.ini:19` `hw.audioInput=yes` |
| 게스트의 마이크 장치 | 있음 | [실측] `dumpsys media.audio_policy`에 `Built-In Mic`, `Built-In Back Mic`가 있습니다(`M`:96-97). |
| 호스트 마이크 → 게스트 전달 | **기본은 꺼짐** | 에뮬레이터 도움말: `-allow-host-audio` "Allows sending of audio from audio input devices. Otherwise, zeroes out audio." (`logs/emulator-help.txt`). `scripts/start-emulator.sh:7-9`에는 이 옵션이 없습니다. 따라서 이 스크립트로 켜면 마이크 입력은 0(무음)으로 들어갑니다. |
| 문서가 안내하는 방법 | Extended Controls | [문서] "에뮬레이터 패널에서 Extended Controls 화면을 엽니다. Microphone 메뉴 화면에서 오디오 입력을 수신하도록 설정합니다." (`EMU`configure-pleos-connect-emulator#마이크-접근-설정). 창 모드에서만 쓸 수 있습니다. 이번 헤드리스 실행에서는 쓰지 못했습니다. |
| 호스트 오디오 백엔드 | 불명 | 1절의 `pa` 드라이버 초기화 실패 참고. 마이크 입력도 같은 백엔드를 거치므로, 위 설정을 켜도 실제로 들어오는지는 확인하지 못했습니다. |

AVD 설정을 바꿀 필요는 없습니다. 마이크를 켜는 방법은 다음 둘 중 하나입니다(직접 실행하지 않았습니다).

1. 실행 명령에 옵션을 추가합니다. `start-emulator.sh`는 남는 인자를 그대로 넘기므로 `./scripts/start-emulator.sh -allow-host-audio`로 실행합니다.
2. 창 모드로 실행한 뒤 Extended Controls > Microphone에서 호스트 오디오 입력 사용 토글을 켭니다(Android 에뮬레이터 UI 기준 항목명은 "Virtual microphone uses host audio input"이며, 이 노트북에서 화면으로 확인하지는 않았습니다).

### 마이크 대신 오디오 파일 넣기

- [문서] SDK `sendAudio(ByteArray)` + `completeAudioSend()`: "차량 마이크 대신 앱이 보유한 PCM 오디오를 인식하려면 sendAudio()에 ByteArray를 전달합니다. 이 기능은 ON_DEVICE 모드에서만 사용할 수 있습니다." 예시는 16kHz·16bit·mono PCM을 3,200바이트(100ms) 단위로 나눠 보내고, 앱 `assets/test_audio.pcm`을 읽습니다(`DOC`connect-sdk-pleos/SpeechToText/sending-audio-data). 이 방법은 에뮬레이터 마이크 설정과 상관없습니다.
- [문서] Virtual Console(7개 도메인: Vehicle, Motion, ADAS, Convenience, Safety, Energy, Climate)에는 오디오나 음성 입력 항목이 없습니다(`DOC`app-test-guide/virtual-console-guide).
- 에뮬레이터 자체 기능: SDK에 들어 있는 `emulator/lib/emulator_controller.proto`에 `injectAudio(stream AudioPacket)`("Injects a series of audio packets into the Android microphone")와 `getMicrophoneState`/`setMicrophoneState`가 있습니다. 이 노트북에는 gRPC 클라이언트(grpcurl, Python grpcio)가 없어서 **미실측**입니다. Pleos 문서에는 이 방법이 나오지 않습니다.

### STT 모드별 조건

- 권한: `pleos.car.permission.STT_SERVICE`, 보호 수준 normal(`M`:27-29, `DOC`connect-sdk-pleos/SpeechToText/declaring-permissions).
- 모드와 등록 조건은 TTS와 같습니다. ON_DEVICE는 등록·네트워크가 필요 없고, SERVER와 HYBRID의 서버 인식에는 클라이언트 ID·시크릿이 필요합니다(`DOC`connect-sdk-pleos/SpeechToText/intro, …/app-registration).
- `request()`는 "차량 마이크로 음성 인식을 시작"하고 `stop()`으로 끝냅니다(`DOC`…/SpeechToText/start-and-stop). 오류 `MIC_ERROR`의 권장 조치는 "마이크 상태와 센서 개인정보 보호 설정을 확인합니다"입니다(`DOC`…/SpeechToText/error-code).
- [실측] Gleo AI 앱이 부팅 때 STT를 SERVER 모드로 초기화하고 UA 인증 초기화에 성공한 로그가 있습니다(`M`:103-105). 이것은 시스템 앱의 경로이고, 타사 앱이 쓰는 클라이언트 ID 방식과 같은지는 불명입니다.

### 표준 `SpeechRecognizer`로 대신할 수 있는가: 안 됨 [정적]

- [실측] 기본 음성 인식 서비스는 `voice_recognition_service=ai.umos.ambientai/.service.AmbRecognitionService`이고, `android.speech.RecognitionService`를 제공하는 서비스는 이것 1개뿐입니다. 레이블은 "Test Voice Interaction Service"입니다(`M`:36, 39).
- [정적] `AmbRecognitionService.onStartListening()`과 `onStopListening()`은 로그만 남기고 반환합니다. 콜백(`readyForSpeech`, `results` 등)을 호출하지 않으므로 표준 `SpeechRecognizer`는 결과를 받지 못합니다. 실행해서 확인하지는 않았습니다.

---

## 3. FusedLocation: 에뮬레이터에서 위치를 주입할 수 있는가

**결론: 동작함.** `adb emu geo fix`로 넣은 좌표가 Android 위치 제공자와 Pleos FusedLocationService 양쪽에 1초 안에 반영됐습니다. 앱에서 SDK 콜백을 받는 단계는 앱을 설치하지 않아 직접 보지 못했습니다.

### 실측

| 단계 | 결과 |
|---|---|
| 위치 사용 설정 | `cmd location is-location-enabled --user 10` → `true` (전면 사용자는 10번) |
| 주입 전 | gps·fused 제공자의 마지막 위치는 에뮬레이터 기본값 `39.237255,-123.150032`입니다(`M`:66-68). |
| Pleos 서비스의 구독 | `ai.pleos.playground.service.location.fused`(uid 1010117)가 Android **fused 제공자**에 1초 간격으로 등록돼 있고, 그 요청이 Android `com.android.location.fused`를 거쳐 **gps 제공자**로 이어집니다(`M`:69-71). 내비 앱도 gps와 fused 제공자에 등록합니다. |
| 주입 | `adb -s emulator-5554 emu geo fix 127.0 37.5` → `OK` (콘솔 인증 문제 없음) |
| 주입 후 Android | `dumpsys location`의 gps·fused·passive 마지막 위치가 모두 `37.500000,127.000000`으로 바뀌었습니다(`M`:74-76). |
| 주입 후 Pleos | FusedLocationService 로그에 `onLocationCallback data FusedLocationData(latitude=37.5, longitude=127.0, …)`가 다음 1초 주기에 찍히고, 이후 1초마다 반복됩니다(`M`:77-79). |

`FusedLocationData`의 필드(위도, 경도, 고도, heading, confidence, timestamp)는 문서의 `LocationData` 설명(위도, 경도, 고도, 진행 방향, 신뢰도, 타임스탬프)과 같습니다(`DOC`connect-sdk-pleos/FusedLocation/intro). Pleos 위치 서비스는 에뮬레이터의 표준 GNSS 값을 그대로 받아 씁니다.

### 그 밖의 주입 방법 (미실측)

- 에뮬레이터 콘솔의 `geo` 명령에는 Android 에뮬레이터 문서상 `geo nmea`도 있습니다. 이 노트북에서는 `adb emu help` 목록에 `geo`가 있는 것만 확인했습니다.
- Extended Controls > Location의 경로 재생, GPX·KML 불러오기는 창 모드에서만 쓸 수 있습니다. 이번 헤드리스 실행에서는 시험하지 못했습니다.
- gRPC `setGps(GpsState)`가 `emulator_controller.proto:136`에 있습니다.
- [문서] Virtual Console에는 위치·GPS 도메인이 없습니다(`DOC`app-test-guide/virtual-console-guide). Pleos 문서는 위치 주입 방법을 따로 안내하지 않습니다.

### 앱이 받기 위한 조건

- [문서] `ai.pleos.playground:FusedLocation:1.1.3`, 권한 `pleos.car.permission.FUSED_LOCATION`, 먼저 `isSupported()`를 확인한 뒤 `initialize()`합니다(`DOC`connect-sdk-pleos/FusedLocation/project-setup, …/declaring-permissions, …/initialization-and-release).
- [실측] `FUSED_LOCATION`의 보호 수준은 **dangerous**입니다(`M`:24-26). 앱이 런타임에 권한을 요청해야 하고, 테스트 때는 `adb shell pm grant <패키지> pleos.car.permission.FUSED_LOCATION`으로도 줄 수 있습니다(Android 일반 동작, 미실측).
- [문서] Playground에서는 FusedLocation이 "준비 중"입니다(`DOC`create-my-project). 에뮬레이터의 서비스는 동작하지만 배포 시 사용 승인이 필요한지는 불명입니다.

### 표준 `LocationManager`로는

- [실측] 주입한 값이 Android gps·fused 제공자에 반영됐으므로, 표준 `LocationManager`(ACCESS_FINE_LOCATION)로도 같은 값을 받을 수 있는 상태입니다. 앱 쪽에서 실제로 받아 보지는 않았습니다.
- [문서] FusedLocation 문서는 "Android의 ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION … 위치 접근 정책은 이 SDK 문서에서 별도로 보장하지 않습니다"라고 씁니다(`DOC`connect-sdk-pleos/FusedLocation/declaring-permissions).

---

## 4. Gleo Interface: 음성 명령이 앱까지 오는가

**결론: 불명.** Gleo AI 앱은 에뮬레이터에 들어 있고 실행 중이며, 문서가 말하는 `schema.json` 스캔과 콜백 수신기도 실제로 있습니다. 그러나 이번 실측에서 Gleo 대화를 시작시키지 못했고, 타사 앱의 스키마가 로컬에서 바로 등록되는지, 음성 명령이 타사 앱까지 전달되는지는 확인하지 못했습니다.

### Gleo Interface의 구조 [문서]

- Gleo AI와 타사 앱이 "차량 내에서 사용자의 음성 명령을 처리하기 위해 서로 상호작용하는 방식을 정의하는 인터페이스"입니다. LLM이 앱이 정의한 function call을 만들어 앱을 호출하는 function calling 방식이며, "OpenAI의 function calling 메커니즘과 유사"합니다. "현재 가이드는 개발이 진행됨에 따라 지속적으로 개선될 예정입니다."(`DOC`app-integration-guide/guide/core-concepts)
- 앱이 할 일은 세 가지입니다.
  1. **App Schema**: `assets/schema.json`. 필드는 `packageName`, `appDescription`, `version`(앱 마켓 등록 버전), `actionCalls`(**최대 3개**)입니다. 각 function은 이름(대문자와 `_`), 영어 description, parameters(string/number/boolean/array, enum은 문자열만), `component`(`"activity"`면 `startActivity`, `"service"`면 `sendBroadcast`)를 가집니다(`DOC`app-integration-guide/guide/app-capability).
  2. **Action 수신**: function 이름마다 manifest에 `<intent-filter><action android:name="ADD_REMINDER"/>…`를 선언합니다(`DOC`app-integration-guide/guide/deliver-schema). Gleo는 `action`을 Intent action으로, `packageName`을 `setPackage`로 쓰고, 파라미터는 `ACTION_PARAM` extra에 JSON 문자열로 넣습니다(`DOC`app-integration-guide/guide/examples).
  3. **Callback**: 앱은 `ai.pleos.playground.intent.action.APP_ACTION_RESPONSE` 브로드캐스트에 `packageName`과 `response`(JSON: `functionName`, `status`=success/asking/fail, `message`(영어), `mode`=voice/beep/silent, `data`)를 담아 보냅니다. Gleo는 7초 뒤 Action을 취소합니다(`DOC`app-integration-guide/guide/action_callback, …/examples).
- 등록 절차: "App Schema를 전달받으면, 당사 가이드라인을 준수하는지 검토합니다. 승인 후에는 통합이 자동으로 활성화됩니다." Gleo AI 앱은 부팅 때 한 번 모든 앱의 `assets/schema.json`을 읽어 DB에 저장하고, AAOS에서는 설치·삭제 때 갱신합니다(`DOC`app-integration-guide/guide/deliver-schema). 별도 권한 선언 요구는 문서에 없습니다.
- Playground 릴리스 노트(2026-10-19): "LLM SDK 제공을 종료합니다. Gleo AI와의 연동이 필요한 경우 Gleo Interface를 이용할 수 있습니다."(`DOC`release-note/playground-release-note)

### 에뮬레이터에 Gleo AI가 있는가: 있음 [실측]

- Gleo AI 앱은 `ai.umos.ambientai`(versionCode 169)입니다. 기본 어시스턴트(`voice_interaction_service`, `assistant`)로 지정돼 있고 부팅 후 실행 중입니다(`M`:35, 101-102). 모델 제공 앱 `ai.pleos.gleoai.model.provider`도 있습니다(`M`:12). [정적] 이 APK에서 확인한 모델 파일은 1절의 음성 자산 zip 두 개이고, LLM 실행 라이브러리(`libllama.so`, `libggml*.so`)는 Gleo 앱 APK 안에 있습니다.
- 부팅 로그에 `[Schema] Loaded schema.json from ai.umos.vehiclecontrol / ai.umos.mediaapp / ai.umos.maps.android.navigation.app`이 있습니다(`M`:51-55). 문서의 부팅 스캔 동작이 에뮬레이터에서도 일어납니다. 로그의 스캔 대상 목록 이름이 "InstalledPackages System App Packages"라서, **타사(비시스템) 앱도 스캔하는지, 검토·승인 없이 로컬 스키마가 바로 쓰이는지는 불명**입니다.
- Gleo 앱은 패키지 추가·교체·삭제 브로드캐스트를 받는 수신기를 등록해 두었습니다(`dumpsys activity broadcasts`).
- 콜백 수신기: Gleo 앱의 동적 수신기에 `ai.pleos.playground.intent.action.APP_ACTION_RESPONSE`가 있고, 이 필터에는 `requiredPermission` 표시가 없습니다(`M`:80-86). 반면 manifest에 선언된 `ai.umos.gleo.permission.APP_ACTION`은 signature 보호 수준입니다(`M`:88). 이 권한이 어디에 쓰이는지는 확인하지 않았습니다.
- Gleo 서버 연결: 서버는 `https://connect-gw-coral.umos.ai`이고, 부팅 시 `GleoAppTokenManager: initializeToken. accessToken: , tokenExpireTime: 0`으로 토큰이 비어 있었습니다(`M`:45-46). 이후 로그인 여부는 확인하지 않았습니다.

### 실제로 음성 명령이 앱까지 가는가: 확인 못 함 [실측]

- `adb shell input keyevent KEYCODE_VOICE_ASSIST`를 한 번 보냈습니다. Gleo 앱은 `CLOSE_SYSTEM_DIALOGS (reason=assist)`만 받았고, 대화 상태 변화(Listening 등) 로그는 없었습니다. 8초 뒤 화면에도 Gleo 패널이 없었습니다(`M`:90-94, `logs/gleo-assist-attempt.png`). 다른 호출 방법(PTT 브로드캐스트 등)은 시도하지 않았습니다.
- 위 2절대로 기본 실행에서는 마이크 입력이 0이므로, 음성 명령 경로 전체를 시험하려면 최소한 `-allow-host-audio`가 필요합니다.

### 텍스트나 adb로 흉내 내는 방법

- [문서] Pleos 문서에는 Gleo 없이 시험하는 방법, 텍스트로 명령을 넣는 방법, 에뮬레이터에서의 동작 안내가 **없습니다**.
- 문서의 Intent 형식에서 유도할 수 있는 방법(문서에 적힌 시험 방법은 아님): Gleo가 보내는 것은 평범한 Android Intent이므로 앱 수신부는 adb로 같은 Intent를 보내 시험할 수 있습니다. 예: `adb shell am start -a ADD_REMINDER -p <패키지> --es ACTION_PARAM '{"title":"미팅"}'`, `component="service"`면 `am broadcast`. 이렇게 하면 앱 쪽 처리만 확인하고, Gleo의 LLM 해석과 응답 생성은 확인하지 못합니다. 미실측입니다.
- [정적] Gleo 앱에 문서에 없는 `ai.umos.intent.action.VR_TEST_COMMAND` 수신기가 있습니다. 명령 목록(`ReqACLConnect`, `ReqCall`, `ReqSetRadioFrequency`, `ReqToastMessage`, `ReqVehicleCarProperty` 등 37개)에 자유 텍스트 발화를 넣는 명령은 없습니다. 내부 시험용으로 보이며 공개 인터페이스가 아닙니다.

### 공모전에서 쓸 수 있는가: 불명

- 문서상 스키마는 Pleos 측 검토·승인 뒤 활성화되고, `version`은 "Pleos 앱 마켓에 등록된 애플리케이션 버전"입니다(`DOC`app-integration-guide/guide/app-capability, …/deliver-schema). 공모전 기간에 이 검토를 받을 수 있는지 안내하는 문서는 찾지 못했습니다.
- 에뮬레이터에서 승인 없이 로컬 스키마가 동작하는지는 위와 같이 불명입니다.

---

## 5. NaviHelper·Vehicle 문서의 관련 에뮬레이터 제약

**결론: 불명.** 문서에는 SDK별 에뮬레이터 제약이 따로 적혀 있지 않습니다. 에뮬레이터에 Navi Service와 내비 앱은 있지만, NaviHelper로 연결해 경로 탐색까지 되는지는 확인하지 못했습니다.

- [문서] Vehicle, NaviHelper, TTS, STT, FusedLocation 소개 페이지 모두 같은 "Emulator setup" 6단계(소프트웨어 요구사항, 에뮬레이터 설치, AVD, Virtual Console, **마이크 접근 설정**, Cold boot)를 안내합니다. SDK별 에뮬레이터 제약은 따로 적혀 있지 않습니다.
- [문서] "NaviHelper 요청은 Pleos Connect Navigation 앱에 전달됩니다. … 실제로 전달되는 이벤트는 Navigation 앱의 구현과 현재 상태에 따라 달라질 수 있습니다."(`DOC`connect-sdk-pleos/NaviHelper/intro). 오류 코드에 `CAUSE_SEARCH_ROUTE`("경로 탐색 서버에서 오류")가 있습니다(`DOC`…/NaviHelper/error-handling).
- [실측] 이미지에 Navi Service(`ai.pleos.playground.service.navi`)와 내비 앱 `Navi42`(`ai.umos.maps.android.navigation.app`)가 있고(`M`:9-10), 내비 앱은 부팅 후 실행되며 gps·fused 위치를 구독하고 HYBRID TTS에 연결합니다. NaviHelper 권한 3개(`NAVI_ROUTE`, `NAVI_ROUTE_SEARCH`, `NAVI_CUSTOM_MAP`)는 모두 normal입니다(`M`:15-23).
- [실측] 헤드리스 실행의 화면 캡처에서 내비 지도 영역은 비어 있고 "수정구 시흥동"이라는 위치 표시만 보였습니다(`logs/gleo-assist-attempt.png`). 지도가 비어 있는 이유(헤드리스 렌더링, 지도 데이터, 네트워크)와 NaviHelper로 경로 탐색이 실제로 되는지는 **불명**입니다. 앱이 없어 `NaviHelper.initialize()`도 호출하지 않았습니다.
- [문서] 에뮬레이터 v2.1.0 릴리스 노트에서 제거된 기능은 LLM SDK, CRN, 블루투스 동글 연동입니다. 음성·위치 관련 변경은 없습니다(`DOC`release-note/emulator-release-note).
- 이번 실행 중 logcat에 `sdv_vhal_rust … SecureStorageError … Connection refused`가 2초마다 찍혔습니다. 음성·위치 동작과의 관계는 확인하지 않았습니다.

---

## 1차 프로토타입에서 음성과 위치를 쓸 수 있는가 (사실 정리)

위치는 에뮬레이터에서 `adb emu geo fix`로 좌표를 넣으면 Android 위치 제공자와 Pleos FusedLocationService에 1초 안에 반영되는 것을 확인했고, 앱 쪽 SDK 콜백 수신만 미확인입니다. FusedLocation 권한은 dangerous라 런타임 승인이 필요하고, Playground에서는 이 SDK가 여전히 "준비 중"입니다. 음성은 On-device TTS·STT 엔진과 모델이 이미지에 들어 있고 시스템 앱이 ON_DEVICE·HYBRID 모드로 쓰고 있으며, ON_DEVICE 모드는 문서상 등록과 네트워크가 필요 없습니다. 그러나 타사 앱에서 소리가 실제로 나는지, 인식 결과가 오는지는 확인하지 못했고, 이번 실행에서는 에뮬레이터의 호스트 오디오(PulseAudio) 초기화가 실패했습니다. 마이크 입력은 기본 실행 옵션에서 무음으로 들어가며 `-allow-host-audio`나 Extended Controls 토글이 필요하고, 마이크 없이 PCM 파일을 넣는 `sendAudio`는 ON_DEVICE 모드에서 쓸 수 있습니다. 표준 Android TTS와 표준 `SpeechRecognizer`는 이 이미지에서 각각 하나뿐인 엔진이 실제 처리를 하지 않는 구조(정적 분석)라 대체 수단이 되지 않습니다. 서버 모드에 필요한 클라이언트 ID·시크릿은 지금 발급되는지 불명입니다. Gleo Interface는 Gleo AI 앱과 스키마 스캔, 콜백 수신기가 에뮬레이터에 있지만, 타사 앱의 스키마가 승인 없이 쓰이는지와 음성 명령이 앱까지 오는지는 확인하지 못했고, 문서에는 Gleo 없이 시험하는 방법이 없습니다.

---

## 실측 2 (2026-10-31)

시험용 앱 `prototypes/voice-probe/`(Kotlin, 버튼과 logcat 태그 `VoiceProbe`)를 만들어 에뮬레이터 v2.1.0에 설치하고 SDK를 직접 호출했습니다. 앱은 `adb shell am start -n dev.pleosws.voiceprobe/.MainActivity --es cmd <tts|stt-file|stt-mic|navi|navi-trip|navi-route|loc|seat>`로 움직입니다. 에뮬레이터는 처음에 `./scripts/start-emulator.sh` 그대로 창 모드로 켰고, 마이크 시험 때만 `-allow-host-audio`를 붙여 다시 켰습니다. AVD와 시스템 설정은 바꾸지 않았고, 끝난 뒤 `adb emu kill`로 껐습니다. 로그는 모두 `logs/`(git 제외)에 있습니다.

| 항목 | 결론 | 한 줄 요약 |
|---|---|---|
| TTS ON_DEVICE | **동작함** | 등록 없이 한국어 문장이 합성되고 콜백이 오며, 소리가 노트북 스피커로 나옵니다. |
| STT ON_DEVICE, 파일 입력 | **동작함** | `sendAudio`로 넣은 한국어 PCM이 정확한 문장으로 인식됩니다. |
| STT ON_DEVICE, 마이크 입력 | **조건부** | 마이크 열기까지는 됩니다. 호스트 소리를 게스트 마이크로 넣는 데는 실패했습니다. |
| NaviHelper | **동작함** (경로 주행 시뮬레이션은 **안 됨**) | 경로 요청, 남은 시간·거리, 회전 안내가 옵니다. 내비 위치를 움직이는 방법은 찾지 못했습니다. |
| FusedLocation | **동작함** | 앱 콜백으로 1초마다 위치가 오고, `geo fix` 주입이 반영됩니다. |
| 덤: 차속 | **동작함** | Virtual Console HTTP로 차속을 넣으면 주행 상태로 바뀌고, 비DO 앱 화면이 막힙니다. |
| 덤: 좌석·벨트 | **조건부** | 1·2열 5좌석만 있습니다. 3열은 지원하지 않습니다. |

### 1. TTS ON_DEVICE: 동작함

- `TextToSpeech(context, Mode.ON_DEVICE)` → `initialize(listener)` → `onSuccess` 뒤 `addEventListener`·`setLocale(Locale.KOREA)`·`speak(text, true)` 순서입니다. `registerApp` 없이 됩니다.
- 콜백: `onReady`, `onStart`, `onDone`이 모두 옵니다. 정차 중 실행은 `logs/voice-probe-tts-20261031.txt:1185`(onDone), 주행 중(40km/h, 앱 화면이 막힌 상태) 실행은 `logs/voice-probe-driving-tts-20261031.txt:569,577,858`(onReady, onStart, onDone)입니다. 문장 하나가 약 4초 걸렸습니다.
- 서비스 쪽 로그: 화자 `seoyoon`, `ko_KR`, 모델 로드 727ms, 22,050Hz mono로 재생합니다(`logs/voice-probe-tts-20261031.txt` 첫 실행 기록은 덮어써졌고, 같은 내용이 매 실행 반복됩니다).
- 소리: 창 모드에서는 지난번 헤드리스 실행의 `Could not init 'pa' audio driver`가 나오지 않았고, `qemu-system-x86_64`가 호스트 PipeWire에 재생 스트림을 엽니다. 그 스트림만 `parec --monitor-stream`으로 녹음해 약 6.5초 분량의 음성 파형을 얻었습니다(`logs/tts-capture-ondevice.wav`). 지난번 오디오 실패는 헤드리스 실행 때문이었습니다.
- 주의할 점 세 가지:
  1. `speak()`의 두 번째 인자는 `isFinal`입니다. `false`로 부르면 스트리밍 입력이 끝나지 않은 것으로 보고 문장 앞부분만 읽은 뒤 `onDone`을 보내지 않습니다.
  2. 그렇게 끝나지 않은 스트림은 앱 프로세스가 죽은 뒤에도 서비스에 남아, 다음 요청 때 앞에 붙어 재생됐습니다. 아래 STT 입력에 문장이 두 번 들어간 이유입니다.
  3. `initialize()` 전에 `addEventListener()`를 부르면 `UninitializedPropertyAccessException`으로 앱이 죽습니다(문서의 사용 순서와 다름).

### 2. STT ON_DEVICE

**파일 입력: 동작함.** 위 TTS 녹음을 16kHz·16bit·mono PCM 7.5초(`logs/stt-input.pcm`)로 바꿔 앱 에셋에 넣고, `request()` 없이 3,200바이트씩 100ms 간격으로 `sendAudio()` 한 뒤 `completeAudioSend()`를 불렀습니다.

- 0.4초마다 부분 결과가 오고, 마지막에 `final=true text=목적지까지 남은 시간은 15분입니다 안녕하세요 목적지까지 남은 시간은 15분입니다`가 왔습니다(`logs/voice-probe-stt-file-20261031.txt:916`(첫 부분 결과), `:1513`(최종 결과)). 숫자는 "15분"처럼 아라비아 숫자로 나옵니다.
- 입력이 실시간 속도라 결과도 음성 길이만큼 걸립니다.

**마이크 입력: 조건부.**

- 기본 실행(`start-emulator.sh` 그대로): `request()`로 마이크가 열리고(`isMicrophonePrivacyEnabled: false`, `Built-In Mic` 오디오 패치) `onReady`가 오며, 8초 동안 녹음하지만 인식 결과는 없습니다(`logs/voice-probe-stt-mic-20261031.txt:59,82,108,422`). 지난 조사대로 호스트 입력이 0으로 들어가는 상태입니다.
- `-allow-host-audio`로 다시 켜면 `qemu`가 호스트에 녹음 스트림을 엽니다. 이 노트북은 헤드폰을 쓰고 있어서 스피커→마이크로 소리를 돌릴 수 없었습니다. 그래서 임시 가상 오디오 장치(`module-null-sink`)를 만들어 qemu 녹음 스트림을 그쪽으로 옮기고 같은 음성을 재생했습니다. 그래도 STT의 RMS는 4.6~5.0에 머물렀고 인식 결과가 없었습니다(`logs/voice-probe-stt-mic-hostaudio-20261031.txt:877,1027,1189`). 가상 장치는 시험 뒤 바로 지웠습니다.
- 사람 손이 필요한 다음 단계: 창 모드 에뮬레이터의 Extended Controls(⋯) > Microphone에서 "Virtual microphone uses host audio input"을 켜고, 노트북 마이크에 직접 말해 봅니다. 그 뒤 앱의 `stt-mic` 버튼을 누르면 됩니다.

### 3. NaviHelper: 경로·남은 시간은 동작함, 경로 주행 시뮬레이션은 안 됨

- `NaviHelper(context).initialize(onSuccess, onFailure)`가 바로 성공합니다.
- 조회: `onCurrentLocationInfo 37.4127212,127.094681 addr=수정구 시흥동`, `onRouteStateInfo routing=false mode=SAFE_GUIDING terms=true`(`logs/voice-probe-navi-20261031.txt:107,109`).
- `requestTrip(서울역)` → 0.4초 뒤 `onTripInfo distance=23799 eta=2144 soc=96`(`:335`). 경로를 시작하지 않고 거리·시간·도착 배터리를 받을 수 있습니다.
- `requestRoute(서울역)` → 약 6.5초 뒤 `onRouteStarted name=서울역 duration=2100 distance=23000 toll=700`, `onNavigationStatus ROUTE_DRIVE`, `TBT [TURN_RIGHT 700.0 대왕판교IC 방면, …]`, `onDrivingInfo dest=서울역 remainSec=2100 remainM=23000`(`:1771,1804,2047,2089`). 내비 화면에도 경로와 회전 안내가 뜹니다(`logs/voice-probe-navi-route.png`). 지도 바탕은 비어 있습니다. `onRouteStarted` 직후 `onRouteEnded`도 한 번 왔는데 이유는 확인하지 않았습니다.
- `onCurrentRoadSpeedLimit`은 1초마다 오지만 값은 0이었습니다(위치가 도로 위에 있지 않은 상태).
- **경로 주행 시뮬레이션: 안 됨.** 내비 앱(`GpsLocationSource`)이 에뮬레이터 GNSS가 만드는 NMEA 문장을 모두 `NMEA checksum mismatch: expected=47`로 버립니다(`logs/voice-probe-navi-drive-20261031.txt:28,30`). 에뮬레이터 GNSS HAL이 체크섬을 늘 `*47`로 붙이는 것으로 보입니다. `geo fix`와, 체크섬을 맞춰 보낸 `geo nmea` 둘 다 HAL이 같은 방식으로 다시 만들어서 내비 위치는 출발점에서 움직이지 않았고, 남은 시간도 바뀌지 않았습니다. 내비 화면에서 모의 주행 메뉴도 찾지 못했습니다. Virtual Console에서 차속을 올려도 내비 위치는 움직이지 않았습니다.
- 정리: 출발 전 "남은 시간·거리"를 받아 쓰는 데는 문제가 없습니다. 시연 영상에서 남은 시간이 줄어드는 장면을 보이려면 앱 안에 가짜 진행 값을 두어야 합니다.

### 4. FusedLocation: 동작함

- `isSupported()=true`, `initialize()` 뒤 `getLastKnownLocation`·`registerFusedLocationCallback`으로 1초마다 `onChanged`가 옵니다. `adb emu geo fix 126.9707 37.5547`을 넣자 다음 주기에 `37.554698…,126.970698…`로 바뀌었습니다(`logs/voice-probe-loc-seat-20261031.txt:28,636`).
- 권한 `FUSED_LOCATION`은 dangerous라 시험에서는 `pm grant --user 10`으로 줬습니다.
- 리스너 `onChanged(location: LocationData?)`의 인자는 nullable입니다. non-null로 쓰면 컴파일되지 않습니다.
- 내비 위치와 FusedLocation 위치는 서로 다릅니다. 같은 시점에 FusedLocation은 주입 좌표를, 내비는 출발점을 가리켰습니다.

### 덤 1. 차속과 주행 제한: 동작함

- Virtual Console의 HTTP API(`http://127.0.0.1:8088`)에 `PUT /vehicle/gear?gear=Drive`, `PUT /vehicle/controls?speed=40`을 보내면(세션 유지용 `POST /browser/session?client=…`를 1초마다) 클러스터가 40km/h를 표시하고 `CarDrivingStateService`가 0(정차)→1(공회전)→2(주행)로 바뀝니다. 가속 페달 값(`accelerator=60`)만으로는 차속이 오르지 않았습니다.
- 주행 상태가 되자 시험 앱 화면이 "주행 중에는 사용할 수 없습니다."로 가려졌습니다(`logs/voice-probe-speed.png`). 이때도 앱의 TTS는 정상으로 끝까지 읽었습니다(1절).
- `adb shell cmd car_service get-property-value`는 "requires non-user build"로 막혀 있어 차속을 셸에서 읽지는 못했습니다. `pleos.car.permission.CAR_SPEED`는 설치만으로 승인됩니다(normal).

### 덤 2. 좌석 점유·벨트: 조건부

- `checkSeatOccupancyCapabilities`와 `checkSeatBeltBuckledCapabilities` 모두 지원 좌석이 `ROW_1_LEFT, ROW_1_RIGHT, ROW_2_LEFT, ROW_2_CENTER, ROW_2_RIGHT` 5개입니다(`logs/voice-probe-loc-seat-20261031.txt:925,947`).
- 3열(`ROW_3_*`)은 `area ID … not supported for property ID: SEAT_BELT_BUCKLED / SEAT_OCCUPANCY`로 실패합니다(`:1128` 등). 이 에뮬레이터는 5인승(아이오닉 5 모델) 기준입니다.
- 초기값: 운전석 비어 있음, 조수석과 2열 3석 착좌, 벨트는 모두 풀림입니다(`:1030` 등).
- Virtual Console 카탈로그(63개 항목)에는 좌석 점유(운전석, 조수석, 2열 좌우) 토글이 있지만 **벨트 토글은 없습니다**. 벨트 값을 바꿔 보는 시험은 하지 못했습니다.
