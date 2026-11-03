# Pleos workspace

현대자동차그룹 차량용 앱 개발 공모전 출품작 저장소이며, 이 저장소가 그대로 심사용 제출 저장소가 됩니다. 개발 환경과 에뮬레이터 스크립트는 `docs/setup.md`를 봅니다.

## 가는중 개발 방향 (`ganeunjung/`)

1. **개발 기반 완료**: 기존 프로토타입·환경 설정·기술 검토를 바탕으로 진행
2. **앱 방향**: 출근, 여행, 데이트, 등하교처럼 이동 상황에 맞는 내용을 추천하는 차량용 맞춤 추천 앱. `sample/`에서 검토한 기술·디자인·UI·기능을 선별해 코드로 옮겨 Pleos API와 조합 (빌드로 참조하지 않음)
3. **개발 방식**: 기능을 단계별로 추가하고, `./ganeunjung/gradlew -p ganeunjung :app:assembleDebug :app:lintDebug`와 에뮬레이터 실행으로 검증
4. **구조 원칙**: 기능 추가·변경·제거에 유연하도록 책임과 의존 관계를 분리
5. **기획 상태**: 1차 범위는 여행 중과 출근 중 두 이동 상황이며, 다른 상황과 세부 기능은 개발하면서 구체화

## 제출 규칙

- `README.md`는 심사위원용입니다. 앱 이름과 한 줄 소개, 실행 방법, 테스트 환경과 필요한 설정, APK 위치를 담습니다.
- 지금은 debug APK로만 빌드합니다. 경로는 `ganeunjung/app/build/outputs/apk/debug/app-debug.apk`입니다.
- release APK는 키스토어와 팀명이 정해진 뒤 `apk/팀명_앱이름_release.apk`로 둡니다.
- 서명한 동의서와 팀원 연락처는 `submission/`에만 둡니다. 이 폴더는 git에서 제외되어 push되지 않습니다.

## Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
