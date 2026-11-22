# 길동이앱 · Gildongi App

**여행·출근 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱.**

- 현대자동차그룹 차량용 앱 개발 공모전 출품작.
- 실행 플랫폼: Pleos Connect.
- 주요 기능: Gleo 이동 상황·최근 이동 계속하기, 차량 정보, 장소 추천, Kakao 지도·길안내.
- 추천 흐름: 실제 후보 조회 → 자동차 경로 검증 → Jev 선택 → 정보·사진 카드.

[C4 시스템 구조·BPMN 여정 및 추천 흐름 보기](docs/architecture.md)

## 폴더 구조

```text
gildongi-app/       # 길동이앱 Android 프로젝트
├── app/            # 앱 소스·리소스·테스트
│   └── src/main/java/dev/klyves/pleos/gildongi/
│       ├── input/    # Gleo 입력·명령·Callback
│       ├── ui/       # 화면·상태·사용자 조작
│       ├── context/  # 여정 상태·이벤트 감지
│       ├── agent/    # 추천 계약·정책·실행
│       ├── a2ui/     # 앱 전용 카드 렌더링
│       ├── output/   # 카드·지도·음성 출력 제어
│       ├── data/     # 장소·모델·사진·저장 연동
│       └── app/      # 의존성 조립·요청 연결·SDK 수명
└── pleos/          # 디자인·A2UI·차량·음성·위치·지도 공통 모듈
apk/                # 배포·데모 자료
└── demo-drive-replayer/ # GPS·차량 입력·주행 재생기
docs/               # 환경·개발·검증·설계 문서
scripts/            # 환경 설정·에뮬레이터 실행
```

## 실행 방법

1. 저장소 전체 체크아웃.
2. Android Studio에서 `gildongi-app/` 열기.
3. 루트에서 에뮬레이터 실행. 해당 터미널 유지.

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

런처 실행: **길동이앱** 선택.

| Gleo 발화 예시 | 동작 |
|---|---|
| 길동이 앱으로 안양으로 출근중 | 이동 상황 접수 |
| 길동이 앱으로 이전 안내 계속해 | 최근 이동 맥락 재활성화 |
| 길동이 앱으로 추천해줘 | 활성 여정·정차 상태에서 추천 카드와 음성 제공 |

## 테스트 환경과 설정

| 항목 | 기준 |
|---|---|
| 에뮬레이터 | Pleos Connect v2.1.0 · Android 14 / API 34 · arm64-v8a · Cold boot |
| 빌드 | Gradle 9.8.0 · AGP 9.4.1 · Kotlin 2.4.20 |
| JDK | Launcher 17 · Daemon 25 · Java/Kotlin 타깃 17 |
| Android SDK | minSdk 28 · compileSdk 37.1 · targetSdk 35 · Build Tools 36.0.0 |
| UI | Compose · Pleos 디자인 시스템 · A2UI alpha02 / v0.9.1 |
| 권한 | 첫 실행 중 정차 시 시스템 권한창에서 차량 정보·지도 위치 허용 |
| 지도·경로 | 네트워크·Kakao 네이티브 앱 키·패키지/서명 키 해시 등록 |
| 장소 추천 | 기간 제한 데모 설정이 debug·공모전 release APK에 포함. 직접 빌드할 때는 별도 전달받은 키 설정 |

- Kakao 키: Git 제외 `gildongi-app/local.properties`에 `kakao.nativeAppKey=발급받은_네이티브_앱_키`.
- 추천 데모 키: 직접 빌드할 때만 담당자에게 받은 키를 같은 `local.properties`에 설정. 받은 APK는 별도 키 주입 없이 설치·실행.
- 기본 실행·차량 정보·TTS: Jev 설정 불필요.
- 조작 허용: **P·유효 차속 0·플랫폼 UX 제한 없음**. 활성 여정에서는 지도·위치·출근 경로 준비 후 장소 카드를 자동 조회하고 만료 후 갱신.
- 주행·신호 대기: 읽기 전용 지도·안내와 새 차량 행동 제안 음성. 내비 음성 우선·같은 제안 반복 없음. 상태 미확인에서는 자동 제안 음성 중단.

## APK

- 공모전 release: `apk/klyve_gildongi_release.apk`.
- debug: `gildongi-app/app/build/outputs/apk/debug/app-debug.apk` (Git 제외).
- 두 변형은 같은 장소·차량 추천과 추천 API 설정을 사용합니다.

## 상세 안내

- [전체 문서](docs/README.md)
- [환경·에뮬레이터 설정](docs/setup.md)
- [배포·데모 자료](apk/README.md)
- [추천 설정·시연](gildongi-app/README.md#정차-중-추천-시연)
- [코드 구조·빌드 명령](gildongi-app/README.md#코드와-공통-모듈)
- [검증 범위·한계](docs/verification.md)
