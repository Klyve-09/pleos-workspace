package dev.klyves.pleos.gildongi

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import dev.klyves.pleos.gildongi.agent.contract.GildongiRequestSource
import dev.klyves.pleos.gildongi.agent.contract.PlacePoint
import dev.klyves.pleos.gildongi.agent.contract.PlaceRequest
import dev.klyves.pleos.gildongi.agent.vehicle.GildongiVehicleAgent
import dev.klyves.pleos.gildongi.app.di.GildongiCoilPhotoImages
import dev.klyves.pleos.gildongi.app.di.GildongiPlaceContentAdapter
import dev.klyves.pleos.gildongi.app.di.createGildongiRecommendations
import dev.klyves.pleos.gildongi.app.entry.JourneyContextViewModel
import dev.klyves.pleos.gildongi.app.recommendation.GildongiRecommendations
import dev.klyves.pleos.gildongi.app.recommendation.GildongiVehicleRecommendations
import dev.klyves.pleos.gildongi.app.runtime.GildongiNavigation
import dev.klyves.pleos.gildongi.app.runtime.GildongiServices
import dev.klyves.pleos.gildongi.app.startup.AppSplashScreen
import dev.klyves.pleos.gildongi.app.startup.StartupViewModel
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.model.TripTime
import dev.klyves.pleos.gildongi.context.source.GildongiTripContext
import dev.klyves.pleos.gildongi.data.journey.FileRecentJourneyStore
import dev.klyves.pleos.gildongi.data.place.KakaoDestinationSearch
import dev.klyves.pleos.gildongi.input.command.NavigationStart
import dev.klyves.pleos.gildongi.input.command.RecommendationStart
import dev.klyves.pleos.gildongi.input.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.output.policy.VehiclePresentation
import dev.klyves.pleos.gildongi.output.presentation.speech
import dev.klyves.pleos.gildongi.output.recommendation.RecommendationMemory
import dev.klyves.pleos.gildongi.output.speech.GildongiRecommendationSpeechController
import dev.klyves.pleos.gildongi.output.speech.GildongiVehicleSpeechController
import dev.klyves.pleos.gildongi.output.speech.GildongiVehicleSpeechMemory
import dev.klyves.pleos.gildongi.ui.GildongiApp
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiNavigation
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiPhotoImages
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiPlaceContent
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiRecommendations
import dev.klyves.pleos.gildongi.ui.composition.LocalGildongiVehicleRecommendations
import dev.klyves.pleos.gildongi.ui.composition.LocalNavigationPermission
import dev.klyves.pleos.gildongi.ui.contract.GildongiRecommendationUi
import dev.klyves.pleos.gildongi.ui.theme.GildongiTheme
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.LocationState
import dev.klyves.pleos.location.PleosLocationClient
import dev.klyves.pleos.vehicle.VehicleMonitor
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

// Gleo expects the Callback within 7 seconds. A cold start can need longer for the map,
// so the reply is sent first and guidance may still start until the ready deadline.
private const val GLEO_NAVIGATION_REPLY_MILLIS = 5_500L
private const val NAVIGATION_READY_MILLIS = 15_000L
private const val DESTINATION_SEARCH_MILLIS = 3_000L

class MainActivity : ComponentActivity() {
    private lateinit var trip: GildongiTripContext
    internal val tripState get() = trip.state
    internal val recommendationOutput get() = recommendations.state
    internal val recommendationUi: GildongiRecommendationUi get() = recommendations
    internal val serviceState get() = services.state
    internal val vehicleRecommendationOutput get() = vehicleRecommendations.state
    private val vehicleRecommendations by lazy {
        GildongiVehicleRecommendations(
            agent = GildongiVehicleAgent(),
            snapshot = { trip.state.value.snapshot },
            now = {
                TripTime(android.os.SystemClock.elapsedRealtime(), System.currentTimeMillis())
            },
            parked = ::isParked,
            adviceAllowed = { services.canAnnounceVehicleAdvice() },
            speechAllowed = { recommendationSpeech.canReadWithNavigation() },
            speak = { output, current ->
                output.proposal?.kind?.let { kind ->
                    output.result?.input?.session?.let { vehicleSpeechMemory.claim(it, kind.name) }
                    services.speakRecommendation(
                        getString(kind.speech),
                        false,
                        current,
                    )
                }
            },
            lookup = { kind, revision -> recommendations.search(kind, revision) },
        )
    }
    private val services by lazy {
        GildongiServices(applicationContext, trip::onVehicle) { presentation ->
            navigation.setInteractionAllowed(presentation == VehiclePresentation.PARKED)
            if (BuildConfig.DEBUG) recommendations.onPresentation(presentation)
        }
    }
    private val navigation by lazy {
        GildongiNavigation(applicationContext, ::isParked, trip::onLocation, trip::onNavigation)
    }
    private val recommendationMemory: RecommendationMemory by viewModels()
    private val vehicleSpeechMemory: GildongiVehicleSpeechMemory by viewModels()
    private val vehicleSpeech by lazy {
        GildongiVehicleSpeechController(
            vehicleSpeechMemory,
            android.os.SystemClock::elapsedRealtime,
        ) { output, current ->
            output.speech?.let { text ->
                services.speakAutomaticVehicleAdvice(getString(text), current)
            }
        }
    }
    private val recommendations: GildongiRecommendations by lazy {
        createGildongiRecommendations(
            context = applicationContext,
            scope = lifecycleScope,
            memory = recommendationMemory,
            tripState = { trip.state.value },
            isParked = ::isParked,
            navigation = navigation,
            speechAllowed = recommendationSpeech::canReadWithNavigation,
            onRead = recommendationSpeech::readRecommendation,
            onVoiceReply = recommendationSpeech::readVoiceReply,
            onOutputChanged = services::checkRecommendationSpeech,
        )
    }
    private val recommendationSpeech by lazy {
        GildongiRecommendationSpeechController(
            this,
            lifecycleScope,
            navigation.state,
            trip.state,
            { recommendations.state },
            { recommendations.canContinueSpeech(it) },
            services,
        )
    }
    private val placeContent by lazy { GildongiPlaceContentAdapter(applicationContext) }
    private val destinationSearch by lazy { KakaoDestinationSearch() }

    // Main thread only: Gleo guidance requests still looking up or starting a route.
    private var gleoNavigationRequests = 0
    private val locationPermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            navigation.permissionsChanged()
        }
    private val vehiclePermissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            services.permissionsChanged()
        }
    private val startupViewModel: StartupViewModel by viewModels()
    private val journeyContext: JourneyContextViewModel by viewModels(
        factoryProducer = {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                    extras: CreationExtras,
                ): T = JourneyContextViewModel(
                    extras.createSavedStateHandle(),
                    FileRecentJourneyStore(applicationContext),
                ) as T
            }
        },
        extrasProducer = {
            // Protocol extras are validated by the adapter, never used as restored domain state.
            MutableCreationExtras(defaultViewModelCreationExtras).apply {
                this[DEFAULT_ARGS_KEY] = Bundle.EMPTY
            }
        },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Seed the trip from the restored entry before handling a new launch Intent.
        trip = GildongiTripContext { journeyContext.state.value }
        // Recreating an Activity restores the applied context without replaying its Callback.
        if (savedInstanceState ==
            null
        ) {
            handleGleoIntent(intent)
        }
        lifecycleScope.launch {
            journeyContext.state.collect { trip.syncEntry() }
        }
        if (BuildConfig.DEBUG) {
            lifecycleScope.launch {
                trip.state.collect {
                    vehicleRecommendations.onTripUpdated()
                    recommendations.onTripUpdated(it.snapshot)
                    navigation.navigator.recheckPendingRoute()
                    services.checkRecommendationSpeech()
                }
            }
            lifecycleScope.launch {
                navigation.state.collect {
                    vehicleRecommendations.onTripUpdated()
                    services.checkRecommendationSpeech()
                }
            }
        }
        // ViewModel survives rotation, while a restored task in a new process gets a new splash.
        val freshLaunch = startupViewModel.beginLaunch()
        val animateLaunch = freshLaunch && ValueAnimator.areAnimatorsEnabled()
        enableEdgeToEdge()
        // The starting window is background-only. Reveal the full Compose lockup immediately;
        // it also renders on embedded launchers that omit the system splash callback.
        splashScreen.setOnExitAnimationListener { splash -> splash.remove() }
        setContent {
            GildongiTheme {
                val journey by journeyContext.state.collectAsStateWithLifecycle()
                val entryRevision = journey.revision
                val observedServices by serviceState.collectAsStateWithLifecycle()
                var appSplashFinished by remember {
                    mutableStateOf(!animateLaunch)
                }
                LaunchedEffect(appSplashFinished) {
                    if (appSplashFinished) {
                        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            journeyContext.state.collect {
                                journeyContext.claimStartupPrompt()?.let { prompt ->
                                    services.speakEntryGuidance(entryGuidance(prompt))
                                }
                            }
                        }
                    }
                }
                LaunchedEffect(appSplashFinished) {
                    if (appSplashFinished && BuildConfig.DEBUG) {
                        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            try {
                                while (true) {
                                    recommendations.updateAutomatic(
                                        trip.state.value.snapshot,
                                        allowed = isParked() &&
                                            gleoNavigationRequests == 0 &&
                                            navigation.state.value.navigation.phase !=
                                            NavigationState.Phase.STARTING,
                                    )
                                    delay(500L)
                                }
                            } finally {
                                recommendations.pauseAutomatic()
                            }
                        }
                    }
                }
                LaunchedEffect(appSplashFinished) {
                    if (appSplashFinished && BuildConfig.DEBUG) {
                        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                            combine(
                                vehicleRecommendations.state,
                                navigation.state,
                                services.state,
                                flow {
                                    while (true) {
                                        emit(Unit)
                                        delay(500L)
                                    }
                                },
                            ) { _, _, service, _ ->
                                vehicleRecommendations.automaticAdvice to service.playback.isBusy
                            }
                                .collect { (output, busy) ->
                                    vehicleSpeech.update(
                                        output,
                                        // A voice guidance request is about to replace route advice.
                                        canSpeak =
                                        !busy && !recommendationSpeech.hasPendingReply &&
                                            gleoNavigationRequests == 0 &&
                                            recommendationSpeech.canAnnounceVehicleAdvice(),
                                    ) {
                                        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                                            vehicleRecommendations.canAnnounce(output) &&
                                            recommendationSpeech.canAnnounceVehicleAdvice()
                                    }
                                }
                        }
                    }
                }
                if (!appSplashFinished) {
                    AppSplashScreen(
                        animate = animateLaunch,
                        onFinished = { appSplashFinished = true },
                    )
                } else {
                    CompositionLocalProvider(
                        LocalGildongiNavigation provides navigation,
                        LocalGildongiRecommendations provides
                            recommendations.takeIf { BuildConfig.DEBUG },
                        LocalGildongiVehicleRecommendations provides
                            vehicleRecommendations.takeIf { BuildConfig.DEBUG },
                        LocalGildongiPlaceContent provides placeContent,
                        LocalGildongiPhotoImages provides GildongiCoilPhotoImages,
                        LocalNavigationPermission provides {
                            locationPermissions.launch(
                                arrayOf(
                                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                    PleosLocationClient.PERMISSION,
                                ),
                            )
                        },
                    ) {
                        GildongiApp(
                            entry = journey,
                            onRepeatEntryGuidance = {
                                if (isParked() &&
                                    journeyContext.state.value.active == null
                                ) {
                                    services.speakEntryGuidance(
                                        entryGuidance(journeyContext.state.value),
                                    )
                                }
                            },
                            onEndJourney = {
                                if (isParked() && journeyContext.endJourney(entryRevision)) {
                                    stopSpeech()
                                    onJourneyChanged()
                                }
                            },
                            services = observedServices,
                            onVehiclePermission = {
                                vehiclePermissions.launch(
                                    arrayOf(
                                        VehicleMonitor.SPEED_PERMISSION,
                                        VehicleMonitor.ENERGY_PERMISSION,
                                    ),
                                )
                            },
                            onReadVehicle = services::readVehicleStatus,
                            onStopSpeech = { if (isParked()) stopSpeech() },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        stopSpeech()
        handleGleoIntent(intent)
    }

    private fun handleGleoIntent(intent: Intent) {
        JourneyGleoAction.handle(
            this,
            intent,
            journeyContext,
            onRecommend = { revision, complete ->
                lifecycleScope.launch {
                    var result = RecommendationStart.UNAVAILABLE
                    try {
                        result = startGleoRecommendation(revision)
                    } finally {
                        complete(result)
                    }
                }
            },
            onContextChanged = ::onJourneyChanged,
            onNavigate = { revision, name, complete ->
                gleoNavigationRequests++
                lifecycleScope.launch {
                    var reply: ((NavigationStart, String?) -> Unit)? = complete
                    val report = { state: NavigationStart, place: String? ->
                        reply?.invoke(state, place)
                        reply = null
                    }
                    val deadline = launch {
                        delay(GLEO_NAVIGATION_REPLY_MILLIS)
                        report(NavigationStart.PENDING, null)
                    }
                    var result: Pair<NavigationStart, String?> = NavigationStart.UNAVAILABLE to null
                    try {
                        result = startGleoNavigation(revision, name)
                    } finally {
                        deadline.cancel()
                        gleoNavigationRequests--
                        report(result.first, result.second)
                        Timber.tag("GildongiGleo").i("navigation=%s", result.first.callbackState)
                    }
                }
            },
        )
    }

    /** Starts guidance only for an explicit Gleo guidance request while the vehicle is parked. */
    private suspend fun startGleoNavigation(
        revision: Long,
        name: String,
    ): Pair<NavigationStart, String?> {
        // Captured right after the new context cleared the previous route.
        val generation = navigation.state.value.journeyGeneration
        var result = NavigationStart.UNAVAILABLE
        // A Gleo launch can arrive before vehicle, location and map signals are ready.
        withTimeoutOrNull(NAVIGATION_READY_MILLIS) {
            combine(trip.state, services.state, navigation.state) { _, _, _ -> Unit }.first {
                result = navigationReadiness(revision)
                when (result) {
                    NavigationStart.STARTED, NavigationStart.CONTEXT_CHANGED -> true
                    NavigationStart.NEEDS_PARKED -> when (services.currentPresentation()) {
                        VehiclePresentation.UNKNOWN, VehiclePresentation.PARKED -> false
                        else -> true
                    }
                    else -> false
                }
            }
        }
        if (result != NavigationStart.STARTED) return result to null
        val fix = navigation.state.value.location.fix
        var searched = false
        val destination = try {
            withTimeoutOrNull(DESTINATION_SEARCH_MILLIS) {
                destinationSearch.find(name, PlacePoint(fix.latitude, fix.longitude))
                    .also { searched = true }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("GildongiGleo").w(e, "Destination lookup failed")
            null
        }
        if (destination == null) {
            return (if (searched) NavigationStart.NOT_FOUND else NavigationStart.UNAVAILABLE) to
                null
        }
        // Vehicle or journey state may have changed during the lookup.
        navigationReadiness(revision).takeIf { it != NavigationStart.STARTED }?.let {
            return it to null
        }
        navigation.navigate(destination, generation) {
            journeyContext.state.value.active?.revision == revision
        }
        return NavigationStart.STARTED to destination.name
    }

    private fun navigationReadiness(revision: Long): NavigationStart {
        val state = navigation.state.value
        return when {
            journeyContext.state.value.active?.revision != revision ->
                NavigationStart.CONTEXT_CHANGED
            !isParked() -> NavigationStart.NEEDS_PARKED
            state.location.phase != LocationState.Phase.AVAILABLE -> NavigationStart.NEEDS_LOCATION
            !state.navigation.mapReady -> NavigationStart.NEEDS_MAP
            !navigation.canNavigate() -> NavigationStart.UNAVAILABLE
            else -> NavigationStart.STARTED
        }
    }

    private suspend fun startGleoRecommendation(revision: Long): RecommendationStart {
        if (!BuildConfig.DEBUG) return RecommendationStart.UNAVAILABLE
        var session = trip.state.value.snapshot.takeIf { it.collecting }?.session
        var result = RecommendationStart.NEEDS_PARKED
        // Gleo can bring a stopped task forward. Wait for fresh signals within its Callback budget.
        withTimeoutOrNull(4_500L) {
            combine(trip.state, services.state, navigation.state) { _, _, _ -> Unit }.first {
                val current = trip.state.value.snapshot
                result = when {
                    journeyContext.state.value.active?.revision != revision ->
                        RecommendationStart.CONTEXT_CHANGED
                    session != null && (!current.collecting || current.session != session) ->
                        RecommendationStart.UNAVAILABLE
                    else -> {
                        if (current.collecting) session = current.session
                        recommendations.startSearch(
                            PlaceRequest.CONTEXTUAL,
                            revision,
                            source = GildongiRequestSource.GLEO,
                        )
                    }
                }
                when (result) {
                    RecommendationStart.NEEDS_PARKED -> when (services.currentPresentation()) {
                        VehiclePresentation.UNKNOWN, VehiclePresentation.PARKED -> false
                        else -> true
                    }
                    RecommendationStart.NEEDS_LOCATION, RecommendationStart.NEEDS_MAP -> false
                    else -> true
                }
            }
        }
        return result
    }

    private fun stopSpeech() = recommendationSpeech.stop()

    private fun onJourneyChanged() {
        vehicleRecommendations.clear()
        recommendations.clear()
        trip.syncEntry()
        navigation.clearJourney()
    }

    private fun isParked(): Boolean = services.isParked()

    private fun entryGuidance(state: JourneyEntryState): String = if (
        state.phase == JourneyEntryPhase.CONFIRMING_PREVIOUS
    ) {
        getString(R.string.entry_previous_prompt, state.record?.situationText.orEmpty())
    } else {
        getString(R.string.entry_new_prompt)
    }

    override fun onStart() {
        super.onStart()
        trip.start()
        services.start()
        navigation.start()
    }

    override fun onStop() {
        vehicleSpeech.resetPending()
        vehicleRecommendations.clear()
        recommendationSpeech.cancelPendingReply()
        recommendations.clear(keepForRecreation = isChangingConfigurations)
        navigation.stop()
        trip.stop()
        services.stop()
        super.onStop()
    }

    override fun onDestroy() {
        services.close()
        navigation.close()
        super.onDestroy()
    }
}
