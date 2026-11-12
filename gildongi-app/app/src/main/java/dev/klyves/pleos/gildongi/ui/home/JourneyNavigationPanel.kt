package dev.klyves.pleos.gildongi.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kakaomobility.knsdk.map.knmapview.KNMapView
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosButtonStyle
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.theme.PleosSpacing
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.output.presentation.label
import dev.klyves.pleos.gildongi.ui.components.HomeGlyph
import dev.klyves.pleos.gildongi.ui.components.HomeGlyphType
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiNavigation
import dev.klyves.pleos.gildongi.ui.composition.LocalNavigationPermission
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState
import java.text.DateFormat
import java.util.Date

private enum class NavigationDialog { DESTINATION, OPTIONS }

@Composable
internal fun ColumnScope.JourneyNavigationPanel(
    expanded: Boolean,
    interactionAllowed: Boolean,
    journeyDetails: (@Composable () -> Unit)?,
    @StringRes journeyWarning: Int?,
    mapAspectRatio: Float? = null,
) {
    val owner = LocalGildongiNavigation.current
    if (owner == null) {
        journeyDetails?.invoke()
        Text(
            stringResource(R.string.navigation_waiting),
            Modifier.testTag("navigation-placeholder"),
        )
        return
    }
    val state by owner.state.collectAsStateWithLifecycle()
    val navigation = state.navigation
    val requestPermission = LocalNavigationPermission.current
    val generation = state.journeyGeneration
    var dialog by remember(generation, navigation.mapGeneration, interactionAllowed) {
        mutableStateOf<NavigationDialog?>(null)
    }
    val guiding = navigation.phase == NavigationState.Phase.GUIDING
    val routing = navigation.phase == NavigationState.Phase.ROUTING
    val hasLocation = state.location.phase == LocationState.Phase.AVAILABLE
    val needsPermission = state.location.phase == LocationState.Phase.PERMISSION_REQUIRED ||
        !owner.hasPlatformPermission()
    val canChooseDestination = navigation.mapReady && hasLocation && !routing && !needsPermission
    val canRetry = navigation.phase in
        setOf(NavigationState.Phase.ERROR, NavigationState.Phase.NOT_CONFIGURED) ||
        state.location.phase in setOf(LocationState.Phase.ERROR, LocationState.Phase.STALE)
    val status = when {
        routing || navigation.error != NavigationState.Error.NONE -> navigationStatus(navigation)
        needsPermission -> R.string.navigation_permission_needed
        state.location.phase == LocationState.Phase.STALE -> R.string.navigation_location_stale
        state.location.phase == LocationState.Phase.UNSUPPORTED ->
            R.string.navigation_location_unsupported
        state.location.phase == LocationState.Phase.ERROR -> R.string.navigation_location_error
        !hasLocation && navigation.phase == NavigationState.Phase.READY ->
            R.string.navigation_location_waiting
        else -> navigationStatus(navigation)
    }
    val hasProgress = guiding &&
        hasLocation &&
        navigation.remainingMeters >= 0 &&
        navigation.remainingSeconds >= 0
    val night = PleosTheme.colors.background.red < .3f
    val canShowMap = navigation.mapReady ||
        navigation.phase in setOf(
            NavigationState.Phase.READY,
            NavigationState.Phase.ROUTING,
            NavigationState.Phase.GUIDING,
        )
    val showStatus = canShowMap &&
        status != R.string.navigation_ready &&
        (status != R.string.navigation_guiding || !hasProgress)
    val showMarkerError = interactionAllowed && navigation.markerError
    val details = journeyDetails.takeUnless { guiding }
    val mapSize = when {
        mapAspectRatio != null -> Modifier.fillMaxWidth().aspectRatio(mapAspectRatio)
        expanded -> Modifier.weight(1f).heightIn(min = 180.dp)
        else -> Modifier.height(520.dp * maxOf(1f, LocalDensity.current.fontScale))
    }
    Box(
        mapSize.fillMaxWidth()
            .background(PleosTheme.colors.surfaceLow).testTag("journey-map"),
        contentAlignment = Alignment.Center,
    ) {
        if (canShowMap) {
            AndroidView(
                factory = { context ->
                    KNMapView(context).also { owner.attachMap(it, night) }
                },
                modifier = Modifier.matchParentSize().testTag("native-navigation-map"),
                onRelease = {
                    owner.detachMap(it)
                    it.onHostActivityDestroyed()
                },
                update = {
                    owner.attachMap(it, night)
                },
            )
        } else {
            Text(
                stringResource(status),
                modifier = Modifier.padding(24.dp).testTag("navigation-status"),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        // Measure the bottom control first so the information card cannot cover it.
        Column(
            Modifier.matchParentSize().padding(PleosSpacing.heading),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (guiding ||
                    details != null ||
                    showStatus ||
                    showMarkerError ||
                    journeyWarning != null
                ) {
                    val colors = PleosTheme.colors
                    Surface(
                        modifier = Modifier.widthIn(max = 560.dp).testTag("map-info-overlay"),
                        color = colors.surface,
                        contentColor = colors.onSurface,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, colors.border),
                        shadowElevation = 4.dp,
                    ) {
                        Column(
                            Modifier.verticalScroll(rememberScrollState())
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (showStatus) {
                                Text(
                                    stringResource(status),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.testTag("navigation-status"),
                                )
                            }
                            if (guiding) {
                                RouteSummary(navigation, hasLocation, hasProgress)
                            } else {
                                details?.invoke()
                            }
                            if (journeyWarning != null) {
                                Text(
                                    stringResource(journeyWarning),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag("entry-persistence"),
                                )
                            }
                            if (showMarkerError) {
                                Text(
                                    stringResource(R.string.navigation_marker_error),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
            if (interactionAllowed) {
                when {
                    needsPermission -> NavigationActionButton(
                        R.string.navigation_permission,
                        requestPermission,
                        Modifier.testTag("navigation-permission"),
                    )
                    routing -> NavigationActionButton(
                        R.string.navigation_cancel_route,
                        owner::stopGuidance,
                        Modifier.testTag("stop-navigation"),
                    )
                    guiding -> NavigationActionButton(
                        R.string.navigation_options,
                        { dialog = NavigationDialog.OPTIONS },
                        Modifier.testTag("navigation-options"),
                    )
                    canRetry -> NavigationActionButton(
                        R.string.navigation_retry,
                        owner::retry,
                        Modifier.testTag("navigation-retry"),
                    )
                    else -> NavigationActionButton(
                        R.string.navigation_choose_destination,
                        { dialog = NavigationDialog.DESTINATION },
                        Modifier.testTag("choose-destination"),
                        style = PleosButtonStyle.Filled,
                        enabled = canChooseDestination,
                    )
                }
            }
        }
    }
    if (!interactionAllowed) return
    when (dialog) {
        NavigationDialog.DESTINATION -> DestinationDialog(
            onDismiss = { dialog = null },
            onConfirm = {
                dialog = null
                owner.navigate(it, generation)
            },
            onFollow = (owner::followLocation).takeIf { canChooseDestination && !guiding },
        )
        NavigationDialog.OPTIONS -> if (guiding) {
            NavigationOptionsDialog(
                onDismiss = { dialog = null },
                onChoose = { dialog = NavigationDialog.DESTINATION },
                canChooseDestination = canChooseDestination,
                onStop = owner::stopGuidance,
                onOverview = (owner::showOverview).takeIf { navigation.mapReady },
                onFollow = (owner::followLocation).takeIf { navigation.mapReady && hasLocation },
                onRetry = (owner::retry).takeIf { canRetry },
            )
        }
        null -> Unit
    }
}

@Composable
private fun NavigationActionButton(
    @StringRes label: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PleosButtonStyle = PleosButtonStyle.Basic,
    enabled: Boolean = true,
) {
    PleosButton(
        onClick = onClick,
        modifier = modifier,
        style = style,
        size = PleosControlSize.Large,
        enabled = enabled,
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 40.sp, lineHeight = 52.sp),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RouteSummary(navigation: NavigationState, hasLocation: Boolean, hasProgress: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        navigation.destination?.takeIf { navigation.guidanceStarted }?.let { destination ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HomeGlyph(HomeGlyphType.Location, Modifier.size(28.dp))
                Text(
                    destination.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("navigation-destination"),
                )
            }
        }
        if (hasLocation && navigation.directionCode.isNotEmpty()) {
            Text(
                listOf(
                    directionText(navigation.directionCode),
                    navigation.directionNames.substringBefore(" · "),
                )
                    .filter(String::isNotBlank).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("navigation-maneuver"),
            )
        }
        if (hasProgress) {
            val arrival = DateFormat.getTimeInstance(DateFormat.SHORT).format(
                Date(System.currentTimeMillis() + navigation.remainingSeconds * 1000L),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PleosSpacing.heading),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(
                        R.string.navigation_remaining,
                        navigation.remainingMeters / 1000f,
                        (navigation.remainingSeconds + 59) / 60,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("navigation-metrics"),
                )
                Text(
                    stringResource(R.string.navigation_arrival, arrival),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun NavigationOptionsDialog(
    onDismiss: () -> Unit,
    onChoose: () -> Unit,
    canChooseDestination: Boolean,
    onStop: () -> Unit,
    onOverview: (() -> Unit)?,
    onFollow: (() -> Unit)?,
    onRetry: (() -> Unit)?,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.navigation_options)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PleosButton(
                    stringResource(R.string.navigation_stop),
                    {
                        onDismiss()
                        onStop()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("stop-navigation"),
                    style = PleosButtonStyle.Filled,
                )
                PleosButton(
                    stringResource(R.string.navigation_choose_destination),
                    onChoose,
                    modifier = Modifier.fillMaxWidth().testTag("choose-destination"),
                    enabled = canChooseDestination,
                )
                if (onOverview != null) {
                    PleosButton(
                        stringResource(R.string.navigation_overview),
                        {
                            onDismiss()
                            onOverview()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("navigation-overview"),
                    )
                }
                if (onFollow != null) {
                    PleosButton(
                        stringResource(R.string.navigation_follow),
                        {
                            onDismiss()
                            onFollow()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("navigation-follow"),
                    )
                }
                if (onRetry != null) {
                    PleosButton(
                        stringResource(R.string.navigation_retry),
                        {
                            onDismiss()
                            onRetry()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("navigation-retry"),
                    )
                }
            }
        },
        confirmButton = {
            PleosButton(stringResource(R.string.close_notice), onDismiss)
        },
    )
}

@Composable
private fun DestinationDialog(
    onDismiss: () -> Unit,
    onConfirm: (NavigationDestination) -> Unit,
    onFollow: (() -> Unit)?,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var latitude by rememberSaveable { mutableStateOf("") }
    var longitude by rememberSaveable { mutableStateOf("") }
    val destination = remember(name, latitude, longitude) {
        runCatching {
            NavigationDestination(name, latitude.toDouble(), longitude.toDouble())
        }.getOrNull()
    }
    AlertDialog(
        modifier = Modifier.testTag("destination-dialog"),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.navigation_choose_destination)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (onFollow != null) {
                    NavigationActionButton(
                        R.string.navigation_follow,
                        {
                            onDismiss()
                            onFollow()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("navigation-follow"),
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NavigationActionButton(
                        label = R.string.navigation_gunsan_city_hall,
                        onClick = {
                            name = "군산시청"
                            latitude = "35.967371"
                            longitude = "126.736846"
                        },
                        modifier = Modifier.testTag("destination-gunsan"),
                    )
                    NavigationActionButton(
                        label = R.string.navigation_seoul_station,
                        onClick = {
                            name = "서울역"
                            latitude = "37.5547"
                            longitude = "126.9707"
                        },
                        modifier = Modifier.testTag("destination-seoul"),
                    )
                    NavigationActionButton(
                        label = R.string.navigation_anmok_beach,
                        onClick = {
                            name = "안목해변"
                            latitude = "37.7710"
                            longitude = "128.9486"
                        },
                        modifier = Modifier.testTag("destination-anmok"),
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.navigation_destination_name)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().testTag("destination-name"),
                )
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    label = { Text(stringResource(R.string.navigation_latitude)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().testTag("destination-latitude"),
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    label = { Text(stringResource(R.string.navigation_longitude)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().testTag("destination-longitude"),
                )
            }
        },
        confirmButton = {
            NavigationActionButton(
                R.string.navigation_start,
                { destination?.let(onConfirm) },
                modifier = Modifier.testTag("confirm-destination"),
                style = PleosButtonStyle.Filled,
                enabled = destination != null,
            )
        },
        dismissButton = {
            NavigationActionButton(R.string.navigation_cancel, onDismiss)
        },
    )
}

private fun navigationStatus(state: NavigationState): Int = when {
    state.error == NavigationState.Error.AUTHENTICATION -> R.string.navigation_auth_error
    state.error == NavigationState.Error.LOCATION -> R.string.navigation_location_stale
    state.error == NavigationState.Error.CANCELLED -> R.string.navigation_route_cancelled
    state.error != NavigationState.Error.NONE -> R.string.navigation_error
    state.phase == NavigationState.Phase.NOT_CONFIGURED -> R.string.navigation_not_configured
    state.phase == NavigationState.Phase.STARTING -> R.string.navigation_loading
    state.phase == NavigationState.Phase.GUIDING -> R.string.navigation_guiding
    state.phase == NavigationState.Phase.ROUTING -> R.string.navigation_routing
    state.phase == NavigationState.Phase.READY -> R.string.navigation_ready
    else -> R.string.navigation_waiting
}

@Composable
private fun directionText(code: String): String = stringResource(
    when (code.removePrefix("KNRGCode_")) {
        "LeftTurn", "UnprotectedLeftTurn" -> R.string.navigation_left
        "RightTurn" -> R.string.navigation_right
        "UTurn" -> R.string.navigation_uturn
        "Goal" -> R.string.navigation_arrived
        "Start" -> R.string.navigation_depart
        else -> R.string.navigation_continue
    },
)
