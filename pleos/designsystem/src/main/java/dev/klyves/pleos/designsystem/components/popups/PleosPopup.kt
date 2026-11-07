package dev.klyves.pleos.designsystem.components.popups

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** SVG size annotations interpreted as dp; constrained to the current app window. */
enum class PleosPopupSize(val maximumWidth: Dp) { Medium(760.dp), Large(1200.dp) }

enum class PleosPopupButtonAlignment { Auto, Horizontal, Vertical }

/**
 * Guide-based System Popup: title, scrollable service content and persistent actions.
 * Owns exactly one Dialog window. Callers switch body content instead of nesting popups.
 */
@Composable
fun PleosPopup(
    title: String,
    onDismissRequest: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    secondaryText: String? = null,
    onSecondary: () -> Unit = onDismissRequest,
    size: PleosPopupSize = PleosPopupSize.Medium,
    buttonAlignment: PleosPopupButtonAlignment = PleosPopupButtonAlignment.Auto,
    bodyModifier: Modifier = Modifier,
    bodyScrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = PleosTheme.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(PleosSpacing.panel),
            contentAlignment = Alignment.Center,
        ) {
            val maximumHeight = maxHeight
            val stackButtons = buttonAlignment == PleosPopupButtonAlignment.Vertical ||
                (buttonAlignment == PleosPopupButtonAlignment.Auto && maxWidth < 600.dp)
            Surface(
                modifier = modifier.widthIn(max = size.maximumWidth).fillMaxWidth()
                    .heightIn(max = maximumHeight).semantics { paneTitle = title },
                shape = MaterialTheme.shapes.large,
                color = colors.backgroundPopup,
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = 12.dp,
            ) {
                Column(
                    modifier = Modifier.padding(PleosSpacing.panel),
                    verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
                ) {
                    Text(
                        title,
                        style = PleosTextStyles.section,
                        modifier = Modifier.semantics { heading() },
                    )
                    Column(
                        modifier = bodyModifier.weight(1f, fill = false).fillMaxWidth()
                            .verticalScroll(bodyScrollState),
                        verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph),
                    ) {
                        description?.let {
                            Text(
                                it,
                                style = PleosTextStyles.supporting,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        content()
                    }
                    if (stackButtons && secondaryText != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) {
                            PleosButton(
                                confirmText,
                                onConfirm,
                                Modifier.fillMaxWidth(),
                                style = PleosButtonStyle.Filled,
                            )
                            PleosButton(secondaryText, onSecondary, Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(PleosSpacing.heading)) {
                            if (secondaryText != null) {
                                PleosButton(secondaryText, onSecondary, Modifier.weight(1f))
                            }
                            PleosButton(
                                confirmText,
                                onConfirm,
                                Modifier.weight(1f),
                                style = PleosButtonStyle.Filled,
                            )
                        }
                    }
                }
            }
        }
    }
}
