package dev.klyves.pleos.vehicle

import ai.pleos.playground.vehicle.listener.EvBatteryStateOfChargeListener
import ai.pleos.playground.vehicle.listener.FuelPercentListener
import android.car.Car
import android.car.VehiclePropertyIds
import android.car.drivingstate.CarUxRestrictionsManager
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors

/**
 * Foreground, read-only data collection in SI units.
 * App presentation rules belong to the consumer.
 */
class VehicleMonitor(
    context: Context,
    private val collectAdvice: Boolean,
    private val onObservation: (VehicleSnapshot) -> Unit,
    private val onState: (VehicleSnapshot) -> Unit,
) : AutoCloseable {
    constructor(context: Context, onState: (VehicleSnapshot) -> Unit) : this(context, false, {}, onState)
    constructor(context: Context, onObservation: (VehicleSnapshot) -> Unit, onState: (VehicleSnapshot) -> Unit) : this(context, false, onObservation, onState)

    private val context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { task -> Thread(task, "PleosVehicle") }
    private var current: Session? = null
    private var closed = false
    var state = VehicleSnapshot()
        private set

    private class Session {
        @Volatile var active = true

        @Volatile var carEpoch = 0
        var car: Car? = null
        var properties: CarPropertyManager? = null
        var ux: CarUxRestrictionsManager? = null
        var callback: CarPropertyManager.CarPropertyEventCallback? = null
        var sdk: VehicleConnection? = null
        var batteryListener: EvBatteryStateOfChargeListener? = null
        var fuelListener: FuelPercentListener? = null
        var adviceReader: VehicleAdviceReader? = null
    }

    private val freshness = object : Runnable {
        override fun run() {
            if (current == null) return
            val speed = state.speedMetersPerSecond
            val age = SystemClock.elapsedRealtime() - speed.updatedAtMillis
            if (speed.status == SignalStatus.AVAILABLE && age > VEHICLE_SPEED_MAX_AGE_MILLIS) {
                update(state.copy(speedMetersPerSecond = speed.copy(status = SignalStatus.STALE)))
            }
            handler.postDelayed(this, 500)
        }
    }

    fun start() {
        checkMainThread()
        check(!closed)
        if (current != null) return
        val session = Session()
        current = session
        update(VehicleSnapshot())
        handler.postDelayed(freshness, 500)
        val automotive = context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
        if (Build.VERSION.SDK_INT < 29 || !automotive) {
            update(
                VehicleSnapshot(
                    speedMetersPerSecond = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                    gear = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                    rangeMeters = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                    uxRestrictions = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                    batteryPercent = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                    fuelPercent = VehicleSignal(status = SignalStatus.UNSUPPORTED),
                ),
            )
            return
        }
        startCar(session)
        worker.execute { if (session.active) startEnergy(session) }
    }

    @Suppress("NewApi")
    private fun startCar(session: Session) {
        try {
            session.car = Car.createCar(context, handler, Car.CAR_WAIT_TIMEOUT_DO_NOT_WAIT) { car, ready ->
                if (!session.active || current !== session) return@createCar
                val epoch = ++session.carEpoch
                if (!ready) {
                    update(
                        state.copy(
                            speedMetersPerSecond = VehicleSignal(status = SignalStatus.UNAVAILABLE),
                            gear = VehicleSignal(status = SignalStatus.UNAVAILABLE),
                            rangeMeters = VehicleSignal(status = SignalStatus.UNAVAILABLE),
                            uxRestrictions = VehicleSignal(status = SignalStatus.UNAVAILABLE),
                        ),
                    )
                } else {
                    worker.execute {
                        if (session.active && session.carEpoch == epoch) {
                            registerCar(session, car, epoch)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            carFailed(session)
        } catch (_: LinkageError) {
            carFailed(session)
        }
    }

    // registerCallback is the public API on the API 34 Pleos runtime.
    @Suppress("DEPRECATION")
    private fun registerCar(session: Session, car: Car, epoch: Int) {
        fun deliver(action: () -> Unit) {
            post(session) { if (session.carEpoch == epoch) action() }
        }
        try {
            val properties = car.getCarManager(Car.PROPERTY_SERVICE) as CarPropertyManager
            val callback = object : CarPropertyManager.CarPropertyEventCallback {
                override fun onChangeEvent(value: CarPropertyValue<*>) {
                    val available = value.status == CarPropertyValue.STATUS_AVAILABLE
                    val data = if (available) value.value else null
                    val receivedAt = SystemClock.elapsedRealtime()
                    val timestamp = value.timestamp.takeIf { it > 0 }
                    deliver { receive(value.propertyId, data, receivedAt, timestamp) }
                }
                override fun onErrorEvent(propertyId: Int, areaId: Int) {
                    deliver { propertyFailed(propertyId, SignalStatus.ERROR) }
                }
            }
            // Clean up any previous subscription when the same Car reconnects.
            session.callback?.let { runCatching { session.properties?.unregisterCallback(it) } }
            session.properties = properties
            session.callback = callback
            for ((id, permission) in listOf(
                VehiclePropertyIds.PERF_VEHICLE_SPEED to SPEED_PERMISSION,
                VehiclePropertyIds.GEAR_SELECTION to POWERTRAIN_PERMISSION,
                VehiclePropertyIds.RANGE_REMAINING to ENERGY_PERMISSION,
            )) {
                if (!session.active) return
                if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                    deliver { propertyFailed(id, SignalStatus.PERMISSION_REQUIRED) }
                    continue
                }
                try {
                    if (!properties.registerCallback(callback, id, CarPropertyManager.SENSOR_RATE_UI)) {
                        deliver { propertyFailed(id, SignalStatus.UNSUPPORTED) }
                    }
                } catch (_: SecurityException) {
                    deliver { propertyFailed(id, SignalStatus.PERMISSION_REQUIRED) }
                } catch (_: Exception) {
                    deliver { propertyFailed(id, SignalStatus.ERROR) }
                }
            }
            session.ux?.let { runCatching { it.unregisterListener() } }
            val ux = car.getCarManager(Car.CAR_UX_RESTRICTION_SERVICE) as CarUxRestrictionsManager
            session.ux = ux
            ux.registerListener { restrictions ->
                deliver {
                    update(
                        state.copy(
                            uxRestrictions = VehicleSignal.received(
                                VehicleUxRestrictions(restrictions.isRequiresDistractionOptimization, restrictions.activeRestrictions),
                                SystemClock.elapsedRealtime(),
                            ),
                        ),
                    )
                }
            }
            val restrictions = ux.currentCarUxRestrictions
            deliver {
                update(
                    state.copy(
                        uxRestrictions = VehicleSignal.received(
                            VehicleUxRestrictions(restrictions.isRequiresDistractionOptimization, restrictions.activeRestrictions),
                            SystemClock.elapsedRealtime(),
                        ),
                    ),
                )
            }
        } catch (_: Exception) {
            deliver { carFailed(session) }
        }
    }

    private fun receive(id: Int, value: Any?, now: Long, timestamp: Long?) {
        val previous = when (id) {
            VehiclePropertyIds.PERF_VEHICLE_SPEED -> state.speedMetersPerSecond
            VehiclePropertyIds.GEAR_SELECTION -> state.gear
            VehiclePropertyIds.RANGE_REMAINING -> state.rangeMeters
            else -> return
        }
        // The same AAOS measurement may be delivered again from cache.
        if (timestamp != null && previous.sourceElapsedNanos?.let {
                timestamp < it || (timestamp == it && value != null)
            } == true
        ) return
        when (id) {
            VehiclePropertyIds.PERF_VEHICLE_SPEED -> update(
                state.copy(
                    speedMetersPerSecond = VehicleSignal.received(
                        (value as? Float)?.takeIf {
                            it.isFinite()
                        },
                        now,
                        timestamp,
                    ),
                ),
            )
            VehiclePropertyIds.GEAR_SELECTION -> update(
                state.copy(
                    gear = VehicleSignal.received(
                        (value as? Int)?.let {
                            when (it) {
                                4 -> VehicleGear.PARK
                                8 -> VehicleGear.DRIVE
                                2 -> VehicleGear.REVERSE
                                1 -> VehicleGear.NEUTRAL
                                else -> VehicleGear.OTHER
                            }
                        },
                        now,
                        timestamp,
                    ),
                ),
            )
            VehiclePropertyIds.RANGE_REMAINING -> update(
                state.copy(
                    rangeMeters = VehicleSignal.received(
                        (value as? Float)?.takeIf {
                            it.isFinite() &&
                                it >= 0
                        },
                        now,
                        timestamp,
                    ),
                ),
            )
        }
    }

    private fun propertyFailed(id: Int, status: SignalStatus) {
        when (id) {
            VehiclePropertyIds.PERF_VEHICLE_SPEED -> update(state.copy(speedMetersPerSecond = VehicleSignal(status = status)))
            VehiclePropertyIds.GEAR_SELECTION -> update(state.copy(gear = VehicleSignal(status = status)))
            VehiclePropertyIds.RANGE_REMAINING -> update(state.copy(rangeMeters = VehicleSignal(status = status)))
        }
    }

    private fun carFailed(session: Session) {
        if (current !== session || !session.active) return
        update(
            state.copy(
                speedMetersPerSecond = VehicleSignal(status = SignalStatus.ERROR),
                gear = VehicleSignal(status = SignalStatus.ERROR),
                rangeMeters = VehicleSignal(status = SignalStatus.ERROR),
                uxRestrictions = VehicleSignal(status = SignalStatus.ERROR),
            ),
        )
    }

    private fun startEnergy(session: Session) {
        try {
            val connection = VehicleConnection(context)
            session.sdk = connection
            connection.initialize()
            if (collectAdvice) post(session) {
                session.adviceReader = VehicleAdviceReader(
                    connection.api,
                    { action -> enqueue(session, action) },
                    { advice -> if (current === session && session.active) update(state.copy(advice = advice)) },
                ).also { it.start() }
            }
            val battery = connection.api.getEvBattery()
            val fuel = connection.api.getFuel()
            battery.checkEvBatteryStateOfChargeCapabilities(
                onComplete = { config ->
                    if (config.accessType.name !in setOf("READ", "READ_WRITE")) {
                        post(session) { update(state.copy(batteryPercent = VehicleSignal(status = SignalStatus.UNSUPPORTED))) }
                    } else {
                        enqueue(session) {
                            val events = object : EvBatteryStateOfChargeListener {
                                override fun onEvBatteryStateOfChargeUpdated(value: Int?) = post(session) {
                                    update(
                                        state.copy(
                                            batteryPercent = VehicleSignal.received(
                                                value?.takeIf {
                                                    it in 0..100
                                                },
                                                SystemClock.elapsedRealtime(),
                                            ),
                                        ),
                                    )
                                }
                                override fun onFailed(e: Exception) = energyFailed(session, true)
                            }
                            session.batteryListener = events
                            runCatching {
                                battery.registerEvBatteryStateOfCharge(events)
                                battery.getEvBatteryStateOfCharge(events::onEvBatteryStateOfChargeUpdated, events::onFailed)
                            }.onFailure { energyFailed(session, true) }
                        }
                    }
                },
                onFailed = { energyFailed(session, true) },
            )
            fuel.checkFuelPercentCapabilities(
                onComplete = { config ->
                    if (config.accessType.name !in setOf("READ", "READ_WRITE")) {
                        post(session) { update(state.copy(fuelPercent = VehicleSignal(status = SignalStatus.UNSUPPORTED))) }
                    } else {
                        enqueue(session) {
                            val events = object : FuelPercentListener {
                                override fun onFuelPercentUpdated(value: Int?) = post(session) {
                                    update(
                                        state.copy(
                                            fuelPercent = VehicleSignal.received(
                                                value?.takeIf {
                                                    it in 0..100
                                                },
                                                SystemClock.elapsedRealtime(),
                                            ),
                                        ),
                                    )
                                }
                                override fun onFailed(e: Exception) = energyFailed(session, false)
                            }
                            session.fuelListener = events
                            runCatching {
                                fuel.registerFuelPercent(events)
                                fuel.getFuelPercent(events::onFuelPercentUpdated, events::onFailed)
                            }.onFailure { energyFailed(session, false) }
                        }
                    }
                },
                onFailed = { energyFailed(session, false) },
            )
        } catch (_: Exception) {
            energyFailed(session, true)
            energyFailed(session, false)
        }
    }

    private fun energyFailed(session: Session, battery: Boolean) = post(session) {
        if (battery) {
            update(state.copy(batteryPercent = VehicleSignal(status = SignalStatus.UNAVAILABLE)))
        } else {
            update(state.copy(fuelPercent = VehicleSignal(status = SignalStatus.UNAVAILABLE)))
        }
    }

    fun stop() {
        checkMainThread()
        val session = current ?: return
        current = null
        session.active = false
        session.adviceReader?.close()
        handler.removeCallbacks(freshness)
        update(VehicleSnapshot())
        worker.execute {
            session.callback?.let { runCatching { session.properties?.unregisterCallback(it) } }
            runCatching { session.ux?.unregisterListener() }
            runCatching { session.car?.disconnect() }
            session.sdk?.let { connection ->
                session.batteryListener?.let { runCatching { connection.api.getEvBattery().unregisterEvBatteryStateOfCharge(it) } }
                session.fuelListener?.let { runCatching { connection.api.getFuel().unregisterFuelPercent(it) } }
                runCatching { connection.close() }
            }
        }
    }

    override fun close() {
        stop()
        closed = true
        worker.shutdown()
    }
    private fun enqueue(session: Session, action: () -> Unit) {
        post(session) { if (!closed) worker.execute { if (session.active) action() } }
    }
    private fun post(session: Session, action: () -> Unit) {
        handler.post { if (current === session && session.active) action() }
    }
    private fun update(value: VehicleSnapshot) {
        val previous = state
        state = value
        val changed = previous != value
        // Retain freshness internally without continuously recomposing unchanged dashboard text.
        if (previous.speedMetersPerSecond.sameReading(value.speedMetersPerSecond) &&
            previous.gear.sameReading(value.gear) &&
            previous.rangeMeters.sameReading(value.rangeMeters) &&
            previous.batteryPercent.sameReading(value.batteryPercent) &&
            previous.fuelPercent.sameReading(value.fuelPercent) &&
            previous.advice.signals.zip(value.advice.signals).all { (a, b) -> a.sameReading(b) } &&
            previous.uxRestrictions.sameReading(value.uxRestrictions)
        ) {
            if (changed) onObservation(value)
            return
        }
        onState(value)
        onObservation(value)
    }
    private fun VehicleSignal<*>.sameReading(other: VehicleSignal<*>): Boolean = value == other.value && status == other.status
    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper())
    }

    companion object {
        const val SPEED_PERMISSION = "android.car.permission.CAR_SPEED"
        const val ENERGY_PERMISSION = "android.car.permission.CAR_ENERGY"
        const val POWERTRAIN_PERMISSION = "android.car.permission.CAR_POWERTRAIN"
    }
}
