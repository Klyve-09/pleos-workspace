# 가는중 공통 디자인 기반

검증한 Pleos Compose 디자인 샘플의 테마 기반을 옮긴 독립 Android 라이브러리입니다. `sample/`을 빌드로 참조하지 않습니다. Vehicle SDK와 A2UI 의존성은 앱에서 관리합니다.

- 기반: 디자인 샘플의 `e414503` 커밋에 포함된 테마·색상 대비 계약. 이후 Material 고정 색상 역할 보완도 샘플과 함께 반영했습니다.
- `PleosColors.kt`: 공식 가이드의 원본 팔레트와 의미 토큰.
- `PleosColorScheme.kt`: Material 색상 역할과 콘텐츠 대비 보정.
- `PleosTheme.kt`: Asta Sans, 기본·강조 Typography, 16/24/32dp 모서리, standard 모션.
- `PleosPresentation.kt`: 설정 앱과 비교해 보완한 화면용 글자 스타일(`PleosTextStyles`)과 간격(`PleosSpacing`).
- `res/font`와 `assets/licenses`: 앱에서 옮긴 동일한 Asta Sans와 OFL 원문. APK의 라이선스 경로는 `assets/licenses/AstaSans-OFL.txt`입니다.

앱의 `GaneunjungTheme`은 `PleosTheme`을 감쌉니다. 기존 Material A2UI 텍스트는 이 테마를 상속합니다. 버튼 등 개별 Pleos 컴포넌트의 A2UI 연결과 새 카드·액션은 이후 단계에서 추가합니다.

## 화면용 글자와 간격

디자인 카탈로그의 `CatalogPresentation.kt`에서 검증한 표시 규칙을 공통 API로 옮겼습니다. Pleos 설정 앱과 크기를 비교해 정한 앱 표현 규칙이며, 공식 가이드의 원본 Typography와 구분합니다. 카탈로그의 메뉴 폭과 반응형 분기점은 포함하지 않습니다.

| `PleosTextStyles` | 용도 | 글자 크기 / 행간 |
| --- | --- | --- |
| `heading` | 화면 제목 | 56 / 72sp |
| `section` | 구역 제목 | 36 / 48sp |
| `body` | 본문·메뉴 | 32 / 44sp |
| `supporting` | 설명 | 28 / 42sp |
| `caption` | 상태·보조 정보 | 26 / 36sp |
| `code` | 코드·로그 | 26 / 40sp, Monospace |

`PleosSpacing.heading`은 제목–설명 16dp, `paragraph`는 문단 24dp, `panel`은 패널 간격·안쪽 여백 32dp, `section`은 큰 구역 간격 40dp입니다. 글자는 sp, 여백은 dp를 사용하며 시스템의 글꼴 배율을 따릅니다.

다음처럼 `PleosTheme` 안에서 사용합니다. 가는중의 화면 제목·설명과 오류 대체 화면에도 연결했습니다. 기존 A2UI 내부 Text/Column의 역할 매핑과 간격은 SDK 구현을 유지하며, 이 API를 추가하는 것만으로 바뀌지는 않습니다.

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import dev.pleosws.designsystem.theme.PleosSpacing
import dev.pleosws.designsystem.theme.PleosTextStyles
import dev.pleosws.designsystem.theme.PleosTheme

PleosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) {
        Text("화면 제목", style = PleosTextStyles.heading)
        Text("설명 문장", style = PleosTextStyles.supporting)
    }
}
```

같은 Gradle 프로젝트에서는 `implementation(project(":core:designsystem"))`으로 사용합니다. 다른 독립 앱에는 모듈을 포함하거나, 호환되는 Compose 의존성과 함께 AAR을 연결합니다. 현재 Maven 배포는 설정하지 않았습니다.

[디자인 토큰과 보정 정책](../../../sample/pleos-compose-design-sample/docs/design-tokens.md), [공식 Pleos 디자인 가이드](https://document.pleos.ai/docs/connect/guide/docs-design/Introduction/intro)를 기준으로 유지합니다. 색상 쌍과 세 가지 콘텐츠 표면의 대비는 단위 테스트로 확인하며, 모든 배경·상태의 가독성을 보장하는 의미는 아닙니다.

```sh
./gradlew :core:designsystem:assembleDebug :core:designsystem:testDebugUnitTest :core:designsystem:lintDebug
```
