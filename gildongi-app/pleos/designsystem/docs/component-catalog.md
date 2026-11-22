# 공식 가이드별 컴포넌트 구현 현황

**기준:** 가이드 대조 확인일 2026-10-31 · 공통 API 현황 갱신일 2026-11-07. 공식 디자인 가이드 사이드바 분류와 공개 소스를 대조한 목록. 공통 라이브러리는 독립 Compose 구현이며 공식 Pleos UI 라이브러리·전체 디자인 시스템 완성본 아님.
관련 문서: [컴포넌트 구현 근거](component-sources.md) · [디자인 토큰](design-tokens.md)

| 상태 | 의미 |
|---|---|
| **부분 구현** | 가이드의 형태·수치·상태 일부 직접 반영. 전체 옵션·시각 일치 미검증 |
| **테마 어댑터** | Material 3 컴포넌트에 공통 색상·글꼴·일부 크기 적용. 공식 Pleos 컴포넌트 재현 아님 |
| **미구현** | 해당 공개 API·전용 구현 파일 없음. 빈 Composable·동작하지 않는 placeholder 만들지 않음 |

- 범위: 14개 사이드바 분류 전체. Bar·Controllers는 같은 페이지 안의 유형도 따로 표시
- 집계: 25개 항목 중 부분 구현 6 · 테마 어댑터 3 · 미구현 16
- 집계 제외: 보조 레이아웃 Panel · 버튼 공통 크기 정의
- 상태 의미: 디자인·API 범위 설명. 빌드·테스트 통과 여부와 별개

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

- 미구현 분류: 현황표로만 관리. 빈 패키지·파일 만들지 않음
- 구현 시: 해당 가이드 분류에 파일 추가 + 상태·범위 함께 갱신

## Actions

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Basic button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/basic-button) | 부분 구현 | [PleosButton.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosButton.kt) | Basic/Filled 위계 · L/M/S · pressed·disabled·loading · 아이콘 슬롯. 색상·치수 일부 반영. Disabled 테두리·loading 시각·모든 세부 옵션은 원본과 완전히 같지 않음 |
| [Toggle button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/toggle-button) | 부분 구현 | [PleosToggleButton.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosToggleButton.kt) | checked·enabled · 공통 크기 · selected 표면·그림자. Floating 옵션·전용 pressed 시각 미제공. corner smoothing·그림자는 근사 |
| [Text button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/text-button) | 미구현 | — | 전용 Text button API 없음. |
| [Icon button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/icon-button) | 부분 구현 | [PleosIconButton.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosIconButton.kt) | 공통 L/M/S 크기·모서리·Basic 표면 · 선택적 selected 상태·선택 표면 · 접근성 이름·클릭 동작. Material Surface 상호작용 표시 사용. 가이드 전용 pressed 시각·비활성화·로딩 API 미제공 |
| [Keypad](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/keypad) | 미구현 | — | 키 배열·입력 동작을 갖춘 전용 API 없음. |

공유 정의: [PleosControlSize.kt](../src/main/java/dev/klyves/pleos/designsystem/components/actions/PleosControlSize.kt). `PleosControlSize`는 공통 크기 enum, 별도 공식 컴포넌트 아님.

## Bar

공식 문서: [Bar](https://document.pleos.ai/docs/connect/guide/docs-design/components/bar).

| 가이드의 유형 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| Window bar | 미구현 | — | 시스템 window 크기 변경·drag handle 연동 없음. |
| Scroll bar | 미구현 | — | 가이드형 drag control 없음. 화면 스크롤 자체는 이 구현으로 세지 않음 |

## Controllers

공식 문서: [Controllers](https://document.pleos.ai/docs/connect/guide/docs-design/components/controllers).

| 가이드의 유형 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| Continuous Slider | 테마 어댑터 | [PleosSlider.kt](../src/main/java/dev/klyves/pleos/designsystem/components/controllers/PleosSlider.kt) | Material 3 Slider에 색상·글꼴·레이블 적용. 값 범위·enabled 지원. 가이드 전용 track/handle · floating · icon · stepper · Step 옵션 미구현 |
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
| [Text Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/text-field) | 테마 어댑터 | [PleosTextField.kt](../src/main/java/dev/klyves/pleos/designsystem/components/fields/PleosTextField.kt) | Material 3 OutlinedTextField에 공통 테마·최소 높이·코너 적용. 값 입력·enabled·isError·보조 문구 지원. Read Only · 입력 유형별 옵션 · Medium/Small API · 원본 placeholder/suffix 배치 미제공 |
| [Number Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/number-field) | 미구현 | — | 숫자 입력·범위 처리를 위한 전용 API 없음. |

## Page Navigation

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [Page Navigation](https://document.pleos.ai/docs/connect/guide/docs-design/components/page-navigation) | 미구현 | — | Main/Depth 형태, 앱 아이콘과 Primary/Secondary 메뉴를 묶은 전용 구현 없음. 데모 앱의 화면 제목·탭은 이 컴포넌트를 대신하지 않음 |

## Popups

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [System Popup](https://document.pleos.ai/docs/connect/guide/docs-design/components/popups/system-popup) | 부분 구현 | [PleosPopup.kt](../src/main/java/dev/klyves/pleos/designsystem/components/popups/PleosPopup.kt) | Medium 760 / Large 1200 최대 폭 · 제목·선택 설명·사용자 본문 · 본문 스크롤·고정 버튼 · 1/2개 버튼과 가로·세로·자동 배치. 전용 Header 아이콘·SubTitle 옵션, 원본 corner smoothing·shadow 정밀 일치는 미구현 |
| [Toast Popup](https://document.pleos.ai/docs/connect/guide/docs-design/components/popups/toast-popup) | 미구현 | — | 전용 popup API 없음. 아래 독립 Toast 항목과 구분 |

## Tabs

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Tabs](https://document.pleos.ai/docs/connect/guide/docs-design/components/segmented-menu) | 부분 구현 | [PleosTabs.kt](../src/main/java/dev/klyves/pleos/designsystem/components/tabs/PleosTabs.kt) | Box 형태 선택 탭 · 좁은 창 가로 스크롤. 높이·inset 일부 반영. Line 타입 · Fitted 옵션 · 원본 corner smoothing·shadow 미제공 |

## Selections

| 공식 가이드 항목 | 상태 | 현재 소스 | 구현 범위와 남은 차이 |
| --- | --- | --- | --- |
| [Checkbox](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/checkbox) | 부분 구현 | [PleosCheckbox.kt](../src/main/java/dev/klyves/pleos/designsystem/components/selections/PleosCheckbox.kt) | checked·enabled · 행 전체 toggle · 48dp control·12dp radius·활성색 반영. 체크 glyph·색은 샘플 선택. 전용 pressed 시각 미반영 |
| [Radio button](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/radio) | 미구현 | — | 단일 선택 그룹용 전용 API 없음. |
| [Switch](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/switches) | 테마 어댑터 | [PleosSwitch.kt](../src/main/java/dev/klyves/pleos/designsystem/components/selections/PleosSwitch.kt) | Material 3 Switch·행 전체 toggle에 테마 적용. checked·enabled 지원. 가이드의 정확한 handle/track 형태·Invalid 옵션 미구현 |

## Spinner · System Notification · Toast · Widgets

| 공식 가이드 항목 | 상태 | 현재 소스 | 범위 |
| --- | --- | --- | --- |
| [Spinner](https://document.pleos.ai/docs/connect/guide/docs-design/components/spinner) | 미구현 | — | 전용 Spinner API 없음. 버튼 내부 Material 3 CircularProgressIndicator는 공식 Spinner 구현으로 세지 않음 |
| [System Notification](https://document.pleos.ai/docs/connect/guide/docs-design/components/notification/system-notification) | 미구현 | — | 전용 notification component 및 시스템 연동 없음. |
| [Toast](https://document.pleos.ai/docs/connect/guide/docs-design/components/toast) | 미구현 | — | 전용 Toast API 없음. |
| [Widgets](https://document.pleos.ai/docs/connect/guide/docs-design/components/widgets) | 미구현 | — | 전용 widget container 및 상호작용 없음. |

## 보조 레이아웃

- [PleosPanel.kt](../src/main/java/dev/klyves/pleos/designsystem/components/layout/PleosPanel.kt)의 `PleosPanel`: 데모 화면의 카드형 컨테이너
- 대응 공식 가이드 항목 없음. Bar·Popup·Widget 구현으로 분류 안 함
- `layout` 패키지에 두어 가이드 기반 컴포넌트와 구분
- 근거: 공식 수치·SVG 단위의 dp 해석·시각 차이·검증 한계는 [컴포넌트 구현 근거](component-sources.md), 색상·글꼴 매핑은 [디자인 토큰](design-tokens.md)
