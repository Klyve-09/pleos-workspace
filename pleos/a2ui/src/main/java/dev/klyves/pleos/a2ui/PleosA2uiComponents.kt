package dev.klyves.pleos.a2ui

import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiComponentProperties
import androidx.a2ui.compose.runtime.A2uiComponentState
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.protocol.A2uiException.A2uiRuntimeException
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.components.controllers.PleosSlider
import dev.klyves.pleos.designsystem.components.fields.PleosTextField
import dev.klyves.pleos.designsystem.components.selections.PleosCheckbox
import dev.klyves.pleos.designsystem.components.tabs.PleosTabs
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTextStyles
import dev.klyves.pleos.designsystem.theme.PleosTheme

internal fun Modifier.pleosAccessibility(attributes: A2uiBasicCatalogV1.AccessibilityAttributes?): Modifier {
    val label = listOfNotNull(attributes?.label, attributes?.description).filter(String::isNotBlank).distinct().joinToString(". ")
    return if (label.isEmpty()) this else semantics { contentDescription = label }
}

@Composable
private fun A2uiComponentScope.Child(id: String, modifier: Modifier = Modifier) {
    when (val state = observeA2uiComponentState(id)) {
        is A2uiComponentState.Success -> A2uiComponent(state.component, modifier)
        is A2uiComponentState.Loading -> CircularProgressIndicator(modifier)
        is A2uiComponentState.Error -> PleosA2uiError()
    }
}

internal object PleosA2uiCard : A2uiBasicCatalogV1.Card {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        childId: String,
        accessibility: A2uiBasicCatalogV1.AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        Surface(
            modifier = modifier.pleosAccessibility(accessibility),
            color = PleosTheme.colors.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, PleosTheme.colors.border),
        ) {
            Child(childId, Modifier.padding(PleosSpacing.paragraph))
        }
    }
}

internal object PleosA2uiButton : A2uiBasicCatalogV1.Button {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        childId: String,
        variant: A2uiBasicCatalogV1.Button.Variant,
        action: Map<String, Any?>,
        accessibility: A2uiBasicCatalogV1.AccessibilityAttributes?,
        checks: List<A2uiBasicCatalogV1.CheckRule>,
        modifier: Modifier,
    ) {
        val currentAction by rememberUpdatedState(action)
        val childState = observeA2uiComponentState(childId)
        val failed = checks.firstOrNull { !it.condition }
        val enabled = childState is A2uiComponentState.Success && failed == null
        val semantics = Modifier.pleosAccessibility(accessibility).semantics {
            failed?.message?.let { error(it) }
        }
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (variant == A2uiBasicCatalogV1.Button.Variant.Borderless) {
                TextButton(
                    onClick = { dispatchAction(currentAction) }, enabled = enabled,
                    modifier = semantics.heightIn(min = PleosControlSize.Medium.minimumHeight),
                ) { Child(childId) }
            } else {
                PleosButton(
                    onClick = { dispatchAction(currentAction) }, enabled = enabled,
                    loading = childState is A2uiComponentState.Loading,
                    loadingDescription = stringResource(R.string.pleos_a2ui_loading),
                    style = if (variant == A2uiBasicCatalogV1.Button.Variant.Primary) PleosButtonStyle.Filled else PleosButtonStyle.Basic,
                    modifier = semantics,
                ) {
                    if (childState !is A2uiComponentState.Loading) Child(childId)
                }
            }
            failed?.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = PleosTextStyles.caption) }
        }
    }
}

internal object PleosA2uiTextField : A2uiBasicCatalogV1.TextField {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String,
        value: String?,
        variant: A2uiBasicCatalogV1.TextField.Variant,
        validationRegexp: String?,
        onValueChange: (String) -> Unit,
        enabled: Boolean,
        accessibility: A2uiBasicCatalogV1.AccessibilityAttributes?,
        checks: List<A2uiBasicCatalogV1.CheckRule>,
        modifier: Modifier,
    ) {
        val regex = remember(validationRegexp) { runCatching { validationRegexp?.let(::Regex) } }
        if (regex.isFailure) SideEffect { reportError(A2uiRuntimeException("Invalid text validation pattern.")) }
        val failed = checks.firstOrNull { !it.condition }
        val invalid = regex.getOrNull()?.let { !value.isNullOrEmpty() && !it.matches(value) } == true
        val obscured = variant == A2uiBasicCatalogV1.TextField.Variant.Obscured
        PleosTextField(
            value = value.orEmpty(), onValueChange = onValueChange, label = label,
            enabled = enabled && regex.isSuccess, isError = invalid || failed != null,
            supportingText = failed?.message,
            singleLine = variant != A2uiBasicCatalogV1.TextField.Variant.LongText,
            keyboardOptions = KeyboardOptions(keyboardType = when {
                obscured -> KeyboardType.Password
                variant == A2uiBasicCatalogV1.TextField.Variant.Number -> KeyboardType.Decimal
                else -> KeyboardType.Text
            }),
            visualTransformation = if (obscured) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = modifier.pleosAccessibility(accessibility),
        )
    }
}

internal object PleosA2uiCheckbox : A2uiBasicCatalogV1.CheckBox {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String,
        value: Boolean,
        onValueChange: (Boolean) -> Unit,
        enabled: Boolean,
        accessibility: A2uiBasicCatalogV1.AccessibilityAttributes?,
        checks: List<A2uiBasicCatalogV1.CheckRule>,
        modifier: Modifier,
    ) {
        val failed = checks.firstOrNull { !it.condition }
        Column(modifier) {
            PleosCheckbox(label, value, onValueChange, enabled = enabled,
                modifier = Modifier.pleosAccessibility(accessibility).semantics { failed?.message?.let { error(it) } })
            failed?.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = PleosTextStyles.caption) }
        }
    }
}

internal object PleosA2uiSlider : A2uiBasicCatalogV1.Slider {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        label: String?,
        min: Float,
        max: Float,
        value: Float,
        onValueChange: (Float) -> Unit,
        enabled: Boolean,
        accessibility: A2uiBasicCatalogV1.AccessibilityAttributes?,
        checks: List<A2uiBasicCatalogV1.CheckRule>,
        modifier: Modifier,
    ) {
        if (!min.isFinite() || !max.isFinite() || !value.isFinite() || min > max) {
            SideEffect { reportError(A2uiRuntimeException("Invalid slider range or value.")) }
            PleosA2uiError()
            return
        }
        val failed = checks.firstOrNull { !it.condition }
        Column(modifier) {
            if (min == max) {
                Text(label.orEmpty() + " " + min, style = PleosTextStyles.body)
            } else {
                PleosSlider(value.coerceIn(min, max), onValueChange, label.orEmpty(),
                    enabled = enabled, valueRange = min..max,
                    modifier = Modifier.pleosAccessibility(accessibility).semantics { failed?.message?.let { error(it) } })
            }
            failed?.message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = PleosTextStyles.caption) }
        }
    }
}

internal object PleosA2uiTabs : A2uiBasicCatalogV1.Tabs {
    @Composable
    override fun A2uiComponentScope.TypedContent(
        tabs: List<A2uiBasicCatalogV1.Tabs.Tab>,
        accessibility: A2uiBasicCatalogV1.AccessibilityAttributes?,
        modifier: Modifier,
    ) {
        if (tabs.isEmpty()) return
        var selected by rememberSaveable { mutableIntStateOf(0) }
        val current = selected.coerceIn(tabs.indices)
        Column(modifier.pleosAccessibility(accessibility), verticalArrangement = Arrangement.spacedBy(PleosSpacing.paragraph)) {
            PleosTabs(tabs.map { it.title }, current, { selected = it })
            Child(tabs[current].childId)
        }
    }
}

/** Lazy lists need a finite viewport even inside a vertically scrolling vehicle window. */
internal object PleosA2uiList : A2uiBasicCatalogV1.List by MaterialA2uiBasicCatalogV1Defaults.list {
    @Composable
    override fun A2uiComponentScope.Content(properties: A2uiComponentProperties, modifier: Modifier) {
        with(MaterialA2uiBasicCatalogV1Defaults.list) {
            Content(properties, modifier.heightIn(max = 480.dp))
        }
    }
}
