# KakaoMaps-SDK-Sample
  * 문서 다운로드 경로: https://apis.map.kakao.com/android_v2/sample/

## Pleos용 내비게이션 예제

메인 목록에서 두 방식을 비교할 수 있습니다.

| 메뉴 | Activity | 화면 구성 |
| --- | --- | --- |
| Navigation | `NaviTutorialActivity` | 1번 with UI: SDK의 `KNNaviView` 사용 |
| Navigation Custom | `CustomNaviActivity` | 2번: `KNMapView`와 `KNGuidance`로 직접 구성 |

### 1번: SDK 제공 UI

[카카오모빌리티 내비게이션 기본 화면 튜토리얼](https://developers.kakaomobility.com/tutorials/and_01)의
SDK 인증, 경로 탐색, `KNNaviView`, 안내 이벤트 연결을 현재 API에 맞춰 추가했습니다.
기존 KakaoMaps 지도 예제와 같은 앱에 들어 있지만, 길안내에는 별도 길찾기 SDK를 사용합니다.

- 카카오내비 UI SDK: `com.kakaomobility.knsdk:knsdk_ui:1.12.8-hotfix05`
- 차량 위치: `ai.pleos.playground:FusedLocation:1.1.3`
- 빌드: JDK 17, Gradle 8.10.2, AGP 8.8.2, compileSdk 35 / minSdk 28

프로젝트의 Git 제외 파일인 `local.properties`에 네이티브 앱 키를 설정합니다.

```properties
kakao.nativeAppKey=발급받은_네이티브_앱_키
```

카카오 콘솔에 패키지명 `com.kakao.maps.open.android`와 실제 APK 서명의 키 해시를 등록해야 합니다.
앱 키는 지도 예제와 내비게이션 예제가 함께 사용합니다.

### 실행

1. Pleos Connect 에뮬레이터에서 앱을 실행하고 **Navigation**을 엽니다.
2. **인증하고 안내 시작**을 누르고 정확한 위치 및 Pleos 차량 위치 권한을 허용합니다.
3. Pleos GPS를 수신하면 SDK 인증, 경로 탐색, 길안내 화면 표시를 차례로 진행합니다.
4. **안내 종료**로 안내를 멈추고 **목록**으로 돌아갑니다. 화면을 나가면 위치 구독도 해제합니다.

출발지는 Pleos에서 받은 차량 위치입니다. 목적지는 공식 튜토리얼의 KATEC 좌표 `(321497, 532896)`를 사용합니다.
GPS를 못 받거나 인증·경로 요청이 실패하면 화면 위에 원인을 표시합니다.
에뮬레이터의 기본 GPS가 미국 좌표라면 Location 설정에서 국내 좌표로 변경한 뒤 시작하세요.
에뮬레이터에서 좌표를 바꾸면 Pleos 위치 콜백을 통해 이 화면에도 반영됩니다.

### GPS 연결 범위

새 예제는 구글의 `FusedLocationProviderClient`를 호출하지 않습니다.
`PleosNaviLocationBridge`가 Pleos의 위치 콜백을 받아 카카오 SDK의 `setExternalGps`로 전달합니다.
SDK 자체가 참조하는 GMS 클래스 및 기존 지도 샘플의 GMS 의존성은 APK에 포함되어 있습니다.

Pleos `LocationData`에는 속도와 미터 단위 정확도가 없으므로, 예제에서는 연속 좌표·시각으로 속도를 추정하고
카카오 SDK에 전달할 정확도는 고정된 보수값을 사용합니다. `confidence`를 미터 단위 정확도로 변환하지 않습니다.
차량 실사용을 위한 측위 정확도·맵매칭 검증은 별도로 필요합니다.

### 2번: 직접 구성한 UI

**Navigation Custom → 인증하고 안내 시작**을 누릅니다. 같은 앱 키와 Pleos GPS를 사용하며,
출발지는 같은 Pleos 차량 위치이며, 2번 예제의 고정 목적지는 판교역(37.394660, 127.111182)입니다.

`CustomNaviActivity`는 `KNNaviView`나 SDK UI 컴포넌트를 사용하지 않습니다.
기본 SDK의 `KNMapView`를 `KNSDK.bindingMapView`로 초기화하고 경로를 직접 표시합니다.
`KNGuidance.startWithTrip`으로 안내를 시작한 뒤 위치·경로 안내 콜백을 받아 다음 내용을 갱신합니다.

- 다음 회전 코드·방면 이름·현재 도로
- 남은 거리·예상 시간·도착 예정 시각
- 차량 위치 표시, 위치 추적 켜기/끄기, 전체 경로 보기
- 경로 변경 시 지도 갱신, 안내 종료 및 화면 이탈 시 자원 정리

지도 자체는 카카오 SDK가 렌더링하고, 버튼·안내 패널·정보 배치는 앱의 XML과 Java로 구성합니다.
기본 회전 코드를 한글로 표시하며 나머지 코드는 SDK 이름으로 표시하는 최소 예제입니다.
차로·안전 운행·C-ITS 패널과 별도 음성 제어는 추가 구현 대상입니다.

이 비교 앱에는 1번 예제도 있어 두 방식의 공통 기능을 포함한 `knsdk_ui` 의존성을 유지합니다.
두 AAR에는 같은 클래스가 있으므로 `knsdk`와 `knsdk_ui`를 함께 추가하지 않습니다.
2번 예제만 별도 앱으로 분리한다면 with UI 의존성 대신 다음 기본 SDK를 사용합니다.

```groovy
implementation('com.kakaomobility.knsdk:knsdk:1.12.8-hotfix05') {
    exclude group: 'androidx.test.ext', module: 'junit-ktx'
}
```

API 참고: [KNMapView](https://developers.kakaomobility.com/reference/android-ref-kotlin/class-KNMapView.html),
[KNGuidance](https://developers.kakaomobility.com/reference/android-ref-kotlin/class-KNGuidance.html).

## 공통 모듈 사용

`Navigation Custom`은 길동이앱과 같은 `pleos:kakaonavi`의 `KakaoNavigator`와 `pleos:location`의 `PleosLocationClient`를 사용합니다. 인증·경로·안내를 Activity에 복사하지 않습니다. with UI 예제의 `PleosNaviLocationBridge`도 두 모듈의 위치 수신·GPS 변환을 사용합니다. SDK 설치도 공통 설치 함수를 사용합니다.

이 앱은 `knsdk_ui` 하나만 runtime에 제공합니다. 공통 모듈의 `compileOnly` 기본 SDK와 중복 패키징되지 않습니다. 저장소 전체를 체크아웃하고 `pleos/`의 상대 위치를 유지합니다. JDK 17에서 `bash gradlew :app:assembleDebug :app:lintDebug`로 검증합니다.
