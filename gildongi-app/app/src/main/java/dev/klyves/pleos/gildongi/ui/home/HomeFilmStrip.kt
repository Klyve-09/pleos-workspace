package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** A static divider for the parked layout. Its perforations follow the panel arrangement. */
@Composable
internal fun HomeFilmStrip(vertical: Boolean, modifier: Modifier = Modifier) {
    val colors = PleosTheme.colors
    Canvas(modifier) {
        val length = if (vertical) size.height else size.width
        val stripWidth = 28.dp.toPx()
        val gutter = ((if (vertical) size.width else size.height) - stripWidth) / 2
        val pitch = 23.dp.toPx()
        val frameLength = pitch * 3
        val frameCount = (length / frameLength).toInt()
        if (frameCount == 0) return@Canvas

        val stripLength = frameCount * frameLength
        val start = (length - stripLength) / 2
        fun position(across: Float, along: Float) = if (vertical) {
            Offset(gutter + across, start + along)
        } else {
            Offset(start + along, gutter + across)
        }
        fun dimensions(across: Float, along: Float) = if (vertical) {
            Size(across, along)
        } else {
            Size(along, across)
        }

        drawRoundRect(
            color = colors.surfaceAccent,
            topLeft = position(0f, 0f),
            size = dimensions(stripWidth, stripLength),
            cornerRadius = CornerRadius(5.dp.toPx()),
        )
        val windowInset = 9.dp.toPx()
        val windowGap = 7.dp.toPx()
        repeat(frameCount) { frame ->
            drawRoundRect(
                color = colors.background,
                topLeft = position(windowInset, frame * frameLength + windowGap / 2),
                size = dimensions(stripWidth - windowInset * 2, frameLength - windowGap),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
        val holeInset = 2.dp.toPx()
        val holeWidth = 4.dp.toPx()
        val holeLength = 8.dp.toPx()
        val holeSize = dimensions(holeWidth, holeLength)
        repeat(frameCount * 3) { perforation ->
            val along = (perforation + .5f) * pitch - holeLength / 2
            drawRoundRect(
                color = colors.background,
                topLeft = position(holeInset, along),
                size = holeSize,
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
            drawRoundRect(
                color = colors.background,
                topLeft = position(stripWidth - holeInset - holeWidth, along),
                size = holeSize,
                cornerRadius = CornerRadius(1.dp.toPx()),
            )
        }
    }
}
