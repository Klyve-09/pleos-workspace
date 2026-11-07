package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R

/** An illustrative UI slot, intentionally independent of geographic data and map providers. */
@Composable
internal fun JourneyMapPreview(modifier: Modifier = Modifier) {
    val colors = PleosTheme.colors
    val dark = colors.background.red < .3f
    val land = if (dark) Color(0xFF242D2A) else Color(0xFFEEF2EA)
    val park = if (dark) Color(0xFF303D32) else Color(0xFFE0EAD8)
    val sea = if (dark) Color(0xFF203B48) else Color(0xFFD7EBEF)
    val road = if (dark) Color(0xFF555C57) else Color.White
    val minorRoad = if (dark) Color(0xFF39423D) else Color(0xFFE1E5DD)
    val route = colors.informativeActive
    val description = stringResource(R.string.home_map_description)
    BoxWithConstraints(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(land)
            .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawPath(
                Path().apply {
                    moveTo(w * .84f, 0f)
                    cubicTo(w * .73f, h * .24f, w * .88f, h * .39f, w * .76f, h * .61f)
                    cubicTo(w * .72f, h * .78f, w * .82f, h * .87f, w * .75f, h)
                    lineTo(w, h)
                    lineTo(w, 0f)
                    close()
                },
                sea,
            )
            drawRoundRect(
                park,
                Offset(w * .05f, h * .13f),
                Size(w * .22f, h * .24f),
                CornerRadius(
                    w * .06f,
                ),
            )
            drawRoundRect(
                park,
                Offset(w * .44f, h * .63f),
                Size(w * .22f, h * .24f),
                CornerRadius(
                    w * .05f,
                ),
            )
            drawRoundRect(
                park,
                Offset(w * .48f, -h * .03f),
                Size(w * .2f, h * .26f),
                CornerRadius(
                    w * .06f,
                ),
            )
            for (i in 0..4) {
                val x = w * (.08f + i * .15f)
                drawPath(
                    Path().apply {
                        moveTo(x, 0f)
                        cubicTo(x + w * .15f, h * .3f, x - w * .13f, h * .55f, x + w * .14f, h)
                    },
                    minorRoad,
                    style = Stroke(3.dp.toPx()),
                )
            }
            for (i in 0..3) {
                val y = h * (.12f + i * .24f)
                drawPath(
                    Path().apply {
                        moveTo(0f, y)
                        cubicTo(
                            w * .25f,
                            y + h * .23f,
                            w * .54f,
                            y - h * .21f,
                            w * .8f,
                            y + h * .07f,
                        )
                    },
                    road,
                    style = Stroke(6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            val path = Path().apply {
                moveTo(w * .16f, h * .8f)
                cubicTo(w * .28f, h * .8f, w * .28f, h * .53f, w * .41f, h * .53f)
                cubicTo(w * .52f, h * .53f, w * .55f, h * .62f, w * .62f, h * .39f)
                cubicTo(w * .67f, h * .2f, w * .7f, h * .29f, w * .78f, h * .23f)
            }
            drawPath(path, road, style = Stroke(19.dp.toPx(), cap = StrokeCap.Round))
            drawPath(path, route, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round))
            val origin = Offset(w * .16f, h * .8f)
            drawCircle(route.copy(alpha = .15f), 31.dp.toPx(), origin)
            drawCircle(road, 20.dp.toPx(), origin)
            drawCircle(route, 13.dp.toPx(), origin)
            val destination = Offset(w * .78f, h * .23f)
            drawCircle(road, 19.dp.toPx(), destination)
            drawCircle(colors.onSurface, 13.dp.toPx(), destination)
            drawCircle(road, 5.dp.toPx(), destination)
        }
        Surface(
            modifier = Modifier.align(Alignment.TopStart).padding(18.dp),
            color = colors.surface.copy(alpha = .94f),
            shape = MaterialTheme.shapes.small,
        ) {
            Text(
                stringResource(R.string.home_route_preview),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
        MapPlaceLabel(
            stringResource(R.string.home_map_wonju),
            Modifier.offset(
                x = maxWidth * .1f,
                y =
                maxHeight * .88f,
            ),
        )
        MapPlaceLabel(
            stringResource(R.string.home_map_pyeongchang),
            Modifier.offset(
                x =
                maxWidth * .34f,
                y = maxHeight * .36f,
            ),
        )
        MapPlaceLabel(
            stringResource(R.string.home_map_daegwallyeong),
            Modifier.offset(
                x =
                maxWidth * .56f,
                y = maxHeight * .64f,
            ),
        )
        MapPlaceLabel(
            stringResource(R.string.home_map_gangneung),
            Modifier.offset(
                x =
                maxWidth * .69f,
                y = maxHeight * .08f,
            ),
        )
        Text(
            stringResource(R.string.home_map_sea),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceTertiary,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
        )
        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            color = colors.surface.copy(alpha = .96f),
            shape = MaterialTheme.shapes.small,
        ) {
            Text(
                stringResource(R.string.home_remaining_time),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun MapPlaceLabel(text: String, modifier: Modifier) {
    Text(
        text,
        modifier,
        style = MaterialTheme.typography.labelSmall,
        color = PleosTheme.colors.onSurfaceVariant,
    )
}
