# Pleos workspace

현대자동차그룹 차량용 앱 개발 공모전 출품작 저장소이며, 이 저장소가 그대로 심사용 제출 저장소가 됩니다. 개발 환경과 에뮬레이터 스크립트는 `docs/setup.md`를 봅니다.

## 제출 규칙

- `README.md`는 심사위원용입니다. 앱 이름과 한 줄 소개, 실행 방법, 테스트 환경과 필요한 설정, APK 위치를 담습니다.
- release APK는 `apk/팀명_앱이름_release.apk`로 둡니다.
- 서명한 동의서와 팀원 연락처는 `submission/`에만 둡니다. 이 폴더는 git에서 제외되어 push되지 않습니다.
- 릴리스 키스토어는 `~/.local/share/pleos/release/`에 있고, 저장소의 `keystore.properties`(git 제외)가 그 위치와 비밀번호를 가리킵니다.
- `samples/vehicle-sdk`는 공식 샘플 클론이라 수정하지 않고 참고용으로만 씁니다.

## Agent skills

### Issue tracker

Issues live in GitHub Issues at `Klyve-09/pleos-workspace`, managed with the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

The five default labels, each named after its role: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
