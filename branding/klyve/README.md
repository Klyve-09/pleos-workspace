# klyve 팀 로고

산 하나가 가운데에서 갈라진 픽셀 마크입니다. 팀 이름 klyve는 고대 노르드어 kljúfa(쪼개다)에서 온 노르웨이 지명이고, 노르웨이어 동사로는 "기어오르다"라는 뜻입니다.

- 격자: 16×16, 색 2개 (`#233B36` 짙은 녹색, `#F2F0E5` 아이보리)
- 모든 PNG는 격자를 정수배로 키운 것이라 픽셀 경계가 흐려지지 않습니다.

## 파일

| 용도 | 파일 |
| --- | --- |
| 마크 단독 (투명) | `mark.png`, `export/mark.svg` |
| 앱 아이콘 배지 | `mark-badge.png`, `mark-dark.png`, `export/mark-badge.svg`, `export/mark-dark.svg` |
| 가로형 로고 | `lockup.png`, `lockup-light.png`, `export/lockup.svg`, `export/lockup-light.svg` |
| 세로형 로고 | `stacked.png`, `export/stacked.svg` |
| 파비콘 | `export/favicon.ico` (16·32·48), `mark-16.png`, `mark-32.png`, `mark-dark-32.png` |
| 프로필 이미지 | `export/avatar-{64,128,256,512,1024}.png`, `export/avatar-dark-*.png` |

인쇄나 큰 화면에는 SVG를 씁니다.

## 수정하기

마크 격자와 글자 모양은 `build.py` 안의 `MARK`, `FONT`에 있습니다. 고친 뒤 다음을 실행하면 모든 파일과 `mark.json`, `font.json`이 다시 만들어집니다. Pillow가 필요합니다.

```sh
python3 build.py
```
