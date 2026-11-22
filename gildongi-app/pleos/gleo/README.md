# Pleos Gleo 연동

`dev.klyves.pleos.gleo` · `:pleos:gleo`
**사용:** 길동이앱 · Gleo 샘플
**제공:** Gleo Interface의 Intent 파라미터 해석·Callback 전송. `pleos-sample-gleo-app`에서 검증한 통신 처리 추출

## 책임

`dev.klyves.pleos.gleo.GleoTransport`

| API | 기능 |
|---|---|
| `normalizeAction` | 짧은 함수 이름·대상 패키지를 붙인 Action 이름 정규화 |
| `readParameters` | `ACTION_PARAM` JSON·이중 인코딩 JSON·개별 extras 읽기. 앱이 선언한 키만 반환. JSON 문자열 최대 4096자 |
| `createCallback` | `functionName` · `status` · `message` · `mode` · `data`(JSON 객체 배열 문자열) 직렬화 |
| `sendCallback` | 응답 Broadcast에 호출 앱의 패키지·Callback JSON을 담아 전송. 전송 성공 ≠ Gleo 최종 수락 |

## 빌드·의존성

- 포함: 소비 프로젝트 `settings.gradle.kts`에서 이 디렉터리를 `:pleos:gleo`로 포함 → `implementation(project(":pleos:gleo"))`
- Android library 플러그인 버전: 소비 프로젝트가 결정
- Kotlin 플러그인 의존 없음
- 산출물: 소비 프로젝트의 `build/pleos/gleo/`

## 경계

- 의존 없음: 앱 · 샘플 · Vehicle SDK · 디자인 시스템
- 앱 소유: Schema · Manifest 수신 선언 · 필수 값·타입·길이 검증 · 앱 상태·화면 갱신 · 중복 처리 정책
- 공통 모듈에 두지 않음: 입력된 문장·Callback `message`를 만드는 도메인 로직

## 검증

- 기존 샘플의 `ActionContractTest`: 실제 Activity/BroadcastReceiver · 세 가지 파라미터 전송 형식 · 오류 응답 · Callback 배열 문자열 · 화면 재생성 동작
