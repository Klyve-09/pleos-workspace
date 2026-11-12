# Pleos workspace

현대자동차그룹 차량용 앱 개발 공모전 출품작 저장소이며, 이 저장소가 그대로 심사용 제출 저장소가 됩니다. 개발 환경과 에뮬레이터 스크립트는 `docs/setup.md`를 봅니다.

## 길동이앱 개발 방향 (`gildongi-app/`)

1. **개발 기반 완료**: 기존 프로토타입·환경 설정·기술 검토를 바탕으로 진행
2. **앱 방향**: 출근, 여행, 데이트, 등하교처럼 이동 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱. `sample/`에서 검토한 기술·디자인·UI·기능을 선별해 적용하고 Pleos API와 조합. 검증된 재사용 코드는 `pleos/`의 독립 공통 모듈로 관리하며 길동이앱과 샘플이 함께 사용. 길동이앱은 샘플 앱·실험 코드에 직접 의존하지 않음
3. **개발 방식**: 기능을 단계별로 추가하고, `./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug`와 에뮬레이터 실행으로 검증
4. **구조 원칙**: 기능 추가·변경·제거에 유연하도록 책임과 의존 관계를 분리. 앱의 실제 소스 패키지는 `input`·`ui`·`context`·`agent`·`a2ui`를 중심으로 나누고 `app`·`output`·`data`가 실행 연결·출력 정책·외부 어댑터를 소유함([ADR 0019](docs/adr/0019-visible-app-package-boundaries.md)). 실제 요청 실행·Agent 계약·출력 Controller·UI 포트의 책임은 [ADR 0020](docs/adr/0020-agent-contracts-and-output-ownership.md)을 따름. 폴더와 Kotlin package를 일치시키며 `:app:verifyPackageBoundaries`로 검사
5. **기획 상태**: 1차 범위는 여행 중과 출근 중 두 이동 상황이며, 다른 상황과 세부 기능은 개발하면서 구체화

## Pleos 공통 모듈 (`pleos/`)

- `pleos/`는 Pleos 디자인과 SDK 연동에 관한 공통 모듈을 모으는 폴더이며, 하위 폴더가 각각 독립 라이브러리 모듈입니다.
- 길동이앱과 공통 모듈의 패키지·Android namespace는 `dev.klyves.pleos`로 시작합니다. 예: `dev.klyves.pleos.gildongi`, `dev.klyves.pleos.designsystem`, `dev.klyves.pleos.gleo`.
- 현재 공통 모듈은 `pleos/designsystem`, `pleos/a2ui`, `pleos/gleo`, `pleos/vehicle`, `pleos/tts`, `pleos/location`, `pleos/kakaonavi`입니다. 차량·음성 연동은 [ADR 0008](docs/adr/0008-vehicle-signals-and-speech-integration.md), 위치·지도·길안내는 [ADR 0009](docs/adr/0009-shared-location-and-kakao-navigation.md)을 따릅니다. 디자인 시스템은 길동이앱과 디자인 카탈로그가 같은 소스를 사용하며, 테마·컴포넌트·폰트·디자인 문서를 관리합니다. Gleo 모듈은 길동이앱과 Gleo 샘플이 Intent 해석·Action 정규화·Callback 전송을 공유합니다.
- A2UI 공통 렌더링·컴포넌트 어댑터는 `pleos/a2ui`에 두고, alpha02·프로토콜 v0.9.1을 사용합니다. 앱 전용 추천 카드와 이벤트 정책은 앱이 소유하며 [ADR 0010](docs/adr/0010-pleos-a2ui-rendering.md)을 따릅니다.
- 디자인 시스템은 Vehicle SDK와 A2UI에 의존하지 않습니다. SDK 연동 모듈은 실제 재사용 코드가 필요해질 때 추가합니다.
- Pleos 에뮬레이터의 지도·길안내는 Kakao 내장형 SDK를 사용합니다. GPX → 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS로 연결하며, 길동이앱은 NaviHelper·기본 Navigation 앱에 의존하지 않습니다([ADR 0012](docs/adr/0012-embedded-kakao-navigation-for-emulator.md)). GPX와 차량 차속·기어 입력은 구분합니다.
- 길동이앱은 직접 STT를 사용하지 않고 Gleo로 음성 이동 상황을 받습니다. STT 검토 코드는 STT 샘플 내부에서만 관리하며 공통 모듈과 길동이앱에 두지 않습니다. TTS 출력은 유지합니다([ADR 0011](docs/adr/0011-gleo-only-voice-entry.md)).
- 여행 중·출근 중 추천 같은 길동이앱 고유 기능은 앱에 둡니다. 의존 방향과 소유 범위는 [ADR 0006](docs/adr/0006-shared-pleos-modules.md)을 따릅니다.

## Gleo 진입

- 앱 표시명은 한국어 `길동이앱`, 영어 `Gildongi App`입니다. 패키지·applicationId는 `dev.klyves.pleos.gildongi`, 프로젝트·폴더명은 `gildongi-app`, 코드의 클래스·함수 접두사는 `Gildongi`를 사용합니다.
- Gleo debug Schema의 `invokeWord`는 `길동이`입니다. 사용자는 `길동이 앱으로 …`라고 말하며, 앱 표시명과 호출 이름을 혼동하지 않습니다.
- `OPEN_JOURNEY_CONTEXT`의 필수 문자열 `situationText`를 화면 제목과 추천 맥락에 함께 사용합니다. 이 값은 Gleo가 전달한 이동 상황 문장이며 STT 발화 원문 보장을 뜻하지 않습니다.
- 아이콘 새 실행의 최근 이동 확인·시작 TTS와 `CONTINUE_JOURNEY_CONTEXT`는 [ADR 0013](docs/adr/0013-app-entry-and-recent-journey.md)을 따릅니다. 최근 기록은 사용자별 한 건·24시간 미만이며, 계속하기는 맥락 재활성화입니다.
- 추천 생성·목적지 추출·경로 변경은 이 진입 처리에 포함하지 않습니다. 현재는 맥락 전달까지만 연결합니다. 적용 범위와 검증 기준은 [ADR 0007](docs/adr/0007-gleo-journey-context-entry.md)을 따릅니다.

## 제출 규칙

- `README.md`는 심사위원용입니다. 앱 이름과 한 줄 소개, 실행 방법, 테스트 환경과 필요한 설정, APK 위치를 담습니다.
- 지금은 debug APK로만 빌드합니다. 경로는 `gildongi-app/app/build/outputs/apk/debug/app-debug.apk`입니다.
- release APK는 키스토어와 팀명이 정해진 뒤 `apk/팀명_앱이름_release.apk`로 둡니다.
- 서명한 동의서와 팀원 연락처는 `submission/`에만 둡니다. 이 폴더는 git에서 제외되어 push되지 않습니다.

## Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
