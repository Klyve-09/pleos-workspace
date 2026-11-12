# 장소 사진은 공급자가 반환한 실제 URL로 조회한다

2026-11-10. [사진 URL 연동 플랜](../../gildongi-app/docs/step-4-place-photo-url-plan.md)을 구현하며 ADR 0016의 내장 사진 공급·이미지 제한 항목을 대체한다. 카드 유효 시간·차량 제한·선택·음성 정책은 유지한다.

## 공급원과 장소 연결

- Kakao 내장형 SDK `1.12.8-hotfix05`에 `imageUrl` 필드가 있지만 실제 주변 검색의 식당·주차장·편의점 각 10건에서 모두 비어 있었다. SDK 필드를 장소 사진 공급원으로 간주하지 않는다.
- TourAPI에서 조회한 추천 장소는 해당 콘텐츠의 대표 이미지를 사용한다. Kakao 장소만 있는 경우 `KorService2/searchKeyword2`에서 이름·도로명과 건물 번호·좌표 100m 이내가 함께 일치하는 콘텐츠 한 곳을 찾는다. 쓸 수 있는 대표 이미지가 없으면 같은 콘텐츠 ID의 `detailImage2`를 한 번 조회한다. 조회 응답의 `Type1`·`Type3`만 허용한다. `Type3`는 자르기·사진 위 그래픽·색상 변경 없이 원본 비율로 표시한다.
- TourAPI 키가 없거나 유효한 사진을 찾지 못하면 한국어 위키백과의 장소 문서와 Commons를 조회한다. 공백·문장부호·옛/구·본관 표기와 장소 주소의 시·군·구 별칭을 정규화한 제목이 일치하고 문서의 지구 좌표가 100m 이내인 후보 한 곳의 대표 파일만 사용한다. 좌표 누락·복수 일치·사진 파일 누락은 사진 없음으로 처리한다. 주소가 없는 이 공급원은 제목과 좌표가 엄격하게 맞는 범위만 지원한다.
- Commons `imageinfo`가 반환한 실제 이미지 URL·파일 출처·저작자·라이선스를 사용한다. 현재 지원 라이선스는 CC BY 4.0·CC BY-SA 4.0·CC0다. 파일 출처와 이용 조건 링크를 카드에 함께 표시한다.
- 사진 목록·장소별 파일명·예시 이미지 URL을 앱에 넣지 않는다. 기존 세 장의 JPEG는 APK에서 제거하고 과거 출처는 [기록](../../gildongi-app/docs/previous-place-photo-credits.txt)으로 보관한다. 사진이 없거나 실패하면 텍스트 카드로 표시하며 사진 유무로 장소 추천 순위를 바꾸지 않는다.

100m는 이름·주소 일치와 함께 적용하는 보수적인 초기 한도이며 모든 사진 공급원의 좌표 품질을 보장하지 않는다. 장소명·주소가 달라 연결되지 않는 결과를 임의로 보정하지 않는다. 사진 공급자의 ID는 Kakao 장소 ID나 목적지 좌표를 대신하지 않는다.

## 책임과 수명

[ADR 0019](0019-visible-app-package-boundaries.md)의 패키지 정리 후 `data/photo`가 공급원 조회·매칭·권리 정보·통신을 소유한다. `ui/recommendation`은 현재 카드의 사진 조회·참조 수명을, `ui/cards`는 출처 표시를 소유하고 Coil `AsyncImage`가 이미지 요청·디코딩·표시·취소·메모리 캐시를 담당한다. 추천·경로 평가·Jev를 사진 때문에 다시 실행하지 않으며 공통 Pleos 모듈은 변경하지 않는다.

A2UI에는 현재 카드의 사진 키만 전달하고 실제 참조는 앱의 CompositionLocal로 연결한다. 사진 준비 전에도 텍스트를 표시하며, A2UI 오류 시 같은 Compose 카드와 사진 계약을 사용한다. 카드 ID·여정/접수/수집/경로 세션·장소가 달라지면 사진 상태를 새로 만들고 이전 요청을 취소한다. 카드·지도 핀 전환, 만료, 주행·신호 대기·UX 제한, 화면 이탈·재생성에서 이전 비트맵을 새 카드에 표시하지 않는다. 사진 완료는 동작 갱신 번호·추천 만료·TTS·길안내를 변경하지 않는다.

## 통신과 리소스

- TourAPI 조회 최대 두 번·3초, 필요 시 Wikimedia 조회 최대 두 번·3초다. 둘을 순서대로 사용하면 메타데이터 조회의 최대 대기는 6초이며 텍스트 추천 완료를 기다리게 하지 않는다. 이미지 다운로드는 별도로 전체 5초 이내다. 자동 재시도·대기 카드 미리 받기는 없다.
- 메타데이터 응답은 64 KiB, 이미지 본문은 2 MiB를 실제 읽은 바이트로 제한한다. 이미지의 원본 한 변 최대 4096 px·1600만 픽셀, 표시 비트맵 한 변 최대 960 px, 동시 이미지 요청/디코딩 한 건, 비트맵 메모리 캐시 4 MiB다. 디스크 캐시와 사진 영구 저장은 사용하지 않는다.
- Coil `coil-compose:3.6.3`과 `AsyncImage`를 사용한다. 실제 URL을 ImageRequest의 data로 전달하고 Coil의 Fetcher 확장 지점에 기존 OkHttp 기반의 호스트·전송 크기 제한을 적용한다. 헤더의 크기만 검사한 뒤 비트맵 디코딩·스케일링·메모리 캐시는 Coil에 맡긴다. 응답은 작업 스레드에서 읽고 취소를 실제 HTTP Call에 전달한다. 별도 수동 LruCache·Bitmap 디코딩/스케일링 경로는 두지 않는다.
- 메타데이터는 `apis.data.go.kr`, `ko.wikipedia.org`, `commons.wikimedia.org`, 이미지는 `tong.visitkorea.or.kr`, `upload.wikimedia.org`, `thumb.wikimedia.org`의 HTTPS만 허용한다. TourAPI 인증 요청은 리다이렉트를 따르지 않는다. TourAPI가 `tong.visitkorea.or.kr`의 HTTP 이미지 URL을 반환하면 같은 파일을 HTTPS로 요청한다. JPEG·PNG·WebP를 디코딩하며 TourAPI 실응답에서 확인한 `image/jpg`도 JPEG 유형으로 허용한다.
- `TOUR_API_KEY`는 Git 제외 `gildongi-app/local.properties`에서 설정 도구로 앱 비백업 저장소의 `recommendation.properties`에 전달한다. debug에서만 읽으며 APK·BuildConfig·assets·로그에는 넣지 않는다. 모델 인증 헤더와 공급자 키를 이미지 호스트로 전달하지 않는다.

## 근거와 검증

실제 공급원·에뮬레이터 검증과 남은 범위는 [검증 기록](../../gildongi-app/docs/verification.md)에 남긴다. API 필드 존재·고정 응답 시험·실제 다운로드·실제 추천 흐름을 구분한다.

- [TourAPI 공식 서비스·Swagger](https://www.data.go.kr/data/15101578/openapi.do), [공공누리 이용 조건](https://www.kogl.or.kr/info/license.do)
- [MediaWiki PageImages](https://www.mediawiki.org/wiki/Extension:PageImages#API), [Commons API](https://commons.wikimedia.org/wiki/Commons:API/MediaWiki), [Commons 재사용 조건](https://commons.wikimedia.org/wiki/Commons:Reusing_content_outside_Wikimedia)
- [ADR 0016: 이전 사진·카드 정책](0016-parked-recommendation-output.md), [ADR 0017: 지도·목적지](0017-recommendation-map-and-destination.md)

- [Coil Compose AsyncImage](https://coil-kt.github.io/coil/compose/), [Coil 확장](https://coil-kt.github.io/coil/extending_image_pipeline/)
