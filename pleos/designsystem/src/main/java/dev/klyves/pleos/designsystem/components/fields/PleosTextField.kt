package dev.klyves.pleos.designsystem.components.fields

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.theme.PleosTheme

/** Material3 text input adapted to the shared palette and type. */
@Composable
fun PleosTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val colors = PleosTheme.colors
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        modifier = modifier.heightIn(min = 80.dp),
        enabled = enabled, isError = isError, singleLine = singleLine,
        keyboardOptions = keyboardOptions, visualTransformation = visualTransformation,
        textStyle = MaterialTheme.typography.bodyMedium,
        shape = RoundedCornerShape(24.dp),
        supportingText = supportingText?.let { { Text(it, style = MaterialTheme.typography.labelSmall) } },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.onSurface, unfocusedTextColor = colors.onSurface,
            focusedBorderColor = colors.onSurface, unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            cursorColor = colors.onSurface,
            focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
        ),
    )
}
