package dev.klyves.pleos.gildongi.context.engine

import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleSignal
import org.junit.Assert.assertEquals
import org.junit.Test

class ObservedDrivingTimeTest {
    @Test
    fun countsOnlyFreshMovingIntervalsAndNeverTheUnobservedGap() {
        val time = ObservedDrivingTime()
        time.observe(speed(1_000), 1_000)
        time.observe(speed(2_000), 2_000)
        time.observe(speed(2_000), 2_500)
        assertEquals(1_000L, time.millis)
        time.observe(speed(10_000), 10_000)
        assertEquals(1_000L, time.millis)
        time.observe(speed(11_000, 0f), 11_000)
        time.observe(speed(12_000), 12_000)
        assertEquals(1_000L, time.millis)
        time.observe(speed(13_000), 13_000)
        assertEquals(2_000L, time.millis)
    }

    @Test
    fun staleAndInvalidObservationsBreakTheCountingInterval() {
        val time = ObservedDrivingTime()
        time.observe(speed(1_000), 1_000)
        time.observe(speed(1_000).copy(status = SignalStatus.STALE), 4_001)
        time.observe(speed(2_000), 2_000)
        assertEquals(0L, time.millis)
        time.observe(speed(3_000, Float.NaN), 3_000)
        time.observe(speed(4_000), 4_000)
        assertEquals(0L, time.millis)
        time.observe(speed(5_000), 8_001)
        time.observe(speed(6_000), 6_000)
        assertEquals(0L, time.millis)
    }

    private fun speed(at: Long, value: Float = 10f) =
        VehicleSignal(value, SignalStatus.AVAILABLE, at)
}
