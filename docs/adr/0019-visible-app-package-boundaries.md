# 앱의 입력·화면·Context Engine·Agent·A2UI 책임을 실제 패키지로 드러낸다

2026-11-12. 제출 저장소의 폴더만 펼쳐도 앱의 주요 처리 영역을 확인할 수 있도록 소스를 재배치한다. 기존 `journey`·`recommendation`·`data/pleos`에는 여러 단계의 책임이 함께 있어 실제 구현과 실행 흐름을 찾기 어려웠다.

같은 날 후속 [ADR 0020](0020-agent-contracts-and-output-ownership.md)에서 요청 실행·출력 Controller·Agent 입력/결과·UI 포트와 실제 Agent 등록·선택을 분리했다. 아래의 단일 실행 소유자와 정책만 분리한 상태는 최초 패키지 정리 시점의 범위이며, 현재 소유 관계는 ADR 0020을 따른다.

## 책임과 위치

기준 경로는 `gildongi-app/app/src/main/java/dev/klyves/pleos/gildongi/`다. 디렉터리와 Kotlin의 `package`를 일치시키며 별칭 파일이나 빈 기능 폴더로 구현 범위를 표현하지 않는다.

| 위치 | 소유 책임 |
|---|---|
| `input/command`, `input/gleo` | 이동 상황 입력 인터페이스, Gleo Action·인수 검사·Callback. 구체 ViewModel 대신 `GildongiJourneyInput` 사용 |
| `ui` | Home·지도 배치, 화면 상태 연결, 네이티브 카드. 현재 카드에 묶인 사진·상세 조회 연결은 `ui/recommendation` |
| `context/journey`, `context/model` | 이동 상황·최근 여정 계약, 입력 출처·시각·유효성이 있는 통합 상태 |
| `context/engine`, `context/event`, `context/source` | Trip Context Engine, 변화·불일치 감지, 기존 SDK 소유자의 관측을 통합 입력으로 변환 |
| `agent/contract` | 공통 요청 유형·장소와 출처 정보·조회 인터페이스·결과·정책 인터페이스 |
| `agent/routing`, `agent/runtime` | 이동 상황에 맞는 기존 정책 선택과 단일 추천 요청의 공통 조회·검증·Jev 선택 |
| `agent/travel`, `agent/commute` | 각 이동 상황의 검색 범위·유형·선호와 접근/우회 조건 |
| `a2ui/catalog`, `a2ui/renderer` | 앱 전용 스키마·컴포넌트 등록, Surface·데이터 바인딩·이벤트 검증·오류 시 같은 카드 표현 |
| `output` | 카드·선택·목적지 확인 상태의 계약, 차량 화면 제한 정책, 낭독 문장 |
| `data` | Kakao·TourAPI·Jev·Claude·사진·저장·HTTP·런타임 설정 어댑터 |
| `app` | 진입 상태 복원, SDK 수명, 명시 요청과 추천·카드·지도·음성 연결 |

## 의존 관계와 실행

- Gleo 입력은 공통 입력 인터페이스로 여정 상태를 갱신한다. 추천 명령은 현재 여정의 갱신 번호를 사용하며 기존 접수 Callback과 비동기 추천 결과를 구분한다.
- 차량·위치·길안내는 기존 단일 구독 소유자에서 `context/source`로 전달한다. Context Engine은 통합 상태와 감지 이벤트를 만들며 화면·Agent·공급자를 참조하지 않는다.
- `agent/routing`은 명시적 여행/출퇴근 단서와 기존 유형 우선순위로 정책을 선택한다. Travel·Commute 정책은 공통 계약을 사용하며 SDK 구독이나 화면·음성·경로를 직접 변경하지 않는다.
- `app/recommendation`은 현재 상태와 요청으로 공통 엔진을 실행하고 결과 수명·카드 선택·지도·확인 동작을 연결한다. 이 실행 소유자의 추가 세분화와 독립 Agent 작업 조율은 6단계 후속 범위다.
- 앱 전용 A2UI 카탈로그와 렌더러는 `ui/cards`의 네이티브 표현을 사용한다. Home 레이아웃이나 사진·장소 공급자 구현을 참조하지 않는다. 카드 사진·상세 조회는 UI 호스트가 현재 카드 수명에 묶어 전달한다.
- `app:verifyPackageBoundaries`를 `preBuild`에 연결해 폴더/패키지 일치와 Context·Agent·입력·데이터·출력·A2UI의 금지된 의존성을 검사한다. 이 검사는 현재 책임 경계의 import를 확인하며 전이 의존성 전체를 분석하는 도구는 아니다.

## 적용 범위와 기존 결정

기존 명시 요청, 후보·규칙 조건, 모델 역할과 실행 예산, 정차 제한, 오래된 응답 무효화, 카드·사진·지도·목적지 확인·음성 수명은 유지한다. Travel의 접근 조건과 Commute의 우회 조건을 각각 정책 파일로 추출하되 공통 엔진 한 건에서 실행한다.

독립 Agent 등록·자식 작업 실행·Coordinator·복합 추천·Daily·Business는 이 변경의 구현 범위에 포함하지 않는다. [6단계 플랜](../../gildongi-app/docs/step-6-recommendation-agent-coordination-plan.md)의 A 중 기존 정책 추출 일부와 구분해 추적한다.

앱 내부 Gradle 모듈은 `:app`을 유지한다. [ADR 0006](0006-shared-pleos-modules.md)의 공통 모듈 소유권과 의존 방향을 유지하며 공통 A2UI 렌더러는 계속 `pleos/a2ui`에 둔다. 앱의 `a2ui/`는 앱 전용 등록과 연결 코드다. [ADR 0014](0014-trip-context-and-event-detection.md)·[0015](0015-recommendation-agent.md)·[0016](0016-parked-recommendation-output.md)·[0017](0017-recommendation-map-and-destination.md)·[0018](0018-remote-place-photos.md)의 기능 계약을 변경하지 않는다.

## 검증

소스 재배치 후 debug 빌드·Lint·단위 테스트·계측 APK 빌드·포맷과 패키지 경계를 검사한다. Travel·Commute의 기존 경계 조건과 이동 상황 해석을 고정 입력으로 확인하고 Pleos 에뮬레이터에서 진입·카드·차량 제한·Gleo 관련 회귀를 실행한다. 실제 실행 범위와 결과는 [검증 기록](../../gildongi-app/docs/verification.md)에 남긴다.
