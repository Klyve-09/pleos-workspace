# gildongi-app — 길동이앱 Android 프로젝트

# 예선 탈락으로 개발 종료합니다... 

**기준:** 기본 골격·Pleos SDK 연동 위에 여행·출근 추천을 순서대로 개발.
관련 문서: [개발 진행 순서](../docs/development.md)(현재 상태·다음 단계) · [검증 기록](../docs/verification.md)(확인 결과)

| 항목 | 값 |
|---|---|
| 표시명 | `길동이앱` / `Gildongi App` |
| Gleo 호출 이름 | `길동이` |
| 패키지·applicationId | `dev.klyves.pleos.gildongi` |
| 클래스·함수 접두사 | `Gildongi` |

## 빌드·실행

- 저장소 전체 체크아웃 → Android Studio에서 이 폴더 열기. `app/`·공통 모듈 `pleos/` 함께 동기화
- 앱 브랜드 벡터: `app/src/main/res/drawable/`에 포함
- SDK·JDK·에뮬레이터 설정: [개발 환경 안내](../docs/setup.md)

저장소 루트에서 실행:

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
```

| 항목 | 기준 |
|---|---|
| 실행 대상 | Pleos Connect v2.1.0 / API 34 / arm64-v8a |
| 빌드 | Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 / compileSdk 37.1 / Build Tools 36.0.0 |
| JDK | Gradle launcher JDK 17 · `gradle/gradle-daemon-jvm.properties`의 daemon JDK 25 · Java·Kotlin 바이트코드 타깃 17 |
| Kotlin 플러그인 | AGP 내장 Kotlin 사용. `org.jetbrains.kotlin.android` 별도 추가 안 함 |

## 현재 기능

| 영역 | 구현 범위 |
|---|---|
| Home·실행 | 준비·이전 이동 확인·새 이동 대기·활성, 작업 상태 복원, 주간·야간·한국어·영어·소개·고지 |
| 추천 | 정차 중 TourAPI 관광명소·행사·숙박과 Kakao 주변 장소 조회, Kakao 경로 검증, Jev 선택, 공통 A2UI 카드와 장소 사진·읽어주기 |
| 차량 | 차속·기어·UX 제한·잔량·주행 가능 거리 수신, 상태에 따른 카드·조작 제한 |
| 지도·안내 | Pleos 현재 위치, Kakao 지도, 명시적 목적지 선택·좌표 입력·길안내 |
| 음성 | Gleo 새 이동·이전 안내 계속·정차 중 장소 추천, 정차/주행 중 차량 행동 자동 TTS |

- A2UI 미리보기 컴포넌트·생성 이미지: 별도 렌더링 시험에만 유지. 실제 장소 추천에 사용 안 함
- 지도·차량 상태 수치: SDK 수신값 사용. 누락·오류를 예시 값으로 채우지 않음
- 직접 STT 사용 안 함

**Home 배치** ([ADR 0021](../docs/adr.md#adr-0021))
- 넓은 가로 창: **세로형 지도 40% · 추천 60%**
  - 지도: 본문 높이의 80%를 쓰는 직사각형
  - 추천 영역: **상단 차량 기반 안내 30% · 하단 Agent 추천 70%**
  - 상단: 이동 상황·차량·경로를 함께 판단하는 차량 Agent의 행동 제안
  - 하단: 기존 장소 추천·사진·설명·동작
- 작은 창: 차량 안내 → 추천 → 지도 순서로 스크롤

## 차량 Agent 추천

**정차 중 화면**
- 활성 여정에서 정차 시 우측 상단에 차량 행동 제안 **자동 표시·갱신**
- 판단 근거: 현재 Gleo 이동 상황·차량 상태·유효한 경로
- 차량 추천 확인·다시 추천 버튼 없음
- 같은 장시간 이동: 도착이 가까우면 도착 후 휴식, 아직 멀면 이어서 가기 전 휴식 제안
- 에너지 여유 작음: 추가 관광·우회보다 충전·주유 준비 우선
- 정차 중 **다른 제안**으로 최대 네 개 확인, **제안 읽어주기**로 명시적 청취
- 수동 읽기: 길안내 중 미제공

**자동 음성**
- 정차·D 주행·D/0에서 **최우선 제안 자동 낭독**
- 내비 음성 재생 여부 확인 → 끝날 때까지 대기. 새 길안내 음성 시작 시 중단
- 같은 여정·맥락의 같은 제안: 정차 복귀·경로 변경·화면 재생성 후에도 자동 반복 없음
- 주행 중: 차량 제안 카드·모든 화면 조작 숨김. 정보 없음·추가 제안 없음 상태도 읽지 않음
- 후진·음수 차속·차량 신호 미확인: 자동 발화 중단
- 장소 추천: 앞화면의 정차 중에만 자동 조회·갱신. 주행 중 조회 안 함

**연결·설정**
- 카페·숙박·주차장 찾기: 사용자 선택 시 기존 장소 Agent 실행
- 차량 상태만으로 목적지 변경·차량 설정 조작 안 함
- 차량 행동 판단: 기기의 규칙 기반 Agent. 모델 키 없이 동작
- 후속 장소 선택: 기존 Jev·공급자 설정 필요
- 개요: [개발 문서](../docs/development.md#차량-agent-행동-추천) · 계약: [ADR 0022](../docs/adr.md#adr-0022)

## 이동 상황·차량·지도 정책

**최근 이동** (저장·만료·음성 계약: [ADR 0013](../docs/adr.md#adr-0013))
- 아이콘 새 실행: 최근 이동 한 건을 확인 후보로 읽음 → TTS·화면에서 계속 요청 또는 새 이동 발화 안내
- **“글레오, 길동이 앱으로 이전 안내 계속해.”** → 파라미터 없는 `CONTINUE_JOURNEY_CONTEXT`로 수신
- 후보 조건: 진행 중 기록, 마지막 갱신부터 24시간 미만
- 단순 복귀·작업 복원: 현재 상태 유지, 시작 TTS 반복 없음
- 정차 중 **안내 다시 듣기**·**이동 마치기** 사용 가능

**Gleo 진입**
- `OPEN_JOURNEY_CONTEXT`의 필수 문자열 `situationText`: 제목·추천 맥락에 함께 반영
- Gleo Schema: `app/src/main/assets/schema.json`. debug·공모전 release에 함께 포함
- 새 유효 입력: 이전 목적지·경로 삭제 → 현재 위치 지도·새 문장 표시
- 명시적 Gleo 안내 요청의 `destinationName` 있음 → 정차 중 안내 시작. 그 외 목적지는 화면에서 확정
- 장소 추천: 정차 중 자동 조회 또는 Gleo 요청

```sh
adb -s emulator-5554 shell 'am start --user current -a dev.klyves.pleos.gildongi.OPEN_JOURNEY_CONTEXT -p dev.klyves.pleos.gildongi --es situationText "안양으로 출근중"'
```

- 위 명령: Intent 수신부 시험. 실제 Gleo 음성 인식 시험과 구분
- Callback·입력 검증·복원 계약: [ADR 0007](../docs/adr.md#adr-0007)

**차량 제한** ([ADR 0008](../docs/adr.md#adr-0008))
- 카드·지도 조작: 확인된 P·0km/h·플랫폼 UX 제한 없음 상태에서만 제공
- D·0km/h: 신호 대기. 신호 대기·주행·상태 미확인·수신 오류·오래된 차속에서 지도·안내 읽기 전용 유지
- 차량 정보: 앱에서 읽기만 함

**지도·길안내** ([ADR 0009](../docs/adr.md#adr-0009))
- 필요: Git 제외 `local.properties`의 `kakao.nativeAppKey` · Kakao 패키지·서명 키 해시 등록 · 네트워크 · 정확한 Android 위치·Pleos 위치 권한
- 실행: 정차 중 **목적지 선택 → 안내 시작**
- 화면 이탈·Activity 재생성 시 안내 종료. 재진입 때 자동 재개 안 함
- Pleos 에뮬레이터 연결: **GPX → 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS → 내장형 지도·길안내**
- 앱에 NaviHelper SDK·기본 Navigation 앱 연결 없음
- 현재 일산역 → 서울역 GPX·차량 입력: [데모 안내](../apk/데모_주행_매뉴얼.md) · 구조 결정: [ADR 0009](../docs/adr.md#adr-0009)

**차량 정보 TTS** ([ADR 0011](../docs/adr.md#adr-0011))
- **차량 정보 읽기**: 잔량·주행 가능 거리를 한국어로 읽음
- 사용자가 선택한 TTS: 출발 후에도 이어 듣기 가능. **중지**·화면 이탈·새 Intent로 종료
- Gleo 진입·차량 정보 TTS: Jev 호출과 독립 동작

## 정차 중 추천 시연

**추천 설정** ([ADR 0015](../docs/adr.md#adr-0015))

| 경우 | 설정 |
|---|---|
| 담당자에게 받은 debug·공모전 release APK | 기간 제한이 있는 추천 데모 설정 포함. 설치 후 별도 설정 명령 없이 추천 사용 |
| 직접 빌드 | 담당자에게 별도로 전달받은 키를 Git 제외 `gildongi-app/local.properties`에 설정 |

- 직접 빌드 항목: `TYPESAFE_API_KEY` · `TYPESAFE_MODEL` · `ANTHROPIC_API_KEY` · `ANTHROPIC_MODEL` · `TOUR_API_KEY`
- 지도용 `kakao.nativeAppKey`도 같은 파일에 설정
- `TOUR_API_KEY`: 국문 관광정보 서비스의 일반 인증키(Decoding) 사용. [TourAPI 발급 페이지](https://www.data.go.kr/data/15101578/openapi.do)
- debug·diagnostics·공모전 release 빌드: 추천 설정 다섯 항목만 APK에 포함. `local.properties` 전체·서명 설정 미포함
- 키 변경 시 다시 빌드·전달
- 공모전 release도 debug와 같은 장소·차량 추천 실행

**자동 조회**
- 예: Gleo로 **가족과 군산으로 1박 2일 여행 중**처럼 이동 상황 전달
- 정차 1.5초 유지 + 지도·위치·출근 경로 준비 → 별도 발화 없이 장소 카드 자동 조회
- 유효 카드 유지, 만료 후 새로 조회
- 새 자동 장소 카드: 내비·다른 발화 종료 후 한 번 읽음. 같은 장소 연속 낭독 생략
- 최근 세 장소보다 조건을 통과한 다른 장소 우선
- 명시 요청 **길동이 앱으로 추천해줘**도 지원
- 화면의 추천 받기·추천 옵션 버튼 제거

| 이동 상황 | 조회 |
|---|---|
| 위 예(1박 2일 여행) | 여러 유형 조회, 숙박 후보 우선 |
| 당일치기 여행 | 관광명소·행사 |
| 출퇴근 이동 | 확정 목적지·최신 ETA가 있을 때 주변 주차장·편의점 |

**Gleo 요청 낭독**
- 카드와 같은 장소 이름·추천 이유를 한 번 읽음
- 예: 오늘 일정이 있는 행사 → 행사 이름·예상 이동 시간
- 정차 해제·내비게이션 음성 안내 시작 시 읽기 중지

**카드 표시**
- 추천 카드: 장소명·주소·경로/우회·행사 기간 등 핵심 정보 위주로 짧게 표시 ([추천 Agent 정책](../docs/adr.md#adr-0015))
- 긴 이동 상황 제목: 한 줄 표시. 정차 중 더보기에서 전체 문장 확인
- TourAPI 카드: 제공된 주소·설명·문의처와 행사 기간 또는 숙박 체크인·체크아웃 표시
- TourAPI·Wikimedia에서 장소·이용 조건을 확인한 사진: 출처와 함께 표시. 사진 없으면 텍스트 카드 ([사진 연동 정책](../docs/adr.md#adr-0018))

## 코드와 공통 모듈

- 소스 기준 경로: `app/src/main/java/dev/klyves/pleos/gildongi/`
- 실제 Kotlin 패키지 분리: 폴더만 펼쳐도 입력·화면·Context Engine·Agent·A2UI 구분

```text
gildongi/
├── input/                 # 입력 인터페이스와 Gleo Action·Callback
│   ├── command/
│   └── gleo/
├── ui/                    # 화면 배치·네이티브 카드·화면 상태 연결
│   ├── contract/         # 화면 상태·명령·콘텐츠 포트
│   ├── home/
│   ├── navigation/
│   ├── cards/
│   └── recommendation/
├── context/               # 통합 여정 상태와 Context Engine
│   ├── journey/
│   ├── model/
│   ├── engine/
│   ├── event/
│   └── source/
├── agent/                 # 추천 계약·정책 선택·공통 실행
│   ├── contract/
│   ├── policy/
│   ├── routing/
│   ├── runtime/
│   ├── travel/
│   └── commute/
├── a2ui/                  # 앱 전용 A2UI
│   ├── catalog/           # 등록 스키마·컴포넌트
│   └── renderer/          # Surface·데이터 바인딩·이벤트 검증
├── output/                # 카드·지도·음성 Controller와 출력 정책
├── data/                  # 장소·모델·사진·저장·통신 어댑터
└── app/                   # 조립(di)·요청 Runner·진입 복원·SDK 수명
```

**추천 실행**

| 구성 | 책임 |
|---|---|
| `agent/travel/GildongiTravelAgent` · `agent/commute/GildongiCommuteAgent` | 공통 입력·결과 계약으로 이동 상황별 입력 조건·조회 계획 처리 |
| 라우터 | 앱이 등록한 Agent 중 한 개 선택 |
| 공통 `RecommendationEngine` | 주입된 조회·모델 포트와 정책으로 실행 |
| `app/recommendation/GildongiRecommendationRunner` | 요청 접수·실행·취소 |
| `output/recommendation/GildongiRecommendationOutputController` | 카드·지도 핀·목적지 확인·만료·복원 |
| `output/speech/GildongiRecommendationSpeechController` | 추천 음성 |
| `GildongiRecommendations` | 위 소유자 연결 |
| `app/di` | 구체 공급자 생성·연결 |

- 다중 Agent 조율·복합 추천과 Daily·Business: [Agent 후속 계획](../docs/agent-coordination.md)

**입력·출력 흐름**
- Gleo: `GildongiJourneyInput` 사용. UI: `ui/contract`의 화면 상태·명령·사진 포트 사용
- Context Engine의 상태·이벤트와 여정·수집·경로 식별자 → `GildongiAgentInput`으로 전달
- `GildongiParkedRecommendations`: 앞화면의 정차·수명·준비 조건으로 자동 조회 접수. 감지 이벤트 자체로 실행 안 함
- 차량 행동 제안: 정차·D 주행·D/0의 현재 관측으로 평가. 정차 중에만 화면 표시
- Agent가 결정한 조회·경로 검사·선택 조건 → 데이터 어댑터가 API로 변환
- A2UI 렌더러: UI 호스트가 준비한 카드 표현 표시

**패키지 경계** (실제 책임·실행 흐름: [ADR 0019](../docs/adr.md#adr-0019))
- `app:verifyPackageBoundaries`: 폴더/패키지 일치·영역 의존성을 빌드마다 검사
- UI는 앱 실행·데이터 구현 참조 안 함. 데이터 어댑터는 구체 Agent 정책 참조 안 함

**공통 모듈** (소유 범위: [ADR 0006](../docs/adr.md#adr-0006) · A2UI 계약: [ADR 0010](../docs/adr.md#adr-0010))
- 앱 사용 모듈: `designsystem` · `a2ui` · `gleo` · `vehicle` · `tts` · `location` · `kakaonavi`
- STT 검토 코드: STT 샘플 내부에서만 관리
- 앱은 `sample/`에 직접 의존 안 함
- 산출물: 이 프로젝트의 `build/pleos/` 아래 생성
- 디자인 토큰·컴포넌트·폰트: [디자인 시스템](pleos/designsystem/README.md)
- A2UI alpha02·v0.9.1 렌더링: [A2UI 모듈](pleos/a2ui/README.md)

## 검증·진단

저장소 루트에서 실행:

```sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
```

- 에뮬레이터 계측·차량 신호 검증: [환경 안내](../docs/setup.md#길동이앱-차량음성-연동-검증)
- 기능 추가 때마다 빌드·Lint와 해당 시나리오 확인

**진단 변형**

| 항목 | 기준 |
|---|---|
| 기본 debug | 심사용. 진단 도구 미포함 |
| 진단 빌드 | 메모리·스레드 진단이 필요할 때만 별도 `:app:assembleDiagnostics` |
| 진단 APK | `app/build/outputs/apk/diagnostics/app-diagnostics.apk` |
| 앱 ID | `dev.klyves.pleos.gildongi.diagnostics` |
| 진단 전용 포함 | LeakCanary·StrictMode·Compose Tooling |

**로그·포맷**
- Timber: debug·diagnostics는 Logcat 사용, release는 WARN 이상만 기록
- 위치·차량·A2UI 원문 로그 기록 금지
- Spotless·ktlint: 앱·Gradle Kotlin DSL 검사. 포맷 수정: `./gildongi-app/gradlew -p gildongi-app spotlessApply`

## APK·심사용 산출물

| 산출물 | 경로 |
|---|---|
| 공모전 제출본 | `../apk/klyve_gildongi_release.apk` |
| debug | `app/build/outputs/apk/debug/app-debug.apk` |

```sh
./gildongi-app/gradlew -p gildongi-app :app:prepareSubmissionDebug
```

- 검사: 포맷·Lint·진단 의존성·라이선스 고지
- 수집: `app/build/outputs/submission/debug/`에 APK·SPDX SBOM·라이브러리 고지·폰트 OFL
- 앱 **소개 → 오픈소스 라이선스**에서도 고지 확인 가능
- SBOM: 의존성 명세. 취약점 검사 결과 아님

**release 서명·내보내기**
- 실행: `./gradlew :app:exportReleaseApk -PteamName=klyve`
- 서명 설정: Git 제외 `../keystore/keystore.properties`에서 읽음. `storeFile` 상대 경로는 이 설정 파일이 있는 폴더 기준
- 제출 APK 경로: `../apk/팀명_gildongi_release.apk`. 팀명 `klyve` → `klyve_gildongi_release.apk`
- 서명 동의서·연락처: Git 제외 `../submission/`에만 보관
