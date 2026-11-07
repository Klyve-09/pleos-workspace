# 길동이앱 · Gildongi App

길동이앱은 여행이나 출근처럼 지금 이동 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱입니다.

현대자동차그룹 차량용 앱 개발 공모전 출품작입니다. Pleos Connect에서 동작합니다.

메인 Android 프로젝트는 **`gildongi-app/`**, 앱 모듈은 **`gildongi-app/app/`**입니다. 앱 ID는 `dev.klyves.pleos.gildongi`, Gleo 호출 이름은 **길동이**입니다. 실제 차량 잔량·주행 가능 거리를 표시하고 한국어로 읽습니다. Home 좌측에 Pleos 현재 위치와 카카오 지도·길안내를 표시합니다. 확인된 정차 중 목적지를 선택하고 안내를 시작할 수 있으며, 주행·신호 대기·상태 미확인 때는 지도·안내를 읽기 전용으로 남기고 추천 카드와 조작을 숨깁니다. Gleo 문장은 제목과 추천 맥락에 반영하며 자동으로 목적지를 정하지 않습니다. 오른쪽 장소 추천은 미리보기입니다. 앱 내부 음성 명령 연결은 실험 단계이며 직접 STT 검증은 보류했습니다.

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
- SDK: Vehicle 2.3.2, SpeechToText·TextToSpeech 3.3.1, NaviHelper 3.0.5, FusedLocation 1.1.3, Kakao 길찾기 SDK 1.12.8-hotfix05
- UI: Jetpack Compose, 공통 Pleos A2UI 라이브러리(AndroidX 1.0.0-alpha02·프로토콜 v0.9.1), Pleos 가이드 기반 주간·야간 테마
- 빌드: Gradle 9.8.0, AGP 9.4.1, Kotlin 2.4.20, JDK 17
- minSdk 28, compileSdk 37.1, targetSdk 35

2026-11-07에 새 이름·패키지로 Debug·Diagnostics·테스트 APK 빌드, Lint·Spotless·제출 산출물 생성을 통과했습니다. Pleos API 34 / arm64-v8a 에뮬레이터 계측 테스트 14개와 공통 색상 단위 테스트 5개가 통과했고, 한국어·영어 표시명과 실제 Gleo 음성 진입을 확인했습니다. 음성 진입은 Yuna TTS 1회이며 `글레오` 호출어 감지는 제외했습니다. 자세한 범위와 이전 검증은 [검증 기록](gildongi-app/docs/verification.md)을 봅니다.

차량·음성 공통 모듈 연결 후 추가 검증에서 단위 테스트 4개, 계측 테스트 16개, 콘솔 신호·화면 확인 8개가 통과했습니다. 직접 STT 시험 4개는 에뮬레이터 마이크 주입 중 native 종료가 발생해 사용자 요청으로 보류했습니다. 기기 마이크·Gleo 입력이나 앱 기능 기본값을 끄는 변경은 적용하지 않았습니다. 최신 범위와 화면은 [검증 기록](gildongi-app/docs/verification.md#차량음성-공통-모듈-연결--2026-11-07)을 봅니다.

2026-11-08에는 A2UI 공통 라이브러리 연결 후 앱·카탈로그의 빌드·Lint, 단위 테스트 9개, Pleos API 34 계측 33회와 차량 상태별 화면 4회를 확인했습니다. 기존 직접 음성 주입 시험 1개는 건너뛰었습니다. 추천 미리보기의 A2UI 저장·다음 선택과 Gleo 맥락·차량 제한을 검증한 범위는 [최신 A2UI 검증 기록](gildongi-app/docs/verification.md#a2ui-공통-라이브러리-연결--2026-11-08)을 봅니다.

## 필요한 설정

저장소 전체를 체크아웃한 뒤 Android Studio에서 `gildongi-app/`을 열고 Android SDK Platform 37.1과 Build Tools 36.0.0을 설치합니다. 공통 모듈이 있는 루트 `pleos/`도 빌드에 필요합니다. 터미널 빌드에는 `ANDROID_HOME`을 설정하거나 `gildongi-app/local.properties`에 `sdk.dir`을 지정합니다. 기본 실행과 차량 정보 읽기는 외부 API 키 없이 동작합니다. 처음 실행한 뒤 **차량 정보 접근 허용**에서 차속·에너지 권한을 허용합니다. 지도에서는 **위치 사용 허용**으로 정확한 Android 위치와 Pleos 위치 권한을 허용합니다.

`gildongi-app/local.properties`에 `kakao.nativeAppKey=발급받은_네이티브_앱_키`를 추가하고 Kakao에 앱 패키지와 APK 서명의 키 해시를 등록합니다. 이 파일은 Git에서 제외됩니다. 지도·경로 요청에는 네트워크가 필요합니다. 정차 중 **목적지 선택**에서 장소를 고르거나 이름·좌표를 입력한 뒤 **안내 시작**을 누릅니다. 화면을 벗어나면 길안내와 위치 구독이 종료됩니다.

차량 상태는 Virtual Console(`http://127.0.0.1:8088/`)에서 바꿉니다. 에뮬레이터 실행 후 `adb forward tcp:8088 tcp:8088`로 포트를 연결합니다. 앱은 차량 상태를 읽기만 합니다. 에뮬레이터의 값 변경은 별도 검증 도구가 담당합니다.

앱 내부 음성 명령은 Jev 중계 서버 URL이 있어야 합니다. 기본 빌드에서는 비활성화하며, Gleo의 이동 상황 접수와 별개입니다. 제공 키는 APK에 넣지 않습니다. 에뮬레이터용 로컬 중계와 debug 설정은 [중계 도구 안내](tools/jev-relay/README.md), 차량·음성 기능과 검증 방법은 [메인 프로젝트 안내](gildongi-app/README.md)를 봅니다.

개발 환경 설치와 에뮬레이터 스크립트 설명은 [설정 문서](docs/setup.md)를 봅니다.
