# 공식 가이드별 컴포넌트 구현 현황

가이드 대조 확인일: 2026-10-31. 공통 API 현황 갱신일: 2026-11-07. 공식 디자인 가이드의 사이드바 분류와 공개 소스를 대조한 목록입니다. 공통 라이브러리는 독립적인 Compose 구현이며 공식 Pleos UI 라이브러리나 전체 디자인 시스템의 완성본이 아닙니다.

- **부분 구현**: 가이드의 형태·수치·상태 일부를 직접 반영했으나 전체 옵션과 시각적 일치는 검증하지 않았습니다.
- **테마 어댑터**: Material 3 컴포넌트에 공통 색상·글꼴·일부 크기를 적용한 구현입니다. 공식 Pleos 컴포넌트를 재현했다는 의미가 아닙니다.
- **미구현**: 해당 공개 API와 전용 구현 파일이 없습니다. 빈 Composable이나 동작하지 않는 placeholder는 만들지 않았습니다.

아래 표는 14개 사이드바 분류를 모두 포함합니다. Bar와 Controllers는 같은 페이지 안의 유형도 따로 표시했습니다. 이 기준의 25개 항목 중 부분 구현 6개, 테마 어댑터 3개, 미구현 16개입니다. 보조 레이아웃 Panel과 버튼 공통 크기 정의는 이 개수에서 제외합니다.

## 파일 구조

기준 패키지: `dev.klyves.pleos.designsystem.components`

```text
gildongi-app/pleos/designsystem/src/main/java/dev/klyves/pleos/designsystem/components/  # 저장소 루트 기준
├── actions/
│   ├── PleosButton.kt          # Basic button + PleosButtonStyle
│   ├── PleosIconButton.kt      # 아이콘 전용 동작과 선택 상태
│   ├── PleosToggleButton.kt    # Toggle button
│   └── PleosControlSize.kt     # 버튼의 공통 크기 정의
├── controllers/
│   └── PleosSlider.kt          # Continuous Slider 테마 어댑터
├── fields/
│   └── PleosTextField.kt       # Text Field 테마 어댑터
├── selections/
│   ├── PleosCheckbox.kt
│   └── PleosSwitch.kt          # Switch 테마 어댑터
├── tabs/
│   └── PleosTabs.kt
├── popups/
│   └── PleosPopup.kt           # 앱 내부 모달, 스크롤 본문과 고정 하단 버튼
└── layout/
    └── PleosPanel.kt           # 샘플 화면용 컨테이너
```

미구현 분류는 현황표로 관리하며 빈 패키지와 파일을 만들지 않습니다. 컴포넌트가 구현될 때 해당 가이드 분류에 파일을 추가하고 상태·범위를 함께 갱신합니다.

## Actions

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Basic button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/basic-button) | 부분 구현 | [PleosButton.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosButton.kt) | Basic/Filled 위계, L/M/S, pressed·disabled·loading, 아이콘 슬롯. 색상과 치수 일부를 반영했습니다. Disabled 테두리·loading 시각·모든 세부 옵션이 원본과 같지는 않습니다. |
| [Toggle button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/toggle-button) | 부분 구현 | [PleosToggleButton.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosToggleButton.kt) | checked·enabled, 공통 크기, selected 표면·그림자. Floating 옵션과 전용 pressed 시각은 제공하지 않으며 corner smoothing·그림자는 근사합니다. |
| [Text button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/text-button) | 미구현 | — | 전용 Text button API 없음. |
| [Icon button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/icon-button) | 부분 구현 | [PleosIconButton.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosIconButton.kt) | 공통 L/M/S 크기·모서리·Basic 표면, 선택적 selected 상태와 선택 표면, 접근성 이름·클릭 동작을 제공합니다. Material Surface의 상호작용 표시를 사용하며 가이드 전용 pressed 시각·비활성화·로딩 API는 제공하지 않습니다. |
| [Keypad](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/keypad) | 미구현 | — | 키 배열·입력 동작을 갖춘 전용 API 없음. |

공유 정의: [PleosControlSize.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosControlSize.kt). `PleosControlSize`는 공통 크기 enum이며 별도의 공식 컴포넌트가 아닙니다.

## Bar

공식 문서: [Bar](https://document.pleos.ai/docs/connect/guide/docs-design/components/bar).

| 가이드의 유형 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| Window bar | 미구현 | — | 시스템 window 크기 변경·drag handle 연동 없음. |
| Scroll bar | 미구현 | — | 가이드형 drag control 없음. 화면 스크롤 자체를 이 구현으로 세지 않습니다. |

## Controllers

공식 문서: [Controllers](https://document.pleos.ai/docs/connect/guide/docs-design/components/controllers).

| 가이드의 유형 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| Continuous Slider | 테마 어댑터 | [PleosSlider.kt](../src/main/java/dev/klyves/pleos/designsystem/components/controllers/PleosSlider.kt) | Material 3 Slider에 색상·글꼴·레이블을 적용합니다. 값 범위와 enabled를 지원합니다. 가이드 전용 track/handle, floating, icon, stepper와 Step 옵션은 구현하지 않았습니다. |
| Centered Slider | 미구현 | — | 중앙 기준 track 및 전용 동작 없음. |
| Stepper | 미구현 | — | 증가·감소 버튼과 current value를 묶은 전용 API 없음. |

## Indicator · Dropdown

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [Indicator](https://document.pleos.ai/docs/connect/guide/docs-design/components/indicator) | 미구현 | — | 전용 컴포넌트 없음. |
| [Dropdown](https://document.pleos.ai/docs/connect/guide/docs-design/components/dropdown) | 미구현 | — | 전용 컴포넌트 없음. |

## Fields

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Text Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/text-field) | 테마 어댑터 | [PleosTextField.kt](../src/main/java/dev/klyves/pleos/designsystem/components/fields/PleosTextField.kt) | Material 3 OutlinedTextField에 공통 테마·최소 높이·코너를 적용합니다. 값 입력·enabled·isError·보조 문구를 지원합니다. Read Only, 입력 유형별 옵션, Medium/Small API와 원본 placeholder/suffix 배치는 제공하지 않습니다. |
| [Number Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/number-field) | 미구현 | — | 숫자 입력·범위 처리를 위한 전용 API 없음. |

## Page Navigation

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [Page Navigation](https://document.pleos.ai/docs/connect/guide/docs-design/components/page-navigation) | 미구현 | — | Main/Depth 형태, 앱 아이콘과 Primary/Secondary 메뉴를 묶은 전용 구현 없음. 데모 앱의 화면 제목과 탭은 이 컴포넌트를 대신하지 않습니다. |

## Popups

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [System Popup](https://document.pleos.ai/docs/connect/guide/docs-design/components/popups/system-popup) | 부분 구현 | [PleosPopup.kt](../src/main/java/dev/klyves/pleos/designsystem/components/popups/PleosPopup.kt) | Medium 760 / Large 1200 최대 폭, 제목·선택 설명·사용자 본문, 본문 스크롤과 고정 버튼, 1/2개 버튼과 가로·세로·자동 배치. 전용 Header 아이콘·SubTitle 옵션, 원본 corner smoothing·shadow의 정밀 일치는 미구현. |
| [Toast Popup](https://document.pleos.ai/docs/connect/guide/docs-design/components/popups/toast-popup) | 미구현 | — | 전용 popup API 없음. 아래 독립 Toast 항목과 구분합니다. |

## Tabs

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Tabs](https://document.pleos.ai/docs/connect/guide/docs-design/components/segmented-menu) | 부분 구현 | [PleosTabs.kt](../src/main/java/dev/klyves/pleos/designsystem/components/tabs/PleosTabs.kt) | Box 형태의 선택 탭과 좁은 창의 가로 스크롤을 제공합니다. 높이·inset 일부를 반영했습니다. Line 타입, Fitted 옵션, 원본 corner smoothing·shadow는 제공하지 않습니다. |

## Selections

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Checkbox](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/checkbox) | 부분 구현 | [PleosCheckbox.kt](../src/main/java/dev/klyves/pleos/designsystem/components/selections/PleosCheckbox.kt) | checked·enabled, 행 전체 toggle, 48dp control·12dp radius·활성색을 반영합니다. 체크 glyph·색은 샘플 선택이며 전용 pressed 시각은 미반영입니다. |
| [Radio button](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/radio) | 미구현 | — | 단일 선택 그룹용 전용 API 없음. |
| [Switch](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/switches) | 테마 어댑터 | [PleosSwitch.kt](../src/main/java/dev/klyves/pleos/designsystem/components/selections/PleosSwitch.kt) | Material 3 Switch와 행 전체 toggle에 테마를 적용합니다. checked·enabled를 지원합니다. 가이드의 정확한 handle/track 형태와 Invalid 옵션은 구현하지 않았습니다. |

## Spinner · System Notification · Toast · Widgets

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [Spinner](https://document.pleos.ai/docs/connect/guide/docs-design/components/spinner) | 미구현 | — | 전용 Spinner API 없음. 버튼 내부의 Material 3 CircularProgressIndicator는 공식 Spinner 구현으로 세지 않습니다. |
| [System Notification](https://document.pleos.ai/docs/connect/guide/docs-design/components/notification/system-notification) | 미구현 | — | 전용 notification component 및 시스템 연동 없음. |
| [Toast](https://document.pleos.ai/docs/connect/guide/docs-design/components/toast) | 미구현 | — | 전용 Toast API 없음. |
| [Widgets](https://document.pleos.ai/docs/connect/guide/docs-design/components/widgets) | 미구현 | — | 전용 widget container 및 상호작용 없음. |

## 보조 레이아웃

[PleosPanel.kt](../src/main/java/dev/klyves/pleos/designsystem/components/layout/PleosPanel.kt)의 `PleosPanel`은 데모 화면의 카드형 컨테이너입니다. 공식 가이드와 대응하는 항목은 없으며 Bar, Popup, Widget 구현으로 분류하지 않습니다. `layout` 패키지에 두어 가이드 기반 컴포넌트와 구분합니다.

공식 수치의 근거, SVG 단위의 dp 해석, 시각적 차이와 검증 한계는 [컴포넌트 구현 근거](component-sources.md)를, 색상·글꼴 매핑은 [디자인 토큰](design-tokens.md)을 참고하세요. 이 현황표의 상태는 디자인·API 범위에 대한 설명이며 빌드나 테스트 통과 여부와는 별개입니다.
