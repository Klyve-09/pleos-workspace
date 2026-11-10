# 추천 장소 사진 URL 연동 수정 플랜

2026-11-09 계획 작성. 2026-11-10 실제 URL 조회·로더·A2UI 카드 연결을 구현했다. 확정한 공급원·제한·수명은 [ADR 0018](../../docs/adr/0018-remote-place-photos.md), 실제 통과 범위와 남은 검증은 [검증 기록](verification.md)을 따른다.

## 목표와 구현 판단

검증된 추천 장소에 연결된 사진 URL을 확보해 우측 카드에 비동기로 표시한다. 텍스트·지도·TTS는 사진 조회를 기다리지 않는다. 사진이 없거나 장소·이용 조건이 불명확하면 텍스트 카드를 유지한다.

이 문서는 [4단계 공통 출력](step-4-common-a2ui-renderer-plan.md)의 사진 공급·로딩 범위를 보완한다. [3단계](step-3-recommendation-agent-plan.md)의 장소 검증·Jev 선택과 [5단계](step-5-recommendation-map-integration-plan.md)의 카드·핀 선택·목적지 확인 계약을 유지한다. 사진 유무는 추천 순위나 지도·길안내 허용 조건이 아니다.

## 착수 검토와 실제 공급원 결정

| 확인 항목 | 결과와 적용 |
|---|---|
| Kakao Local REST | 사진 URL이 없는 응답과 내장형 SDK의 결과를 구분한다. `place_url`은 상세 페이지이며 이미지 주소로 사용하지 않는다 |
| Kakao 내장형 SDK | `1.12.8-hotfix05`의 `KNPoiAroundData`에 `getImageUrl()`과 `image_url` 파싱이 있음. 키워드 `KNSearchPOI`·상세 `KNPoiDetailInfo`에는 해당 getter가 없음 |
| 실제 SDK 조회 | 군산 식당·편의점, 안양 주차장 각 10건의 이미지 URL이 모두 비어 있었음. SDK 필드만으로 사진 공급이 가능하다고 완료 처리하지 않음 |
| TourAPI | 사용자 설정 후 실제 키워드 조회와 사진 URL·권리 유형을 확인. 군산근대역사박물관의 이름·주소·좌표와 이미지 다운로드를 검증해 우선 공급원으로 연결 |
| Wikimedia | 키가 없는 경우도 지원하도록 도입. 옛 군산세관의 한국어 문서·좌표·대표 파일과 Commons 저작자·라이선스·실제 이미지 URL을 확인 |
| 기존 사진 | 군산 세 곳의 내장 목록과 JPEG를 제거. 과거 출처는 [이전 사진 기록](previous-place-photo-credits.txt)으로 보존 |

SDK URL 우선·TourAPI 보완이라는 초기 순서는 실측 결과에 따라 **TourAPI 우선·Wikimedia 보완**으로 바꿨다. 공급자 결과의 실제 URL만 사용하며 장소별 이미지 URL을 코드에 고정하지 않는다. 모든 카페·식당·주차장의 사진을 보장하지 않는다.

## 공급원별 매칭과 이용 조건

| 공급원 | 조회와 일치 조건 | 사진 조건 |
|---|---|---|
| TourAPI | TourAPI 추천 후보의 콘텐츠 ID를 사용. Kakao 장소만 있으면 `searchKeyword2`에서 이름·도로명과 건물 번호·좌표 100m 이내가 함께 맞는 콘텐츠를 찾음. 필요한 경우 같은 ID의 `detailImage2` 최대 한 번 | 공공누리 Type1·Type3와 허용된 이미지 호스트의 HTTPS를 사용. Type3는 원본 비율을 유지하고 자르기와 사진 위 그래픽을 적용하지 않음 |
| Wikimedia | 한국어 위키백과 `coordinates`·`pageimages`로 이름·좌표 100m 이내가 일치하는 문서 한 곳. 대표 파일의 Commons `imageinfo` 조회 | API가 반환한 실제 썸네일/원본 URL, 저작자·출처·CC BY 4.0·CC BY-SA 4.0·CC0 조건을 확인 |

공백·문장부호, 이름 앞의 옛/구, 끝의 본관 표기를 정규화한다. 검증된 장소 주소에서 얻은 시·군·구 이름만 접두사와 괄호 지역명 별칭으로 인정하고 지점명은 보존한다. TourAPI 주소는 도로명과 건물 번호를 대조하며, 도로명 주소가 없으면 정규화한 전체 주소를 대조한다. 문서 제목만 같은 다른 지역·좌표 없는 문서·복수 일치는 거절한다. 100m는 이름·주소 검증과 함께 사용하는 초기 한도이며 좌표만으로 동일 장소를 확정하지 않는다.

다른 공급원의 ID를 Kakao 장소 ID로 사용하거나 사진의 좌표로 지도·목적지를 보정하지 않는다. 공급자 ID가 없는 추천 카드도 사진을 별도로 확인할 수 있지만 지도·길안내 동작이 새로 활성화되지는 않는다.

TourAPI의 정확한 응답 필드(`contentid`, `title`, `addr1`, `mapx/mapy`, `firstimage`, `cpyrhtDivCd`, `originimgurl`)는 공공데이터포털의 공식 Swagger와 실응답으로 확인했다. 공공누리·Commons 이용 조건 링크와 공급원·저작자를 카드에 표시한다. 일반 이미지 검색·상세 페이지 스크래핑·모델이 생성한 URL·Google Places 사진은 공급원으로 넣지 않는다.

## 데이터와 책임

| 구성 | 구현 책임 |
|---|---|
| `recommendation/photos/PlacePhotoProvider.kt` | 공급원 선택, 실제 사진 참조 반환, Wikimedia 문서·파일 매칭 |
| `recommendation/photos/TourPlacePhotos.kt` | TourAPI 콘텐츠의 사진 선택과 장소 매칭·권리 유형 확인 |
| `recommendation/tour/TourApi.kt` | TourAPI 조회와 런타임 키 사용 |
| `recommendation/RecommendationHttp.kt` | 허용 호스트·HTTPS·리다이렉트·응답 크기·실제 Call 취소. 기존 OkHttp 사용 |
| `recommendation/photos/RecommendationImages.kt` | Coil 3.6.3 ImageLoader·Fetcher·요청 크기·메모리 캐시·디스크 캐시 끄기 |
| `ui/cards/RecommendationPhotos.kt` | Coil `AsyncImage`·원본 비율 표시·출처 링크. 내장 사진 enum과 직접 디코딩·캐시 제거 |
| `ui/cards/GildongiResultSurface.kt` | 카드 ID·세션·장소에 묶인 사진 조회와 현재성, A2UI 사진 키와 앱의 사진 참조 연결 |
| `tools/RecommendationConfig.java` | 기존 모델 설정과 함께 `TOUR_API_KEY`를 앱 비백업 저장소에 전달 |

`PlacePhoto`는 앱의 장소 키·공급원·사진 ID·실제 URL·출처·저작자·라이선스와 링크를 가진다. A2UI에는 사진 키만 넣고 Bitmap·URL·인증 정보를 JSON에 넣지 않는다. 앱의 CompositionLocal에서 현재 키와 일치하는 참조만 찾으며 A2UI 오류 시 같은 Compose 사진 표현을 사용한다.

사진은 선택된 장소의 텍스트 카드가 준비된 뒤 별도로 조회한다. 이미지 요청·디코딩·표시·취소·메모리 캐시는 Coil `AsyncImage`가 담당하며 `RecommendationImages`의 Coil Fetcher가 허용 호스트·전송/원본 크기 제한을 적용한다. 사진 때문에 POI·경로 평가·Jev를 다시 실행하거나 공통 `pleos/a2ui`·디자인 시스템에 추천·네트워크 의존성을 추가하지 않는다.

## 키 설정

Git 제외 `gildongi-app/local.properties`에 공공데이터포털의 디코딩 키를 `TOUR_API_KEY`로 설정한다. debug APK 설치 후 대상 사용자의 앱 전용 비백업 저장소에 전달한다.

```sh
source scripts/env.sh
java gildongi-app/tools/RecommendationConfig.java 10 gildongi-app/local.properties
```

키는 APK·BuildConfig·assets·로그에 포함하지 않는다. 사진 조회에서 TourAPI 키를 쓸 수 없으면 Wikimedia 조회 또는 텍스트 카드로 이어진다. 공급자 키와 모델 인증 헤더를 이미지 호스트로 전달하지 않는다.

## 수명과 리소스

사진 조회는 현재 카드가 표시되는 정차 수명에 연결한다. 카드·핀 전환·만료·새 이동 상황·경로 변경·수집 종료·화면 이탈·재생성·차량 제한 때 취소한다. 카드 ID·여정/접수/수집/경로 세션·장소가 바뀌면 처음부터 빈 사진 상태로 시작해 이전 비트맵이 남지 않게 한다. 매 GPS 틱·저장 표시 갱신만으로 재요청하지 않는다.

| 항목 | 구현 예산 |
|---|---|
| 메타데이터 | TourAPI 최대 두 번·3초, 필요 시 Wikimedia 최대 두 번·3초. 순차 보완 시 최대 6초, 각 응답 64 KiB |
| 이미지 | 현재 카드 한 장, 동시 한 요청·한 디코딩. 다운로드는 리다이렉트 포함 전체 5초·실제 본문 2 MiB 이내 |
| 디코딩 | 원본 한 변 최대 4096 px·1600만 픽셀, 축소 후 한 변 최대 960 px |
| 캐시 | 비트맵 메모리 4 MiB. 디스크 캐시·사진 영구 저장·대기 카드 미리 받기 없음 |
| 재시도·실패 | 자동 재시도 없음. 오류·미매칭·권리 미확인·한도 초과는 사진만 생략 |

HTTPS와 공급원별 호스트를 리다이렉트마다 검사한다. Content-Length에 의존하지 않고 실제 읽은 바이트를 제한한다. 작업 스레드에서 응답을 읽고 취소를 실제 HTTP Call에 연결한다. JPEG·PNG·WebP를 지원하며 TourAPI의 실제 `image/jpg` 응답도 처리한다.

사진 완료는 추천 유효 시간·동작 갱신 번호·TTS·카메라·길안내를 바꾸지 않는다. 기존 추천의 실행 상한과 P95는 사진 완료를 기다리도록 확장하지 않는다.

## 검증과 완료 기준

| 시험 | 확인 대상 |
|---|---|
| 공급원 실측 | SDK 카테고리별 실제 URL 제공률, TourAPI 실제 매칭·다운로드·권리 유형, Commons 실제 메타데이터·다운로드 |
| 잘못된 연결 | 동명 다른 지역·주소 불일치·좌표 누락·복수 일치·미지원 라이선스·비허용 URL 거절 |
| 통신 경계 | 길이 미상 과대 스트림·HTTP/다른 호스트 리다이렉트·요청 취소·느림·키 없음/쿼터 오류 |
| 카드 | 텍스트 우선, 실제 원격 사진과 출처, A2UI, 카드 전환 뒤 이전 사진 제거, 로딩 중 이탈 취소 |
| 실제 추천 | Kakao·경로 평가·Jev 결과와 사진, 저장·다음·Activity 재생성·P/0 → D/0 → P/0 → D/40, 카페 읽어주기 |
| 회귀·성능 | 지도 선택·목적지·활성 안내 유지, 반복 전후 메모리·CPU·사진/텍스트 표시 지연. [5단계 통합 검증](step-5-recommendation-map-integration-plan.md#5단계-구현-후-통합-검증)과 함께 측정 |

고정 응답·실제 공급원 다운로드·실제 추천 흐름을 구분해 결과를 `verification.md`에 기록한다. 내장 사진이나 정적 필드 확인만으로 원격 기능 완료를 표시하지 않는다. 전화·실제 Gleo·전체 창/글자 크기·장시간 반복 등 기존 미검증 범위는 별도로 유지한다.

```sh
source scripts/env.sh
./gildongi-app/gradlew -p gildongi-app :app:assembleDebug :app:lintDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :spotlessCheck
adb -s emulator-5554 shell am instrument --user current -w -r -e livePhotos true -e class dev.klyves.pleos.gildongi.recommendation.photos.PlacePhotoTest,dev.klyves.pleos.gildongi.RemotePhotoCardTest,dev.klyves.pleos.gildongi.PlacePhotoProviderIntegrationTest dev.klyves.pleos.gildongi.test/androidx.test.runner.AndroidJUnitRunner
```

실제 추천 시험은 [3단계 입력 준비](step-3-recommendation-agent-plan.md)와 [환경 안내](../../docs/setup.md)에 따라 차량·GPS·모델 키를 별도로 준비하고 입력을 복원한다.
