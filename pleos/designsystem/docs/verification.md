# 공통 디자인 검증

현재 공통 디자인 패키지·Android namespace는 `dev.klyves.pleos.designsystem`이며, 메인 앱은 [길동이앱](../../../gildongi-app/README.md)입니다. 아래 이름 변경 이전의 검증 기록에 나오는 앱 이름·패키지·명령은 당시 값을 보존합니다.

## System Popup — 2026-11-07

`PleosPopup`을 추가하고 가는중의 About과 디자인 카탈로그에서 같은 소스를 사용합니다. Medium·Large 최대 폭, 제목·스크롤 본문·고정 버튼, 단일·가로·세로 동작 배치를 제공합니다. 구현 범위와 공식 가이드 근거는 [컴포넌트 출처](component-sources.md)를 봅니다.

두 소비 앱의 `:app:assembleDebug :app:lintDebug`가 성공했습니다. 앱 Lint 오류는 모두 0개이며, 가는중은 기존 경고 33개, 카탈로그는 기존 경고 2개·Hint 5개입니다. 가는중의 Pleos 에뮬레이터 UI 테스트 9개에서 단일 Dialog 유지·단계 전환·본문 끝까지 스크롤·복원을 확인했고, 태블릿 가로·세로 및 주간·야간 표시도 확인했습니다. 상세 명령과 범위는 [길동이앱 검증 기록](../../../gildongi-app/docs/verification.md)과 [카탈로그 검증 기록](../../../sample/pleos-compose-design-sample/docs/verification.md)을 봅니다.

## 공통 디자인 라이브러리 통합 — 2026-11-07

가는중의 `core/designsystem`과 디자인 샘플의 `pleos-ui`를 저장소 루트의 `pleos/designsystem`으로 통합했습니다. 두 Gradle 프로젝트는 같은 소스를 `:pleos:designsystem`으로 사용하며, 빌드 결과물은 각 프로젝트의 `build/pleos/designsystem/`에 분리합니다.

### 변경 범위

- 중복 테마·색상·폰트·OFL 원문·색상 대비 테스트를 한 벌로 합쳤습니다. 샘플의 공통 컴포넌트 9개 Kotlin 파일은 패키지를 `dev.pleosws.designsystem`으로 바꾸어 옮겼으며, 패키지 변경을 제외한 소스가 기존과 같음을 확인했습니다.
- 카탈로그의 화면용 글자·간격 복사본을 제거하고 `PleosTextStyles`·`PleosSpacing`을 직접 사용합니다. 카탈로그 전용 크기·메뉴 폭·반응형 분기점은 샘플 앱에서 관리합니다.
- 디자인 토큰·컴포넌트 출처·구현 현황과 수정하지 않은 Figma 참고 원본을 공통 모듈로 모았습니다. 폰트·OFL·Figma 파일이 이관 전과 바이트 단위로 같음을 확인했습니다.
- Vehicle·A2UI와 가는중의 추천 기능은 공통 디자인 모듈의 의존성에 포함하지 않았습니다.

### 빌드와 자동 검증

저장소 루트에서 `source scripts/env.sh`로 JDK·SDK를 설정한 뒤 다음 명령을 실행했습니다.

```sh
./ganeunjung/gradlew -p ganeunjung \
  :app:assembleDebug :app:lintDebug \
  :pleos:designsystem:assembleDebug :pleos:designsystem:testDebugUnitTest \
  :pleos:designsystem:lintDebug
ANDROID_SERIAL=emulator-5554 ./ganeunjung/gradlew -p ganeunjung \
  :app:connectedDebugAndroidTest

ANDROID_SERIAL=emulator-5554 ./sample/pleos-compose-design-sample/gradlew \
  -p sample/pleos-compose-design-sample \
  :app:assembleDebug :app:lintDebug \
  :pleos:designsystem:assembleDebug :pleos:designsystem:testDebugUnitTest \
  :pleos:designsystem:lintDebug :app:connectedDebugAndroidTest
```

세 명령 모두 **BUILD SUCCESSFUL**입니다. 테스트 결과 XML과 Lint XML에서 다음 결과를 확인했습니다.

| 소비 프로젝트 | 공통 테마 단위 테스트 | 앱 UI 테스트 | 앱 Lint | 공통 모듈 Lint |
| --- | --- | --- | --- | --- |
| 가는중 | 5개 통과 | 1개 통과 | 오류 0, 경고 13 | 오류·경고 0 |
| 디자인 샘플 | 5개 통과 | 9개 통과 | 오류 0, 경고 2, Hint 5 | 오류·경고 0 |

UI 테스트는 Pleos Connect v2.1.0 / Android 14(API 34) / 2560×1440 / density 160의 `emulator-5554`만 지정해 실행했습니다. 가는중의 A2UI 카드·글꼴·제목·문단 간격과 샘플의 검색·필터·상태 복원·버튼 입력 제한·선택·입력 오류·주간/야간 테마를 확인했습니다. 샘플의 628×855dp 콘텐츠 영역과 fontScale 1.3 테스트도 통과했습니다. 이 좁은 영역은 테스트 내 Compose 크기·글꼴 설정이며 별도 보조 디스플레이 검증은 아닙니다.

앱 Lint 항목은 기존의 target API·빌드 도구/의존성 버전·속성 호환성·백업 설정·상태 boxing 안내입니다. 이관한 Slider와 샘플의 Clipboard·Compose 테스트 API, Gradle에서도 기존 폐기 예정 API 안내가 출력되며 이번 구조 변경에서는 해당 API를 교체하지 않았습니다.

### APK·AAR와 실제 실행

- 두 앱의 debug APK와 각 빌드가 생성한 AAR에 Asta Sans가 정확히 한 번 포함되고, 폰트·OFL 내용이 공통 원본과 일치하는 것을 ZIP 엔트리와 바이트 비교로 확인했습니다.
- 두 최종 APK를 같은 Pleos 에뮬레이터에 설치·실행하고 가는중 시작 화면과 샘플 카탈로그의 제목·본문·검색·목록을 확인했습니다. 테스트가 저장한 일반 카탈로그와 큰 글꼴의 좁은 버튼 상세 화면도 확인했습니다. 검증 후 가는중을 화면에 남겼습니다.
- 공통 모듈의 로컬 Markdown 링크와 `git diff --check`를 확인했습니다.

앱 APK는 각 프로젝트의 `app/build/outputs/apk/debug/app-debug.apk`, AAR은 각 프로젝트의 `build/pleos/designsystem/outputs/aar/designsystem-debug.aar`에 있습니다.

로컬 검증 로그는 git에서 제외되는 `logs/shared-design-ganeunjung-build.log`, `logs/shared-design-ganeunjung-ui.log`, `logs/shared-design-sample-build-ui.log`입니다. 수동 실행 화면과 UI 계층은 `logs/shared-design-main.*`, `logs/shared-design-sample.*`, 샘플 테스트 화면은 `logs/shared-design-screenshots/`에 보관했습니다.
