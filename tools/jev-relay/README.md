# 에뮬레이터 검증용 Jev 중계

API 키를 APK에 넣지 않고 Jev Choice의 요청·응답을 확인하던 로컬 검토 도구입니다. 2026-11-08에 길동이앱의 직접 STT와 Jev 음성 중계 연결을 제거했으며 현재 앱에서 사용하지 않습니다([ADR 0011](../../docs/adr/0011-gleo-only-voice-entry.md)). 이전 전체 경로 검증은 [에뮬레이터 종료 현상](../../docs/research/pleos-emulator-stt-injection-crash.md)으로 보류했습니다. Python 표준 라이브러리만 사용하며 `127.0.0.1`에만 바인딩합니다. 공용 배포 서버가 아닙니다. 운영 서버는 [3단계 플랜](../../gildongi-app/docs/step-3-recommendation-agent-plan.md)의 공통 추천 서버로, ADR 0001의 Cloudflare Workers 방향에 따라 별도로 구성합니다. 이 도구를 그 서버로 쓰지 않습니다.

키는 서버 환경 변수 `TYPESAFE_API_KEY`, 모델은 `TYPESAFE_MODEL=jev-1.14.0`으로 제공합니다. 파일을 사용한다면 git에서 제외된 `logs/` 아래에 권한 600으로 저장합니다. 소스·BuildConfig·assets·명령 로그에 키를 넣지 않습니다.

```sh
python3 tools/jev-relay/server.py --env-file logs/local-jev.env
```

이 명령은 독립 서버만 실행합니다. 길동이앱에는 중계 URL Gradle 속성·BuildConfig·클라이언트와 loopback HTTP 예외가 없습니다. 아래는 검토용 서버의 계약이며 현재 앱 기능을 뜻하지 않습니다.

- `GET /health`: Jev 모델 조회가 성공하면 `{ "ready": true }`.
- `POST /voice/choice`: `{ "text": "카드를 닫아줘", "availableCommands": ["READ_SUMMARY", "SKIP", "CLOSE_CARD"] }`.
- 응답: `{ "command": "CLOSE_CARD", "confidence": 0.97 }`.

서버는 고정된 허용 목록과 요청의 현재 가능한 명령의 교집합만 Jev에 보냅니다. `UNKNOWN`을 항상 포함하며 confidence 0.6 미만은 `UNKNOWN`으로 반환합니다. 명령 실행은 서버가 하지 않습니다. 제거 전 앱은 `READ_SUMMARY`를 차량 정보 읽기, `SKIP`·`CLOSE_CARD`를 미리보기 카드 조작으로 처리했습니다. 목적지·경로·충전 설정·체크리스트 변경은 구현하지 않습니다. 요청 본문·인증 헤더는 로그에 남기지 않습니다.

공식 계약: [TypeSafe API](https://docs.typesafe.ai/api/system-one), [Choice](https://docs.typesafe.ai/primitives/choice).
