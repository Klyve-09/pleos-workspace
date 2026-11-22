# 개발 환경 설정

**기준:** 개발·빌드·Pleos 에뮬레이터 실행은 macOS 전용. 명령은 macOS Bash 기준.
저장소 전체 체크아웃 → Android Studio에서 `gildongi-app/` 열기. 명령은 저장소 루트에서 실행.
관련 문서: [앱 안내](../gildongi-app/README.md) · [검증](verification.md) · [데모 안내](../apk/데모_주행_매뉴얼.md)

## SDK·JDK

| 항목 | 설정 |
|---|---|
| 개발 장비 | Mac mini M1 · 메모리 16GB에서 빌드·테스트·실행 |
| Android SDK | Platform 37.1 · Build Tools 36.0.0 |
| 빌드 | Gradle 9.8.0 · AGP 9.4.1 · Kotlin 2.4.20 |
| JDK | Launcher 17 · Daemon 25 · 바이트코드 타깃 17 |
| Android Studio | Gradle JDK `temurin-17` |
| SDK 경로 | `ANDROID_HOME` 또는 Git 제외 `gildongi-app/local.properties`의 `sdk.dir` |
| SDK 기본값 | macOS `~/Library/Android/sdk` |

도구 경로 설정 (터미널마다 실행):

```sh
source scripts/env.sh
```

- `env.sh`: 기존 설정 유지, macOS의 JDK 17 자동 탐색

## 실행

| 항목 | 기준 |
|---|---|
| 대상 | Pleos Connect v2.1.0 · Android 14/API 34 · arm64-v8a |
| 부팅 | 항상 Cold boot (VHAL). 차량 서비스는 Pleos 에뮬레이터 필요 |
| 기본 AVD | `Pleos_Connect_v2_1` 또는 `Pleos_Connect_v2.1.0` |
| 다른 AVD | `PLEOS_AVD_NAME="AVD 이름" ./scripts/start-emulator.sh` |
| Virtual Console | <http://127.0.0.1:8088/> |

**1. 에뮬레이터 실행** (전용 터미널, 부팅 완료까지 대기)

```sh
./scripts/start-emulator.sh
```

**2. 빌드·설치·실행** (별도 터미널)

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

- 에뮬레이터 재연결 시 포트 전달 다시 설정
- 차량 상태는 콘솔·별도 검증 도구로 변경. 앱은 차량 정보 읽기만 함

**3. GPS·차량 신호 재생**
- 절차: [데모 안내](../apk/데모_주행_매뉴얼.md)
- Extended Controls: GPS 입력
- `follow.py`: 기어·차속 등 차량값 입력

## 앱 권한·지도 설정

**권한**
- 첫 실행에서 기어 P·플랫폼 제한 해제 확인 시 함께 요청: 차속·에너지 · Android 위치 · Pleos 위치
- 시스템 권한창에서 허용: 앱 사용 중 정확한 위치 · 차량 정보 접근
- 거절 후 재허용: 시스템의 길동이앱 권한 설정
- Pleos Connect v2.1.0은 Pleos 위치 권한을 **알 수 없는 작업**으로 표시

**지도·길안내 준비**
1. Git 제외 `gildongi-app/local.properties`에 `kakao.nativeAppKey` 설정
2. Kakao에 앱 패키지·APK 서명 키 해시 등록
3. 네트워크·유효한 국내 위치 준비
4. P·0km/h·UX 제한 없음에서 **목적지 선택 → 안내 시작**

- 지도: Kakao 내장형 SDK
- 위치 경로: GPX → 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS. 차량 차속·기어와 별개

**추천 설정**

| 경우 | 설정 |
|---|---|
| 받은 debug·공모전 release APK | 추천 설정 포함. 추가 설정 없음 |
| 직접 빌드 | 받은 키를 `local.properties`에 입력. 키 변경 시 다시 빌드. 항목: [추천 설정](../gildongi-app/README.md#정차-중-추천-시연) |
| Gleo 이동 상황 접수 · 차량 정보 TTS | Jev 설정 불필요 |

- 직접 STT 미사용 ([ADR 0011](adr.md#adr-0011))

## 길동이앱 차량·음성 연동 검증

**debug 계측**

1. 앱·테스트 APK 빌드 후 현재 운전자 프로필에 설치 (`-g`: 계측용 런타임 권한 사전 부여)

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
adb -s emulator-5554 install --user current -r -g gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 install --user current -r -g gildongi-app/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5554 forward tcp:8088 tcp:8088
```

2. Virtual Console에서 P·0km/h 입력과 활성 콘솔 세션 유지
3. 기본 계측 실행 (Home · Gleo · 실행 상태 · 저장 · 고지 · 차량 · TTS)

```sh
adb -s emulator-5554 shell am instrument --user current -w -r -e class dev.klyves.pleos.gildongi.HomeScreenTest,dev.klyves.pleos.gildongi.JourneyContextIntegrationTest,dev.klyves.pleos.gildongi.app.entry.JourneyEntryModelTest,dev.klyves.pleos.gildongi.OpenSourceNoticesTest,dev.klyves.pleos.gildongi.SdkIntegrationTest,dev.klyves.pleos.gildongi.SpeechCaptionIntegrationTest dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
```

**지도 계측** `NavigationIntegrationTest`
- 필요: 지도 키 · 위치 권한 · 유효한 GPS · 정차 입력
- 실행: 같은 명령에 `-e class dev.klyves.pleos.gildongi.NavigationIntegrationTest -e liveNavigation true` 지정

**공모전 release 계측**
- `-PtestBuildType=release`: 계측·단위 테스트 대상을 release로 변경. 앱은 debuggable 아님
- 서명: Git 제외 `keystore/keystore.properties`. 키스토어 상대 경로는 그 폴더 기준

```sh
./gildongi-app/gradlew -p gildongi-app :app:exportReleaseApk :app:lintRelease :app:testReleaseUnitTest :app:assembleReleaseAndroidTest -PteamName=klyve -PtestBuildType=release
adb -s emulator-5554 install --user current -r -g apk/klyve_gildongi_release.apk
adb -s emulator-5554 install --user current -r -g gildongi-app/app/build/outputs/apk/androidTest/release/app-release-androidTest.apk
adb -s emulator-5554 shell am instrument --user current -w -r -e class dev.klyves.pleos.gildongi.data.config.RecommendationSettingsTest,dev.klyves.pleos.gildongi.HomeScreenTest,dev.klyves.pleos.gildongi.JourneyContextIntegrationTest,dev.klyves.pleos.gildongi.SdkIntegrationTest,dev.klyves.pleos.gildongi.SpeechCaptionIntegrationTest dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
```

**주의**
- debug·release 서명이 다르면 덮어 설치 불가 → 앱 데이터 백업 후 앱·계측 APK 교체
- 실제 장소 추천: GPS·차량 입력·권한·Kakao 서명 키 해시 준비 후 별도 실서비스 시험

**화면 제한 수동 확인**
1. Virtual Console에서 P/0 · D/0 · D/40 · R/0 입력
2. 각 상태의 화면 제한 확인
3. 원래 값으로 복원, 결과는 [검증 기록](verification.md)에 기록

- GPX·차량 입력: [독립 데모 도구](../apk/데모_주행_매뉴얼.md)
- 폼팩터 검증: 아래 공식 안내

## 공식 자료

- [에뮬레이터 설치](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator)
- [Vehicle SDK 설정](https://document.pleos.ai/en/docs/pleos-only/connect-sdk-pleos/Vehicle/project-setup)
- [Virtual Console](https://document.pleos.ai/en/docs/connect/guide/getting-started/application-development/use-vehicle-emulator)
- [폼팩터 테스트](https://document.pleos.ai/en/docs/pleos-only/app-test-guide/form-factor-test-guide)
- [공식 Vehicle 샘플](https://github.com/Pleos-Playground/pleos-sample-vehicle-app)
