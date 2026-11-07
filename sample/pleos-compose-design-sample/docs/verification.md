# 빌드 및 실행 확인

최근 확인일: 2026-11-08. 아래 항목은 날짜별 검증 이력입니다.

현재 디자인 소스는 [`pleos/designsystem`](../../../pleos/designsystem/README.md)에서 길동이앱과 함께 관리합니다. 과거 기록의 앱 이름·`:pleos-ui` 명령·출력 경로는 당시 구성이며, 현재 명령과 AAR 경로는 [샘플 안내](../README.md)를 따릅니다.

## A2UI 공통 렌더러와 카탈로그 — 2026-11-08

`pleos/a2ui`의 AndroidX **1.0.0-alpha02·프로토콜 v0.9.1**을 연결하고 `A2UI · Pleos` 항목을 추가했습니다. 기존 공식 Pleos 25개 가이드 항목은 유지하며 A2UI 지원 수와 별도로 표시합니다. 공통 카탈로그는 기본 12개 컴포넌트에 호스트 이미지 렌더러를 제공하면 Image를 더해 13개를 등록합니다. 렌더러와 내보내는 스키마의 원본은 공통 모듈입니다.

```sh
./sample/pleos-compose-design-sample/gradlew -p sample/pleos-compose-design-sample \
  :app:assembleDebug :app:lintDebug :app:assembleDebugAndroidTest \
  :pleos:designsystem:testDebugUnitTest :pleos:a2ui:assembleDebug :pleos:a2ui:lintDebug
```

- 앱·테스트 APK·공통 AAR와 Lint **통과**. 앱 Lint 오류 0개·경고 11개, 공통 A2UI 오류·경고 0개입니다. 공통 색상 단위 테스트 **5개 통과**.
- 실제 의존성은 A2UI Runtime·UI·Model·Engine·Material3 A2UI alpha02, Compose Runtime·UI·Foundation·Animation 1.13.0-alpha03, Material 3 1.5.0-rc01입니다. Tooling·Preview·UI 테스트도 1.13.0-alpha03으로 맞췄습니다.
- **Pleos Connect v2.1.0 / Android 14(API 34) / arm64-v8a / 사용자 10**에서 전체 계측 **15개 통과, 실패·건너뜀 0개**. 공통 A2UI 6개, 기존 카탈로그 8개, 기존 PleosButton 계약 1개입니다.
- A2UI 항목 검색·진입, Card/Text/Image/Icon/Row/Column/Divider, 필수 입력 checks와 버튼 비활성화, TextField·CheckBox·Slider 양방향 바인딩과 이벤트 context의 실제 값, 데이터 패치 후 입력 유지, Tabs·상대 경로 List 갱신을 확인했습니다.
- Surface 삭제/재생성, 원시 전송 delete 뒤 호스트 setSurface 재생성, v1.0 메시지 거부·명시적 오류·기본값 복구, 미등록 Video의 오류 표시, 이탈 후 닫힌 세션의 메시지 거부를 확인했습니다.
- 초기 JSONL과 등록 스키마 표시·복사를 실제로 실행하고 복사한 JSON을 파싱했습니다. 지원하지 않는 Video가 스키마에 없는 것도 확인했습니다. 스키마는 읽기 쉽도록 들여쓰기해 표시합니다.
- 실제 카탈로그의 주간/야간 전환, Asta Sans, 별도 628×855dp 제약 창에서 목록·탭을 확인했습니다. 기존 큰 글자 시험은 시험용 Context의 배율이 Composition에서 유지되지 않은 실행이 있어 LocalConfiguration·LocalDensity에 1.3을 명시했습니다. TextLayoutResult의 실제 배율 검사는 유지했고 보완 후 전체 실행이 통과했습니다. 기기의 전역 글꼴·density·물리 창 설정은 바꾸지 않았습니다.

로그·실제 의존성 그래프·원본 캡처는 git 제외 `logs/a2ui-verification/`에 있습니다. APK는 `app/build/outputs/apk/debug/app-debug.apk`, A2UI AAR는 `build/pleos/a2ui/outputs/aar/a2ui-debug.aar`입니다. x86_64와 실차는 이번 검증 범위에 없습니다.

![공통 A2UI 카탈로그의 야간 미리보기와 메시지 제어](screenshots/a2ui-catalog-dark.png)

![628×855dp 제약 뷰포트의 야간 탭·목록 시험](screenshots/a2ui-narrow-dark.png)

## System Popup 카탈로그 — 2026-11-07

공통 `PleosPopup`을 사용하는 System Popup 예제를 추가했습니다. Medium(760dp)·Large(1200dp), 보조 버튼, 가로·세로·자동 버튼 배치, 긴 본문을 조작할 수 있습니다. 공식 가이드의 부분 구현으로 표시합니다.

샘플 `:app:assembleDebug :app:lintDebug`가 성공했고 Lint 오류 0개, 기존 경고 2개·Hint 5개입니다. 공통 컴포넌트를 사용하는 가는중에서도 빌드·Lint와 Pleos 에뮬레이터 UI 테스트 9개를 통과했습니다. 단일 Dialog·본문 스크롤·복원과 태블릿 실행 결과는 [길동이앱 검증 기록](../../../gildongi-app/docs/verification.md)을 봅니다. 이번 샘플 변경에 대해 샘플 UI 테스트를 재실행한 기록은 아닙니다. 빌드 로그는 `/tmp/ganeunjung-about-popup/catalog-build-final.log`입니다.

## 공통 라이브러리 통합 — 2026-11-07

`pleos/designsystem` 통합 후 샘플의 debug 빌드·Lint, 공통 색상 단위 테스트 5개와 Pleos 에뮬레이터 UI 테스트 9개가 통과했습니다. Lint 오류는 0개이며 앱 경고 2개·Hint 5개, 공통 모듈 경고 0개입니다. 가는중도 같은 소스로 빌드·검증했습니다. 명령과 두 소비자의 결과, 실제 실행·폰트 번들 확인은 [공통 모듈 검증 기록](../../../pleos/designsystem/docs/verification.md)을 봅니다.

## Pleos 설정 앱 기준 글자·문장 간격 보완 (2026-11-06)

기준은 에뮬레이터에 설치된 Pleos 설정 앱과 [Typography](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/typography)·[Iconography](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/contents-creation/iconography) 가이드입니다. 동일한 2560×1440 / 160 DPI 화면에서 비교했습니다. 설정 앱의 메뉴 텍스트 영역은 높이 약 36px, 제목 영역은 약 64px였습니다. 기존 카탈로그 메뉴는 19sp 고정값으로 낮춰 쓰고 있었습니다.

카탈로그 전용 `CatalogPresentation.kt`에 표시 규칙을 모았습니다. 아래 값은 앱의 표시 역할이며, 라이브러리 컴포넌트와 Typography 미리보기의 원본 규격을 바꾸는 값은 아닙니다.

| 역할 | 글자 크기 / 행간 |
| --- | --- |
| 화면 제목 | 56 / 72sp |
| 분류·카드·패널 제목 | 36 / 48sp |
| 메뉴·검색 입력·설정 | 32 / 44sp |
| 설명·이벤트 문장 | 28 / 42sp |
| 상태·선택 항목 | 26 / 36sp |
| 코드 | 26 / 40sp |

- 제목–설명 16dp, 문단 24dp, 패널 32dp, 큰 구역 40dp로 간격을 구분했습니다. 메뉴 행과 카드 여백도 함께 넓혔습니다.
- 검색·뒤로가기·이동 아이콘은 48dp 그리드를 사용합니다. 버튼 예제는 Medium/Large 48dp, Small 32dp입니다. 필터는 기존 48dp Checkbox를 재사용하며, 설정 스위치는 시각 크기와 배치 공간을 함께 확보했습니다.
- 글자 크기에 맞춰 메뉴 폭을 360dp로 넓혔습니다. 좁은 창은 한 열 배치와 가로 스크롤 선택 항목을 사용합니다. 한 화면에 보이는 항목 수보다 글자의 가독성을 우선합니다.

### 검증 결과

- 앱·테스트 APK 빌드와 Lint **성공**. Lint 오류 0, 기존 경고 2/정보 5입니다.
- Pleos Connect v2.1.0 / API 34 (`emulator-5554`)에서 최종 UI 테스트 **9개 통과, 실패 0, 건너뜀 0**. 검색·필터·뒤로가기·상태 보존·초기화·개별 컴포넌트 조작·주간/야간 전환을 확인했습니다.
- 추가 테스트는 628×855dp 제약 뷰포트와 독립적인 fontScale 1.3 Context를 사용합니다. 실제 TextLayoutResult의 입력 배율을 확인하고, 검색·양쪽 아이콘이 있는 버튼 조작·설정 접근·복귀를 검사했습니다. 이는 Compose 레이아웃 시험이며 시스템 창 자체의 크기를 변경한 시험은 아닙니다.
- 최종 APK 재설치·실행 성공. 실제 표시된 카탈로그 제목 영역 높이는 66px, 메뉴는 38px로 설정 앱과 가까운 크기를 확인했습니다. 이 영역 높이를 원시 fontSize와 동일한 단위로 해석하지 않습니다.
- 기본 창과 제한된 뷰포트의 캡처를 확인했습니다. 상세의 아래쪽 내용은 세로 스크롤, 긴 선택 항목·코드는 가로 스크롤로 접근합니다.
- 기기 전체 해상도·density·글꼴 설정은 그대로입니다. 로그와 원본 화면은 `/tmp/pleos-readability-20261106/`에 있습니다.

![설정 앱 기준으로 조정한 카탈로그](screenshots/vehicle-settings-scale-catalog.png)

![글자와 문단 간격을 조정한 상세 화면](screenshots/vehicle-settings-scale-detail.png)

## Pleos 공식 환경 정렬과 Expressive 테마 보완 (2026-11-06)

공식 Vehicle 샘플 갱신을 검증한 뒤 같은 Gradle 9.8.0 / AGP 9.4.1 / Kotlin Compose plugin 2.4.20 / JDK·JVM 17 / compileSdk 37.1 환경을 적용했습니다. minSdk 28과 targetSdk 35는 유지합니다. Compose BOM 2026.09.00으로 UI·Foundation·Runtime·Animation·Tooling 1.12.1을 선택하며, Expressive 공개 API를 위해 Material 3 1.5.0-rc01을 명시합니다. RC는 안정 버전과 구분합니다.

- 공식 원본 팔레트(`PleosColors.kt`)와 Material 역할(`PleosColorScheme.kt`)을 분리했습니다. 활성 accent 전경의 대비를 보완하고, Material 표면 역할 전체를 중립 색상으로 지정했습니다.
- Asta Sans를 기본·강조 Typography에 적용하고, 기존 컨트롤의 모서리 16/24/32dp를 공통 Shape 역할에 연결했습니다. 모션은 `MotionScheme.standard()`입니다.
- Text Field·Checkbox·Switch의 활성 경계에 가독성 있는 outline을 적용했습니다. Colors의 ‘Material 적용’ 그룹과 Typography의 ‘Expressive 강조’에서 값을 확인할 수 있습니다.
- 새 컴포넌트와 A2UI 연결은 추가하지 않았습니다. 25개 가이드 항목의 기존 부분 구현·어댑터·미구현 구분을 유지합니다.

### 검증 결과

- 앱·Android 테스트 APK·라이브러리 AAR 빌드와 앱·라이브러리 Lint: **성공**. Lint 오류 0, 앱 경고 2/정보 5, 라이브러리 경고 0입니다.
- 주간·야간 콘텐츠 색상 쌍과 기본 표면·배경·높은 표면의 accent 전경, 테마 전환 시 고정 색상 역할을 검사하는 단위 테스트 **5개 통과**. 앱 이관 시 추가 확인한 Material `*Fixed` 역할 12개도 원본 팔레트에 연결했습니다.
- Pleos Connect v2.1.0 / API 34, `emulator-5554`에서 UI 테스트 **8개 통과, 실패 0, 건너뜀 0**. 기존 7개 동작과 Material 색상·강조 글꼴 확인, 화면 이동 후 상태 보존·초기화를 검증했습니다.
- 새 UI 테스트의 첫 실행에서는 부분 문자열 비교 옵션 누락으로 1개가 실패했습니다. 실제 강조 스타일은 정상 표시됐고, 검사 옵션을 수정한 최종 전체 실행은 통과했습니다.
- 캡처에서 색상 적용값, 강조 글꼴, 오류 입력 화면의 배치·가독성을 확인했습니다. 오류 색상은 실제 렌더링 픽셀도 보정된 역할 색과 일치합니다.

검증 범위는 1682×1210 앱 창과 기본 글꼴 배율입니다. 다양한 창 크기·접근성 배율·공식 Figma 원본과의 일치 검증은 별도입니다. 최신 빌드·의존성·테스트 로그는 `/tmp/pleos-alignment-20261106/design-*`에 있습니다.

![Material 적용 색상](screenshots/ssot-material-colors.png)

![Expressive 강조 글꼴](screenshots/ssot-expressive-typography.png)

## Material 3 Expressive 테마 기반 전환 (2026-11-06)

기존 `PleosTheme`을 `MaterialExpressiveTheme`에 연결했습니다. Pleos 색상 매핑과 Asta Sans Typography를 유지하고, 상위 Material Shapes와 `MotionScheme.standard()`를 명시했습니다. 컴포넌트 API·데모·테스트 코드는 변경하지 않았으며 A2UI와 새 컴포넌트도 추가하지 않았습니다.

### 빌드 환경과 의존성

- 유지: Gradle 8.10.2, AGP 8.8.2, Kotlin/Compose compiler plugin 2.0.0, JDK 17, compile/target SDK 35, min SDK 28.
- Compose BOM: 2025.08.01. 앱·라이브러리·Android 테스트에 같은 BOM을 적용했습니다.
- Material 3: 1.5.0-alpha08을 앱과 라이브러리에 명시했습니다. Expressive 테마 API를 제공하는 알파 버전입니다.
- 앱 `debugRuntimeClasspath`의 실제 선택 결과: UI·Foundation·Runtime·Animation·Tooling 1.9.0, Material 3 1.5.0-alpha08, Kotlin stdlib 2.0.21. 상위 Compose 버전이나 A2UI 의존성 유입은 없습니다.

```sh
./gradlew --no-daemon --max-workers=2 \
  :app:assembleDebug :app:assembleDebugAndroidTest :pleos-ui:assembleDebug \
  :app:lintDebug :pleos-ui:lintDebug
ANDROID_SERIAL=emulator-5554 ./gradlew --no-daemon --max-workers=2 \
  :app:connectedDebugAndroidTest
```

- 앱 APK·테스트 APK·라이브러리 AAR 빌드: **BUILD SUCCESSFUL**.
- Lint: 앱 오류 0/경고 10, 라이브러리 오류 0/경고 2. 경고는 SDK·의존성 버전 안내이며, 앱에는 상태 boxing 관련 정보 5건도 표시됩니다.
- 컴파일 시 기존 `LocalClipboardManager` 사용에 대한 deprecated 경고가 있습니다. 이번 테마 전환에서 해당 API는 변경하지 않았습니다.

### 기능 확인

동일한 Pleos Connect v2.1.0 / API 34 에뮬레이터에서 변경 전·후를 확인했습니다. 디스플레이는 2560×1440 / 160 DPI이고, 앱 영역은 1682×1210입니다. 실제 기기가 함께 연결되어 있어 테스트 대상을 `emulator-5554`로 제한했습니다.

- 변경 전: 기존 UI 테스트 **7개 통과**.
- 변경 후 최종 전체 실행: **7개 통과, 실패 0, 건너뜀 0**.
- 검색·필터·상세 화면·뒤로가기·설정 보존과 초기화, 버튼·토글·입력 필드·체크박스·스위치·탭·Slider preset, 주간/야간 전환과 로딩 중 버튼 차단을 확인했습니다.
- 추가 터치 확인: Slider를 직접 드래그해 50→73으로 값이 바뀌고, 비활성화 후 드래그에서는 값이 유지됐습니다. Switch도 실제 터치로 켜짐/꺼짐을 확인했습니다.

변경 후 최초 실행에서는 버튼 로딩 테스트가 두 번째 클릭의 Compose root 조회에서 한 번 실패했습니다(`No compose hierarchies found`). 로그에 테스트 Activity의 차량 윈도 재배치와 PAUSED/STOPPED 전환이 있어 일시적인 창 생명주기 경쟁으로 추정합니다. 해당 테스트 단독 재실행과 이후 전체 7개 재실행은 모두 통과했습니다. 제품 코드나 테스트의 대기·검증 조건을 바꾸지는 않았습니다.

### 전후 화면과 남은 차이

같은 에뮬레이터에서 변경 전·후 이미지를 수집해 비교했습니다. 아래 이미지는 왼쪽이 변경 전, 오른쪽이 변경 후입니다.

- 버튼의 크기·모서리·색상·글자 배치와 주간/야간 테마를 유지했습니다.
- 카탈로그와 상세 화면의 구조·조작을 유지했고, 확인한 화면에 겹침이나 잘림은 없습니다.
- Material 기본 Slider는 얇은 track/원형 thumb에서 두꺼운 track/세로 thumb로 바뀌었습니다. 입력 필드와 검색창의 기본 여백·라벨 배치도 일부 달라졌습니다. 이는 Material 버전 변경에 따른 차이로, 화면이 픽셀 단위로 동일한 결과는 아닙니다.
- 이번에는 기존 Material 어댑터의 내부 형상을 별도로 재구현하지 않았습니다. 컴포넌트별 시각 규격 조정은 다음 검토 대상으로 남깁니다.

![버튼 전후 비교](screenshots/expressive-button-comparison.png)

![입력 필드 전후 비교](screenshots/expressive-field-comparison.png)

![Slider·Switch 주간/야간 전후 비교](screenshots/expressive-controls-comparison.png)

이번 비교는 위 에뮬레이터 창과 기본 글꼴 배율에서 수행했습니다. 작은 창·큰 접근성 글꼴과 공식 Figma 원본의 일치 검증은 별도 범위입니다.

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

공식 가이드 분류에 맞춰 `components/actions`, `controllers`, `fields`, `selections`, `tabs`, `layout`의 9개 Kotlin 파일로 분리했다. 공개 Composable 8개와 enum 2개를 유지하고 앱·테스트 import를 새 패키지로 갱신했다. 항목별 구현 범위는 [컴포넌트 구현 현황](../../../pleos/designsystem/docs/component-catalog.md)에 정리했다.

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
