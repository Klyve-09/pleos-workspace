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
import dev.klyves.pleos.gildongi.data.pleos.GildongiNavigation
import dev.klyves.pleos.gildongi.data.pleos.GildongiServices
import dev.klyves.pleos.gildongi.data.pleos.GildongiTripContext
import dev.klyves.pleos.gildongi.data.pleos.LocalGildongiNavigation
import dev.klyves.pleos.gildongi.data.pleos.LocalNavigationPermission
import dev.klyves.pleos.gildongi.integration.gleo.JourneyGleoAction
import dev.klyves.pleos.gildongi.journey.FileRecentJourneyStore
import dev.klyves.pleos.gildongi.journey.JourneyContextViewModel
import dev.klyves.pleos.gildongi.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.recommendation.GildongiRecommendations
import dev.klyves.pleos.gildongi.recommendation.LocalGildongiRecommendations
import dev.klyves.pleos.gildongi.recommendation.RecommendationCard
import dev.klyves.pleos.gildongi.recommendation.RecommendationCardEntry
import dev.klyves.pleos.gildongi.recommendation.RecommendationMemory
import dev.klyves.pleos.gildongi.startup.AppSplashScreen
import dev.klyves.pleos.gildongi.startup.StartupViewModel
import dev.klyves.pleos.gildongi.ui.GildongiApp
import dev.klyves.pleos.gildongi.ui.theme.GildongiTheme
import dev.klyves.pleos.gildongi.vehicle.VehiclePresentation
import dev.klyves.pleos.kakaonavi.NavigationState
import dev.klyves.pleos.location.PleosLocationClient
import dev.klyves.pleos.vehicle.VehicleMonitor
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var trip: GildongiTripContext
    internal val tripState get() = trip.state
    internal val recommendationOutput get() = recommendations.state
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
    private val recommendations: GildongiRecommendations by lazy {
        GildongiRecommendations(
            context = applicationContext,
            scope = lifecycleScope,
            memory = recommendationMemory,
            snapshot = { trip.state.value.snapshot },
            isParked = ::isParked,
            sdkReady = {
                navigation.navigator.state.phase in setOf(
                    NavigationState.Phase.READY,
                    NavigationState.Phase.GUIDING,
                )
            },
            speechAllowed = ::canReadWithNavigation,
            onRead = ::readRecommendation,
            onOutputChanged = ::checkRecommendationSpeech,
        )
    }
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
            JourneyGleoAction.handle(this, intent, journeyContext, ::onJourneyChanged)
        }
        lifecycleScope.launch {
            journeyContext.state.collect { trip.syncEntry() }
        }
        if (BuildConfig.DEBUG) {
            lifecycleScope.launch {
                trip.state.collect {
                    recommendations.onTripUpdated(it.snapshot)
                    checkRecommendationSpeech()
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
                val serviceState by services.state.collectAsStateWithLifecycle()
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
                                    services.stopSpeech()
                                    onJourneyChanged()
                                }
                            },
                            services = serviceState,
                            onVehiclePermission = {
                                vehiclePermissions.launch(
                                    arrayOf(
                                        VehicleMonitor.SPEED_PERMISSION,
                                        VehicleMonitor.ENERGY_PERMISSION,
                                    ),
                                )
                            },
                            onReadVehicle = services::readVehicleStatus,
                            onStopSpeech = services::stopSpeech,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        services.stopSpeech()
        JourneyGleoAction.handle(this, intent, journeyContext, ::onJourneyChanged)
    }

    private fun readRecommendation(entry: RecommendationCardEntry) {
        if (!canReadWithNavigation()) return
        val text = when (val card = entry.card) {
            is RecommendationCard.Place -> {
                val detour = card.place.detour
                val facts = detour ?: card.place.road
                getString(
                    if (detour ==
                        null
                    ) {
                        R.string.recommendation_speak_road
                    } else {
                        R.string.recommendation_speak_detour
                    },
                    card.place.place.name,
                    facts.meters,
                    facts.seconds,
                )
            }
            is RecommendationCard.Summary -> getString(
                R.string.recommendation_speak_summary,
                card.destination,
                card.remainingMeters,
                card.remainingSeconds,
            )
            is RecommendationCard.Checklist -> return
        }
        services.speakRecommendation(entry.id, text.take(260))
    }

    private fun canReadWithNavigation(): Boolean = navigation.navigator.state.phase !in
        setOf(NavigationState.Phase.ROUTING, NavigationState.Phase.GUIDING)

    private fun checkRecommendationSpeech() {
        val id = services.spokenRecommendation ?: return
        if (!canReadWithNavigation() ||
            !recommendations.canContinueSpeech(id)
        ) {
            services.stopSpeech()
        }
    }

    private fun onJourneyChanged() {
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
