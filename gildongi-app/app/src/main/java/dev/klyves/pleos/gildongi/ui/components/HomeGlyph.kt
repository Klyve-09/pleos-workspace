package dev.klyves.pleos.gildongi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

internal enum class HomeGlyphType { Bookmark, Next, Battery, Location }

/** Small code-native glyphs for preview controls; no SDK or external icon dependency. */
@Composable
internal fun HomeGlyph(
    type: HomeGlyphType,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * .075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (type) {
            HomeGlyphType.Bookmark -> {
                val path = Path().apply {
                    moveTo(w * .25f, h * .15f)
                    lineTo(w * .75f, h * .15f)
                    lineTo(w * .75f, h * .88f)
                    lineTo(w * .5f, h * .69f)
                    lineTo(w * .25f, h * .88f)
                    close()
                }
                drawPath(path, color, style = stroke)
            }
            HomeGlyphType.Next -> {
                drawLine(
                    color,
                    Offset(w * .17f, h * .5f),
                    Offset(w * .82f, h * .5f),
                    stroke.width,
                    StrokeCap.Round,
                )
                drawPath(
                    Path().apply {
                        moveTo(w * .55f, h * .23f)
                        lineTo(w * .82f, h * .5f)
                        lineTo(w * .55f, h * .77f)
                    },
                    color,
                    style = stroke,
                )
            }
            HomeGlyphType.Battery -> {
                drawRoundRect(
                    color,
                    Offset(w * .1f, h * .27f),
                    Size(w * .72f, h * .48f),
                    CornerRadius(
                        w * .05f,
                    ),
                    style = stroke,
                )
                drawRoundRect(
                    color,
                    Offset(w * .86f, h * .4f),
                    Size(w * .08f, h * .2f),
                    CornerRadius(
                        w * .02f,
                    ),
                )
                drawRoundRect(
                    color,
                    Offset(w * .2f, h * .37f),
                    Size(w * .38f, h * .28f),
                    CornerRadius(
                        w * .02f,
                    ),
                )
            }
            HomeGlyphType.Location -> {
                drawCircle(
                    color,
                    radius = w * .27f,
                    center = Offset(w * .5f, h * .36f),
                    style = stroke,
                )
                drawCircle(color, radius = w * .07f, center = Offset(w * .5f, h * .36f))
                drawPath(
                    Path().apply {
                        moveTo(w * .26f, h * .5f)
                        lineTo(w * .5f, h * .88f)
                        lineTo(w * .74f, h * .5f)
                    },
                    color,
                    style = stroke,
                )
            }
        }
    }
}
