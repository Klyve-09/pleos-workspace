# Pleos 가이드와 Compose 토큰

**기준:** 공개 Pleos Connect 디자인 가이드를 코드로 옮긴 길동이앱·디자인 샘플 공통 독립 라이브러리. 수치는 웹 가이드 PNG/SVG 표에 인쇄된 값 기준.
관련 문서: [컴포넌트 출처](component-sources.md) · [컴포넌트 구현 현황](component-catalog.md)

- Pleos 배포 공식 UI 라이브러리 아님. 원격 Figma 노드 추출·픽셀 단위 대조 결과도 아님
- 확인 범위: 공식 다운로드 `.fig` 에셋 존재 · 가이드 색상·타이포그래피 표
- 기존 문서의 ‘샘플 선택’: 최초 구현 당시 결정이자 현재 공통 라이브러리가 유지하는 정책

## 원본

- [저장소에 보관한 Figma 원본](../design/Pleos_Connect_design_assets_215.fig)
- [Colors 가이드](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/colors)
- [Typography 가이드](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/typography)
- [공식 Grayscale 표](https://document.pleos.ai/assets/images/grayscale-f6be0c4273c5777035ffd84ea28013c9.png)
- [Background 표](https://document.pleos.ai/assets/images/system-color-background-7bee5722e2912af73a71dd8267a463f0.png), [Surface 표](https://document.pleos.ai/assets/images/system-color-surface-d06b9b9d696cedf82963437c12832af3.png)
- [Button 표](https://document.pleos.ai/assets/images/system-color-button-7fe4b0136b1e45f7264ce44b7297c896.png), [Text 표](https://document.pleos.ai/assets/images/system-color-text-e7366a153c7953a16d9d7939a9ce2b25.png)
- [Informative 표](https://document.pleos.ai/assets/images/system-color-informative-ef19e6a5596f00f102603ca3413577e3.png)

원본 확인일: 2026-10-30. Material 역할 보완: 2026-11-06.

## Material 3 Expressive 적용 규칙 (2026-11-06)

- 보존: `PleosColors.kt`의 원본 HEX·별칭과 `PleosTheme.colors`
- 분리: `PleosColorScheme.kt`가 Material 역할을 따로 정의
- 공식 색상표와 일치하는 원시 색이라도 모든 배경의 글자색으로 쓸 수 있다는 의미 아님

| 역할 | 기준 |
|---|---|
| `primary` · `secondary` | 가독성 있는 중립 강조색. Basic 버튼 5% alpha 채움은 전용 `buttonBasic`/`neutral`에 유지, Material 전경 역할 `secondary`로 사용 안 함 |
| `tertiary` · `error` · 활성 `outline` | 원본 positive·negative·보조 텍스트에서 출발. 기본 표면·화면 배경·`surface_high` 세 배경 각각 ≥ 4.5:1까지 최소 단계 보정(주간 → 진한 중립색, 야간 → 흰색 방향) |
| 채움 위 글자색 | 밝은·어두운 대비색 중 더 읽기 쉬운 색 선택. 비활성 상태·장식 경계는 별도 역할 |
| `surfaceDim` · `surfaceBright` · `surfaceContainer*` | Pleos 중립 척도로 명시 → 기본 Material 색상 혼입 방지 |
| `*Fixed` 12개 | 테마가 바뀌어도 유지되는 역할도 명시. 주간 팔레트의 중립 표면·파랑·대비색 재사용. 주간·야간 동일 값·콘텐츠 쌍 ≥ 4.5:1 검사. Material 확장 정책 |
| 모서리 | extraSmall/small/medium/large/extraLarge = 16/16/24/32/32dp. 기존 컨트롤에서 가져온 샘플 공통 정책. 공식 문서의 모든 컴포넌트가 이 역할을 강제한다는 뜻 아님 |
| Typography | 기본 크기·행간은 아래 표 유지. Expressive 강조 역할도 Asta Sans·같은 크기·행간, Headline/Title 800 · Body 700 · Label 500으로 강조. Body/Label 숫자 굵기는 Material 역할용 샘플 확장값, 공식 Strong의 숫자 해석으로 주장 안 함 |
| 모션 | 초기값 `MotionScheme.standard()`. 주행 허용·시선 유도 애니메이션은 테마가 결정 안 함 |

- 대비 검사: `PleosColorSchemeTest`가 주간·야간 콘텐츠 쌍과 위 세 표면의 accent 전경 검사
- 한계: 임의의 모든 배경·투명도 조합, 실제 디스플레이 물리 가독성 보장 아님

## 원시 팔레트

| 토큰 | Light | Dark |
| --- | --- | --- |
| basic_00 | `#FFFFFF` | `#131417` |
| basic_50 | `#F7F8FA` | `#1D1E21` |
| basic_100 | `#EDEEF2` | `#313236` |
| basic_200 | `#E0E1E6` | `#44464E` |
| basic_300 | `#C7C9CE` | `#686A72` |
| basic_400 | `#A4A8AE` | `#A4A8AE` |
| basic_500 | `#686A72` | `#C7C9CE` |
| basic_600 | `#44464E` | `#E0E1E6` |
| basic_700 | `#313236` | `#EDEEF2` |
| basic_800 | `#1D1E21` | `#F7F8FA` |
| basic_900 | `#131417` | `#FFFFFF` |

## 의미 토큰과 샘플 API

- 값: 표에 인쇄된 별칭을 위 원시 팔레트로 해석
- 예외: Basic 버튼 enabled/pressed는 아래 개별 컴포넌트 SVG 우선 규칙 적용

| 가이드 토큰 | Light 별칭 | Dark 별칭 | `PleosTheme.colors` |
| --- | --- | --- | --- |
| background_primary | basic_50 | basic_50 | background |
| background_secondary | basic_00 | basic_00 | backgroundSecondary |
| background_popup | basic_00 | basic_100 | backgroundPopup |
| surface_basic | basic_00 | basic_50 | surface |
| surface_low | basic_50 | basic_00 | surfaceLow |
| surface_high | basic_100 | basic_100 | surfaceVariant |
| surface_accent | basic_200 | basic_200 | surfaceAccent |
| button_filled_enabled | basic_600 | basic_600 | primary |
| button_filled_pressed | basic_700 | basic_500 | buttonFilledPressed |
| button_filled_disabled | alpha_dark_50 | alpha_dark_50 | buttonFilledDisabled |
| button_basic_enabled | alpha_dark_50 | alpha_dark_50 | buttonBasic |
| button_basic_pressed | alpha_dark_100 | alpha_dark_100 | buttonBasicPressed |
| button_basic_disabled | alpha_light_200 | alpha_light_200 | buttonBasicDisabled |

**텍스트**
- 기본색: Light `#131417` · Dark `#FFFFFF`
- 알파: primary/secondary/tertiary/quaternary = 100%/84%/64%/32%
- 연결: 순서대로 `onSurface` · `onSurfaceVariant` · `onSurfaceTertiary` · `onSurfaceDisabled`
- 반전 텍스트 행: 같은 이름이 반복 → 별도 공식 토큰 이름 추정 안 함

**샘플 역할**
- `neutral` = `button_basic_enabled` 재사용, `border` = `surface_accent` 재사용. 샘플의 역할 이름
- `onNeutral` · `onPrimary`: 샘플의 내용 대비색
- 채워진 버튼: Light 어두운 배경 → 흰색, Dark 밝은 배경 → `#131417`
- 가이드에 없는 공식 토큰이 있다고 주장 안 함
- Material 3 primary/secondary/container/inverse/scrim 역할 연결도 샘플 어댑터

| Informative 가이드 토큰 | Light | Dark | 샘플 역할 |
| --- | --- | --- | --- |
| informative_active | `#02C265` | `#00E074` | informativeActive |
| informative_positive | `#0064FF` | `#0082FF` | informativePositive |
| informative_negative | `#FE3D16` | `#FF4C28` | error |
| informative_autonomous_driving | `#5A46FA` | `#6A57FF` | informativeAutonomousDriving |

- 샘플 결정: `error`를 negative에 연결, 채워진 오류 표면의 `onError`에 `#131417` 사용

### 가이드 내부의 불일치 처리

**견본과 별칭 불일치**
- 일부 의미 토큰 표에서 색상 견본과 인쇄된 별칭이 맞지 않음
- 예: Background 표 `background_primary`는 양쪽 `basic_50` 표기, 견본은 Grayscale 표 `basic_50`과 다름. Surface·Button 표도 유사한 차이
- 원칙: **견본 픽셀 추출 대신 인쇄된 별칭 + Grayscale 표의 명시적 HEX 값** 따름
- Basic 버튼: 아래의 더 구체적인 컴포넌트 SVG 우선
- 실제 제품 적용 전 최신 원본 디자인과 확인 필요

**알파 척도**

| 표 | 토큰 | Light | Dark |
|---|---|---|---|
| [White Alpha 표](https://document.pleos.ai/assets/images/white-alpha-1a1359524cb98282c87149651de538d8.png) | `basic_alpha_light_*` | `#131417` | `#FFFFFF` |
| [Gray Alpha 표](https://document.pleos.ai/assets/images/gray-alpha-0ce361ac45bdc95d66fc57411cf28ae6.png) | `basic_alpha_dark_*` | `#FFFFFF` | `#131417` |

- 접미사 50/100/200/300/400/500 = 알파 5%/10%/20%/30%/40%/50%
- 의미 표에서 생략된 `basic_` 접두사: 같은 척도로 연결

**Basic 버튼**
- [Hierarchy SVG](https://document.pleos.ai/assets/images/basic_hierarchy-f5942b136c40fa910ceb0670c5c643e3.svg)·[State SVG](https://document.pleos.ai/assets/images/basic_state-4ec1963c8af4268285a73d71eae42d18.svg): Light 배경에 enabled=`#131417` 5%, pressed=`#131417` 10%
- 이 컴포넌트 값을 `buttonBasic`/`buttonBasicPressed`·`neutral`에 적용
- Dark: 흰색 5%/10%로 반전. **샘플의 명시적인 적응 결정**이며 확인된 공식 Dark 수치로 주장 안 함
- disabled 알파 속성: 색상표에 인쇄된 이름 그대로 해석

**2026-11-13 보완: `PleosButton` 비활성**
- 배경: Basic → `buttonBasicDisabled`, Filled → `buttonFilledDisabled`
- 전경: `onSurfaceDisabled`(기본 글자색의 32%)
- 활성 버튼을 로딩 중 잠글 때: 활성 배경·전경·로더 유지
- 호출자가 `enabled=false` 지정 시: 로딩 여부와 관계없이 비활성 색상 적용

## 타이포그래피

| 가이드 분류 | Large 크기/행간 | Medium 크기/행간 | Small 크기/행간 | 가이드의 굵기 선택지 |
| --- | --- | --- | --- | --- |
| Headline | 60 / 80 | 56 / 72 | 48 / 64 | Extra Bold, Bold |
| Title | 40 / 52 | 36 / 44 | 32 / 40 | Extra Bold, Bold, Regular |
| Body | 30 / 38 | 28 / 36 | 26 / 34 | Strong, Normal |
| Label | 미기재 | 24 / 28 | 20 / 24 | Normal |

원본 SVG: [Headline](https://document.pleos.ai/assets/images/headline-cdddc157495a452d70cb6fc2cc2d7359.svg), [Title](https://document.pleos.ai/assets/images/title-4ba825297b802194558f4ac3a33de511.svg), [Body](https://document.pleos.ai/assets/images/body-a60c3c3a40cf6fcc0b4b2c4e39eeccf1.svg), [Label](https://document.pleos.ai/assets/images/label-573dca295b60eefe86fabf8f0f0ba734.svg).

**단위**
- 가이드 Size·Line height 수치 → Compose `sp`로 해석해 접근성 글꼴 배율 적용. `sp` 적용은 샘플의 단위 해석
- 가이드의 최소 12sp와 실제 픽셀 높이 18px 이상: 같은 단위로 간주 안 함

**굵기·역할 연결**
- 샘플 선택: Headline/Title Bold(700), Body/Label Normal(400)
- `Strong` 숫자 굵기: 가이드에서 확인 불가 → 추정 안 함
- MaterialTheme headline/title/body 이름에 같은 분류 연결. display는 headline 재사용
- 가이드에 없는 `labelLarge`: 24sp 재사용

**행간·자간**
- 행간: 공식 Typography 페이지 오른쪽 Line height 열에서 확인한 표 수치
- display: Headline의 크기·행간 재사용. labelLarge: Label Medium 24/28 재사용
- 자간 0sp: 샘플의 선택

## Asta Sans

- 출처: 가이드의 시스템 글꼴 링크 [Google Fonts Asta Sans](https://fonts.google.com/specimen/Asta+Sans)
- 번들: 한국어·라틴 문자 포함 variable TTF를 앱 리소스로 포함 → 네트워크 없이 표시
- 굵기: `FontVariation.weight`로 300/400/500/600/700/800 명시
- 앱 minSdk: 28

**배포·라이선스**
- 배포 파일: [google/fonts/ofl/astasans](https://github.com/google/fonts/tree/main/ofl/astasans)
- 메타데이터: [METADATA.pb](https://raw.githubusercontent.com/google/fonts/main/ofl/astasans/METADATA.pb) — designer=42dot, wght=300..800
- 원저장소: [42dot/Asta-Sans](https://github.com/42dot/Asta-Sans)
- 라이선스: [SIL Open Font License 1.1 원문](https://raw.githubusercontent.com/google/fonts/main/ofl/astasans/OFL.txt), [모듈에 포함한 OFL 원문](../src/main/assets/licenses/AstaSans-OFL.txt)
- 보관: 폰트 저작권·OFL 원문을 프로젝트에 함께 보관
- OFL 적용 대상: 폰트. 이 샘플이 Pleos 공식 배포물이라는 의미 아님
