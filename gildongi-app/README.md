# gildongi-app — 길동이앱 Android 프로젝트

기본 골격과 Pleos SDK 연동을 바탕으로 여행·출근 추천을 순서대로 개발합니다. 현재 상태와 다음 단계는 [개발 진행 순서](../docs/development/README.md), 확인한 결과는 [검증 기록](../docs/verification/README.md)에 둡니다.

앱 표시명은 `길동이앱` / `Gildongi App`, Gleo 호출 이름은 `길동이`, 패키지·applicationId는 `dev.klyves.pleos.gildongi`입니다. 클래스·함수 접두사는 `Gildongi`를 사용합니다.

## 빌드·실행

저장소 전체를 체크아웃한 뒤 Android Studio에서 이 폴더를 엽니다. `app/`과 공통 모듈 `pleos/`가 함께 동기화됩니다. 앱이 사용하는 브랜드 벡터는 `app/src/main/res/drawable/`에 포함합니다. SDK·JDK·에뮬레이터 설정은 [개발 환경 안내](../docs/setup/README.md)를 봅니다.

저장소 루트에서 실행합니다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5554 shell am start --user current -n dev.klyves.pleos.gildongi/.MainActivity
```

실행 대상은 Pleos Connect v2.1.0 / API 34 / arm64-v8a입니다. 빌드는 Gradle 9.8.0 / AGP 9.4.1 / Kotlin 2.4.20 / compileSdk 37.1 / Build Tools 36.0.0을 사용합니다. Gradle launcher는 JDK 17, `gradle/gradle-daemon-jvm.properties`는 daemon JDK 25, Java·Kotlin 바이트코드 타깃은 17입니다. AGP 내장 Kotlin을 사용하므로 `org.jetbrains.kotlin.android`를 별도로 추가하지 않습니다.

## 현재 기능

| 영역 | 구현 범위 |
|---|---|
| Home·실행 | 준비·이전 이동 확인·새 이동 대기·활성, 작업 상태 복원, 주간·야간·한국어·영어·소개·고지 |
| 추천 | 정차 중 TourAPI 관광명소·행사·숙박과 Kakao 주변 장소 조회, Kakao 경로 검증, Jev 선택, 공통 A2UI 카드와 장소 사진·읽어주기 |
| 차량 | 차속·기어·UX 제한·잔량·주행 가능 거리 수신, 상태에 따른 카드·조작 제한 |
| 지도·안내 | Pleos 현재 위치, Kakao 지도, 명시적 목적지 선택·좌표 입력·길안내 |
| 음성 | Gleo 새 이동·이전 안내 계속·정차 중 장소 추천, 정차/주행 중 차량 행동 자동 TTS |

A2UI 미리보기 컴포넌트와 생성 이미지는 별도 렌더링 시험에 남겨 두며 실제 장소 추천으로 사용하지 않습니다. 지도·차량 상태 수치는 SDK 수신값을 사용하고 누락·오류를 예시 값으로 채우지 않습니다. 현재 앱은 직접 STT를 사용하지 않습니다.

Home의 넓은 가로 창은 **세로형 지도 40% · 추천 60%**로 배치합니다. 지도는 본문 높이의 80%를 쓰는 직사각형으로 표시하고, 추천 영역은 **상단 차량 기반 안내 30% · 하단 Agent 추천 70%**로 나눕니다. 상단은 이동 상황·차량·경로를 함께 판단하는 차량 Agent의 행동 제안, 하단은 기존 장소 추천·사진·설명·동작을 표시합니다. 작은 창에서는 차량 안내 → 추천 → 지도 순서로 스크롤합니다([ADR 0021](../docs/adr/README.md#adr-0021)).

## 차량 Agent 추천

활성 여정에서 정차하면 우측 상단에 현재 Gleo 이동 상황·차량 상태·유효한 경로를 함께 판단한 차량 행동 제안이 **자동 표시·갱신**됩니다. 차량 추천 확인·다시 추천 버튼은 없습니다. 같은 장시간 이동도 도착이 가까우면 도착 후 휴식, 아직 멀면 이어서 가기 전 휴식을 제안합니다. 에너지 여유가 작으면 추가 관광·우회보다 충전·주유 준비를 우선합니다. 정차 중 **다른 제안**으로 최대 네 개를 확인하고 **제안 읽어주기**로 명시적으로 들을 수 있습니다. 수동 읽기는 길안내 중 제공하지 않습니다.

차량 행동은 정차·D 주행·D/0에서 **최우선 제안을 자동 낭독**합니다. 내비 음성 재생 여부를 확인해 끝날 때까지 기다리고, 새 길안내 음성이 시작되면 중단합니다. 같은 여정·맥락의 같은 제안은 정차 복귀·경로 변경·화면 재생성 후에도 자동 반복하지 않습니다. 주행 중에는 차량 제안 카드와 모든 화면 조작을 숨기며, 정보 없음·추가 제안 없음 상태도 읽지 않습니다. 후진·음수 차속·차량 신호 미확인에서는 자동 발화를 중단합니다. 장소 추천은 앞화면의 정차 중에만 자동 조회·갱신하며 주행 중에는 조회하지 않습니다.

카페·숙박·주차장 찾기는 사용자가 선택할 때 기존 장소 Agent를 실행합니다. 차량 상태만으로 목적지를 변경하거나 차량 설정을 조작하지 않습니다. 차량 행동 판단은 기기의 규칙 기반 Agent이며 모델 키 없이 동작합니다. 후속 장소 선택에는 기존 Jev·공급자 설정이 필요합니다. 차량 행동 개요는 [개발 문서](../docs/development/README.md#차량-agent-행동-추천), 계약은 [ADR 0022](../docs/adr/README.md#adr-0022)를 봅니다.

## 이동 상황·차량·지도 정책

아이콘 새 실행은 최근 이동 한 건을 확인 후보로 읽고, TTS와 화면에서 계속 요청 또는 새 이동 발화를 안내합니다. **“글레오, 길동이 앱으로 이전 안내 계속해.”**는 파라미터 없는 `CONTINUE_JOURNEY_CONTEXT`로 받습니다. 진행 중인 기록은 마지막 갱신부터 24시간 미만일 때만 후보로 제시합니다. 단순 복귀와 작업 복원은 현재 상태를 유지하고 시작 TTS를 반복하지 않습니다. 정차 중 **안내 다시 듣기**·**이동 마치기**를 사용할 수 있습니다. 저장·만료·음성 계약은 [ADR 0013](../docs/adr/README.md#adr-0013)을 따릅니다.

Gleo `OPEN_JOURNEY_CONTEXT`의 필수 문자열 `situationText`를 제목과 추천 맥락에 함께 반영합니다. Gleo Schema는 `app/src/main/assets/schema.json`에서 debug·공모전 release에 함께 포함합니다. 새 유효 입력은 이전 목적지·경로를 지우고 현재 위치 지도와 새 문장을 표시합니다. 명시적 Gleo 안내 요청의 `destinationName`이 있으면 정차 중 안내를 시작합니다. 그 외 목적지는 화면에서 확정합니다. 장소 추천은 정차 중 자동 조회하거나 Gleo로 요청합니다.

```sh
adb -s emulator-5554 shell 'am start --user current -a dev.klyves.pleos.gildongi.OPEN_JOURNEY_CONTEXT -p dev.klyves.pleos.gildongi --es situationText "안양으로 출근중"'
```

이 명령은 Intent 수신부 시험이며 실제 Gleo 음성 인식 시험과 구분합니다. Callback·입력 검증·복원 계약은 [ADR 0007](../docs/adr/README.md#adr-0007)에 있습니다.

확인된 P·0km/h·플랫폼 UX 제한 없음 상태에서만 카드와 지도 조작을 제공합니다. D·0km/h는 신호 대기이며 주행·상태 미확인·수신 오류·오래된 차속 때도 지도·안내를 읽기 전용으로 유지합니다. 차량 정보는 앱에서 읽기만 합니다([ADR 0008](../docs/adr/README.md#adr-0008)).

지도는 Git 제외 `local.properties`의 `kakao.nativeAppKey`, Kakao 패키지·서명 키 해시 등록, 네트워크, 정확한 Android 위치·Pleos 위치 권한이 필요합니다. 정차 중 **목적지 선택 → 안내 시작**으로 실행합니다. 화면 이탈·Activity 재생성 시 안내를 종료하며 재진입 때 자동 재개하지 않습니다([ADR 0009](../docs/adr/README.md#adr-0009)).

Pleos 에뮬레이터에서는 **GPX → 에뮬레이터 GPS → Pleos FusedLocation → Kakao 외부 GPS → 내장형 지도·길안내**로 연결합니다. 앱에 NaviHelper SDK·기본 Navigation 앱 연결은 없습니다. 현재 일산역 → 서울역 GPX와 차량 입력은 [데모 안내](../apk/데모_주행_매뉴얼.md), 구조 결정은 [ADR 0012](../docs/adr/README.md#adr-0012)를 봅니다.

**차량 정보 읽기**는 잔량·주행 가능 거리를 한국어로 읽습니다. 사용자가 선택한 TTS는 출발 후 이어 들을 수 있고 **중지**·화면 이탈·새 Intent로 종료합니다. Gleo 진입과 차량 정보 TTS는 Jev 호출과 독립적으로 동작합니다([ADR 0011](../docs/adr/README.md#adr-0011)).

## 정차 중 추천 시연

담당자에게 받은 debug·공모전 release APK에는 기간 제한이 있는 추천 데모 설정이 포함되어 있습니다. APK를 설치하면 별도 설정 명령 없이 추천을 사용할 수 있습니다.

직접 빌드할 때는 담당자에게 별도로 전달받은 `TYPESAFE_API_KEY`, `TYPESAFE_MODEL`, `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`, `TOUR_API_KEY`를 Git 제외 `gildongi-app/local.properties`에 설정합니다. 지도용 `kakao.nativeAppKey`도 같은 파일에 둡니다. 국문 관광정보 서비스의 `TOUR_API_KEY`는 일반 인증키(Decoding)를 사용합니다. [TourAPI 발급 페이지](https://www.data.go.kr/data/15101578/openapi.do)

debug·diagnostics·공모전 release 빌드는 추천 설정 다섯 항목만 APK에 포함합니다. `local.properties` 전체와 서명 설정은 포함하지 않습니다. 키가 바뀌면 다시 빌드·전달합니다. 공모전 release에서도 debug와 같은 장소·차량 추천을 실행합니다([ADR 0015](../docs/adr/README.md#adr-0015)).

Gleo로 **가족과 군산으로 1박 2일 여행 중**처럼 이동 상황을 전달합니다. 정차가 1.5초 유지되고 지도·위치·출근 경로가 준비되면 별도 발화 없이 장소 카드를 자동 조회합니다. 유효한 카드는 유지하고 만료 후 새로 조회합니다. 새 자동 장소 카드는 내비·다른 발화가 끝난 뒤 한 번 읽으며 같은 장소의 연속 낭독은 생략합니다. 최근 세 장소보다 조건을 통과한 다른 장소를 우선합니다. **길동이 앱으로 추천해줘**라는 명시 요청도 지원합니다. 앱이 여러 유형을 조회하고 이 예에서는 숙박 후보를 우선합니다. 당일치기 여행은 관광명소와 행사를 조회합니다. 출퇴근 이동은 확정 목적지와 최신 ETA가 있을 때 주변 주차장과 편의점을 조회합니다. 화면의 추천 받기·추천 옵션 버튼은 제거했습니다.

Gleo로 요청하면 앱이 카드와 같은 장소 이름과 추천 이유를 한 번 읽습니다. 예를 들어 오늘 일정이 있는 행사라면 행사 이름과 예상 이동 시간을 알려줍니다. 정차 상태가 풀리거나 내비게이션 음성 안내가 시작되면 읽기를 중지합니다.

추천 카드는 장소명·주소·경로/우회·행사 기간 등 핵심 정보 위주로 짧게 표시합니다. 긴 이동 상황 제목은 한 줄로 표시하고, 정차 중 더보기에서 전체 문장을 확인합니다. [추천 Agent 정책](../docs/adr/README.md#adr-0015)

TourAPI 카드에는 제공된 주소·설명·문의처와 행사 기간 또는 숙박 체크인·체크아웃을 표시합니다. TourAPI와 Wikimedia에서 장소와 이용 조건을 확인한 사진은 출처와 함께 표시합니다. 사진이 없으면 텍스트 카드로 볼 수 있습니다. [사진 연동 정책](../docs/adr/README.md#adr-0018)

## 코드와 공통 모듈

소스 기준 경로는 `app/src/main/java/dev/klyves/pleos/gildongi/`입니다.

폴더를 펼치면 입력·화면·Context Engine·Agent·A2UI를 바로 구분할 수 있도록 실제 Kotlin 패키지를 나눴습니다.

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

`agent/travel/GildongiTravelAgent`와 `agent/commute/GildongiCommuteAgent`가 공통 입력·결과 계약으로 이동 상황별 입력 조건·조회 계획을 처리합니다. 라우터는 앱이 등록한 Agent 중 한 개를 선택하고, 공통 `RecommendationEngine`은 주입된 조회·모델 포트와 정책으로 실행합니다. 다중 Agent 조율·복합 추천과 Daily·Business는 [Agent 후속 계획](../docs/development/agent-coordination.md)입니다.

`app/recommendation/GildongiRecommendationRunner`는 요청 접수·실행·취소를, `output/recommendation/GildongiRecommendationOutputController`는 카드·지도 핀·목적지 확인·만료·복원을, `output/speech/GildongiRecommendationSpeechController`는 추천 음성을 소유합니다. `GildongiRecommendations`는 이 소유자들을 연결합니다. 구체 공급자의 생성·연결은 `app/di`에 모았습니다.

Gleo는 `GildongiJourneyInput`, UI는 `ui/contract`의 화면 상태·명령·사진 포트를 사용합니다. Context Engine의 상태·이벤트와 여정·수집·경로 식별자는 `GildongiAgentInput`으로 전달합니다. `GildongiParkedRecommendations`가 앞화면의 정차·수명·준비 조건으로 자동 조회를 접수하며 감지 이벤트 자체로 실행하지 않습니다. 차량 행동 제안은 정차·D 주행·D/0의 현재 관측으로 평가하고 정차 중에만 화면에 표시합니다. Agent가 결정한 조회·경로 검사·선택 조건을 데이터 어댑터가 API로 변환합니다. A2UI 렌더러는 UI 호스트가 준비한 카드 표현을 표시합니다.

`app:verifyPackageBoundaries`는 폴더/패키지 일치와 영역 의존성을 빌드마다 검사합니다. UI는 앱 실행·데이터 구현을 참조하지 않고, 데이터 어댑터는 구체 Agent 정책을 참조하지 않습니다. 실제 책임·실행 흐름은 [ADR 0020](../docs/adr/README.md#adr-0020)을 따릅니다.

앱이 사용하는 공통 모듈은 `designsystem`, `a2ui`, `gleo`, `vehicle`, `tts`, `location`, `kakaonavi`입니다. STT 검토 코드는 STT 샘플 내부에서만 관리합니다. 앱은 `sample/`에 직접 의존하지 않습니다. 소유 범위는 [ADR 0006](../docs/adr/README.md#adr-0006), A2UI 계약은 [ADR 0010](../docs/adr/README.md#adr-0010)을 따릅니다.

공통 모듈 산출물은 이 프로젝트의 `build/pleos/` 아래에 생성합니다. 디자인 토큰·컴포넌트·폰트는 [디자인 시스템](pleos/designsystem/README.md), A2UI alpha02·v0.9.1 렌더링은 [A2UI 모듈](pleos/a2ui/README.md)에서 관리합니다.

## 검증·진단

저장소 루트에서 실행합니다.

```sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
```

에뮬레이터 계측·차량 신호 검증은 [환경 안내](../docs/setup/README.md#길동이앱-차량음성-연동-검증)를 봅니다. 기능을 추가할 때마다 빌드·Lint와 해당 시나리오를 확인합니다.

기본 debug는 심사용이며 진단 도구를 포함하지 않습니다. 메모리·스레드 진단이 필요할 때만 별도 `:app:assembleDiagnostics`를 사용합니다. 진단 APK는 `app/build/outputs/apk/diagnostics/app-diagnostics.apk`, 앱 ID는 `dev.klyves.pleos.gildongi.diagnostics`입니다. LeakCanary·StrictMode·Compose Tooling은 이 변형에만 포함합니다.

Timber는 debug·diagnostics에서 Logcat을 사용하고 release에서는 WARN 이상만 기록합니다. 위치·차량·A2UI 원문을 로그에 남기지 않습니다. Spotless·ktlint는 앱과 Gradle Kotlin DSL을 검사하며 `./gildongi-app/gradlew -p gildongi-app spotlessApply`로 포맷을 수정합니다.

## APK·심사용 산출물

공모전 제출본은 `../apk/klyve_gildongi_release.apk`입니다. debug 경로는 `app/build/outputs/apk/debug/app-debug.apk`입니다.

```sh
./gildongi-app/gradlew -p gildongi-app :app:prepareSubmissionDebug
```

이 작업은 포맷·Lint·진단 의존성·라이선스 고지를 검사하고 `app/build/outputs/submission/debug/`에 APK·SPDX SBOM·라이브러리 고지·폰트 OFL을 모읍니다. 앱의 **소개 → 오픈소스 라이선스**에서도 고지를 확인할 수 있습니다. SBOM은 의존성 명세이며 취약점 검사 결과를 뜻하지 않습니다.

release 서명·내보내기는 `./gradlew :app:exportReleaseApk -PteamName=klyve`로 실행합니다. 서명 설정은 Git 제외 `../keystore/keystore.properties`에서 읽으며 `storeFile`의 상대 경로는 이 설정 파일이 있는 폴더를 기준으로 합니다. 제출 APK 경로는 `../apk/팀명_gildongi_release.apk`입니다. 팀명 `klyve`의 파일명은 `klyve_gildongi_release.apk`입니다. 서명 동의서·연락처는 Git 제외 `../submission/`에만 둡니다.
