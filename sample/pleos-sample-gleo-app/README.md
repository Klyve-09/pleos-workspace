# pleos-sample-gleo-app

**샘플 라디오** — Gleo AI의 App Schema → Action → 앱 처리 → Callback 흐름을 확인하는 독립 Android 샘플입니다.

공식 라디오 예제를 바탕으로 만들었습니다. 실제 방송 음원이나 차량 라디오 하드웨어를 사용하지 않고, 앱 내부의 데모 상태와 방송국 5개를 다룹니다. 별도 Gleo SDK, API 키, 앱의 마이크 권한은 필요하지 않습니다. 음성 인식은 에뮬레이터의 Gleo AI가 담당합니다.

Intent 해석·Action 이름 정규화·Callback 전송은 공통 모듈 [`pleos/gleo`](../../pleos/gleo/README.md)를 사용합니다. 라디오 상태와 명령 검증은 이 샘플이 소유하며, 다른 앱은 샘플에 직접 의존하지 않고 공통 모듈을 사용합니다. 빌드하려면 저장소 전체와 `pleos/`의 상대 위치를 유지해야 합니다.

## 실행 환경

- JDK 17
- Android SDK Platform 35
- Gradle 8.10.2 / Android Gradle Plugin 8.8.2 / Kotlin 2.0.0
- Pleos Connect Emulator 2.1.0, Android 14 / API 34
- Android 최소 버전 API 28

Android Studio에서 이 디렉터리를 프로젝트로 엽니다. Mac의 일반적인 SDK 위치는 `~/Library/Android/sdk`이고, `ANDROID_HOME` 또는 git에서 제외되는 `local.properties`의 `sdk.dir`로 지정할 수 있습니다.

```sh
# 이 README가 있는 디렉터리에서 실행
./gradlew :app:assembleDebug
adb -s emulator-5554 install --user 10 -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user 10 -n dev.pleosws.gleosample/.MainActivity
```

Pleos의 현재 운전자 사용자는 보통 `10`이며, `adb shell am get-current-user`로 실제 값을 확인합니다. 위 명령의 사용자 ID는 해당 값으로 바꾸세요.

**Debug APK:** `app/build/outputs/apk/debug/app-debug.apk`

## 화면에서 확인하기

- FM/AM 버튼으로 데모 밴드를 전환합니다.
- 방송국을 선택하거나 주파수를 입력해 데모 재생 상태를 바꿉니다.
- 이름·밴드·주파수로 방송국을 검색합니다.
- Callback의 `voice` / `beep` / `silent` 응답 방식을 선택합니다.
- 하단 **연동 기록**을 펼치면 요청 파라미터, 처리 결과, Callback JSON, 전송 여부와 처리 시간이 표시됩니다.

화면 버튼은 같은 앱 로직을 실행하는 **로컬 테스트**입니다. Gleo에서 시작한 대화가 아니므로 Callback을 보내지 않습니다. 외부 Intent는 Callback 전송 여부를 기록하지만, 전송되었다는 사실만으로 Gleo가 응답을 수락했다고 표시하지 않습니다.

## App Schema와 수신 경로

`app/src/main/assets/schema.json`은 최대 3개 Action, 영어 description, 파라미터 타입과 필수 항목을 선언합니다.

| Function | 파라미터 | component | 수신부 |
| --- | --- | --- | --- |
| `SWITCH_SAMPLE_BAND` | `band: "FM" 또는 "AM"` | `service` | `GleoActionReceiver` |
| `SEARCH_SAMPLE_STATION` | `searchTerm: string` | `activity` | `MainActivity` |
| `PLAY_SAMPLE_FREQUENCY` | `frequency: number` | `service` | `GleoActionReceiver` |

**`component="service"`는 Android Service 시작이 아니라 `sendBroadcast()`를 뜻합니다.** 공개 Action을 받는 BroadcastReceiver가 필요합니다.

현재 에뮬레이터의 실제 음성 시험에서 Gleo가 `dev.pleosws.gleosample.SWITCH_SAMPLE_BAND`처럼 호출 대상의 패키지명을 Action 앞에 붙이는 동작을 확인했습니다. Manifest와 파서는 가이드의 짧은 Action 이름과 이 전체 이름을 모두 지원합니다.

`ACTION_PARAM`의 JSON 객체 문자열을 기본으로 읽으며, 예제의 이중 인코딩 JSON 문자열과 문서 설명의 개별 Intent extra도 처리합니다. 잘못된 JSON·타입·범위는 `fail`, 누락된 필수 값이나 여러 검색 후보는 `asking`으로 반환합니다.

FM은 데모 범위 `87.5–108 MHz` 또는 `87500–108000 kHz`, AM은 `531–1602 kHz`를 허용합니다. 이 값은 샘플의 검증 범위입니다. 데모 방송국 이름은 실제 방송국을 의미하지 않습니다.

## Callback

외부 Action을 처리하면 다음 Broadcast를 보냅니다.

```text
action: ai.pleos.playground.intent.action.APP_ACTION_RESPONSE
extras:
  packageName: dev.pleosws.gleosample
  response: Callback JSON 문자열
```

`response`에는 Schema와 같은 원래 function 이름, `status`, 완전한 영어 문장인 `message`, `mode`, JSON 객체 **배열 문자열**인 `data`를 넣습니다. 앱 처리는 동기적으로 짧게 끝나며, Gleo의 7초 제한 안에 응답하도록 구현했습니다.

화면 재생성에서는 기존 외부 Action을 다시 실행하거나 Callback을 중복 전송하지 않습니다.

## ADB로 Action 전송하기

JSON이 Android 셸에서 손상되지 않도록 인자를 따로 인용하는 보조 스크립트를 제공합니다.

```sh
python3 scripts/send-action.py SWITCH_SAMPLE_BAND --params '{"band":"AM"}'
python3 scripts/send-action.py SEARCH_SAMPLE_STATION --params '{"searchTerm":"뉴스"}'
python3 scripts/send-action.py PLAY_SAMPLE_FREQUENCY --params '{"frequency":91.9}'

# 문서의 짧은 Action 이름, 개별 extra, 이중 JSON 형식 확인
python3 scripts/send-action.py SWITCH_SAMPLE_BAND --bare --transport extras --params '{"band":"FM"}'
python3 scripts/send-action.py SEARCH_SAMPLE_STATION --transport quoted-json --params '{"searchTerm":"드라이브"}'

# 필수 값 누락(asking), 잘못된 값(fail)
python3 scripts/send-action.py PLAY_SAMPLE_FREQUENCY --params '{}'
python3 scripts/send-action.py PLAY_SAMPLE_FREQUENCY --params '{"frequency":-1}'
```

기기가 여러 대면 `--serial emulator-5554`를 지정합니다. 기본 사용자는 현재 운전자입니다. 이 스크립트는 실제 Activity/Receiver와 Callback 생성까지 검사하며, Gleo 음성 해석과 대화의 최종 수락은 별도 실제 음성 시험에서 확인해야 합니다.

## 자동 검사

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
python3 scripts/verify-emulator.py --serial emulator-5554 --skip-build
```

`verify-emulator.py`를 `--skip-build` 없이 실행하면 빌드·단위 테스트·Lint도 함께 수행합니다.

계측 테스트는 현재 Android 사용자에게 앱과 테스트 APK를 설치하고, 이 샘플의 데모 상태·연동 기록만 초기화합니다. 다음을 확인합니다.

- Schema의 모든 Action이 Manifest의 올바른 Activity/Receiver로 해석되는지
- 실제 Broadcast/Activity, Callback JSON 배열 형식, 7초 이내 처리
- 기본·패키지명 포함 Action, 개별 extra·JSON·이중 JSON
- 필수 값 누락, 잘못된 JSON, 비정상 숫자 처리
- 화면 버튼 조작과 Activity 재생성 후 상태 유지·중복 호출 방지

결과와 화면은 `build/verification/`에 저장됩니다. 단위 테스트 보고서는 `app/build/reports/tests/testDebugUnitTest/`, Lint 보고서는 `app/build/reports/lint-results-debug.html`입니다.

### 현재 점검 결과

Mac mini / Pleos Connect Emulator 2.1.0 / Android 14(API 34) / 운전자 사용자 10에서 확인했습니다.

- 단위 테스트 13개 통과
- 에뮬레이터 계측·화면 테스트 11개 통과
- Debug APK 및 테스트 APK 빌드 성공, Lint 오류 0개
- Gleo 로그에서 이 앱의 `schema.json` 로딩 확인
- 한글 검색어 `뉴스`, `드라이브`의 실제 Activity 전달과 Callback 생성 확인
- 실제 마이크의 한국어 발화 → Gleo → 앱의 AM 전환 → Callback 수신 → Gleo 음성 응답 완료 확인

2026-11-01 실제 음성 시험에서 “샘플 라디오에서 AM으로 바꿔줘”가 `SWITCH_SAMPLE_BAND`와 `band="AM"`으로 해석되었습니다. 앱은 AM 810 kHz로 전환하고 50ms 안에 Callback을 전송했습니다. Gleo가 `Thinking` 상태에서 응답을 수신한 뒤 `appAction.result` 처리와 TTS 완료를 기록한 것까지 확인했습니다. 상세 결과는 `build/verification/voice-results.json`, 로그는 `voice-session.txt`, 최종 화면은 `voice-success.png`입니다.

실제 음성 시험 항목은 AM 전환입니다. 검색과 주파수 선택은 계측 테스트와 ADB 전송으로 확인했습니다.

## 한글 지원과 명령 예시

앱 화면, 데모 방송국 이름, 검색어는 한글을 지원합니다. Gleo를 호출한 다음 아래처럼 한국어로 요청할 수 있습니다.

| 기능 | 한국어 요청 예시 |
| --- | --- |
| 밴드 변경 | “샘플 라디오에서 AM으로 바꿔줘”, “샘플 라디오에서 FM으로 바꿔줘” |
| 방송국 검색 | “샘플 라디오에서 드라이브 찾아줘”, “샘플 라디오에서 뉴스 찾아줘” |
| 주파수 선택 | “샘플 라디오에서 91.9 메가헤르츠 선택해줘”, “샘플 라디오에서 810 킬로헤르츠 선택해줘” |

Schema의 설명과 Callback의 `message`는 공식 가이드에 맞춰 영어로 작성했습니다. 사용자 발화와 검색어를 영어로 제한하는 설정은 아닙니다. 실제 음성 해석과 최종 안내 언어는 에뮬레이터의 Gleo 설정과 응답에 따라 확인해야 합니다. “재생 중지”는 현재 화면 버튼으로 제공하며 Gleo Action에는 등록하지 않았습니다.

## Gleo에서 실제 음성으로 확인하기

1. 앱을 현재 운전자 사용자에게 설치하고 한 번 실행합니다.
2. Gleo AI가 설치되어 있고 기본 어시스턴트로 설정된 Pleos 에뮬레이터를 사용합니다.
3. 호스트 마이크를 연결하고 에뮬레이터의 **Extended Controls → Microphone → Virtual microphone uses host audio input**을 켭니다.
4. 에뮬레이터의 음성 버튼이나 “글레오”로 Gleo를 호출한 뒤, 아래 명령을 말합니다.

```text
샘플 라디오에서 AM으로 바꿔줘
샘플 라디오에서 드라이브 찾아줘
샘플 라디오에서 91.9 메가헤르츠 선택해줘
```

단독 명령이 기본 차량 라디오로 연결되면 **“샘플 라디오에서”**를 포함하세요. 화면의 외부 Action 기록, 상태 변화, Gleo의 완료 응답을 함께 확인해야 실제 연동 성공으로 판단할 수 있습니다.

필요하면 터미널의 `adb shell cmd voiceinteraction show`로 기본 어시스턴트 세션을 열 수 있습니다. 로컬 에뮬레이터의 Schema 로딩과 실제 배포를 위한 Pleos 측 Schema 검토·승인은 별개입니다.

## 코드 위치

| 파일 | 역할 |
| --- | --- |
| `app/src/main/assets/schema.json` | Gleo에 노출할 기능 3개 |
| `MainActivity.kt` | 화면, Activity Action 수신 |
| `gleo/GleoActionReceiver.kt` | Broadcast Action 수신 |
| `gleo/GleoContract.kt` | 파라미터 해석, 앱 로직 호출, Callback 전송 |
| `radio/RadioEngine.kt` | Android에 의존하지 않는 라디오 데모 동작 |
| `radio/RadioStore.kt` | 상태·최근 20개 기록·진단 스냅샷 저장 |

## 공식 참고 자료

- [Gleo Interface](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/core-concepts)
- [App Schema](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/app-capability)
- [Callback Schema](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/action_callback)
- [Intent·Callback 예제](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/examples)
- [Schema 전달](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/deliver-schema)
- [라디오 앱 예제](https://document.pleos.ai/docs/pleos-only/app-integration-guide/use-cases/radio-app)
