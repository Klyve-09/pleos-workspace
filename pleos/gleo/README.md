# Pleos Gleo 연동

Gleo Interface의 Intent 파라미터 해석과 Callback 전송을 공유하는 독립 Android 라이브러리입니다. `pleos-sample-gleo-app`에서 검증한 통신 처리를 추출했습니다. 앱·샘플·Vehicle SDK·디자인 시스템에 의존하지 않습니다.

소비 프로젝트는 `settings.gradle.kts`에서 이 디렉터리를 `:pleos:gleo`로 포함하고 `implementation(project(":pleos:gleo"))`로 사용합니다. Android library 플러그인 버전은 소비 프로젝트가 정합니다. Kotlin 플러그인에 의존하지 않으며 빌드 결과는 소비 프로젝트의 `build/pleos/gleo/`에 분리합니다.

`dev.klyves.pleos.gleo.GleoTransport`가 제공하는 기능은 다음과 같습니다.

- `normalizeAction`: 짧은 함수 이름과 대상 패키지를 붙인 Action 이름을 정규화합니다.
- `readParameters`: `ACTION_PARAM` JSON·이중 인코딩 JSON·개별 extras를 읽고, 앱이 선언한 키만 반환합니다. JSON 문자열은 최대 4096자입니다.
- `createCallback`: `functionName`, `status`, `message`, `mode`, JSON 객체 배열 문자열인 `data`를 직렬화합니다.
- `sendCallback`: 응답 Broadcast에 호출 앱의 패키지와 Callback JSON을 담아 전송합니다. 전송 성공은 Gleo의 최종 수락을 의미하지 않습니다.

Schema, Manifest 수신 선언, 필수 값·타입·길이 검증, 앱 상태와 화면 갱신, 중복 처리 정책은 각 앱이 소유합니다. 입력된 문장과 Callback의 `message`를 만드는 도메인 로직도 공통 모듈에 두지 않습니다.

기존 샘플의 `ActionContractTest`는 실제 Activity/BroadcastReceiver, 세 가지 파라미터 전송 형식, 오류 응답, Callback 배열 문자열과 화면 재생성 동작을 검증합니다.
