# 검증 기록

**기준:** 공모전 release APK와 Pleos·AAOS 14 통합 검증. 시험별 원본 로그는 Git에 포함하지 않음.
관련 문서: [환경·재시험 절차](setup.md) · [후속 범위](development.md#후속-범위)

## Pleos·AAOS 14 통합 검증 · 2026-11-23

- **대상:** 소스 `27b25df`의 debug APK 0.1.0(1), minSdk 28·targetSdk 35. Pleos Connect v2.1.0, Android 14/API 34, arm64, 운전자 사용자 10, Gleo AI 4.2.0.15.
- **APK SHA-256:** `638d384f057619f2566861134314c45d1c836f75945add4269f9dbdb020df63d`
- **검증 범위:** 현재 길동이앱이 사용하는 API와 주행·음성·터치·화면 이탈 및 복귀 계약. 상용 확장 제안의 네 콘텐츠 모드는 미구현으로 기록.

### 설계 원칙과 API 적용 범위

| 영역 | 확인 결과와 남은 조건 |
|---|---|
| 주행 규제 | DO 선언과 `CarUxRestrictions` 초기 조회·변경 구독 확인. 조작 허용은 P·유효 차속 0·UX 제한 없음의 교집합. 카드·핀·목적지 확인·지도 조작도 앱 정책을 적용. 지역·차종별 다른 규제 조합은 별도 대상. [주행 규제 개발 가이드](https://document.pleos.ai/docs/pleos-only/vehicle-app-developer-guide/driving-restriction-development-guide) |
| 앱 카테고리 | 길동이앱은 맞춤 추천을 제공하고 Kakao 내장 길안내를 사용. 상용 등록 카테고리와 그 카테고리에서 허용되는 주행 중 표시·조작 범위는 등록 단계에서 확인 필요. [앱 카테고리](https://document.pleos.ai/docs/pleos-only/vehicle-app-planning-guide/app-category) |
| 화면·생명주기 | Home의 가용 크기별 2단·세로 배치, `onStop`의 차량·위치·지도·TTS 정리, 복귀 시 새 수집을 코드에서 확인. Connect-S/W 실제 창 조합, 동승석 디스플레이와 사용자 전환은 추가 계측 대상. [앱 구조 및 동작 모델](https://document.pleos.ai/docs/pleos-only/vehicle-app-planning-guide/app-structure-screen-model) · [폼 팩터 테스트](https://document.pleos.ai/docs/pleos-only/app-test-guide/form-factor-test-guide) |
| 하드웨어·SDK 가용성 | 표준 AAOS 차속·기어·주행 가능 거리, Pleos Vehicle 2.3.2의 잔량·차량 행동 근거를 읽기 전용으로 사용. 공개 Capability·권한·수신 유효성 확인. 신호별 지원 여부와 권한은 대상 환경에서 재확인. [SDK API 정책](https://document.pleos.ai/docs/pleos-only/vehicle-app-planning-guide/pleos-connect-sdk-api) · [API 가용성](https://document.pleos.ai/en/docs/pleos-only/vehicle-app-planning-guide/api-compatibility-availability) |
| 위치·음성 SDK | FusedLocation 1.1.3 → 검증된 위치 → Kakao 내장 SDK. TTS 3.3.1과 일시 오디오 포커스 사용. NaviHelper와 직접 STT는 앱 적용 대상 밖. [SDK 사용 가이드](https://document.pleos.ai/docs/pleos-only/connect-sdk-pleos/) · [오디오 포커스 가이드](https://document.pleos.ai/docs/pleos-only/vehicle-app-developer-guide/audio-focus-development-guide/audio-focus-development) |
| Gleo 계약 | APK `assets/schema.json`, 매니페스트 단축·전체 Action, 앱 핸들러의 세 함수 일치 확인. `situationText`, `destinationName` 설명에 구체적인 예시가 있어 공식 스키마 작성 가이드와 불일치. 입력 형식·유효성·상태별 Callback과 7초 계약은 계측 대상으로 분리. [Gleo Interface](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/core-concepts) · [App Schema](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/app-capability) · [Callback Schema](https://document.pleos.ai/docs/pleos-only/app-integration-guide/guide/action_callback) |
| 권한·데이터 | Android 위치·차량 권한과 앱 내부 최근 이동 저장, 백업 비활성화 및 평문 HTTP 차단 확인. 병합 APK의 `READ_PHONE_STATE`는 Kakao SDK에서 유입됨. 상용 배포 전 권한 승인 범위, 외부 전송 데이터·보관 목적, 운전자 전환에 따른 격리 확인 필요. [보안과 개인정보 보호](https://document.pleos.ai/docs/pleos-only/vehicle-app-planning-guide/security-privacy) |
| 파일·서명·Android 14 | arm64 지원 APK의 Android 14용 v2 서명 확인. 앱 시작·복귀와 Gleo Activity 진입, 런타임 Receiver 등록·오디오·위치·글꼴 배율을 해당 기능의 검증 범위로 적용. Android Auto 호스트, 앱의 FGS·정확한 알람·미디어 세션 등 미사용 기능은 적용 대상 밖. [Android 14 전체 앱 변경](https://developer.android.com/about/versions/14/behavior-changes-all) · [대상 SDK 변경](https://developer.android.com/about/versions/14/behavior-changes-14) |
| AAOS 14 플랫폼 책임 | 동시 다중 사용자·후석 입력 잠금·디스플레이 미러링, 오디오 구역·캐스팅, 전원 정책·원격 깨우기, EVS 프레임 메타데이터, VHAL·ADAS와 시스템 UI, CTS·STS·VTS는 플랫폼 수준의 검증 대상. 길동이앱에서 관련된 관측 범위는 화면 이탈·복귀, 사용자별 저장, 오디오 포커스와 읽는 차량·위치 신호. [AAOS 14 릴리스 항목](https://source.android.com/docs/automotive/start/releases/u_udc_release) |

### 빌드·정적 확인

- Debug 앱·계측 APK와 현재 소스의 release APK 빌드, `verifyPackageBoundaries`, Spotless 통과. Debug·release 각각 Lint 오류 0건·경고 67건·힌트 1건, 단위 테스트 104개 통과.
- 현재 사용자 10에 두 APK를 설치했고, 설치된 앱 해시가 검증 대상과 일치함을 확인. APK의 병합 매니페스트에서 `RECORD_AUDIO`, 백그라운드 위치, FGS 선언이 없음을 확인.
- 새 release APK는 API 34 기준 v2 서명을 확인했다. 해시 `2d4fae3f0657184d42b6ccd5d6d15d8a461e967fb2e23c798a20c9f107adad83`. 아래 공모전 APK의 계측 기록과는 빌드가 다르다.
- 상용 검토 항목으로 Android 12 이상 데이터 이전 규칙과 TourAPI 사진 출처 문구의 한·영 포맷 인수 불일치를 Lint에서 확인했다.

### 에뮬레이터 계측

- 기본 계측 107개 중 **90개 통과 · 1개 실패 · 16개 조건부 건너뜀**. `OpenSourceNoticesTest#closeFromFontPageDismissesTheWholePopupAndReopeningStartsAtAbout`은 묶음 실행 첫 진입에서 `about-button`을 찾지 못했고 단독 재시험은 통과했다.
- `SdkIntegrationTest` 2개 통과. P·0m/s·312,000m·배터리 82%가 Virtual Console 설정과 일치했고 동일 차속의 새 관측을 수신했다. 연료 잔량은 이 EV 에뮬레이터에서 `UNAVAILABLE`이었다.
- Vehicle 행동 근거 2개 통과. 콘솔의 문·창문 닫힘과 와이퍼 작동이 앱 관측과 일치했고, 재시작 후 문·창문·와이퍼·실내 온도를 다시 수신했다. 주행 시간·워셔액·엔진오일·브레이크액은 `UNAVAILABLE`, 착석은 `UNSUPPORTED`였다.
- D/40 3개, D/0 2개 통과. 화면 잠금, 실제 Pleos TTS 재생·자막·중복 억제와 제안 없음 처리. 내비 음성 중단 확인은 Kakao 음성 상태를 주입하고 실제 앱 TTS가 중단되는 방식으로 실행했다.
- 기본 계측의 Gleo는 실제 Activity에 전달한 Gleo 형식 Intent와 앱이 보낸 Callback을 검사한다. 스키마 한도 3개, 입력 형식·누락·오류, 이전 이동 계속, 늦은 결과, 재생성 시 재전송 억제를 포함한다.
- 에뮬레이터 가상 마이크에 합성 발화를 주입했다. 실제 Gleo 앱의 `OPEN_JOURNEY_CONTEXT` 2회(이동 상황·서울역 길안내), `RECOMMEND_CURRENT_JOURNEY`, `CONTINUE_JOURNEY_CONTEXT`에서 앱의 `success` Callback 전송을 각각 49ms·306ms·118ms·176ms에 확인했다. 서울역 요청은 경로 탐색 화면을 확인했다. 계속하기의 첫 표현은 Action이 전달되지 않았고, 앱 프로세스를 닫은 뒤 화면 안내 문구로 재시험했을 때 전달됐다. 시간은 앱의 Action 수신부터 전송까지다. 물리 호출어·마이크와 Gleo 최종 응답 수락은 추가 확인 대상이다.
- 실서비스 지도·길안내 1개, GPX 좌표 일부 주입 1개, 실서비스 사진 2개 통과. GPX 초반 좌표로 309m 이동했고, 같은 안내의 남은 거리가 220.451km에서 219.848km로, 남은 시간이 9,563초에서 9,418초로 갱신됐다. 위치와 차량 신호를 분리해 시험했으며 전체 주행과 도착은 확인 대상에 포함되지 않았다.
- 실서비스 여행 추천은 위치 기대값을 설정한 재시험에서 통과했다. 안양시청으로 안내 중인 출근 여정의 Gleo 형식 명시 요청은 후보를 조회했으나 경로 검증 통과 0건, 최종 `UNAVAILABLE`로 실패했다. 두 시험의 첫 실행은 위치 기대값 전달 누락으로 시험 시작 전 실패했다.
- 서울역 출근 여정의 정차 자동 추천은 별도 계측에서 첫 카드 표시와 만료 후 새 카드 갱신을 확인했다.

| 입력 | DO / `ActiveRestrictions` | 관측한 반응 |
|---|---|---|
| P/0 | 불필요 / `0x00` | 정차 상태 줄과 추천 영역·더보기 |
| D/0 → D/40 → D/0 | 필요 / `0x50` | 신호 대기 ↔ 주행 중 상태 줄, 추천 영역 숨김 |
| N/0 | 필요 / `0x50` | 차량 화면 사용 제한 상태 줄 |
| R/0 → P/0 | 필요 / `0x50` → 불필요 / `0x00` | Pleos 후방 카메라가 앞화면 점유. P 복귀 시 정차 화면과 다시 연결 표시. 지도에는 길안내 연결 오류가 재현됨 |

- Android `wm size`를 1,600×1,000으로 강제하고 글꼴 200%를 적용했을 때 앱 콘텐츠 우측 잘림과 시스템 UI 겹침이 관측됐다. 기본 해상도와 글꼴로 복원했다.
- 공식 Host Display Bridge의 DISPLAY2에서 Home을 실행해 1,080×1,920 세로 스크롤과 1,920×1,080 가로 2단 배치를 확인했다. 세로·글꼴 200% 재시험에서 제목·주요 조작·시작 TTS 자막이 표시됐고, 강제 해상도 시험의 우측 잘림은 관측되지 않았다. 가로 재시험에서는 재생성된 Android 논리 디스플레이 ID를 조회해 실행했다. 기본 디스플레이의 두 앱 분할 전환은 추가 시험으로 남았다. [Pleos 폼 팩터 테스트 가이드](https://document.pleos.ai/docs/pleos-only/app-test-guide/form-factor-test-guide)
- 성능 예비 표본은 debug·기본 창·활성 경로 없는 상태로 측정했다. cold start `TotalTime` 1,358ms, P/0·D/40 PSS 각각 약 157·175MiB. CPU 단기 표본은 장시간 주행 기준 판정에 사용하지 않았다. [성능과 리소스 효율 가이드](https://document.pleos.ai/docs/pleos-only/vehicle-app-planning-guide/performance-resource-mgmt)

### 남은 검증

- **기능:** R→P 지도 서비스 복구, 안양시청 출근 경로의 명시 추천, 고지 팝업 전체 묶음 재시험. 주행 중 카드·핀·목적지 조작 교차 시험 중 실서비스 추천 카드가 있는 상태의 P↔D 전환과 목적지 접근·안내 도착 전환은 추가로 확인한다.
- **환경:** 초기 권한 거절·철회, 실제 Gleo 최종 응답과 물리 오디오, 기본 디스플레이에서의 Pleos 분할 창 전환, 지역·디스플레이별 규제 조합, 연속 50분 GPX, 상용 release 장시간 CPU·메모리·안정성, 앱 카테고리와 등록 권한 및 개인정보 항목 검토.
- **미구현·플랫폼:** 네 가지 신규 콘텐츠 모드 전체에 대한 교차 검증은 구현 뒤 실시한다. 실차와 AAOS 플랫폼 인증은 별도 검증 대상이다.

## release APK

| 항목 | 값 |
|---|---|
| 파일 | `apk/klyve_gildongi_release.apk` · 0.1.0 / versionCode 1 · 105,722,519바이트 |
| SHA-256 | `2222d6579c4a136884734d7475c63aebc1ccfc3566665f0c7c4ce4267f011dfb` |
| 소스 | `f047330`에서 추가. 이후 `a81ef8e` 첫 실행 권한 통합·스플래시 제거는 미포함 |
| 환경 | Pleos Connect v2.1.0 · Android 14/API 34 · arm64 · 사용자 10 |

- APK 재생성 시 아래 항목 재시험, 해시·소스 커밋 갱신

## 통과 항목

| 구분 | 결과 |
|---|---|
| 빌드·정적 검사 | debug·release 빌드/Lint · Spotless · 패키지 경계 검사 |
| 단위 테스트 | 103개 |
| 서명·설치 | APK v2 서명 검증 · 설치 앱 non-debuggable |
| 설정 일치 | debug·release 추천 설정 값·Gleo 스키마 일치. 서명 파일·`local.properties` 전체는 APK 미포함 |
| release 기본 계측 | 50개 통과 · 2개 건너뜀(선택 조건 미지정) |
| TTS 자막 계측 | 2개 통과 |
| 실서비스 여행 | 추천 카드 표시 |
| 실서비스 출근 | 콜드 부팅 직후 단독 계측에서 `SELECTED` · 기존 길안내 유지 |

- 기본 계측 범위: 설정 로드 · Home · Gleo 형식 Intent · 여정 복원 · 차량/TTS · 추천 엔진 · 카드 · 모델 어댑터 · 음성 정책
- 자막 계측 범위: 실제 PLAYING 문장 일치 · 하단 배치 · 완료/중지/이탈 시 제거 · 작은 화면 · 다크 테마 · 큰 글꼴

## 기능별 확인 범위

| 영역 | 확인 | 제외 |
|---|---|---|
| 진입·최근 이동 | Gleo 형식 Intent · 합성 음성을 Gleo에 주입한 발화 · 프로세스 복원 | 물리 호출어·마이크 · 반복 인식률 |
| 여정 상태 | GPS·차량 동시 재생에서 불일치 · ETA 변화 · 에너지 부족/회복 감지 | 전체 여정 · 도착 · 실차 |
| 장소 추천 | Kakao·TourAPI 실제 후보 · 경로 검증 · Jev 선택 · 정차 자동 조회 · 만료 후 갱신 | 공급원·위치별 선택률 · 장시간 회귀 |
| 사진 | TourAPI·Wikimedia 실제 다운로드 · 출처 표시 | 일부 장소 매칭 실패. Kakao 사진 URL 미제공 |
| 차량 행동 음성 | D/40·D/0 실제 TTS · 화면 잠금 · 중복 억제 · 내비 음성 중단 | 실제 Kakao 음성과 동시 청취 · 22종 전체 실측 |
| 음성 목적지 | Intent 접수 후 정차 중 안내 시작 · D 주행은 `needs_parked` | 실제 Gleo의 `destinationName` 전달 |

## 한계

**관측된 문제**
- 연속 실서비스 시험 중 GNSS NMEA 처리의 시스템 Watchdog 재시작 관측
- 대표 시험은 콜드 부팅 후 실행. 연속 여정 전체 통과로 집계하지 않음

**미검증**
- 50분 GPX 연속 주행
- 물리 음성 입출력
- 실차
- 장시간 CPU·메모리·안정성

**판단에서 제외한 Vehicle SDK 값**
- 당시 서비스 미지원: 주행 시간 · 워셔액 · 오일
- 착석: Empty/Occupied 변환 불일치

**정상 정책**
- 낮은 확신도 보류 · 추천 없음 · 사진 없음
- 통과를 위해 선택 기준을 낮추지 않음

## 기록 기준

- 필수 기록: 날짜 · APK 해시 · 소스 커밋 · 환경 · 통과/실패/건너뜀 · 미검증 범위
- 구분 기록: Intent·고정 공급자·부분 재생 시험 ↔ 실제 Gleo 발화·실서비스·전체 여정
