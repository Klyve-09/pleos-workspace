package dev.klyves.pleos.gildongi.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kakaomobility.knsdk.map.knmapview.KNMapView
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.components.actions.PleosControlSize
import dev.klyves.pleos.designsystem.theme.PleosTheme
import dev.klyves.pleos.gildongi.R
import dev.klyves.pleos.gildongi.data.pleos.LocalGildongiNavigation
import dev.klyves.pleos.gildongi.data.pleos.LocalNavigationPermission
import dev.klyves.pleos.kakaonavi.NavigationDestination
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState
import java.text.DateFormat
import java.util.Date

@Composable
internal fun ColumnScope.JourneyNavigationPanel(expanded: Boolean, interactionAllowed: Boolean) {
    val owner = LocalGildongiNavigation.current
    if (owner == null) {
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
    var destinationOpen by remember(generation, navigation.mapGeneration) { mutableStateOf(false) }
    LaunchedEffect(interactionAllowed) {
        if (!interactionAllowed) destinationOpen = false
    }
    val night = PleosTheme.colors.background.red < .3f
    val canShowMap = navigation.mapReady ||
        navigation.phase in setOf(
            NavigationState.Phase.READY,
            NavigationState.Phase.ROUTING,
            NavigationState.Phase.GUIDING,
        )
    Box(
        (if (expanded) Modifier.weight(1f).heightIn(min = 180.dp) else Modifier.height(320.dp))
            .fillMaxWidth()
            .background(PleosTheme.colors.surfaceLow).testTag("journey-map"),
        contentAlignment = Alignment.Center,
    ) {
        if (canShowMap) {
            AndroidView(
                factory = { context ->
                    KNMapView(context).also { owner.navigator.attachMap(it, night) }
                },
                modifier = Modifier.fillMaxSize().testTag("native-navigation-map"),
                onRelease = {
                    owner.navigator.detachMap(it)
                    it.onHostActivityDestroyed()
                },
                update = {
                    owner.navigator.attachMap(it, night)
                },
            )
        } else {
            Text(
                stringResource(navigationStatus(navigation)),
                modifier = Modifier.padding(24.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(
                when (state.location.phase) {
                    LocationState.Phase.AVAILABLE -> R.string.navigation_location_live
                    LocationState.Phase.STALE -> R.string.navigation_location_stale
                    LocationState.Phase.PERMISSION_REQUIRED -> R.string.navigation_permission_needed
                    LocationState.Phase.UNSUPPORTED -> R.string.navigation_location_unsupported
                    LocationState.Phase.ERROR -> R.string.navigation_location_error
                    else -> R.string.navigation_location_waiting
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("location-status"),
        )
        Text(
            stringResource(navigationStatus(navigation)),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("navigation-status"),
        )
        if (navigation.markerError && interactionAllowed) {
            Text(stringResource(R.string.navigation_marker_error))
        }
        navigation.destination?.takeIf { navigation.guidanceStarted }?.let { destination ->
            Text(
                destination.name,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.testTag("navigation-destination"),
            )
        }
        if (navigation.phase == NavigationState.Phase.GUIDING) {
            if (navigation.directionCode.isNotEmpty() &&
                state.location.phase == LocationState.Phase.AVAILABLE
            ) {
                Text(
                    directionText(navigation.directionCode) + " " + navigation.directionNames,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.testTag("navigation-maneuver"),
                )
            }
            if (navigation.remainingMeters >= 0 &&
                navigation.remainingSeconds >= 0 &&
                state.location.phase == LocationState.Phase.AVAILABLE
            ) {
                val arrival = DateFormat.getTimeInstance(DateFormat.SHORT).format(
                    Date(System.currentTimeMillis() + navigation.remainingSeconds * 1000L),
                )
                Text(
                    stringResource(
                        R.string.navigation_remaining,
                        navigation.remainingMeters / 1000f,
                        (navigation.remainingSeconds + 59) / 60,
                        arrival,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("navigation-metrics"),
                )
            }
        }
        if (interactionAllowed) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.location.phase == LocationState.Phase.PERMISSION_REQUIRED ||
                    !owner.hasPlatformPermission()
                ) {
                    PleosButton(
                        stringResource(R.string.navigation_permission),
                        requestPermission,
                        size = PleosControlSize.Small,
                        modifier = Modifier.testTag("navigation-permission"),
                    )
                } else {
                    PleosButton(
                        stringResource(R.string.navigation_choose_destination),
                        { destinationOpen = true },
                        size = PleosControlSize.Small,
                        enabled = navigation.mapReady &&
                            state.location.phase == LocationState.Phase.AVAILABLE &&
                            navigation.phase != NavigationState.Phase.ROUTING,
                        modifier = Modifier.testTag("choose-destination"),
                    )
                }
                if (navigation.phase in
                    setOf(NavigationState.Phase.ERROR, NavigationState.Phase.NOT_CONFIGURED) ||
                    state.location.phase in
                    setOf(LocationState.Phase.ERROR, LocationState.Phase.STALE)
                ) {
                    PleosButton(
                        stringResource(R.string.navigation_retry),
                        owner::retry,
                        size = PleosControlSize.Small,
                        modifier = Modifier.testTag("navigation-retry"),
                    )
                }
                if (navigation.phase in
                    setOf(NavigationState.Phase.GUIDING, NavigationState.Phase.ROUTING)
                ) {
                    PleosButton(
                        stringResource(R.string.navigation_stop),
                        owner::stopGuidance,
                        size = PleosControlSize.Small,
                        modifier = Modifier.testTag("stop-navigation"),
                    )
                    if (navigation.phase == NavigationState.Phase.GUIDING) {
                        PleosButton(
                            stringResource(R.string.navigation_overview),
                            owner::showOverview,
                            size = PleosControlSize.Small,
                        )
                    }
                }
                if (navigation.mapReady && state.location.phase == LocationState.Phase.AVAILABLE) {
                    PleosButton(
                        stringResource(R.string.navigation_follow),
                        owner::followLocation,
                        size = PleosControlSize.Small,
                        modifier = Modifier.testTag("navigation-follow"),
                    )
                }
            }
        }
    }
    if (destinationOpen && interactionAllowed) {
        DestinationDialog(
            onDismiss = { destinationOpen = false },
            onConfirm = {
                destinationOpen = false
                owner.navigate(it, generation)
            },
        )
    }
}

@Composable
private fun DestinationDialog(onDismiss: () -> Unit, onConfirm: (NavigationDestination) -> Unit) {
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.navigation_destination_help))
                TextButton(
                    onClick = {
                        name = "군산시청"
                        latitude = "35.967371"
                        longitude = "126.736846"
                    },
                    modifier = Modifier.testTag("destination-gunsan"),
                ) { Text(stringResource(R.string.navigation_gunsan_city_hall)) }
                TextButton(
                    onClick = {
                        name = "서울역"
                        latitude = "37.5547"
                        longitude = "126.9707"
                    },
                    modifier = Modifier.testTag("destination-seoul"),
                ) { Text(stringResource(R.string.navigation_seoul_station)) }
                TextButton(
                    onClick = {
                        name = "안목해변"
                        latitude = "37.7710"
                        longitude = "128.9486"
                    },
                    modifier = Modifier.testTag("destination-anmok"),
                ) { Text(stringResource(R.string.navigation_anmok_beach)) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.navigation_destination_name)) },
                    singleLine = true,
                    modifier = Modifier.testTag("destination-name"),
                )
                OutlinedTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    label = { Text(stringResource(R.string.navigation_latitude)) },
                    singleLine = true,
                    modifier = Modifier.testTag("destination-latitude"),
                )
                OutlinedTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    label = { Text(stringResource(R.string.navigation_longitude)) },
                    singleLine = true,
                    modifier = Modifier.testTag("destination-longitude"),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = destination != null,
                onClick = { destination?.let(onConfirm) },
                modifier = Modifier.testTag("confirm-destination"),
            ) { Text(stringResource(R.string.navigation_start)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.navigation_cancel)) }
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
