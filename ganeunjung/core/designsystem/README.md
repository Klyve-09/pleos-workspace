# 가는중 공통 디자인 기반

검증한 Pleos Compose 디자인 샘플의 테마 기반을 옮긴 독립 Android 라이브러리입니다. `sample/`을 빌드로 참조하지 않습니다. Vehicle SDK와 A2UI 의존성은 앱에서 관리합니다.

- 기반: 디자인 샘플의 `e414503` 커밋에 포함된 테마·색상 대비 계약. 이후 Material 고정 색상 역할 보완도 샘플과 함께 반영했습니다.
- `PleosColors.kt`: 공식 가이드의 원본 팔레트와 의미 토큰.
- `PleosColorScheme.kt`: Material 색상 역할과 콘텐츠 대비 보정.
- `PleosTheme.kt`: Asta Sans, 기본·강조 Typography, 16/24/32dp 모서리, standard 모션.
- `res/font`와 `assets/licenses`: 앱에서 옮긴 동일한 Asta Sans와 OFL 원문. APK의 라이선스 경로는 `assets/licenses/AstaSans-OFL.txt`입니다.

앱의 `GaneunjungTheme`은 `PleosTheme`을 감쌉니다. 기존 Material A2UI 텍스트는 이 테마를 상속합니다. 버튼 등 개별 Pleos 컴포넌트의 A2UI 연결과 새 카드·액션은 이후 단계에서 추가합니다.

[디자인 토큰과 보정 정책](../../../sample/pleos-compose-design-sample/docs/design-tokens.md), [공식 Pleos 디자인 가이드](https://document.pleos.ai/docs/connect/guide/docs-design/Introduction/intro)를 기준으로 유지합니다. 색상 쌍과 세 가지 콘텐츠 표면의 대비는 단위 테스트로 확인하며, 모든 배경·상태의 가독성을 보장하는 의미는 아닙니다.

```sh
./gradlew :core:designsystem:assembleDebug :core:designsystem:testDebugUnitTest :core:designsystem:lintDebug
```
