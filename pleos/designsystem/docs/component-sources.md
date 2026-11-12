# Pleos 컴포넌트 출처와 구현 범위

확인일: 2026-10-30. 공식 가이드 본문과 해당 페이지가 제공하는 SVG를 읽고 시각적으로 확인했습니다. 디자인 샘플에서 검토한 Compose 구현을 현재 길동이앱과 샘플이 사용하는 공통 디자인 라이브러리로 관리합니다. Pleos가 배포하는 공식 Android UI 라이브러리가 아닙니다. 아래의 ‘샘플 선택’은 최초 구현 당시의 결정이며, 현재 공통 라이브러리가 유지하는 정책입니다.

## 수치의 의미

아래 치수는 공식 SVG의 원본 좌표에서 계산한 **SVG 단위**입니다. 웹 문서에는 이 숫자가 Android dp라고 명시되어 있지 않습니다. 동일한 숫자를 dp에 적용하는 것은 이 샘플의 구현 선택입니다. 그림의 라벨은 outline path이므로 폰트 크기·weight·line-height를 path의 외곽 크기에서 추측하지 않았습니다. 타이포그래피 값은 별도의 Foundations 문서를 기준으로 확인해야 합니다.

## 직접 확인한 컴포넌트

| 컴포넌트 | 공식 문서의 상태·옵션 | 원본 SVG에서 확인한 수치·색상 |
| --- | --- | --- |
| Basic button | Pressed, Disabled, Loading. Loading은 입력을 막고 loader를 표시. | Large 높이 100 / radius 32, Medium 80 / 24, Small 64 / 16. Enabled 배경 `#131417` 5%, pressed 10%. Disabled label `#1B1C1E` 32%, border `#131417` 10%. Hierarchy 그림은 Primary를 밝은 배경, Secondary를 `#44464E` 배경으로 명명. |
| Toggle button | Toggled 기본 false, Pressed 기본 false, Disabled. Floating, Large/Medium/Small 옵션. | 상태·속성 예제 높이 80, neutral 배경 `#131417` 5%. Selected는 밝은 floating 표면/그림자로 표현. 모서리는 smoothing이 있는 path이므로 단일 radius와의 정확한 일치는 확인하지 않음. |
| Tabs | Enable, Pressed, Selected. Box/Line 타입. Fitted=true는 같은 폭으로 배치, false는 왼쪽 정렬. | Box 상태 예제 outer 높이 100, 내부 선택/눌림 영역 높이 84, 상하 inset 8. Outer `#131417` 5%, pressed overlay 10%. 모서리는 smoothing path. |
| Checkbox | Checked, Pressed, Disabled. | control 48×48, radius 12. Checked `#02C265`, pressed dark overlay `#131417` 10%. |
| Text Field | Value, Focused, Disabled, Read Only, Invalid. Text/Tel/Url/Email/Password. Medium/Small 옵션. | Anatomy 그림 field 높이 80, radius 24, cursor 3×32. Status 그림에는 높이 100/radius 24 예제도 존재하므로 80/100과 Medium/Small의 대응은 확정하지 않음. |
| Bar | Light/Dark, Dragging, Disabled, Pressed. Window bar와 Scroll bar 구분. | 앱의 실제 시스템 window resizing/drag 동작과 연결되는 항목. 샘플 패널 헤더를 공식 Window bar로 부르지 않음. |

## 공식 링크

- [Basic button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/basic-button): [size SVG](https://document.pleos.ai/assets/images/basic_size-033b09c8bbef4d1776a3f4c7c70a49d0.svg), [state SVG](https://document.pleos.ai/assets/images/basic_state-4ec1963c8af4268285a73d71eae42d18.svg), [hierarchy SVG](https://document.pleos.ai/assets/images/basic_hierarchy-f5942b136c40fa910ceb0670c5c643e3.svg).
- [Toggle button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/toggle-button): [state SVG](https://document.pleos.ai/assets/images/toggle_state-ac74e8fc7902462ab2e74b5950d96c63.svg), [property SVG](https://document.pleos.ai/assets/images/toggle_property-5f7bb328641d7572fc4d70ff552b0579.svg).
- [Tabs](https://document.pleos.ai/docs/connect/guide/docs-design/components/segmented-menu): [state SVG](https://document.pleos.ai/assets/images/Segmented7-d19cfa2c49a16afc12931f6eeeb28c5c.svg).
- [Checkbox](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/checkbox): [unchecked states](https://document.pleos.ai/assets/images/Checkbox2-7fe36bdcf09b4a531b37e865114d687b.svg), [checked states](https://document.pleos.ai/assets/images/Checkbox4-7b5b179e93cd4a291f761a84ec258c7f.svg).
- [Text Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/text-field): [anatomy SVG](https://document.pleos.ai/assets/images/text_anatomy-0a5a4aae318ff4d2607b4402446a781d.svg), [status SVG](https://document.pleos.ai/assets/images/text_status-536367f063e7ef067ab7fa4a1d8e0339.svg).
- [Bar](https://document.pleos.ai/docs/connect/guide/docs-design/components/bar).
- [Typography](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/typography), [Colors](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/colors).

## 아직 확인하지 않은 부분과 샘플 선택

2026-11-13 보완: 공통 `PleosButton`의 비활성 배경을 일괄 `neutral` 대신 공식 Button 표의 Basic/Filled 전용 토큰으로 연결했다. 비활성 전경은 공통 32% 글자색 토큰을 사용한다. 토큰명·알파와 가이드 내부 불일치의 해석은 [디자인 토큰](design-tokens.md)을 따른다. 앱의 Agent 추천 패널은 별도 녹색 혼합을 제거하고 `surface_basic` 표면색을 사용한다.

- 실제 Figma 파일의 특정 node, variable binding, component variants와의 일치 여부는 검증하지 않았습니다.
- 모든 컴포넌트의 dark mode, 정확한 corner smoothing, shadow blur/spread/offset, 애니메이션 시간과 easing은 전부 재현했다고 보장하지 않습니다.
- Material 3 기반 switch/slider 등 어댑터와 앱용 패널은 테마 재사용 예시입니다. 해당 요소를 공식 Pleos 컴포넌트의 정확한 구현이라고 해석하면 안 됩니다.
- Checkbox의 48dp control, 12dp radius, green 활성색은 위 SVG를 따릅니다. 체크 glyph는 Canvas로 직접 그린 근사 형태이며, 체크 표시의 대비를 위해 어두운 색을 선택했습니다. 가이드 그림의 밝은 체크 표시와 다릅니다. Box Tabs의 원형 corner smoothing과 Toggle의 selected shadow도 기본 Compose shape/elevation으로 근사합니다.
- 샘플의 spacing, responsive layout, 추가 interaction, 임의 accent 사용은 데모 앱의 선택입니다. 위 표에 명시된 출처 수치와 구분해서 변경할 수 있습니다.

2026-11-06 보완: 활성 Text Field·미선택 Checkbox·미선택 Switch의 경계는 `MaterialTheme.colorScheme.outline`을 사용합니다. 이는 기본 콘텐츠 표면에서 4.5:1 대비를 확보하기 위한 샘플의 역할 매핑이며, 원본 SVG의 모든 stroke 색을 그대로 재현한 결과로 주장하지 않습니다. 원본 팔레트와 Material 적용색의 차이는 [디자인 토큰](design-tokens.md)에 기록합니다.

2026-11-07 보완: `PleosIconButton`은 앱에서 사용하는 아이콘 전용 동작을 공통 API로 제공합니다. 크기·모서리는 기존 `PleosControlSize`를, 기본 표면과 선택 표면은 기존 버튼 색상을 재사용합니다. `contentDescription`과 선택적 `selected` semantics를 제공하고 Material `Surface`의 클릭 상호작용을 사용합니다. 이 추가는 공식 Icon button 원본의 전체 상태·옵션을 새로 대조한 결과가 아니며, 전용 pressed·disabled·loading 시각을 구현했다고 주장하지 않습니다.

## System Popup — 2026-11-07

[공식 System Popup 가이드](https://document.pleos.ai/en/docs/connect/guide/docs-design/components/popups/system-popup)의 Root·Title·Description·Confirm/Cancel Action 구조, 사용자 Body, Large/Medium 및 Single/Vertical/Horizontal 버튼 배치를 확인했습니다. [크기 SVG](https://document.pleos.ai/assets/images/pop_size-f9d32156cd7f49791cef63ce50637d1a.svg)에는 Large 1200, Medium 760 폭이 명시되어 있습니다. 이 숫자를 Android dp 최대 폭으로 사용하는 것은 공통 모듈의 구현 선택입니다.

`PleosPopup`은 앱 창 안에서 크기를 제한하는 Compose Dialog이며 공유 `backgroundPopup`·글꼴·32dp 모서리·버튼을 사용합니다. 원본 corner smoothing과 그림자는 근사하며, Header 아이콘·SubTitle의 독립 옵션은 제공하지 않습니다. 본문만 스크롤하고 제목·버튼을 고정하며, 좁은 창에서 자동으로 버튼을 세로 배치하는 동작을 추가했습니다. 기본 바깥 터치 닫기는 비활성화하고 Back/버튼 동작은 호출자가 정합니다. 길동이앱은 소개·고지 메뉴·폰트 전문을 같은 인스턴스의 본문으로 전환합니다. 네이티브 충전 설정 화면을 그대로 복제한 컴포넌트는 아닙니다.
