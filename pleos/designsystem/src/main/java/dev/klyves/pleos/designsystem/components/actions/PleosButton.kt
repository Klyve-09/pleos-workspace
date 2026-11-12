package dev.klyves.pleos.designsystem.components.actions

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** Basic = guide Primary; Filled = guide Secondary. */
enum class PleosButtonStyle { Basic, Filled }

@Composable
fun PleosButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PleosButtonStyle = PleosButtonStyle.Basic,
    size: PleosControlSize = PleosControlSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingDescription: String = "불러오는 중",
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    PleosButton(
        onClick = onClick, modifier = modifier, style = style, size = size,
        enabled = enabled, loading = loading, loadingDescription = loadingDescription,
        leadingIcon = leadingIcon, trailingIcon = trailingIcon,
    ) {
        Text(text, style = if (size == PleosControlSize.Small) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium)
    }
}

/** Content slot for composed labels and icons; shares the same size and interaction contract. */
@Composable
fun PleosButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PleosButtonStyle = PleosButtonStyle.Basic,
    size: PleosControlSize = PleosControlSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingDescription: String = "불러오는 중",
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = PleosTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val active = enabled && !loading
    val background = when {
        !enabled -> if (style == PleosButtonStyle.Filled) colors.buttonFilledDisabled else colors.buttonBasicDisabled
        style == PleosButtonStyle.Filled -> if (pressed) colors.buttonFilledPressed else colors.primary
        pressed -> colors.buttonBasicPressed
        else -> colors.buttonBasic
    }
    val foreground = when {
        !enabled -> colors.onSurfaceDisabled
        style == PleosButtonStyle.Filled -> colors.onPrimary
        else -> colors.onNeutral
    }
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = size.minimumHeight).semantics {
            if (loading) stateDescription = loadingDescription
        },
        enabled = active,
        interactionSource = source,
        shape = RoundedCornerShape(size.cornerRadius),
        elevation = null,
        contentPadding = PaddingValues(horizontal = size.padding, vertical = 14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = background,
            contentColor = foreground,
            // Loading keeps its enabled palette; disabled uses the guide's state-specific tokens.
            disabledContainerColor = background,
            disabledContentColor = foreground,
        ),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (loading) CircularProgressIndicator(Modifier.size(28.dp), color = foreground, strokeWidth = 3.dp)
            else leadingIcon?.invoke()
            content()
            trailingIcon?.invoke()
        }
    }
}
