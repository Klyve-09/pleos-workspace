# Pleos 문서 기준 의존성 정렬 — 2026-11-06

기준은 [Pleos 개발 환경](https://document.pleos.ai/docs/connect/guide/getting-started/application-development/setup-connect-sdk-emulator)과 [Vehicle SDK 가져오기](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/Vehicle/project-setup)입니다. 공식 샘플 원본 `959981d`의 minSdk 23 / Vehicle 2.3.1보다 문서의 minSdk 28 이상 / Vehicle 2.3.2를 우선합니다. 로컬 Vehicle 의존성은 이미 2.3.2였으며 이번에도 유지했습니다.

AndroidX는 2026-11-06 Google Maven 기준 안정 버전으로 갱신했습니다. Compose BOM 2026.09.00은 UI/Foundation/Runtime 1.12.1과 Material 3 1.4.0을 선택합니다. Core 1.19.1, Lifecycle 2.11.0, Activity 1.13.0을 사용합니다. 최신 Material 3가 더 이상 간접 제공하지 않는 기존 뒤로가기 아이콘은 `material-icons-core` 직접 의존성으로 선언했습니다.

빌드 환경은 Gradle 9.8.0 / AGP 9.4.1 / Kotlin Compose plugin·reflection 2.4.20 / JDK·JVM 17 / compileSdk 37.1입니다. 라이브러리의 최소 요구 compileSdk 37 및 AGP 9.1 이상을 충족하는 워크스페이스 공통 조합입니다. targetSdk 35, minSdk 28, 실행 대상 Pleos Connect v2.1.0 / API 34는 각각 별도로 유지합니다. 이 빌드 도구 버전을 Pleos가 강제한다는 의미는 아닙니다.

## 검증 결과

- `:app:assembleDebug :app:lintDebug :app:testDebugUnitTest`: **BUILD SUCCESSFUL**. 단위 테스트 소스가 없어 해당 테스트 작업은 `NO-SOURCE`입니다.
- Lint: 오류 0, 경고 7. 빌드 도구의 새 버전 안내, 기존 불필요한 super 호출·v24 리소스·미사용 아이콘 경고입니다.
- 실제 runtime 의존성에서 Vehicle 2.3.2, Compose 1.12.1, Material 3 1.4.0을 확인했습니다.
- `emulator-5554`에 debug APK 설치·실행 성공. SDK 2.3.2 / Vehicle Service 2.3.22 / SDK initialized와 19개 도메인을 확인했습니다.
- Door Position 상세에서 capability `READ_WRITE`, 선택 영역 범위 `0..1`, 실제 SDK 조회 `Door position read: 0` / `Complete`를 확인했습니다. 화면 캡처에서 카탈로그의 배치와 상세 조회 표시를 확인했습니다.
- 이번 검증에서 차량 값 쓰기나 주행 상태 변경은 하지 않았습니다. 구독 콜백과 전체 차량 API의 동작을 모두 검증한 결과는 아닙니다.

APK: `app/build/outputs/apk/debug/app-debug.apk`. 빌드·의존성 로그와 화면은 `/tmp/pleos-alignment-20261106/vehicle-*`에 있습니다.
