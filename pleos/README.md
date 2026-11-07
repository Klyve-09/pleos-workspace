# Pleos 공통 모듈

Pleos 디자인 규칙과 SDK 연동처럼 여러 앱에서 재사용할 코드를 관리합니다. 각 하위 폴더는 독립 Android 라이브러리 모듈이며, 길동이앱과 샘플이 필요한 모듈을 함께 사용합니다. `pleos/` 자체는 앱이나 별도 Gradle 빌드가 아닙니다.

공통 모듈의 패키지·Android namespace는 `dev.klyves.pleos.<모듈명>`을 사용합니다. 현재 모듈은 아래 여덟 개입니다.

| 모듈 | 역할 | 사용하는 프로젝트 |
| --- | --- | --- |
| [designsystem](designsystem/README.md) | 공통 테마·폰트·화면용 글자·간격·Compose 컴포넌트 | 길동이앱, Pleos Compose 디자인 샘플 |
| [a2ui](a2ui/README.md) | AndroidX alpha02·v0.9.1 렌더링 수명, Pleos 컴포넌트 카탈로그·바인딩·이벤트 | 길동이앱, Pleos Compose 디자인 샘플 |
| [gleo](gleo/README.md) | Gleo Intent 파라미터·Action 정규화·Callback 전송 | 길동이앱, Gleo 샘플 |
| [vehicle](vehicle/README.md) | Vehicle 연결·잔량, AAOS 속도·기어·주행 가능 거리·UX 제한 수신 | 길동이앱, 두 Vehicle 샘플 |
| [tts](tts/README.md) | 한국어 ON_DEVICE 음성 출력·중지·수명 | 길동이앱, TTS 샘플 |
| [stt](stt/README.md) | 한국어 ON_DEVICE 마이크 인식·최종 결과·수명 | STT 샘플(길동이앱은 미사용, ADR 0011) |
| [location](location/README.md) | Pleos 위치·마지막 위치·근접 이벤트·수명 | 길동이앱, FusedLocation·Kakao 샘플 |
| [kakaonavi](kakaonavi/README.md) | Kakao 지도·경로·안내·외부 GPS 변환 | 길동이앱, Kakao 샘플 |

## 의존 관계

- 앱과 샘플은 공통 모듈을 참조합니다. 공통 모듈은 앱·샘플 코드를 참조하지 않습니다.
- 공통 디자인은 `designsystem`에서 수정하고, 디자인 샘플에서 시연·검증합니다. 앱이나 샘플에 복사본을 두지 않습니다.
- A2UI 어댑터는 `a2ui`에서 디자인 시스템을 사용합니다. 앱의 추천 카드 조립과 이벤트 처리는 앱에 둡니다([ADR 0010](../docs/adr/0010-pleos-a2ui-rendering.md)).
- 위치 수신은 `location`, Kakao 지도·안내는 `kakaonavi`가 소유합니다. 디자인 시스템은 Vehicle SDK와 A2UI에 의존하지 않습니다.
- 여행 중·출근 중 추천처럼 길동이앱 고유의 기능은 `gildongi-app/`에서 관리합니다.

두 앱은 저장소 전체를 체크아웃한 상태에서 각자의 Gradle 프로젝트로 빌드합니다. 구조를 선택한 배경은 [ADR-0006](../docs/adr/0006-shared-pleos-modules.md)을 봅니다.
