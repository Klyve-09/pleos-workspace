# Pleos SDK 공백과 공모전 응모 자격 사실 확인

조사일: 2026-10-29. 대상은 Vehicle SDK 2.3.2, NaviHelper 3.0.5, 에뮬레이터 v2.1.0, 공모전 사이트 https://appdevchallenge.auto-hmg.io/ 입니다.

2026-10-31 업데이트: 사용자가 제공한 운영사무국 이메일 회신을 응모 자격과 미성년자 제출 서류에 반영했습니다. 우리 팀은 **일반(스타트업 포함) 부문**으로 참가합니다.

결론은 **있음 / 없음 / 불명** 셋 중 하나로 적습니다. 각 결론에는 출처를 붙였습니다.

출처 표기는 아래 약어를 씁니다.

| 약어 | 가리키는 곳 |
|---|---|
| `V/` | Vehicle SDK 2.3.2 소스 jar 안의 `ai/pleos/playground/vehicle/` |
| `DOC` | `https://document.pleos.ai/docs/pleos-only/` |
| `CON` | `https://appdevchallenge.auto-hmg.io/` |
| `MAIL` | 사용자 제공 차량용 앱 개발 공모전 운영사무국 이메일 회신 캡처 (2026-10-31 문서 반영, 회신 날짜는 캡처에 없음) |
| `HTML` | `logs/virtual-console-20261026.html` |
| `CAT` | `logs/vehicle-catalog.json` (한 줄짜리 파일이라 feature id로 표기) |

소스 jar 경로는 `~/.gradle/caches/modules-2/files-2.1/ai.pleos.playground/Vehicle/2.3.2/ba7981c6c1b7355e0f501cf82f3f898259f1ed94/Vehicle-2.3.2-sources.jar` 입니다.

`VHAL`은 에뮬레이터 시스템 이미지의 `vendor.img`에 들어 있는 VHAL JSON 설정입니다. 경로는 `~/Android/Sdk/system-images/android-34/pleos_car_emulator/x86_64/vendor.img` 이고, 바이트 검색으로 확인해 줄번호가 없습니다.

---

## 4. 응모 자격 (가장 중요)

| 질문 | 결론 | 근거 |
|---|---|---|
| 고등학생이 팀원으로 참가할 수 있나 | **있음** (참가 가능) | 운영사무국은 나이·학력에 따른 참가 제한이 없으며, 고등학생이 포함된 팀도 일반 부문으로 참가할 수 있다고 답했습니다(`MAIL`). |
| 팀원 전원이 응모 대상이어야 하나 / 혼합 팀은 어느 부문인가 | **있음** (성인·고등학생 팀은 일반 부문 참가 가능) | 성인과 고등학생으로 구성된 부자 팀의 일반 부문 지원 가능 여부를 문의했고, 운영사무국이 가능하다고 확인했습니다(`MAIL`). 우리 팀은 **일반(스타트업 포함)** 부문으로 참가합니다. 다른 혼합 팀 구성의 부문 분류까지 확인한 회신은 아닙니다. |
| 미성년자 보호자(법정대리인) 동의 | **있음** (2차 본선 진출 및 최종 수상 시) | 1차 접수에는 접수양식(기획서)과 개인정보 수집·이용 동의서를 제출하며, 미성년자라는 이유로 추가 서류를 내지 않습니다. 2차 본선 진출 및 최종 수상(상금 수령) 시에는 법정대리인 동의서와 가족관계증명 서류를 제출합니다. 1차 접수용 개인정보 동의서와 이후 법정대리인 동의서는 구분해 준비해야 합니다(`MAIL`). |
| 대표자 자격 | **불명** (별도 요건 없음) | 약관은 "하나의 출품작에는 팀장 한 명과 팀장이 초대한 팀원이 참여할 수 있습니다", "팀장은 모든 팀원으로부터 … 동의를 받아야 하며"라고만 씁니다(`CON`terms 제8조). 상금은 "대표 신청자에게 일괄 지급되며, 분할 지급되지 않습니다"입니다(`CON`notice/c0a1a000-2026-4923-8000-000000000006). |
| 2차 PT 참석 인원 | **불명** | "2차 PT 심사 기준"은 "추후 안내 예정"입니다(`CON`guide/judging-awards). 확인된 것은 아래 일정과 의무뿐입니다. |
| 현대자동차그룹 임직원 | **있음** (수상 제외) | "현대자동차그룹 임직원은 공모전 참가는 가능하나, 최종 수상(시상 및 상금 수여) 대상에서는 제외됩니다"(`CON`notice/…0006). **아빠가 그룹 계열사 소속이면 수상할 수 없습니다.** |

**2차 PT 일정과 의무**

- 일정은 2026.12.03(목)–12.04(금)이고 오프라인 발표입니다. 장소는 현대자동차 강남대로사옥 1층 UX스튜디오 서울(강남구 강남대로 350)입니다(`CON`notice/c0a1a000-2026-4923-8000-000000000001, `CON`guide/schedule).
- 1차 합격팀(20팀)은 "실제 동작 가능한 앱 시연(에뮬레이터 구동 화면 또는 기기 시연)을 필수적으로 진행"해야 합니다(`CON`notice/…0006).
- 최종 10팀은 "2027년 2월 … 공식 행사 현장에 직접 참여하여 시연 및 공식 시상식에 참석할 의무"가 있습니다(같은 공지). 평일 일정이므로 학교 결석 문제가 생길 수 있습니다.

**기타 일정·조건**

- 접수 기간은 2026.10.21–11.15입니다(`CON`faq).
- 상금은 제세공과금(기타소득세 등)을 원천징수한 뒤 지급합니다(`CON`notice/…0006).

**참가 부문·서류 준비 (2026-10-31 반영)**

- 참가 부문: **일반(스타트업 포함)**으로 확정했습니다.
- 1차 접수: 접수양식(기획서)과 개인정보 수집·이용 동의서를 준비합니다. 미성년자 추가 서류는 없습니다(`MAIL`).
- 2차 본선 진출 및 최종 수상(상금 수령): 법정대리인 동의서와 가족관계증명 서류를 준비합니다(`MAIL`).
- 서명한 동의서와 팀원 연락처, 가족관계증명 서류는 git에서 제외된 `submission/`에만 보관합니다.

**남은 확인**: 2차 PT 참석 인원은 이번 회신에서 다루지 않았습니다. 사무국 appdevchallenge@hyundai-partners.com 에 별도로 확인해야 합니다.

---

## 1. Vehicle SDK 신호 (이전 조사 검증)

**큰 전제**: Pleos 문서는 표준 데이터를 SDK에 중복해서 넣지 않습니다.

- 원문: "표준 우선 정책 … SDK에서는 중복 기능을 제공하지 않습니다"
- 차속·기어·외기 온도·연료 레벨은 AAOS Car API(`CarPropertyManager`)로 읽으라고 안내합니다(`DOC`vehicle-app-planning-guide/pleos-connect-sdk-api).
- FAQ도 차속은 `CarPropertyManager`의 `PERF_VEHICLE_SPEED`로 읽으라고 안내합니다(`DOC`vehicle-app-developer-guide/vehicle-app-faq).

따라서 이전 조사의 "없음"은 **Vehicle SDK 기준으로만** 맞습니다.

| 이전 주장 | 결론 | 근거와 대체 신호 |
|---|---|---|
| 차속 조회 없음 → 기어 D/R로만 추정 | SDK: **없음**. AAOS: **있음** (문서 근거). 에뮬레이터 동작: **불명** | 릴리스 노트에 `VehicleSpeedListener`·`onSpeedUpdated`를 삭제했다고 나옵니다(`DOC`release-note/sdk-261015). VHAL에는 `PERF_VEHICLE_SPEED`(기본 0.0, 10~20Hz)와 `PERF_VEHICLE_SPEED_DISPLAY`가 있습니다. 콘솔은 페달 물리 계산으로 `speed_kph`를 만들어 `PUT /vehicle/controls?speed=`로 보냅니다(`HTML:1139-1156`, `HTML:1186`). 하지만 이 값이 `PERF_VEHICLE_SPEED`로 들어가는지는 확인하지 못했습니다(`CAT`에서는 `BRAKE_PEDAL_STATUS`·`PERF_STEERING_ANGLE`만 연결됨). 필요한 Android 권한(`CAR_SPEED`)도 확인하지 못했습니다. → 에뮬레이터에서 `adb shell cmd car_service get-property-value`로 확인해야 합니다. |
| (기어) | SDK: 숨김 처리되고 deprecated | `Gear`의 메서드는 모두 `@hide`·`@Deprecated`이고 "use the Google GEAR_SELECTION property"라고 적혀 있습니다(`V/api/Gear.kt:34,56,75`). 기어도 AAOS `GEAR_SELECTION`으로 읽는 것이 정석입니다. |
| 파워 상태 (Off/Ready/On/Driving) | SDK: **없음** | `IgnitionState`는 `@hide`이고 다른 곳에서 쓰지 않습니다(`V/constant/control/IgnitionState.kt:8-19`). 콘솔 `power-system-actual`(Off/Ready/On/Driving)은 숨김이고 연결된 property가 없습니다(`CAT`). `Safety`의 power-down 경고는 엔진 이상 경고이지 시동 상태가 아닙니다. |
| 주차 브레이크 | SDK: **사실상 없음**. VHAL: 있음 | 소개 표에는 "Brake / 브레이크 페달, 주차 브레이크 상태 조회"라고 되어 있습니다(`DOC`connect-sdk-pleos/Vehicle/intro). 그러나 실제 `Brake`에는 페달 메서드만 있습니다(`V/api/Brake.kt:42`). 주차 브레이크는 텔테일 `PARKING_BRAKE`/`ELECTRONIC_PARKING_BRAKE`로만 나옵니다(`V/constant/telltale/TelltaleType.kt:7-8`). 텔테일은 런타임에 `PRIVATE_CAR_SAFETY`(signature\|privileged) 권한을 검사합니다(`V/api/implement/SafetyImpl.kt:335`). VHAL에는 `PARKING_BRAKE_ON`이 있습니다. |
| `getCurrentDrivingModeState`의 의미 | **주행 모드** (주행 여부 아님) | `DrivingModeType`은 NORMAL/ECO/SPORT이고 주석은 "Represents the driving mode."입니다(`V/constant/control/DrivingModeType.kt:6-11`, 메서드는 `V/api/DrivingMode.kt:101`). |
| 순간 연비 | **있음** | `getInstantaneousFuelEconomy` (L/100km, `V/api/Fuel.kt:123`, 리스너 `:237`)와 EV용 `getInstantaneousEvEfficiency`(`V/api/EvBattery.kt:214`)가 있습니다. 콘솔에서 바꿀 수 있는 항목은 아닙니다. |
| 그 밖의 주행 관련 신호 | 있음 | 브레이크 페달 Boolean(`V/api/Brake.kt:42`), 누적 주행거리 km(`V/api/Odometer.kt:45`), 현재 세션 주행 시간(분, `:132`)·거리(m, `:284`), 앞바퀴 조향각(`V/api/SteeringWheel.kt:109`), 방향지시등(`V/api/TurnSignal.kt:42`) |
| 주행/정차 판단(UX 제한) | SDK: **없음**. AAOS: **있음** | 문서는 `CarUxRestrictionsManager`와 `onUxRestrictionsChanged()`를 쓰라고 안내합니다(`DOC`vehicle-app-developer-guide/driving-restriction-development-guide). **주행 여부를 판단하는 정식 방법은 이것입니다.** |
| DMS·ADAS 없음, 크루즈만 있음 | SDK 공개 API: **맞음** (크루즈만 있음) | 크루즈 상태 enum(`V/constant/control/CruiseControl.kt:9-14`)과 목표 속도(m/s, `V/api/DrivingMode.kt:73`)가 있습니다. 텔테일에 FCA·LKA·LFA·LCA·ICC·`DRIVER_ATTENTION`·`OVER_SPEED` 같은 ADAS·DMS 항목이 있습니다(`V/constant/telltale/TelltaleType.kt:44-101`). 하지만 PRIVATE 권한이라 일반 앱은 쓸 수 없고, 콘솔에서도 id 0~36만 바꿀 수 있어 재현할 수 없습니다(`CAT` telltales). VHAL에는 `LANE_DEPARTURE_WARNING_STATE`·`FORWARD_COLLISION_WARNING_STATE`·`AUTOMATIC_EMERGENCY_BRAKING_STATE`·`DMS_DISTRACTION_WARNING`이 있습니다. 일반 앱이 읽을 수 있는지는 **불명**입니다. 졸음(drowsiness)은 VHAL에도 없습니다. |
| 비 센서 없음, 와이퍼 스위치만 | **맞음** | SDK, vehicle-data, VHAL 어디에도 비 센서가 없습니다. 와이퍼 스위치(AUTO/MIST/INTERMITTENT/CONTINUOUS 등)는 조회만 되고(`V/api/Wiper.kt:109`), 리스너는 작동 상태(OFF/ON)만 있습니다(`:144`). 콘솔 선택지는 Off/Auto/Low/High입니다. |
| 외기 온도 없음 | SDK: **없음**. AAOS: **있음** (문서 근거) | 문서가 외기 온도를 AAOS 대상으로 명시합니다. VHAL에 `ENV_OUTSIDE_TEMPERATURE`(기본 25.0)가 있습니다. 콘솔에서 바꿀 수 있는지는 불명입니다. |
| HVAC 현재 온도 = 실내 온도인가 | **있음** (실내 온도) | `getHvacTemperatureCurrent`의 주석은 "Gets the current internal temperature of the vehicle in degrees Celsius"입니다(`V/api/HVAC.kt:1030`). `getHvacTemperature`는 설정 온도입니다(`:979`). 콘솔에 `HVAC_TEMPERATURE_CURRENT` 항목이 없어 에뮬레이터에서는 값을 바꿀 수 없을 것으로 보입니다(추정). |
| 톨게이트: 통행료·게이트 정보 없음, ETCS 음량만 | SDK: **맞음** | `Toll`에는 ETCS 안내 음성 볼륨의 get/set/register만 있습니다(`V/api/Toll.kt:28-86`). |
| (콘솔 tollgate-open/failure 버튼) | 영향: **불명** | 버튼(`HTML:237-238`)은 `PUT /vehicle/etcs?scenario=…`만 보냅니다(`HTML:886-891`). 콘솔 상태에는 `current_balance`, `last_transaction.tollgate_name`, `amount_paid` 같은 값이 있습니다(`HTML:391,900-917`). 하지만 `CAT`의 ETCS 항목에는 연결된 property가 없습니다. VHAL에는 AAOS 표준 `ELECTRONIC_TOLL_COLLECTION_CARD_TYPE/STATUS`만 있습니다. 공식 콘솔 가이드에는 Card In/Out과 Entrance/Exit만 나옵니다(`DOC`app-test-guide/virtual-console-guide). 앱이 통행료나 게이트 이벤트를 받을 공식 경로는 **없음**으로 봅니다. 단, 아래 NaviHelper의 `DestinationInfo.tollFare`(경로 통행료, 원)가 대안입니다. |

### 권한 메모

- SDK 권한은 `CAR_*`, `CONTROL_CAR_*`(normal)과 `PRIVATE_CAR_*`(signature\|privileged)입니다(`V/constant/PleosPermission.kt:6-39`).
- "퍼미션은 Pleos App Market과 사전 협의 및 승인된 범위 내에서만 사용할 수 있습니다. 승인되지 않은 퍼미션을 선언하거나 해당 API를 호출하는 경우 앱 심사를 통과할 수 없습니다"(`DOC`connect-sdk-pleos/).

---

## 2. NaviHelper SDK

| 항목 | 결론 | 근거 |
|---|---|---|
| Maven 좌표 | **있음** | 저장소 `https://nexus-playground.pleos.ai/repository/maven-releases/`, 의존성 `ai.pleos.playground:NaviHelper:3.0.5` (`DOC`connect-sdk-pleos/NaviHelper/importing-sdk) |
| 사용 가능 여부 / 신청 | **있음**, 신청 불필요 | "Vehicle State와 NaviHelper SDK가 이 상태에 해당합니다. 이 두 SDK는 신청 없이 바로 사용 가능합니다." (`DOC`create-my-project). 실제 차량에서는 "내비게이션이 탑재된 차량에 한해 전체 호환"입니다(`DOC`vehicle-app-planning-guide/api-compatibility-availability). |
| 권한 | 있음 | `NAVI_ROUTE`(get*Info, requestTrip), `NAVI_ROUTE_SEARCH`(경로 요청·취소·재탐색·경유지·옵션), `NAVI_CUSTOM_MAP`(requestNavigationScreen) (`DOC`…/NaviHelper/declaring-permissions) |
| 목적지 설정·조회 | **있음** | `requestRoute(RouteInfo)`, `requestRouteWithWaypoints`, `cancelRoute`, `requestReRoute`, `changeRouteOption`(RECOMMENDED/SHORT_DISTANCE/SHORT_TIME/FREE/HIGHWAY/COMFORTABLE/SCHOOL_ZONE), `getDestinationInfo`. 조회는 값을 바로 돌려주지 않고 콜백으로 받습니다(`DOC`…/NaviHelper/destinations). |
| 경유지 | **있음** | `addWaypoint`, `removeWaypoint`, `getWaypointInfo`. "경유지는 최대 두 개까지"입니다(`DOC`…/NaviHelper/waypoint-settings). |
| 남은 거리·남은 시간·통행료 | **있음** | `DestinationInfo`·`WaypointInfo`에 `remainDistance`(m), `remainTime`(초), `tollFare`(원)가 있습니다(필드명 변경은 `DOC`release-note/sdk-261015). |
| ETA, 도착 시 예상 SoC | **있음** | `TripInfo(distance, eta, estimatedSocAtDest, energyConsumption, summary)`. `eta`는 "Estimated Time of Arrival (ETA) in seconds", `estimatedSocAtDest`(Int)는 "Estimated remaining battery after route driving (%)"이고, `requestTrip(TripRequest)` → `onTripInfo`로 받습니다(`DOC`connect-sdk-pleos/NaviHelper/navi-helper/ai.pleos.playground.navi.data/trip-info). |
| 기타 조회 | 있음 | `getRouteStateInfo`, `getTBTInfo`, `getCurrentLocationInfo`, `getBookmarkInfo`, `getRecentDestinationInfo`, `getChargerOperatorInfo`, `requestNavigationScreen` |
| 리스너 | **있음** | `NaviHelperEventListener`가 다음을 제공합니다(`DOC`…/NaviHelper/event-listeners). <br>• 경로: onRouteStarted, onRoutingCompleted, onReRouteEnded, onRouteCancelled, onRouteOptionChanged, onRouteStateInfo <br>• 목적지: onDestinationChanged/Info/Arrived <br>• 경유지: onWayPointInfo/Arrived, onWaypointChanged <br>• 주행 정보: onTripInfo, onDrivingInfo, onTBTInfo, onCurrentLocationInfo <br>• 안전 정보: onCurrentRoadSpeedLimit(매초), onCameraAlert, onCautionPointInfo <br>• 상태: onNavigationStatus(INACTIVE/INITIALIZING/FREE_DRIVE/ROUTE_DRIVE) <br>• 기타: onBookmarkInfo, onChargerOperatorInfo, onError |
| 에뮬레이터 v2.1.0 경로 주행 시뮬레이션 | **불명** (문서상 근거 없음) | Virtual Console 가이드의 7개 도메인(Vehicle, Motion, ADAS, Convenience, Safety, Energy, Climate)에 내비·GPS·위치 항목이 없습니다. 에뮬레이터 릴리스 노트에도 관련 내용이 없습니다(`DOC`app-test-guide/virtual-console-guide, `DOC`release-note/emulator-261015). 에뮬레이터에 내비 앱이 탑재되어 NaviHelper가 연결되는지는 직접 실행해서 확인해야 합니다. |
| 로컬 자료 | 없음 | gradle 캐시에 있는 Pleos 아티팩트는 `Vehicle 2.3.2`, `vehicle-aidl 1.1.1`, `vehicle-data 1.1.11` 세 개뿐입니다. |

---

## 3. TTS, STT, FusedLocation, Vehicle Control 공개 상태

| 항목 | 결론 | 근거 |
|---|---|---|
| Playground 상태 | **준비 중 ("Not Available Yet")** | "준비 중 상태: API 제공 준비 중인 상태로 신청 버튼이 나타나지 않습니다. Comming Soon 배지가 표시됩니다. FusedLocation, TextToSpeech, SpeechToText, Vehicle Control SDK가 이 상태에 해당합니다." (`DOC`create-my-project). 포털 번역 데이터에서 `status_prepare_badge_label`의 영어 값이 "Not Available Yet", 한국어 값이 "준비 중"입니다(https://pleos.ai/playground). |
| 같은 문서 안의 모순 | 있음 | TTS·STT(v3.3.1) 문서는 Maven 좌표를 정상 게시하고 "ON_DEVICE … 앱 등록이 필요하지 않습니다"라고 씁니다. SDK 릴리스 노트(2026-10)도 TTS, STT, FusedLocation 1.1.3을 정식 버전으로 나열합니다. 실제로 받아서 에뮬레이터에서 동작하는지는 **불명**입니다. |
| 신청 절차 | 있음 (단, 지금은 신청 불가) | Workspace > My Project에서 프로젝트를 만들고 SDK 메뉴에서 신청합니다. 상태는 검토 중 → 사용 가능/반려로 바뀝니다. 서버 모드 TTS/STT는 클라이언트 ID·시크릿으로 `registerApp()`을 호출해야 합니다. 준비 중 상태는 "신청할 수 없으므로 신청 필요 상태로 변경된 후 진행하시기 바랍니다"입니다(`DOC`create-my-project). |
| 공모전 FAQ | 상태를 따로 명시하지 않음 | "Vehicle SDK, NaviHelper SDK, TextToSpeech SDK, SpeechToText SDK, FusedLocation SDK입니다. 각 SDK의 현재 제공 상태와 사용 조건은 SDK 문서 페이지에서 확인해 주세요." (`CON`faq). 심사 기준: "Pleos Playground에서 제공하는 SDK·API를 앱의 핵심 기능과 사용 경험에 적절히 활용했는가" (`CON`guide/judging-awards). |
| 표준 Android TTS / LocationManager 대체 | 금지 조항 **없음**, 허용 명시도 **없음** → **불명** | 관련 원문은 두 가지입니다. "표준 우선 정책: 동일하거나 유사한 기능의 API가 AAOS 표준에 이미 존재하는 경우, 해당 표준 API 사용을 권장하며"(`DOC`vehicle-app-planning-guide/pleos-connect-sdk-api). FusedLocation 문서는 "Android의 ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION … 위치 접근 정책은 이 SDK 문서에서 별도로 보장하지 않습니다"라고 씁니다(`DOC`connect-sdk-pleos/FusedLocation/declaring-permissions). 앱 리뷰 가이드라인에는 위치정보를 쓰는 앱은 "서비스 이용 약관과 개인정보처리 방침을 함께 제출해야" 한다는 조항만 있습니다(`DOC`distribute/app-review-guide/). 에뮬레이터에 표준 TTS 엔진이 설치되어 있는지는 확인하지 않았습니다. |

---

## 5. 주행 중 화면 사용 제한

**앱 리뷰 가이드라인 「운전자 주의 분산 요소 최소화 설계」**
출처: `DOC`distribute/app-review-guide/review-driver-distraction-elements

- Pleos Connect UI Design Guide를 반드시 사전에 확인해야 합니다. 심사에서 추가 위험 요소가 있다고 판단되면 등록이 거부될 수 있습니다.
- 미디어 앱은 "동영상, 게임, 브라우저 기능을 갖는 앱"으로 정의됩니다. 미디어 앱에는 아래 규칙이 적용됩니다.
  - "모든 미디어 앱은 정차 중에만 사용 가능합니다", "운전이 시작되면 앱의 UI를 숨깁니다"
  - 운전 중에는 '일시 중지'를 해제할 수 없습니다.
  - 헤드업 알림을 게시할 수 없고, 운전과 관련 없는 알림도 쓸 수 없습니다.

**설계 원칙 「주행 안전을 고려한 설계」**
출처: `DOC`vehicle-app-planning-guide/driver-distraction-guideline

- "앱은 CarUxRestrictions를 기준으로 주행 중 제한 상태를 확인하고, 제한 대상 기능의 UI와 동작을 적절히 축소하거나 비활성화해야 합니다." 주행 규제 상태에서는 영상 재생을 시작하거나 재개하지 않습니다.
- 동영상·애니메이션을 최소화하고, 큰 터치 영역과 높은 대비를 씁니다.
- 텍스트 입력을 최소화하고 음성·프리셋을 우선합니다.
- 게임, 인터넷 서핑, 피트니스처럼 주의를 분산시키는 활동을 유도하지 않습니다.

**정차·주행 판단 기준**
출처: `DOC`vehicle-app-planning-guide/driving-restiction-policy

- 판단은 "차량의 속도·기어·브레이크 등 하드웨어 신호와 지역별 안전 규정에 따라 적용"됩니다. 앱은 직접 판정하지 말고 `CarUxRestrictions`를 따르면 됩니다.
- 상태는 Parking·Idling·Driving 셋입니다.
- DO(Distraction Optimization)를 선언하지 않은 앱은 Parking에서만 사용할 수 있고 Drive에서는 사용할 수 없습니다.
- 한국은 표에 명시되어 있지 않아 '그외 지역'에 해당한다고 추정합니다. 그외 지역에서 Driving 중 허용 여부는 다음과 같습니다.

| 기능 | Driving 중 |
|---|---|
| 키보드, 다이얼패드, 검색 | 허용 |
| 미디어 앱 로그인·설정·검색 | 허용 |
| 내비 검색 | 허용 |
| 디지털키·도어·시트·차량 설정 | 제한 |
| 동영상 시청 | 제한 |
| QR 로그인 | 제한 |
| 매뉴얼(대용량 텍스트) | 제한 |

참고로 북미는 검색만 음성으로 허용하고 나머지는 모두 제한합니다. 유럽은 미디어 앱 로그인·설정·검색까지 제한합니다.

- 해제 조건은 InfoLINK 전용 페이지에만 나옵니다(`DOC`infolink-emulator/driving-restiction-policy). Pleos Connect 페이지에는 구체 조건이 없습니다.
  - 원문: "시동(IGN1) 또는 엔진(구동 준비)이 꺼져 있을 때 주행 규제가 해제됩니다. 주행 속도가 5 km/h 이하일 때 다음 조건 중 하나라도 충족하면 해제됩니다. 기어가 P / Parking Brake가 ON / Auto Hold가 활성"
- 스크롤 제한: **불명**. 스크롤 자체를 다룬 규정은 없습니다. 대용량 텍스트는 `UX_RESTRICTIONS_LIMIT_CONTENT`·`LIMIT_STRING_LENGTH`로 제한합니다.

---

## 남은 확인 (에뮬레이터 실행 필요)

1. 콘솔에서 페달로 속도를 올린 뒤 `adb shell cmd car_service get-property-value`로 `PERF_VEHICLE_SPEED`, `GEAR_SELECTION`, `ENV_OUTSIDE_TEMPERATURE`, `PARKING_BRAKE_ON`이 바뀌는지 확인합니다. 같은 상태에서 `CarUxRestrictions`가 바뀌는지도 봅니다.
2. `adb shell pm list permissions -f`로 `CAR_SPEED` 등 AAOS 권한의 보호 수준을 확인합니다.
3. ETCS 시나리오 버튼을 누르기 전후로 `ELECTRONIC_TOLL_COLLECTION_*` 값을 비교합니다.
4. 에뮬레이터에서 NaviHelper `initialize()`가 연결되는지, `onNavigationStatus`가 무엇을 주는지 확인합니다.
5. 표준 TTS 엔진이 있는지 `adb shell cmd package query-services -a android.intent.action.TTS_SERVICE`로 확인합니다.
