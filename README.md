# 앱 이름 (미정)

한 줄 소개 (미정)

현대자동차그룹 차량용 앱 개발 공모전 출품작입니다. Pleos Connect에서 동작합니다.

## APK

`apk/팀명_앱이름_release.apk` (release 빌드)

## 실행 방법

1. Pleos Connect v2.1.0 에뮬레이터(Android 14, API 34)를 Cold boot로 실행합니다.
2. `adb install -r apk/팀명_앱이름_release.apk`로 설치합니다.
3. 앱 런처에서 앱을 실행합니다.

소스에서 빌드하려면 다음 명령을 사용합니다.

```bash
./gradlew assembleRelease
```

## 테스트 환경

- Pleos Connect v2.1.0 에뮬레이터, Android 14 / API 34 / x86_64
- Vehicle SDK 2.3.2, Vehicle Service 2.3.22
- minSdk 28, compile/target SDK 35, JDK 17

## 필요한 설정

차량 상태는 Virtual Console(`http://127.0.0.1:8088/`)에서 바꿉니다. 에뮬레이터 실행 후 `adb forward tcp:8088 tcp:8088`로 포트를 연결합니다.

개발 환경 설치와 에뮬레이터 스크립트 설명은 `docs/setup.md`를 봅니다.
