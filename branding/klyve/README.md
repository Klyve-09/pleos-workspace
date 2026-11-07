# klyve 팀 로고

산 하나가 가운데에서 갈라진 픽셀 마크입니다. 팀 이름 klyve는 고대 노르드어 kljúfa(쪼개다)에서 온 노르웨이 지명이고, 노르웨이어 동사로는 "기어오르다"라는 뜻입니다.

- 격자: 16×16, 색 2개
- 색은 [Pleos Connect Colors 가이드](https://document.pleos.ai/docs/connect/guide/docs-design/foundations/colors)의 Static Color를 씁니다. 로고는 주간·야간 테마에 따라 바뀌면 안 되기 때문입니다.
  - Static Dark `#131417` (Grayscale Light `basic_900`, 기본 텍스트색)
  - Static Light `#FFFFFF` (Grayscale Light `basic_00`)
  - 두 색의 대비는 18.4:1입니다. 값의 출처는 `pleos/designsystem/docs/design-tokens.md`에 정리되어 있습니다.
- 모든 PNG는 격자를 정수배로 키운 것이라 픽셀 경계가 흐려지지 않습니다.

## 파일

| 용도 | 파일 |
| --- | --- |
| 마크 단독 (투명) | `mark.png`, `export/mark.svg` |
| 앱 아이콘 배지 | `mark-badge.png`, `mark-dark.png`, `export/mark-badge.svg`, `export/mark-dark.svg` |
| 가로형 로고 | `lockup.png`, `lockup-light.png`, `export/lockup.svg`, `export/lockup-light.svg` |
| 세로형 로고 | `stacked.png`, `export/stacked.svg` |
| 파비콘 | `export/favicon.ico` (16·32·48), `mark-16.png`, `mark-32.png`, `mark-dark-32.png` |
| 앱 아이콘 (Adaptive Icon) | `export/adaptive-icon/ic_launcher_foreground-*.png`, `ic_launcher_background-*.png` (432px = 108dp xxxhdpi, 마크는 66dp 안전 영역 안), `preview-*.png` |
| Android 벡터·Adaptive Icon | [`export/android/res/`](export/android/res/), [사용 안내](export/android/README.md) |
| 프로필 이미지 | `export/avatar-{64,128,256,512,1024}.png`, `export/avatar-dark-*.png` |

인쇄나 큰 화면에는 SVG를 씁니다.

## 수정하기

마크 격자와 글자 모양은 `build.py` 안의 `MARK`, `FONT`에 있습니다. 고친 뒤 다음을 실행하면 PNG·SVG·Android 벡터와 `mark.json`, `font.json`이 다시 만들어집니다. Pillow가 필요합니다.

```sh
python3 build.py
```

기존 SVG에서 Android 리소스만 다시 만들 때는 저장소 루트에서 `python3 branding/klyve/build_android.py`를 실행합니다. 이 명령에는 추가 Python 패키지가 필요하지 않습니다.
