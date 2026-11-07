# Pleos Vehicle SDK 시작 샘플

[Pleos Connect 앱 개발 시작하기](https://document.pleos.ai/docs/pleos-only/getting-started)의 첫 Vehicle SDK API 호출을 구현한 Kotlin Android 앱입니다. 버튼을 누르면 운전석(1열 왼쪽) 도어 위치를 조회하고 결과 또는 오류를 화면에 표시합니다. SDK는 Activity 생성 시 초기화하고 종료 시 해제합니다.

`VehicleConnection`은 길동이앱·다른 Vehicle 샘플과 같은 [`pleos/vehicle`](../../pleos/vehicle/README.md)에서 사용합니다.

## 준비

- Android Studio 및 JDK 17
- Android SDK Platform 35 (compileSdk), API 34 Pleos 실행 환경
- Pleos Maven 저장소와 Vehicle SDK 2.3.2에 대한 접근 권한
- API 34 Pleos Connect Emulator 시스템 이미지 및 이를 이용한 Automotive 가상 기기

시스템 이미지 다운로드 URL과 SDK 사용 권한은 Pleos에서 제공받아야 합니다. 일반 Android 에뮬레이터에서는 Pleos 차량 서비스가 없으므로 조회가 실패할 수 있습니다. 매니페스트에는 조회에 필요한 `pleos.car.permission.CAR_DOORS`가 선언되어 있습니다.

## 실행

1. Android Studio에서 이 폴더를 프로젝트로 열고 Gradle 동기화를 완료합니다.
2. Pleos Connect Emulator를 완전히 부팅합니다. 설치 및 기기 생성은 [에뮬레이터 가이드](https://document.pleos.ai/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator)를 참고하세요.
3. 실행 대상으로 해당 에뮬레이터를 선택하고 `app`을 실행합니다.
4. **도어 위치 조회**를 눌러 SDK가 반환한 숫자 또는 오류를 확인합니다. 차량 서비스 연결 준비가 끝나기 전에 실패했다면 다시 시도하세요.

명령줄 빌드: `./gradlew :app:assembleDebug` (Android SDK 위치는 Android Studio 설정 또는 `ANDROID_HOME`으로 지정). 결과물은 `app/build/outputs/apk/debug/`에 생성됩니다.

의존성을 찾을 수 없다면 [SDK 가져오기 안내](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/Vehicle/project-setup)에서 저장소 접근 권한을 확인하세요.

시작 가이드는 SDK 2.3.1을 예시로 표시하지만, 상세 가져오기 문서는 2.3.2를 안내합니다. 이 프로젝트는 실제 의존성 확인에 성공한 2.3.2를 사용합니다.
