# klyve Android 벡터

`res/` 안의 폴더를 사용할 Android 앱의 `app/src/main/res/`로 복사합니다. SVG를 별도로 가져올 필요 없이 `R.drawable` 또는 `R.mipmap`으로 바로 사용할 수 있습니다.

## 로고

| 리소스 (`res/drawable/`) | 모양 | 기본 크기 |
| --- | --- | --- |
| `ic_klyve_mark.xml` | 투명 배경, 짙은 마크 | 48×48dp |
| `ic_klyve_mark_light.xml` | 투명 배경, 흰 마크 | 48×48dp |
| `ic_klyve_mark_badge.xml` | 흰 배지, 짙은 마크 | 48×48dp |
| `ic_klyve_mark_dark.xml` | 짙은 배지, 흰 마크 | 48×48dp |
| `ic_klyve_lockup.xml` | 투명 배경, 짙은 가로형 로고 | 174×48dp |
| `ic_klyve_lockup_light.xml` | 투명 배경, 흰 가로형 로고 | 174×48dp |
| `ic_klyve_stacked.xml` | 투명 배경, 짙은 세로형 로고 | 126×84dp |
| `ic_klyve_stacked_light.xml` | 투명 배경, 흰 세로형 로고 | 126×84dp |
| `ic_klyve_splash.xml` | 짙은 배지, 흰 마크와 시스템 스플래시용 여백 | 288×288dp |

마크·글자·배지의 픽셀 격자를 그대로 유지한 VectorDrawable입니다. 글자는 경로로 들어 있어 외부 폰트가 필요하지 않습니다. 색은 Static Dark `#131417`와 Static Light `#FFFFFF`로 고정됩니다. 사용할 배경에 맞춰 리소스를 선택하세요.

`ic_klyve_splash`는 마크를 중앙 안전 영역 안에 배치한 시작 화면용 벡터입니다. `klyve`라는 그룹의 `scaleX`·`scaleY`를 애니메이션 대상으로 사용할 수 있습니다.

Compose에서는 `Image`로 표시하면 원래 색을 유지합니다.

```kotlin
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

Image(
    painter = painterResource(R.drawable.ic_klyve_lockup),
    contentDescription = "klyve 팀 로고",
    modifier = Modifier.size(width = 174.dp, height = 48.dp),
)
```

Material `Icon`으로 표시할 때는 `tint = Color.Unspecified`를 지정합니다. XML 레이아웃에서는 `android:src="@drawable/ic_klyve_mark"`로 사용하고 별도 tint를 적용하지 않습니다.

벡터이므로 확대할 수 있습니다. 픽셀 스타일을 선명하게 보이려면 원래 격자(마크 16×16, 가로형 58×16, 세로형 42×28)의 비율을 유지하고, 격자 한 칸이 화면의 정수 픽셀에 맞도록 크기와 위치를 잡습니다. Android에서는 SVG의 `crispEdges` 설정을 지원하지 않아 소수 픽셀에 걸친 경계는 부드럽게 표시될 수 있습니다.

## 런처 아이콘

Android 8.0(API 26) 이상에서 쓰는 Adaptive Icon 두 종류를 제공합니다. `res/drawable/`, `res/mipmap-anydpi-v26/`, `res/values/`를 함께 복사합니다.

| 아이콘 | 배경 / 마크 |
| --- | --- |
| `@mipmap/ic_klyve_launcher` | 흰색 / 짙은색 |
| `@mipmap/ic_klyve_launcher_dark` | 짙은색 / 흰색 |

전경은 108×108dp 캔버스 가운데 64×64dp에 마크를 배치합니다. 기존 Adaptive Icon PNG와 크기·위치가 같으며, 배경색은 `values/klyve_colors.xml`에 있습니다. 원형 등 아이콘 마스크는 런처가 적용합니다.

런처 아이콘으로 적용하려면 `AndroidManifest.xml`의 `<application>`에 다음 속성을 지정합니다. 다크 배경을 선택할 때는 두 값을 모두 `@mipmap/ic_klyve_launcher_dark`로 바꿉니다. 선택한 색은 주간·야간 테마에 따라 자동으로 바뀌지 않습니다.

```xml
android:icon="@mipmap/ic_klyve_launcher"
android:roundIcon="@mipmap/ic_klyve_launcher"
```

## 재생성

저장소 루트에서 실행합니다. 기존 SVG를 읽으며 Python 표준 라이브러리만 사용합니다.

```sh
python3 branding/klyve/build_android.py
```

로고 자체를 수정할 때는 `branding/klyve/build.py`의 격자를 수정하고 `python3 branding/klyve/build.py`를 실행합니다. PNG·SVG·Android 리소스를 함께 갱신하며 Pillow가 필요합니다.
