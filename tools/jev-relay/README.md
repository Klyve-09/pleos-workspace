# 에뮬레이터 검증용 Jev 중계

API 키를 APK에 넣지 않고 Jev Choice의 요청·응답을 확인하는 로컬 도구입니다. 직접 STT → Jev → 앱 동작의 전체 검증은 [에뮬레이터 종료 현상](../../docs/research/pleos-emulator-stt-injection-crash.md)으로 보류했습니다. Python 표준 라이브러리만 사용하며 `127.0.0.1`에만 바인딩합니다. 공용 배포 서버가 아닙니다. 운영 중계 서버는 ADR 0001의 Cloudflare Workers 배포와 인증 설정을 별도로 구성해야 합니다.

키는 서버 환경 변수 `TYPESAFE_API_KEY`, 모델은 `TYPESAFE_MODEL=jev-1.14.0`으로 제공합니다. 파일을 사용한다면 git에서 제외된 `logs/` 아래에 권한 600으로 저장합니다. 소스·BuildConfig·assets·명령 로그에 키를 넣지 않습니다.

```sh
python3 tools/jev-relay/server.py --env-file logs/local-jev.env
# 별도 터미널, 저장소 루트에서
source scripts/env.sh
adb -s emulator-5554 reverse tcp:8787 tcp:8787
./gildongi-app/gradlew -p gildongi-app \
  -Pgildongi.jevRelayUrl=http://127.0.0.1:8787 :app:assembleDebug :app:lintDebug
adb -s emulator-5554 install -r gildongi-app/app/build/outputs/apk/debug/app-debug.apk
```

기본 APK는 중계 URL이 비어 있어 앱 내부 음성 명령을 실행하지 않습니다. debug만 위 URL을 설정할 수 있습니다. release의 URL은 비어 있으며 HTTP 예외도 없습니다. debug HTTP 예외는 `127.0.0.1`에만 적용합니다. 중계 서버를 종료하거나 네트워크가 끊기면 음성 명령을 비활성화하고, 화면의 읽기·선택 칩은 계속 사용할 수 있습니다.

- `GET /health`: Jev 모델 조회가 성공하면 `{ "ready": true }`.
- `POST /voice/choice`: `{ "text": "카드를 닫아줘", "availableCommands": ["READ_SUMMARY", "SKIP", "CLOSE_CARD"] }`.
- 응답: `{ "command": "CLOSE_CARD", "confidence": 0.97 }`.

서버는 고정된 허용 목록과 앱이 전달한 현재 가능한 명령의 교집합만 Jev에 보냅니다. `UNKNOWN`을 항상 포함하며 confidence 0.6 미만은 실행하지 않습니다. `READ_SUMMARY`는 현재 실제 차량 데이터 읽기, `SKIP`·`CLOSE_CARD`는 현재 미리보기 카드에 적용됩니다. Gleo가 전달한 이동 상황에 실제 추천이 아직 없으면 차량 정보 읽기만 후보가 됩니다. 목적지·경로·충전 설정·체크리스트 변경은 구현하지 않습니다. 요청 본문·인증 헤더는 로그에 남기지 않습니다.

공식 계약: [TypeSafe API](https://docs.typesafe.ai/api/system-one), [Choice](https://docs.typesafe.ai/primitives/choice).
