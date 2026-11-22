# Pleos 컴포넌트 출처와 구현 범위

**기준:** 확인일 2026-10-30. 공식 가이드 본문·해당 페이지 제공 SVG를 읽고 시각 확인. 디자인 샘플에서 검토한 Compose 구현을 길동이앱·샘플 공통 디자인 라이브러리로 관리. Pleos 배포 공식 Android UI 라이브러리 아님.
관련 문서: [디자인 토큰](design-tokens.md) · [컴포넌트 구현 현황](component-catalog.md)

- ‘샘플 선택’: 최초 구현 당시 결정이자 현재 공통 라이브러리가 유지하는 정책

## 수치의 의미

- 단위: 아래 치수는 공식 SVG 원본 좌표에서 계산한 **SVG 단위**
- 웹 문서에 Android dp라는 명시 없음. 같은 숫자를 dp로 적용하는 것은 이 샘플의 구현 선택
- 그림 라벨은 outline path → 폰트 크기·weight·line-height를 path 외곽 크기에서 추측 안 함
- 타이포그래피 값: 별도 Foundations 문서 기준으로 확인 필요

## 직접 확인한 컴포넌트

| 컴포넌트 | 공식 문서의 상태·옵션 | 원본 SVG에서 확인한 수치·색상 |
| --- | --- | --- |
| Basic button | Pressed · Disabled · Loading. Loading은 입력 차단·loader 표시 | Large 높이 100 / radius 32, Medium 80 / 24, Small 64 / 16. Enabled 배경 `#131417` 5%, pressed 10%. Disabled label `#1B1C1E` 32%, border `#131417` 10%. Hierarchy 그림: Primary = 밝은 배경, Secondary = `#44464E` 배경으로 명명 |
| Toggle button | Toggled 기본 false · Pressed 기본 false · Disabled. Floating · Large/Medium/Small 옵션 | 상태·속성 예제 높이 80, neutral 배경 `#131417` 5%. Selected는 밝은 floating 표면/그림자로 표현. 모서리는 smoothing path → 단일 radius와 정확한 일치 미확인 |
| Tabs | Enable · Pressed · Selected. Box/Line 타입. Fitted=true 같은 폭 배치, false 왼쪽 정렬 | Box 상태 예제 outer 높이 100, 내부 선택/눌림 영역 높이 84, 상하 inset 8. Outer `#131417` 5%, pressed overlay 10%. 모서리는 smoothing path |
| Checkbox | Checked · Pressed · Disabled | control 48×48, radius 12. Checked `#02C265`, pressed dark overlay `#131417` 10% |
| Text Field | Value · Focused · Disabled · Read Only · Invalid. Text/Tel/Url/Email/Password. Medium/Small 옵션 | Anatomy 그림 field 높이 80, radius 24, cursor 3×32. Status 그림에 높이 100/radius 24 예제도 있음 → 80/100과 Medium/Small 대응 미확정 |
| Bar | Light/Dark · Dragging · Disabled · Pressed. Window bar·Scroll bar 구분 | 앱의 실제 시스템 window resizing/drag 동작과 연결되는 항목. 샘플 패널 헤더를 공식 Window bar로 부르지 않음 |

## 공식 링크

- [Basic button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/basic-button): [size SVG](https://document.pleos.ai/assets/images/basic_size-033b09c8bbef4d1776a3f4c7c70a49d0.svg), [state SVG](https://document.pleos.ai/assets/images/basic_state-4ec1963c8af4268285a73d71eae42d18.svg), [hierarchy SVG](https://document.pleos.ai/assets/images/basic_hierarchy-f5942b136c40fa910ceb0670c5c643e3.svg)
- [Toggle button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/toggle-button): [state SVG](https://document.pleos.ai/assets/images/toggle_state-ac74e8fc7902462ab2e74b5950d96c63.svg), [property SVG](https://document.pleos.ai/assets/images/toggle_property-5f7bb328641d7572fc4d70ff552b0579.svg)
- [Tabs](https://document.pleos.ai/docs/connect/guide/docs-design/components/segmented-menu): [state SVG](https://document.pleos.ai/assets/images/Segmented7-d19cfa2c49a16afc12931f6eeeb28c5c.svg)
- [Checkbox](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/checkbox): [unchecked states](https://document.pleos.ai/assets/images/Checkbox2-7fe36bdcf09b4a531b37e865114d687b.svg), [checked states](https://document.pleos.ai/assets/images/Checkbox4-7b5b179e93cd4a291f761a84ec258c7f.svg)
- [Text Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/text-field): [anatomy SVG](https://document.pleos.ai/assets/images/text_anatomy-0a5a4aae318ff4d2607b4402446a781d.svg), [status SVG](https://document.pleos.ai/assets/images/text_status-536367f063e7ef067ab7fa4a1d8e0339.svg)
- [Bar](https://document.pleos.ai/docs/connect/guide/docs-design/components/bar)
- [Typography](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/typography), [Colors](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/colors)

## 아직 확인하지 않은 부분과 샘플 선택

**2026-11-13 보완**
- 공통 `PleosButton` 비활성 배경: 일괄 `neutral` 대신 공식 Button 표의 Basic/Filled 전용 토큰으로 연결
- 비활성 전경: 공통 32% 글자색 토큰
- 토큰명·알파와 가이드 내부 불일치 해석: [디자인 토큰](design-tokens.md) 따름
- 앱 Agent 추천 패널: 별도 녹색 혼합 제거, `surface_basic` 표면색 사용

**미검증·근사**
- 실제 Figma 파일의 특정 node · variable binding · component variants와의 일치 미검증
- 모든 컴포넌트의 dark mode · 정확한 corner smoothing · shadow blur/spread/offset · 애니메이션 시간·easing: 전부 재현 보장 안 함
- Material 3 기반 switch/slider 등 어댑터·앱용 패널: 테마 재사용 예시. 공식 Pleos 컴포넌트의 정확한 구현으로 해석 금지
- Checkbox: 48dp control · 12dp radius · green 활성색은 위 SVG 따름. 체크 glyph는 Canvas로 직접 그린 근사 형태. 체크 표시 대비를 위해 어두운 색 선택 → 가이드 그림의 밝은 체크 표시와 다름
- Box Tabs 원형 corner smoothing · Toggle selected shadow: 기본 Compose shape/elevation으로 근사
- 샘플의 spacing · responsive layout · 추가 interaction · 임의 accent 사용: 데모 앱의 선택. 위 표의 출처 수치와 구분해 변경 가능

**2026-11-06 보완**
- 활성 Text Field · 미선택 Checkbox · 미선택 Switch 경계: `MaterialTheme.colorScheme.outline` 사용
- 목적: 기본 콘텐츠 표면에서 4.5:1 대비 확보를 위한 샘플의 역할 매핑. 원본 SVG의 모든 stroke 색 재현으로 주장 안 함
- 원본 팔레트와 Material 적용색 차이: [디자인 토큰](design-tokens.md)에 기록

**2026-11-07 보완**
- `PleosIconButton`: 앱에서 쓰는 아이콘 전용 동작을 공통 API로 제공
- 재사용: 크기·모서리는 기존 `PleosControlSize`, 기본·선택 표면은 기존 버튼 색상
- 제공: `contentDescription` · 선택적 `selected` semantics. 클릭 상호작용은 Material `Surface`
- 한계: 공식 Icon button 원본의 전체 상태·옵션을 새로 대조한 결과 아님. 전용 pressed·disabled·loading 시각 구현 주장 안 함

## System Popup — 2026-11-07

**확인 범위**
- [공식 System Popup 가이드](https://document.pleos.ai/en/docs/connect/guide/docs-design/components/popups/system-popup): Root · Title · Description · Confirm/Cancel Action 구조, 사용자 Body, Large/Medium, Single/Vertical/Horizontal 버튼 배치
- [크기 SVG](https://document.pleos.ai/assets/images/pop_size-f9d32156cd7f49791cef63ce50637d1a.svg): Large 1200 · Medium 760 폭 명시. 이 숫자를 Android dp 최대 폭으로 쓰는 것은 공통 모듈의 구현 선택

**`PleosPopup` 구현**
- 앱 창 안에서 크기를 제한하는 Compose Dialog. 공유 `backgroundPopup` · 글꼴 · 32dp 모서리 · 버튼 사용
- 근사: 원본 corner smoothing·그림자
- 미제공: Header 아이콘·SubTitle 독립 옵션
- 추가 동작: 본문만 스크롤, 제목·버튼 고정. 좁은 창에서 버튼 자동 세로 배치
- 닫기: 기본 바깥 터치 닫기 비활성. Back/버튼 동작은 호출자가 결정
- 길동이앱: 소개·고지 메뉴·폰트 전문을 같은 인스턴스의 본문으로 전환
- 네이티브 충전 설정 화면을 그대로 복제한 컴포넌트 아님
