# Kakao 길안내 공통 모듈

`dev.klyves.pleos.kakaonavi` / `:pleos:kakaonavi`. 길동이앱 Home과 Kakao 샘플의 Navigation Custom이 같은 `KakaoNavigator`를 사용합니다.

## 책임과 사용

- `KakaoNavigator`: SDK 설치·인증, KNMapView 바인딩, 명시적으로 선택한 WGS84 목적지의 경로 탐색, KNGuidance 이벤트, 남은 거리·시간, 현재 위치 추적·전체 경로·종료.
- `MapMotion`: 위치 시각을 기준으로 화면 표시만 1,200ms 완충하고, `Choreographer`의 같은 프레임 위치·방향으로 차량 아이콘과 추적 카메라를 갱신합니다. 별도 SDK 애니메이션을 매초 재시작하지 않습니다. 중복 시각·역순·짧은 동일 좌표 반복은 이동 구간에 넣지 않고, 실제 정차의 마지막 관측 시각은 재출발 때 보존합니다. 첫 위치·3초 초과 공백·비연속 좌표는 즉시 반영하며 마지막 관측 위치를 넘어 예측하지 않습니다. 지도 교체·안내 전환·화면 이탈 때 프레임 콜백을 해제하고 시스템 애니메이션 해제 설정을 따릅니다. 위치·차량 신호·남은 거리/시간에는 이 표시 지연을 적용하지 않습니다.
- `PleosGpsAdapter`: Pleos 위치를 `setExternalGps`로 전달합니다. 위치 구독은 소유하지 않으며 `pleos/location`에서 받은 유효한 위치를 소비합니다.
- Extended Controls에서 1Hz 이동 좌표 사이에 같은 좌표가 다시 들어오는 경우, 750ms 미만의 정확히 같은 좌표는 Kakao GPS 입력에서 건너뜁니다. 짧은 반복이 GPS 속도 0과 다음 구간의 과도한 좌표 기반 속도 추정으로 바뀌는 것을 방지합니다. 1초 간격의 실제 정차 위치 갱신은 유지합니다.
- `NavigationState`: 지도 준비·경로 요청·안내·오류를 구분하는 불변 스냅샷입니다. 거리·시간이 없는 경우 -1이며 0이나 예시 값으로 대체하지 않습니다.
- 앱은 메인 스레드에서 `start()`, `attachMap(view, night)`, `updateLocation(fix)`, `navigate(destination)`를 호출합니다. 화면 이탈 시 `stop()`, 네이티브 뷰 해제 시 `detachMap(view)`와 뷰 수명 정리를 수행합니다.
- `navigate()`는 진행 중인 안내를 먼저 종료한 뒤 새 경로를 요청합니다. 장소 미리보기나 후보 평가에 쓰지 않고, 사용자가 확정한 목적지에만 씁니다.
- 호스트가 `setMarkers()`로 WGS84 마커와 선택 ID를 전달하면 모듈이 자체 마커만 갱신합니다. 탭 콜백에는 마커 ID와 지도 세대가 포함됩니다. `showMarker()`는 현재 위치와 핀을 화면에 맞춥니다.
- `navigate(destination, allowed)`는 경로 결과 적용과 SDK 안내 시작 콜백에서 허용 여부를 다시 확인합니다. 호스트는 상태 변경 때 `recheckPendingRoute()`로 미완료 요청을 즉시 무효화할 수 있습니다. 계약은 [ADR 0017](../../docs/adr/README.md#adr-0017)을 따릅니다.

공통 모듈은 위치 권한 창, 목적지 선택 UI, 이동 상황 해석, 추천이나 차량 상태 정책을 소유하지 않습니다. 지도 표시와 경로 수치는 같은 Kakao 엔진에서 가져오며 NaviHelper 경로와 합치지 않습니다. 카카오 샘플의 with UI 비교 화면은 별도 SDK UI 어댑터를 유지하고 위치·GPS 변환은 공통 모듈을 사용합니다.

길동이앱의 에뮬레이터 기준은 GPX → Android Emulator GPS → `pleos/location` → `PleosGpsAdapter` → Kakao 내장형 지도·안내입니다. NaviHelper나 기본 내비 앱의 GPS 파이프라인을 경유하지 않습니다. [ADR 0012](../../docs/adr/README.md#adr-0012)와 [GPX 재생 안내](../../testdata/routes/ilsan-gunsan/README.md)를 봅니다.

## SDK 의존성

이 모듈은 `knsdk:1.12.8-hotfix05`를 `compileOnly`로 참조합니다. 실행 앱은 다음 중 **하나만** 제공합니다.

- 길동이앱: `com.kakaomobility.knsdk:knsdk:1.12.8-hotfix05`
- with UI 비교 예제를 포함하는 Kakao 샘플: `com.kakaomobility.knsdk:knsdk_ui:1.12.8-hotfix05`

두 AAR에는 같은 클래스가 있으므로 함께 넣지 않습니다. KMLocation의 전이 시험 의존성 `androidx.test.ext:junit-ktx`는 제외합니다. 소비 프로젝트의 저장소에 `https://devrepo.kakaomobility.com/repository/kakao-mobility-android-knsdk-public/`와 Pleos Maven을 추가합니다. 산출물은 소비 프로젝트의 `build/pleos/kakaonavi/`에 분리합니다.

## 실행 조건

호스트가 Git 제외 `local.properties`의 `kakao.nativeAppKey`를 읽어 생성자에 전달합니다. 키 값은 저장소에 쓰지 않습니다. 클라이언트용 네이티브 앱 키는 최종 APK에 포함되며, 서버 비밀키와 다릅니다. Kakao에 앱 패키지와 APK 서명의 키 해시를 등록해야 합니다. 정확한 Android 위치와 Pleos 위치 권한을 허용하고 국내 GPS 좌표를 사용합니다.

위치에 속도·미터 정확도 필드가 없어 좌표 간 속도 추정과 명시적인 데모 정확도(수평 30m, 수직 10m, 방향 45도)를 사용합니다. 실제 차량의 측위·맵매칭 정확도는 추가 검증 대상입니다. 지도 SDK의 별도 음성·차로·안전 운행·C-ITS UI는 제공하지 않습니다. arm64 Pleos 에뮬레이터 실행 결과와 범위는 길동이앱 검증 기록을 참고합니다.
