# 추천 카드의 사진과 동작은 정차 중 현재 결과에 연결한다

2026-11-10 추가: 아래 사진 공급·이미지 제한 항목은 [ADR 0018](0018-remote-place-photos.md)로 대체했다. 나머지 카드·차량·음성 결정은 유지한다.

2026-11-09. [4단계 플랜](../../gildongi-app/docs/step-4-common-a2ui-renderer-plan.md)의 출력 결정을 기록한다.

- Travel 경유지 제안, Commute 장소 목록, 이동 요약, 저장한 장소 체크리스트를 앱의 등록 A2UI 컴포넌트 하나로 조립한다. 이동 요약에는 확인된 경로와 차량의 유효한 수치만 표시한다. 카드의 텍스트를 먼저 표시하고 A2UI 오류 시 같은 텍스트 카드로 복구한다.
- 앱에서 후보 한 건을 고르는 [3단계](0015-recommendation-agent.md) 계약을 유지한다. 명시 요청에서 얻은 결과와 사용자가 연 요약·체크리스트를 합쳐 최대 네 장을 보관한다. 같은 후보는 한 장만 유지한다. 장소 결과는 조회 시점부터 60초, 요약은 생성부터 15초 동안 유효하며 현재 여정·접수·수집·경로와 신호 유효성을 계속 확인한다.
- 정차에서만 카드와 사진을 조립하고 동작을 받는다. 동작 시 카드 ID와 출력 갱신 번호, 현재 차량과 여정을 다시 확인한다. 저장은 앱 작업의 메모리에 후보 참조와 시각을 최대 20건 보관한다. 후보 선택은 카드에 표시하며 지도 핀·목적지 확정은 5단계에서 연결한다. 구성 변경 때는 활성 경로가 없던 카드만 새 수집 세션의 최신 신호로 다시 검증해 복원한다. 활성 길안내는 기존 화면 수명 정책을 따른다.
- 사진은 권리가 확인된 Wikimedia Commons 자료를 APK에 포함한다. 옛 군산세관·군산근대역사박물관·동국사의 장소명·주소·좌표를 대조하며, APK에서 임의 URL을 실행하지 않는다. 이미지는 항목당 최대 256 KiB, 한 변 최대 960 px, 동시 디코딩 한 건과 메모리 캐시 4 MiB로 제한한다. 카드 교체나 숨김 때 작업 수명을 종료하며, 오류나 사진이 없는 장소는 텍스트 카드로 표시한다. [사진 사용 조건](../../gildongi-app/docs/previous-place-photo-credits.txt)
- 시작 안내·차량 정보·추천 읽기는 한 재생기와 한 포커스 요청을 사용한다. 앱은 사용자 요청 낭독에 `USAGE_ASSISTANCE_ACCESSIBILITY` 및 `CONTENT_TYPE_SPEECH`를 전달하고 일시 포커스를 요청한다. 포커스 거절 때 발화하지 않으며, 상실·새 Gleo Intent·추천 무효화·화면 이탈 때 중지한다. 중단한 발화는 자동 재개하지 않는다. 내장 Kakao 안내 중에는 카드의 읽기 동작을 제공하지 않는다. [Pleos 오디오 포커스 정책](https://document.pleos.ai/en/docs/pleos-only/vehicle-app-developer-guide/audio-focus-development-guide/audio-focus-development)
- Gleo로 요청한 추천의 자동 음성은 정차와 현재 결과가 유지될 때만 허용한다. 안내 중에는 Kakao SDK의 재생 상태를 확인한다. 안내 음성이 이미 재생 중이면 최대 3초 기다리고, 추천을 읽는 동안 안내 음성이 시작되면 추천을 중지한다. 정차 해제나 여정 변경으로 놓친 음성은 다시 정차하거나 화면을 복원해도 반복하지 않는다. [Kakao 안내 재생 콜백](https://developers.kakaomobility.com/en/reference/android-ui-ref-kotlin/interface-KNSoundPlayerDelegate.html)
