# Pleos 가이드와 Compose 토큰

이 모듈은 공개 Pleos Connect 디자인 가이드를 코드로 옮겨 길동이앱과 디자인 샘플이 함께 사용하는 독립 라이브러리다. Pleos가 배포하는 공식 UI 라이브러리가 아니며, 원격 Figma 노드에서 추출하거나 픽셀 단위로 대조한 결과도 아니다. 공식 다운로드 `.fig` 에셋의 존재와 가이드의 색상·타이포그래피 표를 확인했다. 아래 수치는 웹 가이드가 제공하는 PNG/SVG 표의 인쇄된 값을 기준으로 한다. 기존 문서의 ‘샘플 선택’은 최초 구현 당시의 결정이며, 현재 공통 라이브러리가 유지하는 정책이다.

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

`PleosColors.kt`의 원본 HEX·별칭과 `PleosTheme.colors`는 보존합니다. `PleosColorScheme.kt`는 Material 역할을 따로 정의합니다. 공식 색상표와 일치하는 원시 색을 모든 배경의 글자색으로 사용할 수 있다는 의미는 아닙니다.

- `primary`와 `secondary`는 가독성 있는 중립 강조색을 사용합니다. Basic 버튼의 5% alpha 채움은 전용 `buttonBasic`/`neutral`에 유지하며 Material의 전경 역할 `secondary`로 쓰지 않습니다.
- `tertiary`, `error`, 활성 `outline`은 원본 positive·negative·보조 텍스트에서 출발합니다. 기본 표면·화면 배경·`surface_high` 세 배경에서 각각 4.5:1을 만족할 때까지 주간은 진한 중립색, 야간은 흰색 방향으로 최소 단계 보정합니다. 채움 위 글자색은 밝고 어두운 대비색 중 더 읽기 쉬운 색을 선택합니다. 비활성 상태와 장식 경계는 별도 역할입니다.
- Material의 `surfaceDim`/`surfaceBright`/`surfaceContainer*`도 Pleos 중립 척도로 명시해 기본 Material 색상이 섞이지 않도록 합니다.
- 테마가 바뀌어도 유지되는 Material의 `*Fixed` 역할 12개도 명시합니다. 주간 팔레트의 중립 표면·파랑과 대비색을 재사용하며, 값이 주간·야간에 같고 콘텐츠 쌍이 4.5:1을 만족하는지 검사합니다. 이 연결은 Material 확장 정책입니다.
- 모서리 역할 extraSmall/small/medium/large/extraLarge는 16/16/24/32/32dp로 연결합니다. 기존 컨트롤에서 가져온 샘플 공통 정책이며, 공식 문서의 모든 컴포넌트가 이 역할을 강제한다는 뜻은 아닙니다.
- 기본 Typography 크기·행간은 아래 표를 유지합니다. Expressive 강조 역할도 Asta Sans·같은 크기·행간을 사용하며, Headline/Title 800, Body 700, Label 500으로 강조합니다. Body/Label의 숫자 굵기는 Material 역할을 위한 샘플 확장값이며 공식 Strong의 숫자 해석으로 주장하지 않습니다.
- 초기 모션은 `MotionScheme.standard()`입니다. 주행 허용이나 시선 유도 애니메이션을 테마가 결정하지 않습니다.

색상 대비는 `PleosColorSchemeTest`에서 주간·야간의 콘텐츠 쌍과 위 세 표면의 accent 전경을 검사합니다. 임의의 모든 배경·투명도 조합이나 실제 디스플레이의 물리 가독성을 보장하는 검증은 아닙니다.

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

아래는 표에 인쇄된 별칭을 위 원시 팔레트로 해석한 값이다. Basic 버튼 enabled/pressed는 아래에서 설명하는 개별 컴포넌트 SVG 우선 규칙을 적용한다.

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

텍스트의 기본색은 Light에서 `#131417`, Dark에서 `#FFFFFF`이다. primary/secondary/tertiary/quaternary의 알파는 각각 100%/84%/64%/32%이다. `onSurface`, `onSurfaceVariant`, `onSurfaceTertiary`, `onSurfaceDisabled`에 순서대로 연결한다. 표의 반전 텍스트 행은 같은 이름이 반복되어 있어 별도의 공식 토큰 이름을 추정하지 않았다.

`neutral`은 `button_basic_enabled`, `border`는 `surface_accent`를 재사용하는 샘플의 역할 이름이다. `onNeutral`과 `onPrimary`는 샘플의 내용 대비색이다. 채워진 버튼은 Light의 어두운 배경에 흰색, Dark의 밝은 배경에 `#131417`을 사용한다. 가이드에 없는 공식 토큰이 있다고 주장하지 않는다. Material 3의 primary/secondary/container/inverse/scrim 역할과의 연결 역시 샘플 어댑터이다.

| Informative 가이드 토큰 | Light | Dark | 샘플 역할 |
| --- | --- | --- | --- |
| informative_active | `#02C265` | `#00E074` | informativeActive |
| informative_positive | `#0064FF` | `#0082FF` | informativePositive |
| informative_negative | `#FE3D16` | `#FF4C28` | error |
| informative_autonomous_driving | `#5A46FA` | `#6A57FF` | informativeAutonomousDriving |

`error`를 negative에 연결하고, 채워진 오류 표면의 `onError`에 `#131417`을 쓰는 것은 샘플의 결정이다.

### 가이드 내부의 불일치 처리

일부 의미 토큰 표에서 색상 견본과 인쇄된 별칭이 서로 맞지 않는다. 예를 들어 Background 표의 `background_primary`는 양쪽에 `basic_50`이라고 쓰여 있지만 견본은 Grayscale 표의 `basic_50`과 다르다. Surface 및 Button 표에도 유사한 차이가 있다. 이 구현은 원칙적으로 **견본 픽셀을 추출하는 대신, 인쇄된 별칭과 Grayscale 표의 명시적 HEX 값**을 따른다. Basic 버튼은 아래의 더 구체적인 컴포넌트 SVG를 우선한다. 실제 제품 적용 전에는 최신 원본 디자인과 확인해야 한다.

[White Alpha 표](https://document.pleos.ai/assets/images/white-alpha-1a1359524cb98282c87149651de538d8.png)는 `basic_alpha_light_*`를 Light=`#131417`, Dark=`#FFFFFF`로, [Gray Alpha 표](https://document.pleos.ai/assets/images/gray-alpha-0ce361ac45bdc95d66fc57411cf28ae6.png)는 `basic_alpha_dark_*`를 Light=`#FFFFFF`, Dark=`#131417`로 표시한다. 접미사 50/100/200/300/400/500은 각각 알파 5%/10%/20%/30%/40%/50%이다. 의미 표에서 생략된 `basic_` 접두사는 같은 척도로 연결했다.

Basic 버튼의 [Hierarchy SVG](https://document.pleos.ai/assets/images/basic_hierarchy-f5942b136c40fa910ceb0670c5c643e3.svg)와 [State SVG](https://document.pleos.ai/assets/images/basic_state-4ec1963c8af4268285a73d71eae42d18.svg)는 Light 배경에 enabled=`#131417` 5%, pressed=`#131417` 10%를 사용한다. 이 구체적인 컴포넌트 값을 `buttonBasic`/`buttonBasicPressed`와 `neutral`에 적용했다. Dark에서는 흰색 5%/10%로 반전하는 것이 **샘플의 명시적인 적응 결정**이며, 확인된 공식 Dark 수치로 주장하지 않는다. disabled 알파 속성은 색상표에 인쇄된 이름을 그대로 해석한다.

2026-11-13 보완: `PleosButton`의 비활성 배경은 Basic의 `buttonBasicDisabled`와 Filled의 `buttonFilledDisabled`를 각각 적용한다. 전경은 `onSurfaceDisabled`(기본 글자색의 32%)를 사용한다. 활성 버튼을 로딩 중 잠그는 경우에는 활성 배경·전경과 로더를 유지하며, 호출자가 `enabled=false`로 지정한 경우에는 로딩 여부와 관계없이 비활성 색상을 적용한다.

## 타이포그래피

| 가이드 분류 | Large 크기/행간 | Medium 크기/행간 | Small 크기/행간 | 가이드의 굵기 선택지 |
| --- | --- | --- | --- | --- |
| Headline | 60 / 80 | 56 / 72 | 48 / 64 | Extra Bold, Bold |
| Title | 40 / 52 | 36 / 44 | 32 / 40 | Extra Bold, Bold, Regular |
| Body | 30 / 38 | 28 / 36 | 26 / 34 | Strong, Normal |
| Label | 미기재 | 24 / 28 | 20 / 24 | Normal |

원본 SVG: [Headline](https://document.pleos.ai/assets/images/headline-cdddc157495a452d70cb6fc2cc2d7359.svg), [Title](https://document.pleos.ai/assets/images/title-4ba825297b802194558f4ac3a33de511.svg), [Body](https://document.pleos.ai/assets/images/body-a60c3c3a40cf6fcc0b4b2c4e39eeccf1.svg), [Label](https://document.pleos.ai/assets/images/label-573dca295b60eefe86fabf8f0f0ba734.svg).

가이드의 Size 및 Line height 수치를 Android Compose에서는 접근성 글꼴 배율을 적용하도록 `sp`로 해석했다. `sp` 적용은 샘플의 단위 해석이다. 가이드는 최소 12sp와 실제 픽셀 높이 18px 이상을 설명하지만 이 둘을 같은 단위로 간주하지 않는다.

이 샘플은 Headline/Title에 Bold(700), Body/Label에 Normal(400)을 선택했다. `Strong`의 숫자 굵기는 가이드에서 확인할 수 없어 추정하지 않았다. MaterialTheme의 headline/title/body 이름에 같은 분류를 연결하며, display에는 headline을 재사용한다. 가이드에 없는 `labelLarge`는 24sp를 재사용한다.

행간은 공식 Typography 페이지 오른쪽 Line height 열에서 확인한 표의 수치를 따른다. display는 Headline의 크기와 행간을, labelLarge는 Label Medium의 24/28을 재사용한다. 자간 0sp는 샘플의 선택이다.

## Asta Sans

가이드의 시스템 글꼴 링크는 [Google Fonts Asta Sans](https://fonts.google.com/specimen/Asta+Sans)이다. 모듈은 한국어·라틴 문자를 포함한 variable TTF를 앱 리소스로 번들하여 네트워크 없이 표시한다. `FontVariation.weight`로 300/400/500/600/700/800을 명시한다. 앱의 minSdk는 28이다.

- 배포 파일: [google/fonts/ofl/astasans](https://github.com/google/fonts/tree/main/ofl/astasans)
- 메타데이터: [METADATA.pb](https://raw.githubusercontent.com/google/fonts/main/ofl/astasans/METADATA.pb) — designer=42dot, wght=300..800
- 원저장소: [42dot/Asta-Sans](https://github.com/42dot/Asta-Sans)
- 라이선스: [SIL Open Font License 1.1 원문](https://raw.githubusercontent.com/google/fonts/main/ofl/astasans/OFL.txt), [모듈에 포함한 OFL 원문](../src/main/assets/licenses/AstaSans-OFL.txt)

폰트 저작권과 OFL 원문을 프로젝트에 함께 보관한다. 이 라이선스는 폰트에 적용되며, 이 샘플이 Pleos 공식 배포물임을 의미하지 않는다.
