# 빌드 및 실행 확인

확인일: 2026-10-30.

## 개별 컴포넌트 카탈로그 검증 (2026-10-31)

메인을 검색·분류 목록으로 바꾸고, 선택한 컴포넌트 하나를 테스트하는 상세 화면으로 분리했다. 25개 가이드 항목과 기초/샘플 3개를 목록에 등록했으며, 현재 사용 가능한 상세 화면은 10개다. 미구현 18개는 상태를 표시하고 진입을 비활성화한다.

- 개별 상세: Basic button, Toggle button, Text Field, Checkbox, Switch, Slider, Tabs, Panel, Colors, Typography.
- 각 상세에서 미리보기, 지원 속성 조절, 이벤트/값 표시, 기본값 복원, 현재 설정의 코드 복사를 제공한다.
- 목록 검색·분류·상태 필터, 뒤로가기, 컴포넌트별 설정 보존, 주간/야간 전환을 지원한다.
- `MainActivity`는 진입점만 담당하고 `catalog/`와 분류별 `demos/`로 화면 코드를 분리했다.

### 실행 결과

- `:app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug`: **BUILD SUCCESSFUL**, lint 오류 0/기존 버전 안내 경고 9.
- Pleos Connect v2.1.0 / API 34 에뮬레이터: **7개 테스트 통과, 실패 0, 건너뜀 0**.
- 새 카탈로그 테스트 6개 + 기존 버튼 로딩 계약 테스트 1개를 실행했다. 검색/필터, 미구현 비활성, 상세 분리, 뒤로가기와 상태 보존, 크기·활성화·로딩·아이콘·초기화, 텍스트 오류, 체크박스/스위치, 탭 수 변경과 Slider preset, 테마를 검증했다.
- 실제 휴대폰과 함께 연결된 상태에서 `ANDROID_SERIAL=emulator-5554`로 테스트 대상을 제한했다. Gradle 설치 로그에서도 에뮬레이터만 사용한 것을 확인했다.
- 연결된 Galaxy로 APK 업데이트를 시도할 때 USB/ADB 연결이 해제되어 있어 실제 휴대폰 업데이트는 완료하지 못했다. 최종 APK는 빌드 출력 경로에 준비되어 있다.

```sh
ANDROID_SERIAL=emulator-5554 ./gradlew --no-daemon --max-workers=2 :app:connectedDebugAndroidTest
python3 scripts/collect-screenshots.py
```

### 카탈로그 화면

목록과 상세의 레이아웃, 텍스트, 미리보기와 속성의 구분을 캡처로 확인했다.

![컴포넌트 목록](screenshots/catalog-home.png)

![버튼 개별 상세](screenshots/button-detail.png)

![입력 필드 개별 상세](screenshots/field-detail.png)

![야간 카탈로그](screenshots/catalog-dark.png)

아래의 파일 분리 및 통합 데모 검증 기록은 이전 단계의 이력이다.

## 파일 분리 후 검증 (2026-10-31)

공식 가이드 분류에 맞춰 `components/actions`, `controllers`, `fields`, `selections`, `tabs`, `layout`의 9개 Kotlin 파일로 분리했다. 공개 Composable 8개와 enum 2개를 유지하고 앱·테스트 import를 새 패키지로 갱신했다. 항목별 구현 범위는 [component-catalog.md](component-catalog.md)에 정리했다.

```sh
./gradlew --no-daemon --max-workers=2 \
  :app:assembleDebug :app:assembleDebugAndroidTest :pleos-ui:assembleDebug \
  :app:lintDebug :pleos-ui:lintDebug
```

- 결과: **BUILD SUCCESSFUL**, 앱 APK·테스트 APK·라이브러리 AAR 생성.
- Lint: 앱 오류 0/경고 9, 라이브러리 오류 0/경고 1. 경고는 기존 SDK·의존성 버전 안내이다.
- AAR의 `classes.jar`에서 분리한 패키지별 클래스와 공통 타입이 포함되고 기존 `PleosComponentsKt`가 남지 않은 것을 확인했다.
- 이번 파일 이동에서는 테스트 APK 컴파일을 검증했다. 아래 4개 UI 테스트 실행 결과와 화면 캡처는 2026-10-30 실행 기록이다.

## 최종 결과

- 앱 Debug APK 및 공통 UI Debug AAR 생성 완료.
- 최종 Gradle 실행: **BUILD SUCCESSFUL**.
- Pleos Connect v2.1.0 / Android 14(API 34) / ARM64 에뮬레이터: **UI 테스트 4개 통과, 실패 0, 건너뜀 0**.
- Android lint: **오류 0, 경고 9**. 경고는 targetSdk 35에 대한 최신 API 안내 1개와 의존성 최신 버전 안내 8개이다. 실행 오류나 접근성 오류로 보고된 항목은 없다.
- AAR와 APK에 Asta Sans 폰트 및 `assets/licenses/AstaSans-OFL.txt` 포함을 확인했다.
- Android Studio에서 프로젝트를 열고 Gradle JVM 21로 동기화를 완료했다. CLI 빌드는 JDK 17을 사용했다.

```sh
./gradlew --no-daemon --max-workers=2 \
  :app:connectedDebugAndroidTest :app:lintDebug :pleos-ui:assembleDebug
python3 scripts/collect-screenshots.py
```

연결된 테스트는 앱과 테스트 APK를 빌드·설치하고, 완료 후 제거한다. 검증에 임시 실행한 에뮬레이터는 작업 완료 시 종료한다.

## 확인한 동작

| 테스트 | 검사 내용 |
| --- | --- |
| profileValidationAndSelectionControlsWork | 빈 이름 오류, 이름 입력·저장, 스위치·체크박스 선택 변경 |
| buttonsExposeDisabledLoadingAndToggleStates | 버튼 카운터, disabled 상태, 비동기 적용 완료, 즐겨찾기 토글 |
| themeCanBeChangedWithoutLeavingTheDemo | 시스템 → 주간 → 야간 → 시스템 전환, 주간·야간 화면 캡처 |
| loadingBlocksInputUntilCallerClearsIt | 로딩 중 클릭 callback 차단, 로딩 해제 후 클릭 허용 |

검증 중 발견한 페이지 전환 시 로딩 결과 불일치는 적용 상태를 앱 수준으로 올려 수정했다. 차량 시스템 바는 OS가 관리하도록 automotive 기기에서는 바 아이콘 색상 변경을 수행하지 않는다. 일반 Android 기기에서는 앱 테마에 맞춰 시스템 바 아이콘 대비를 설정한다.

## 화면 확인

테스트가 캡처한 앱 영역은 1682×1210이다. 주간·야간 버튼 화면에서 제목, 탭, 두 열의 패널, 버튼 크기와 텍스트에 겹침·잘림이 없는 것을 시각적으로 확인했다. 아래 이미지는 에뮬레이터의 앱 렌더링이며 Figma 목업이 아니다.

![주간](screenshots/buttons-light.png)

![야간](screenshots/buttons-dark.png)

폰 크기의 실제 기기 및 큰 접근성 글꼴 배율에서의 별도 시각 검증은 수행하지 않았다. 한 열 배치·가로 탭 스크롤·최소 높이 기반 컴포넌트로 대응하도록 구성했다. 모든 Pleos 컴포넌트나 Figma 원본과의 픽셀 일치를 검증한 결과는 아니다.

## 결과 파일

- 앱: `app/build/outputs/apk/debug/app-debug.apk`
- 라이브러리: `pleos-ui/build/outputs/aar/pleos-ui-debug.aar`
- UI 테스트 보고서: `app/build/reports/androidTests/connected/debug/index.html`
- Lint 보고서: `app/build/reports/lint-results-debug.html`
- 캡처 재수집: `scripts/collect-screenshots.py`
- 공식 `.fig` 원본 SHA-256: `64ddc591e4a12f765c1d3b4b36473c22c3de312c78b241aab1bf9b680a228db6`
