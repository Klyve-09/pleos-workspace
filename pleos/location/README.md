# Pleos 차량 위치 공통 모듈

`dev.klyves.pleos.location` / `:pleos:location`. 길동이앱, FusedLocation 샘플, Kakao 내비게이션 샘플이 같은 소스를 사용합니다. FusedLocation SDK 1.1.3을 `api`로 제공합니다.

`PleosLocationClient`는 지원 확인, 초기화, 마지막 위치 조회, 연속 구독, 근접 영역 이벤트와 해제를 담당합니다. 호출과 소비자 콜백은 메인 스레드에서 처리합니다. SDK 콜백은 세대 번호로 구분해 해제 이전의 결과를 무시합니다. 화면 소유자가 `startUpdates()`, `getLastKnownLocation()`을 호출하고 화면 이탈 시 `release()`합니다. 재진입은 새 SDK 객체로 다시 초기화합니다.

앱이 `pleos.car.permission.FUSED_LOCATION`의 런타임 권한을 요청합니다. 미지원·권한 부족·대기·유효 위치·오래된 위치·오류를 `LocationState`로 구분합니다. `LocationFix`는 WGS84 좌표와 원본 타임스탬프를 검사합니다. 15초보다 오래된 캐시를 새로 받아도 최신 위치로 취급하지 않습니다. 신뢰도는 원본 값이며 미터 단위 정확도로 변환하지 않습니다.

FusedLocation 샘플의 모의 GPS 주입·시험 버튼은 샘플에 남습니다. 이 모듈은 지도, 추천, 디자인 시스템이나 모의 위치 권한에 의존하지 않습니다.

각 소비 프로젝트의 `settings.gradle(.kts)`에서 공통 디렉터리를 포함하고 Pleos Maven 저장소를 선언합니다. 빌드 산출물은 소비 프로젝트의 `build/pleos/location/`에 분리합니다. 단위 테스트는 메인 프로젝트에서 `:pleos:location:testDebugUnitTest`로 실행합니다.
