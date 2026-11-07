# Pleos Compose Design Sample

Pleos Connect의 공개 디자인 가이드를 바탕으로 **공통 디자인 라이브러리를 사용하는 데모 앱**을 구성한 Android 샘플입니다. Pleos 공식 SDK가 아닌 독립 구현이며, 차량 API 없이 로컬 상태만 조작합니다.

## 프로젝트 열기와 실행

저장소 전체를 받은 뒤 Android Studio에서 이 폴더를 열고 `app` 구성을 실행합니다. 공통 소스는 저장소 루트의 [`pleos/designsystem`](../../pleos/designsystem/README.md)에 있으며, 길동이앱과 같은 라이브러리를 사용합니다. Android SDK Platform 37.1, Build Tools 36.0.0, Gradle JDK 17, 최소 Android 9(API 28)이 필요합니다. Kotlin/Java 출력은 JVM 17을 대상으로 합니다. Pleos Connect v2.1.0 / API 34 에뮬레이터와 일반 Android 기기에서 실행할 수 있습니다.

```sh
./gradlew :app:assembleDebug :pleos:designsystem:assembleDebug :app:lintDebug
# 실행 중인 에뮬레이터 한 대만 지정할 때
ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest
```

- APK: `app/build/outputs/apk/debug/app-debug.apk`
- 재사용 가능한 AAR: `build/pleos/designsystem/outputs/aar/designsystem-debug.aar`
- 앱 ID: `dev.sample.pleos.design.demo`
- Gradle 9.8.0 / AGP 9.4.1 / Kotlin Compose plugin 2.4.20 / Compose BOM 2026.09.00 / Material 3 1.5.0-rc01

`PleosTheme`은 Material 3 Expressive 기반입니다. Pleos 원본 팔레트와 Material 색상 역할을 분리하고, 기본·강조 Typography 모두 Asta Sans를 사용합니다. 모서리는 기존 컨트롤의 16/24/32dp를 Material 역할에 연결하며, 초기 모션은 `MotionScheme.standard()`를 사용합니다. Colors의 ‘Material 적용’ 그룹과 Typography의 ‘Expressive 강조’에서 적용값을 확인할 수 있습니다.

`A2UI · Pleos` 항목은 공통 [`pleos/a2ui`](../../pleos/a2ui/README.md)의 AndroidX 1.0.0-alpha02·프로토콜 v0.9.1 렌더러를 사용합니다. 카드·입력·탭/목록을 선택해 로컬 이미지·데이터 바인딩·필수 입력 검사·버튼 이벤트를 확인합니다. 데이터 갱신, Surface 삭제/재생성, 버전 오류와 기본값 복원, 초기 JSONL·등록 스키마 복사를 제공합니다. 서버·API 키가 필요하지 않습니다. Compose Runtime·UI·Foundation·Animation과 Tooling·UI 테스트는 1.13.0-alpha03으로 맞춥니다. 이 항목의 A2UI 지원 수는 공식 Pleos 25개 가이드의 구현 수와 별개입니다.

공식 Vehicle 샘플과 빌드 환경·안정 Compose BOM을 맞추고, Expressive 공개 API를 제공하는 Material 3의 최신 RC를 명시했습니다. RC는 안정 버전과 구분합니다. Material 어댑터의 기본 외형은 버전에 따라 달라질 수 있으며, 검증 결과는 [검증 기록](docs/verification.md)을 참고하세요.

## 모듈 구조

| 모듈 | 역할 |
| --- | --- |
| `:pleos:designsystem` (`../../pleos/designsystem`) | Light/Dark 색상 토큰, Asta Sans, Typography, 버튼·토글·탭·입력 필드·체크박스·스위치·슬라이더·패널 |
| `:pleos:a2ui` (`../../pleos/a2ui`) | 공통 A2UI 카탈로그, Pleos 컴포넌트 어댑터, 바인딩·이벤트·렌더링 수명 |
| `app` | 검색·분류 카탈로그, 컴포넌트별 상세 화면, 속성 조절·이벤트 확인·코드 복사 |

공식 가이드의 분류에 맞춰 컴포넌트를 파일과 패키지로 분리했습니다. **[컴포넌트별 구현 현황과 소스](../../pleos/designsystem/docs/component-catalog.md)** 에서 가이드 전체 항목과 현재 구현 범위를 확인할 수 있습니다.

```text
pleos/designsystem/src/main/java/dev/klyves/pleos/designsystem/  # 저장소 루트 기준
├── theme/
│   ├── PleosColors.kt            # 공식 원본 팔레트·의미 토큰
│   ├── PleosColorScheme.kt       # Material 역할·대비 보정
│   ├── PleosTheme.kt             # 글꼴·기본/강조 Typography·모서리·모션
│   └── PleosPresentation.kt      # 화면용 글자 역할·공통 간격
└── components/
    ├── actions/
    │   ├── PleosButton.kt          # Basic button + 버튼 위계
    │   ├── PleosToggleButton.kt
    │   └── PleosControlSize.kt     # 버튼 공통 크기
    ├── controllers/
    │   └── PleosSlider.kt
    ├── fields/
    │   └── PleosTextField.kt
    ├── selections/
    │   ├── PleosCheckbox.kt
    │   └── PleosSwitch.kt
    ├── tabs/
    │   └── PleosTabs.kt
    └── layout/
        └── PleosPanel.kt           # 샘플 앱용 컨테이너
```

각 컴포넌트 파일에는 해당 컴포넌트와 전용 타입을 두며, 여러 버튼이 공유하는 크기 타입은 `actions/PleosControlSize.kt`에서 관리합니다. 가져오기 경로는 위 패키지 분류를 따릅니다.

## 카탈로그 사용

첫 화면에서 이름·한국어 키워드로 검색하거나 가이드 분류를 선택합니다. 기본값은 구현된 항목만 표시하며, 필터를 해제하면 전체 25개 가이드 항목의 구현 상태를 볼 수 있습니다. 미구현 항목에는 상태를 표시하고 진입 동작을 제공하지 않습니다. Foundations의 Colors·Typography와 샘플 Panel도 별도 항목으로 선택할 수 있습니다.

카탈로그의 표시 크기는 실제 Pleos 설정 앱을 기준으로 합니다. 화면 제목 56sp/행간 72sp, 분류·카드 제목 36/48sp, 메뉴·설정 32/44sp, 설명·이벤트 28/42sp, 상태·선택 항목 26/36sp를 사용합니다. 제목–설명 간격 16dp, 문단 간격 24dp, 패널 간격 32dp, 큰 구역 간격 40dp로 정보의 위계를 구분합니다. 검색·뒤로가기·이동 아이콘은 [공식 기본 그리드](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/contents-creation/iconography)인 48dp이며, Medium/Large 버튼의 예제 아이콘도 48dp, Small은 32dp입니다. 설정 스위치의 시각 크기와 터치 영역도 함께 조정했습니다.

글자 역할과 문단 간격은 공통 라이브러리의 `PleosTextStyles`와 `PleosSpacing`에서 관리합니다. 앱의 `CatalogPresentation.kt`에는 카탈로그 전용 컨트롤 크기·메뉴 폭·반응형 분기점만 둡니다. 기기 전체의 density·글꼴 설정을 바꾸지 않으며, 라이브러리 컴포넌트와 Typography 미리보기는 가이드의 실제 수치를 유지합니다. 큰 글자에 맞춰 메뉴 폭을 넓히고, 좁은 창에서는 카드와 상세 패널을 한 열로 배치합니다. [가독성 검증 기록](docs/verification.md)을 참고하세요.

컴포넌트를 누르면 **해당 컴포넌트만 테스트하는 상세 화면**이 열립니다.

- 미리보기: 실제 공통 디자인 컴포넌트와 현재 이벤트·값을 표시합니다.
- 속성: 크기·스타일·활성화·로딩·선택·오류 등 지원하는 옵션을 변경합니다.
- 기본값 복원: 해당 컴포넌트의 옵션·입력·이벤트를 초기화합니다.
- 사용 예: 현재 설정의 Kotlin 코드를 표시하고 복사할 수 있습니다.
- 공식 가이드: 선택한 컴포넌트의 원문 문서를 엽니다.

목록 버튼과 Android 뒤로가기를 지원합니다. 목록으로 돌아와도 검색·분류와 각 컴포넌트의 설정을 유지합니다. 상단의 `시스템 → 주간 → 야간` 테마는 목록과 상세에 함께 적용됩니다. 넓은 창은 분류 사이드바와 미리보기/속성 두 열을, 좁은 창은 가로 분류 선택과 세로 배치를 사용합니다.

## 앱 화면 구조

`MainActivity`는 카탈로그 앱을 실행하는 진입점입니다. 화면은 다음 역할로 나눴습니다.

| 경로 (`app/src/main/java/dev/sample/pleos/design/demo/` 기준) | 역할 |
| --- | --- |
| `catalog/CatalogApp.kt` | 목록/상세 이동, 뒤로가기, 테마와 화면별 상태 보존 |
| `catalog/data/ComponentCatalog.kt` | 분류, 이름, 상태, 검색 키워드, 가이드·소스 경로 |
| `catalog/ui/CatalogHome.kt` | 검색·필터·분류·개별 컴포넌트 카드 |
| `catalog/ui/DemoWorkbench.kt` | 공통 미리보기·속성·코드 복사 영역 |
| `demos/actions/` | Basic button, Toggle button 개별 데모 |
| `demos/controllers/`, `fields/`, `selections/`, `tabs/` | Slider, Text Field, Checkbox, Switch, Tabs 개별 데모 |
| `demos/foundations/`, `layout/` | Colors, Typography, Panel 개별 데모 |

새 컴포넌트를 추가할 때 라이브러리 파일과 개별 데모를 작성하고, `ComponentCatalog.kt`의 항목·상태와 `CatalogApp.kt`의 상세 화면 연결을 함께 갱신합니다. 모든 데모는 실제 공개 API로 미리보기를 렌더링합니다.

다른 앱에서도 같은 공통 모듈을 포함하고 `implementation(project(":pleos:designsystem"))`를 추가합니다. 모듈 연결 방법과 의존성은 [공통 디자인 라이브러리 안내](../../pleos/designsystem/README.md)를 봅니다.

```kotlin
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.theme.PleosTheme

PleosTheme {
    PleosButton(
        text = "설정 적용",
        onClick = { /* apply settings */ },
        style = PleosButtonStyle.Filled,
        size = PleosControlSize.Medium,
        loading = saving,
    )
}
```

모든 상태는 호출자가 전달하는 방식입니다. 각 앱은 ViewModel 등에서 비즈니스 상태를 관리하면 됩니다. 컴포넌트에는 버튼/탭/체크박스/스위치의 접근성 역할과 선택 상태를 적용했습니다. 로딩 중에는 버튼 입력을 막고 진행 상태를 알립니다.

## 공식 페이지와 Figma 에셋

2026-10-30 공식 페이지의 본문과 규격 이미지를 직접 확인했습니다.

- [디자인 원칙과 Figma 다운로드](https://document.pleos.ai/docs/connect/guide/docs-design/Introduction/intro)
- [Colors](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/colors), [Typography](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/typography)
- [Basic button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/basic-button), [Toggle button](https://document.pleos.ai/docs/connect/guide/docs-design/components/actions/toggle-button)
- [Tabs](https://document.pleos.ai/docs/connect/guide/docs-design/components/segmented-menu), [Text Field](https://document.pleos.ai/docs/connect/guide/docs-design/components/fields/text-field), [Checkbox](https://document.pleos.ai/docs/connect/guide/docs-design/components/selections/checkbox), [Bar](https://document.pleos.ai/docs/connect/guide/docs-design/components/bar)

공식 다운로드 원본을 수정 없이 [공통 모듈의 Figma 원본](../../pleos/designsystem/design/Pleos_Connect_design_assets_215.fig)에 보관했습니다. Figma에서 Import하여 코드와 비교할 수 있습니다. 원본: [Pleos Connect design assets](https://document.pleos.ai/img/Pleos_Connect_design_assets_215.fig). Display guide는 [별도 다운로드](https://document.pleos.ai/img/Pleos_Connect_display_guide_215.fig)입니다. 디자인 자료의 권리는 원저작자에게 있습니다.

원격 Figma 파일의 특정 node·variable binding을 추출한 결과는 아닙니다. 공개 가이드의 PNG/SVG 규격을 코드의 근거로 삼았습니다. 공식 SVG의 수치를 dp/sp로 해석한 부분, 색상표의 불일치, smoothing·shadow·Dark 색상 보완값은 [디자인 토큰](../../pleos/designsystem/docs/design-tokens.md)과 [컴포넌트 구현 근거](../../pleos/designsystem/docs/component-sources.md)에 구분했습니다.

버튼 L/M/S는 100/80/64dp, radius 32/24/16dp, Box 탭은 8dp inset과 최소 84dp 선택 영역을 사용합니다. 글꼴 크기와 행간은 공식 Typography 표에 대응합니다. Text Field·Switch·Slider는 Material 3를 테마에 맞게 조정한 어댑터로, 모든 Pleos 변형을 재현한 것은 아닙니다. 시스템 Window bar/차량 윈도우 리사이즈는 구현 범위에 포함하지 않습니다.

폰트는 Google Fonts의 공식 Asta Sans variable TTF를 번들했습니다. 라이선스는 [공통 OFL 원문](../../pleos/designsystem/src/main/assets/licenses/AstaSans-OFL.txt)에 있으며 AAR/APK의 `assets/licenses/`에도 포함합니다.

## 검증

Compose UI 테스트는 카탈로그 검색·필터, 미구현 항목의 비활성화, 개별 상세 화면과 뒤로가기, 설정 보존·초기화, 컴포넌트 조작, 테마 전환을 검사합니다. 실제 실행 결과와 화면은 [docs/verification.md](docs/verification.md)에 기록합니다. 실제 휴대폰과 에뮬레이터가 함께 연결되어 있다면 `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest`처럼 테스트 기기를 명시합니다.
