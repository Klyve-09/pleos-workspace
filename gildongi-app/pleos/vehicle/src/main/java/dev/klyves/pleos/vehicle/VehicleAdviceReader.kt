package dev.klyves.pleos.vehicle

import ai.pleos.playground.vehicle.Vehicle
import ai.pleos.playground.vehicle.api.model.capability.CapabilityConfig
import ai.pleos.playground.vehicle.constant.control.OilLevelState
import ai.pleos.playground.vehicle.constant.control.WiperState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Uses the monitor's existing SDK connection and worker. No writes, reflection or private APIs. */
internal class VehicleAdviceReader(
    private val api: Vehicle,
    private val execute: (() -> Unit) -> Unit,
    private val publish: (VehicleAdviceSnapshot) -> Unit,
) : AutoCloseable {
    private val handler = Handler(Looper.getMainLooper())
    private var active = true
    private var generation = 0L
    private var snapshot = VehicleAdviceSnapshot(
        // SDK 2.3.2 maps occupancy == 1 to true, whereas the verified service reports
        // vacant=1 / occupied=2. Do not turn vacant seats into a companion recommendation.
        occupiedSeatAreas = VehicleSignal(status = SignalStatus.UNSUPPORTED),
    )
    private val refresh = object : Runnable {
        override fun run() {
            if (!active) return
            poll()
            handler.postDelayed(this, 10_000)
        }
    }

    fun start() { handler.post(refresh) }

    private fun poll() {
        ++generation
        val odometer = api.getOdometer()
        sample<Int>({ s, v -> s.copy(drivingMinutes = v) }) { done, fail ->
            odometer.checkTripCurrentDrivingTimeCapabilities({ config ->
                if (readable(config, fail)) {
                    odometer.getTripCurrentDrivingTime({ done(it?.takeIf { v -> v >= 0 }) }, fail)
                }
            }, fail)
        }
        val safety = api.getSafety()
        sample<Boolean>({ s, v -> s.copy(washerFluidLow = v) }) { done, fail ->
            safety.checkLowWasherFluidWarningStateCapabilities({ config ->
                if (readable(config, fail)) safety.hasLowWasherFluidWarning(done, fail)
            }, fail)
        }
        sample<VehicleFluidLevel>({ s, v -> s.copy(engineOil = v) }) { done, fail ->
            safety.checkEngineOilLevelStateCapabilities({ config, _ ->
                if (readable(config, fail)) safety.getEngineOilLevelState({ done(it.toLevel()) }, fail)
            }, fail)
        }
        sample<VehicleFluidLevel>({ s, v -> s.copy(brakeFluid = v) }) { done, fail ->
            safety.checkBrakeFluidLevelStateCapabilities({ config, _ ->
                if (readable(config, fail)) safety.getBrakeFluidLevelState({ done(it.toLevel()) }, fail)
            }, fail)
        }
        val door = api.getDoor()
        sample<Boolean>({ s, v -> s.copy(doorsOpen = v) }) { done, fail ->
            door.checkDoorPositionCapabilities({ config, areas ->
                if (readable(config, fail)) {
                    readMany(areas.entries.toList(), { (area, bounds), next, error ->
                        door.getCurrentDoorPosition(area, { value ->
                            next(value?.takeIf { it in bounds.minValue..bounds.maxValue }?.let { it > bounds.minValue })
                        }, error)
                    }, { it.any { open -> open } }, done, fail)
                }
            }, fail)
        }
        val window = api.getWindow()
        sample<Boolean>({ s, v -> s.copy(windowsOpen = v) }) { done, fail ->
            window.checkWindowPositionCapabilities({ config, areas ->
                if (readable(config, fail)) {
                    readMany(areas.entries.toList(), { (area, bounds), next, error ->
                        window.getCurrentWindowPosition(area, { value ->
                            next(value?.takeIf { it in bounds.minValue..bounds.maxValue }?.let { it > bounds.minValue })
                        }, error)
                    }, { it.any { open -> open } }, done, fail)
                }
            }, fail)
        }
        val wiper = api.getWiper()
        sample<Boolean>({ s, v -> s.copy(wipersActive = v) }) { done, fail ->
            wiper.checkWiperStateCapabilities({ config, areas ->
                if (readable(config, fail)) {
                    readMany(areas.keys.toList(), { area, next, error ->
                        wiper.getCurrentWiperState(area, { state ->
                            next(when (state) { WiperState.ON -> true; WiperState.OFF -> false; else -> null })
                        }, error)
                    }, { it.any { moving -> moving } }, done, fail)
                }
            }, fail)
        }
        val hvac = api.getHVAC()
        sample<Float>({ s, v -> s.copy(cabinCelsius = v) }) { done, fail ->
            hvac.checkHvacTemperatureCurrentCapabilities({ config, areas ->
                if (readable(config, fail)) {
                    // The hottest supported area is a conservative cue for checking cooling.
                    readMany(areas, { area, next, error ->
                        hvac.getHvacTemperatureCurrent(area, { value ->
                            next(value?.takeIf { it.isFinite() && it in -50f..80f })
                        }, error)
                    }, { it.max() }, done, fail)
                }
            }, fail)
        }
    }

    private fun readable(config: CapabilityConfig, fail: (Exception) -> Unit): Boolean {
        val supported = config.accessType.name in setOf("READ", "READ_WRITE")
        if (!supported) fail(UnsupportedOperationException())
        return supported
    }

    private fun <T> sample(
        reduce: (VehicleAdviceSnapshot, VehicleSignal<T>) -> VehicleAdviceSnapshot,
        read: ((T?) -> Unit, (Exception) -> Unit) -> Unit,
    ) {
        val epoch = generation
        var completed = false
        val timeout = Runnable {
            if (!active || generation != epoch || completed) return@Runnable
            completed = true
            snapshot = reduce(snapshot, VehicleSignal(status = SignalStatus.UNAVAILABLE))
            publish(snapshot)
        }
        fun finish(value: T?, status: SignalStatus) {
            handler.post {
                if (!active || generation != epoch || completed) return@post
                completed = true
                handler.removeCallbacks(timeout)
                snapshot = reduce(snapshot, VehicleSignal(value, status, SystemClock.elapsedRealtime()))
                publish(snapshot)
            }
        }
        val fail: (Exception) -> Unit = { error ->
            finish(null, when (error) {
                is SecurityException -> SignalStatus.PERMISSION_REQUIRED
                is UnsupportedOperationException -> SignalStatus.UNSUPPORTED
                else -> SignalStatus.UNAVAILABLE
            })
        }
        handler.postDelayed(timeout, 4_000)
        execute {
            try {
                read({ finish(it, if (it == null) SignalStatus.UNAVAILABLE else SignalStatus.AVAILABLE) }, fail)
            } catch (error: Exception) { fail(error) }
        }
    }

    private fun <A, T : Any, R> readMany(
        areas: List<A>,
        read: (A, (T?) -> Unit, (Exception) -> Unit) -> Unit,
        combine: (List<T>) -> R,
        done: (R?) -> Unit,
        fail: (Exception) -> Unit,
    ) {
        if (areas.isEmpty() || areas.size > 16) { fail(UnsupportedOperationException()); return }
        val values = mutableMapOf<Int, T>()
        var finished = false
        areas.forEachIndexed { index, area ->
            execute {
                try {
                    read(area, { value ->
                        handler.post {
                            if (!active || finished || index in values) return@post
                            if (value == null) {
                                finished = true
                                done(null)
                            } else {
                                values[index] = value
                                if (values.size == areas.size) {
                                    finished = true
                                    done(combine(values.values.toList()))
                                }
                            }
                        }
                    }, fail)
                } catch (error: Exception) { fail(error) }
            }
        }
    }

    override fun close() {
        active = false
        ++generation
        handler.removeCallbacksAndMessages(null)
    }

    private fun OilLevelState?.toLevel(): VehicleFluidLevel? = when (this) {
        OilLevelState.NORMAL -> VehicleFluidLevel.NORMAL
        OilLevelState.LOW -> VehicleFluidLevel.LOW
        OilLevelState.HIGH -> VehicleFluidLevel.HIGH
        OilLevelState.CRITICALLY_LOW -> VehicleFluidLevel.CRITICALLY_LOW
        else -> null
    }
}
