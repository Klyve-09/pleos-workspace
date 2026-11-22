# 길동이앱 · Gildongi App

**현대자동차그룹 차량용 앱 개발 공모전 출품작. Pleos Connect에서 실행.**

- Gleo로 이동 상황 접수·최근 이동 계속하기.
- 차량 정보 기반 행동 제안·장소 추천.
- 실제 장소 조회 → 자동차 경로 검증 → Jev 선택 → 정보·사진 카드.
- Kakao 내장 지도·길안내.


| 항목 | 요약 |
|---|---|
| **앱 이름 및 한 줄 소개** | **길동이앱 · Gildongi App** — 여행·출근 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱 |
| **실행 방법** | **개발·빌드·에뮬레이터 실행은 macOS에서만 가능.** APK 설치 후 런처에서 **길동이앱** 선택. [빌드·실행 안내](#실행-방법) |
| **테스트 환경 및 필요한 설정** | Android 14 / API 34 · 차량 정보·위치 권한·네트워크 필요. 배포 APK에 추천 데모 설정 포함. [상세 설정](#테스트-환경-및-필요한-설정) |
| **개발에 사용한 Pleos Connect 에뮬레이터 버전과 화면 규격** | **Pleos Connect v2.1.0 · 2560 × 1440px (가로형)**. [상세 환경](#개발-에뮬레이터-버전과-화면-규격) |
| **APK 파일 위치 또는 시연영상 링크** | 공모전 APK: [apk/klyve_gildongi_release.apk](apk/klyve_gildongi_release.apk) |

[C4 시스템 구조·BPMN 여정 및 추천 흐름 보기](docs/architecture.md)

## 실행 방법

**개발·빌드·Pleos 에뮬레이터 실행은 macOS에서만 가능.** 아래 명령은 macOS의 Bash 환경 기준.

1. 저장소 전체 체크아웃.
2. Android Studio에서 `gildongi-app/` 열기.
3. 루트에서 에뮬레이터 실행 후 터미널 유지.

```sh
./scripts/start-emulator.sh
```

4. 부팅 후 별도 터미널에서 빌드·설치·실행.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
```

런처에서는 **길동이앱** 선택.

음성은 “글레오”로 호출 후 아래처럼 요청.

| Gleo 발화 예시 | 동작 |
|---|---|
| 길동이 앱으로 안양으로 출근 중 | 이동 상황 접수. 길안내 시작 없음 |
| 길동이 앱으로 가족과 군산으로 여행 중 | 여행 이동 상황 접수 |
| 길동이 앱으로 서울역까지 출근 중 안내해줘 | 이동 상황 접수 후 정차 중 서울역 길안내 시작 |
| 길동이 앱으로 이전 안내 계속해 | 현재 또는 24시간 미만의 미종료 이동 맥락 계속. 길안내 재개 없음 |
| 길동이 앱으로 추천해줘 | 활성 여정·정차 중 장소 추천 요청 |

장소 추천은 지도·위치 준비 필요. 출근 추천은 목적지·최신 ETA도 필요. 정차 조건 충족 시 자동 조회도 지원.

## 테스트 환경 및 필요한 설정

| 항목 | 기준 |
|---|---|
| 개발 OS | macOS 전용 |
| 개발 장비 | Mac mini M1 · 메모리 16GB에서 빌드·테스트·실행 |
| 실행 방식 | 에뮬레이터 Cold boot |
| 빌드 | Gradle 9.8.0 · AGP 9.4.1 · Kotlin 2.4.20 |
| JDK | Launcher 17 · Daemon 25 · Java/Kotlin 타깃 17 |
| Android SDK | minSdk 28 · compileSdk 37.1 · targetSdk 35 · Build Tools 36.0.0 |
| UI | Compose · Pleos 디자인 시스템 · A2UI alpha02 / v0.9.1 |
| 권한 | 첫 실행 중 정차 시 시스템 권한창에서 차량 정보·지도 위치 허용 |
| 지도·경로 | 네트워크·Kakao 네이티브 앱 키·패키지/서명 키 해시 등록 |

배포 APK에는 기간 제한 추천 데모 설정 포함. 별도 키 주입 없이 설치·실행.

직접 빌드 시 Git 제외 파일 `gildongi-app/local.properties`에 설정.

- Kakao: `kakao.nativeAppKey=발급받은_네이티브_앱_키`.
- 추천 API: 담당자에게 받은 키 사용. [설정·시연 안내](gildongi-app/README.md#정차-중-추천-시연) 참고.
- 기본 실행·차량 정보·TTS는 Jev 설정 불필요.

## 개발 에뮬레이터 버전과 화면 규격

- 버전: Pleos Connect v2.1.0 · Android 14 / API 34 · arm64-v8a.
- 화면: 2560 × 1440px (가로형, [검증 기록](docs/verification.md) 기준).

## 사용 조건

- 카드·지도 조작: **P·유효 차속 0·플랫폼 UX 제한 없음**.
- 장소 추천: 활성 여정에서 지도·위치 준비 후 정차 중 자동 조회. 출근은 목적지·최신 ETA도 필요. 카드 만료 후 갱신.
- 주행·신호 대기: 읽기 전용 지도·길안내와 새 차량 행동 제안 음성 제공.
- 음성: 내비 안내 우선. 같은 제안 반복 없음. 차량 상태 미확인 시 자동 제안 음성 중단.

## APK 파일 위치

- 공모전 release: `apk/klyve_gildongi_release.apk`.
- debug: `gildongi-app/app/build/outputs/apk/debug/app-debug.apk` (Git 제외).
- 두 APK의 장소·차량 추천과 추천 API 설정 동일.

## 폴더

| 경로 | 내용 |
|---|---|
| `gildongi-app/` | Android 앱·테스트 |
| `gildongi-app/pleos/` | 디자인·A2UI·차량·음성·위치·지도 공통 모듈 |
| `apk/` | 배포·데모 자료 |
| `apk/demo-drive-replayer/` | GPS·차량 입력·주행 재생기 |
| `docs/` | 환경·개발·검증·설계 |
| `scripts/` | 환경 설정·에뮬레이터 실행 |

## 상세 안내

- [전체 문서](docs/README.md)
- [환경·에뮬레이터 설정](docs/setup.md)
- [배포·데모 자료](apk/README.md)
- [코드 구조·빌드 명령](gildongi-app/README.md#코드와-공통-모듈)
- [검증 범위·한계](docs/verification.md)
