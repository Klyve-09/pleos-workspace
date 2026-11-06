# 공통 Expressive 테마 적용 — 2026-11-06

검증한 Pleos 디자인 샘플의 테마 기반을 앱 내부 `core:designsystem`으로 옮겼습니다. 샘플과 패키지·R 참조를 제외한 테마 소스가 같으며, `sample/` 빌드 참조는 없습니다. 앱의 `GaneunjungTheme`이 공통 `PleosTheme`을 감쌉니다.

- 원본 팔레트·Material 역할·콘텐츠 대비·고정 색상 역할·기본/강조 Asta Sans·모서리·standard 모션을 공유합니다.
- 기존 A2UI 환영 카드의 메시지와 액션 범위를 유지했습니다. 새 컴포넌트·카드·차량 제어·주행 제한 연동은 이번 적용 범위에 포함하지 않습니다.
- 앱에 있던 동일한 Asta Sans와 OFL 원문을 공통 모듈로 옮겼습니다. APK에서 폰트·라이선스가 각각 한 번 포함되고 원본 폰트 SHA-256이 같은 것을 확인했습니다.
- Material 3 1.5.0-rc01 / Compose BOM 2026.09.00 / Core 1.19.1을 사용합니다. A2UI 1.0.0-alpha01의 최소 의존성에 따라 UI·Foundation·Runtime·Animation·Tooling은 1.13.0-alpha03을 선택합니다. RC·알파 사용과 최신 버전 알림을 안정 버전 적용 완료로 해석하지 않습니다.
- Vehicle 2.3.2 / NaviHelper 3.0.5 / FusedLocation 1.1.3, Gradle 9.8.0 / AGP 9.4.1 / Kotlin Compose plugin 2.4.20 / JDK·JVM 17, compileSdk 37.1 / targetSdk 35 / minSdk 28을 유지합니다.

## 검증

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew --no-daemon --max-workers=2 \
  :app:assembleDebug :app:connectedDebugAndroidTest :app:lintDebug \
  :core:designsystem:assembleDebug :core:designsystem:testDebugUnitTest :core:designsystem:lintDebug
```

- 최종 전체 작업 **BUILD SUCCESSFUL**.
- 공통 테마 단위 테스트 **5개 통과**: 주간·야간 색상 대비와 고정 색상 역할을 검증했습니다.
- 실제 앱 UI 테스트 **1개 통과**: A2UI 렌더링 경로에서 환영 카드가 표시되고, 제목의 실제 TextLayoutResult가 공통 Asta Sans와 차량용 글자 크기를 상속하는 것을 확인했습니다.
- Lint 오류 0. 앱 경고 13개는 target/속성 호환성·유지한 빌드 도구 및 A2UI/Compose 버전 안내·기존 백업 설정입니다. 공통 모듈 경고는 0입니다.
- Pleos Connect v2.1.0 / API 34 (`emulator-5554`)에서 debug APK 설치·실행과 실제 화면을 확인했습니다. 확인한 앱 창에서 겹침·잘림이 없습니다. 차량 상태는 변경하지 않았습니다.
- A2UI 렌더링 테스트와 별도 실행에서 오류가 없었으며, 실제 콘텐츠가 기본 Compose 대체 화면이 아닌 A2UI 경로로 표시되는 것을 검사했습니다.

검증은 현재 기본 글꼴 배율·앱 창 범위입니다. 모든 창 크기·접근성 배율·실차·전체 A2UI 컴포넌트·주행 중 동작을 검증한 의미는 아닙니다. 로그·의존성 보고서·화면은 `/tmp/pleos-alignment-20261106/ganeunjung-*`에 있습니다.

APK: `app/build/outputs/apk/debug/app-debug.apk`. 공통 모듈 AAR: `core/designsystem/build/outputs/aar/designsystem-debug.aar`.

![Pleos 에뮬레이터 실행 화면](screenshots/expressive-home.png)
