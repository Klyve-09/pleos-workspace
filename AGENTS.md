# Pleos workspace

- 용도: 현대자동차그룹 차량용 앱 개발 공모전 심사 제출 저장소.
- 앱: 이동 상황별 차량용 맞춤 추천. 1차 범위는 **여행 중·출근 중**.
- 개발 기반: 기존 프로토타입·환경·기술 검토 활용, 기능별 단계 개발.
- 개발·빌드·Pleos 에뮬레이터 실행: macOS에서만 가능. 실행 명령은 macOS Bash 기준.
- 환경·에뮬레이터: [설정 안내](docs/setup.md).

## 이름

| 항목 | 값 |
|---|---|
| 표시명 | 길동이앱 / Gildongi App |
| 프로젝트·폴더 | `gildongi-app` |
| 패키지·applicationId | `dev.klyves.pleos.gildongi` |
| 클래스·함수 접두사 | `Gildongi` |
| 공통 패키지·namespace | `dev.klyves.pleos.*` |
| Gleo `invokeWord` | `길동이` · 발화: “길동이 앱으로 …” |

## 구조·의존성

- 앱 고유 기능: `gildongi-app/app/`. 재사용 코드: `gildongi-app/pleos/`의 독립 라이브러리.
- 샘플의 기술·디자인·기능은 선별 활용. 앱 → 샘플·실험 코드 직접 의존 금지.
- 의존 방향: 앱·샘플 → 공통 모듈([ADR 0006](docs/adr.md#adr-0006)).
- 공통 모듈: `designsystem` · `a2ui` · `gleo` · `vehicle` · `tts` · `location` · `kakaonavi`.
- 디자인 시스템: 테마·컴포넌트·폰트·문서 공유. Vehicle SDK·A2UI 의존 금지.
- SDK 공통 모듈 추가: 실제 재사용 코드가 필요할 때.

| 앱 패키지 | 책임 |
|---|---|
| `input` · `ui` · `context` · `agent` · `a2ui` | 입력·화면·여정 상태·추천·렌더링 |
| `app` · `output` · `data` | 실행 연결·출력 정책·외부 어댑터 |

- 책임 분리: [ADR 0019](docs/adr.md#adr-0019).
- 폴더 = Kotlin package. 검사: `:app:verifyPackageBoundaries`.

## SDK·입출력

- 차량: [ADR 0008](docs/adr.md#adr-0008). TTS: [ADR 0016](docs/adr.md#adr-0016). 위치·지도·안내: [ADR 0009](docs/adr.md#adr-0009).
- 지도: Kakao 내장형 SDK. NaviHelper·기본 Navigation 앱 의존 금지.
- 위치: GPX → 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS.
- GPX와 차량 차속·기어 입력은 별개([ADR 0009](docs/adr.md#adr-0009)).
- 음성 입력: Gleo만 사용. 직접 STT 코드는 STT 샘플에만 유지. TTS 출력 유지([ADR 0011](docs/adr.md#adr-0011)).
- Gleo 공통 모듈: Intent 해석·Action 정규화·Callback 전송 공유.
- A2UI: alpha02 / v0.9.1. 공통 렌더러는 `gildongi-app/pleos/a2ui`, 앱 카드·이벤트 정책은 앱 소유([ADR 0010](docs/adr.md#adr-0010)).

## Gleo 진입 계약

- `OPEN_JOURNEY_CONTEXT`: 필수 `situationText`를 제목·추천 맥락에 함께 사용.
- `situationText`: Gleo 전달 문장. STT 발화 원문 보장 없음.
- 상황 접수 시 기존 목적지·경로 초기화. 접수 자체는 추천 생성·목적지 추출·새 길안내 시작을 포함하지 않음([ADR 0007](docs/adr.md#adr-0007)).
- 예외: 같은 발화에서 안내를 요청하면 Gleo가 선택 `destinationName`을 전달. 접수 후 정차 중에만 안내 시작. 예: “길동이앱으로 서울역까지 출근중 안내해”([ADR 0009](docs/adr.md#adr-0009)).
- 아이콘 새 실행: 최근 이동 확인·시작 TTS.
- 최근 이동: 사용자별 한 건·24시간 미만. `CONTINUE_JOURNEY_CONTEXT`는 맥락 재활성화([ADR 0013](docs/adr.md#adr-0013)).

## 검증·제출

- 기능 변경 후 아래 빌드·Lint와 에뮬레이터 실행으로 검증.

```sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
```

- 루트 `README.md`: 심사위원용. 앱 소개·실행·환경/설정·APK 위치 필수.
- 공모전 release: `apk/klyve_gildongi_release.apk`. debug와 동일한 장소·차량 추천 및 추천 API 설정 포함.
- debug: `gildongi-app/app/build/outputs/apk/debug/app-debug.apk`.
- 서명: Git 제외 `keystore/keystore.properties`와 `keystore/gildongi-release.jks`.
- 동의서·연락처: Git 제외 `submission/`에만 보관.

## 커밋 메시지

- 커밋 제목은 변경 내용에 맞는 Conventional Commits 타입과 간결한 한글 요약으로 작성합니다. 예시는 `test: 계측·단위 테스트 정리`입니다.

## 문서 기준

- 데모 자료·도구·시연 안내는 `apk/` 하위에서 관리. 현재 위치: `apk/demo-drive-replayer/`.

- 문서는 루트 `docs/`에 주제별 한 파일(`setup.md` 등)로 짧게 관리. 목차는 [docs/README.md](docs/README.md).
- 단일 도메인: 루트 [용어집](GLOSSARY.md)·[통합 ADR](docs/adr.md).
- 코드 탐색 전 관련 용어·ADR 확인. 이슈·테스트·설계 설명에도 용어집 표현 사용, 피한 동의어 금지.
- 기존 결정과 다른 제안은 ADR 번호·변경 이유 명시. 대체된 과거 정책 복원 금지.
