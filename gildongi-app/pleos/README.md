# Pleos 공통 모듈

`gildongi-app/pleos/` · Gradle 프로젝트 `:pleos` (모듈 묶음)
**기준:** Pleos 디자인 규칙·SDK 연동 등 여러 앱이 재사용하는 코드. 하위 폴더마다 독립 Android 라이브러리 모듈
**사용:** 길동이앱 · 샘플 (필요한 모듈만)

- 패키지·Android namespace: `dev.klyves.pleos.<모듈명>`
- 현재 모듈 7개

| 모듈 | 역할 | 사용 프로젝트 |
|---|---|---|
| [designsystem](designsystem/README.md) | 공통 테마·폰트·화면용 글자·간격·Compose 컴포넌트 | 길동이앱 · Pleos Compose 디자인 샘플 |
| [a2ui](a2ui/README.md) | AndroidX alpha02·v0.9.1 렌더링 수명, Pleos 컴포넌트 카탈로그·바인딩·이벤트 | 길동이앱 · Pleos Compose 디자인 샘플 |
| [gleo](gleo/README.md) | Gleo Intent 파라미터·Action 정규화·Callback 전송 | 길동이앱 · Gleo 샘플 |
| [vehicle](vehicle/README.md) | Vehicle 연결·잔량, AAOS 속도·기어·주행 가능 거리·UX 제한 수신 | 길동이앱 · 두 Vehicle 샘플 |
| [tts](tts/README.md) | 한국어 ON_DEVICE 음성 출력·중지·수명 | 길동이앱 · TTS 샘플 |
| [location](location/README.md) | Pleos 위치·마지막 위치·근접 이벤트·수명 | 길동이앱 · FusedLocation·Kakao 샘플 |
| [kakaonavi](kakaonavi/README.md) | Kakao 지도·경로·안내·외부 GPS 변환 | 길동이앱 · Kakao 샘플 |

## 의존 관계

- 방향: 앱·샘플 → 공통 모듈. 공통 모듈 → 앱·샘플 코드 참조 금지
- 공통 디자인: `designsystem`에서 수정, 길동이앱에서 검증. 앱·샘플에 복사본 금지
- A2UI 어댑터: `a2ui`에서 디자인 시스템 사용. 앱의 추천 카드 조립·이벤트 처리는 앱 소유([ADR 0010](../../docs/adr.md#adr-0010))
- 위치 수신: `location` 소유. Kakao 지도·안내: `kakaonavi` 소유
- 디자인 시스템: Vehicle SDK·A2UI 의존 금지
- 길동이앱 고유 기능(여행 중·출근 중 추천 등): `gildongi-app/app/`

## 빌드

- 길동이앱: `gildongi-app/`을 Gradle 루트로 사용
- 샘플: 필요한 공통 모듈을 각자의 Gradle 프로젝트에 포함
- 구조 선택 배경: [ADR 0006](../../docs/adr.md#adr-0006)
