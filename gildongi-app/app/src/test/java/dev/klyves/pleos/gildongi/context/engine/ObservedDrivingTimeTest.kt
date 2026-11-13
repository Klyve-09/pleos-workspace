package dev.klyves.pleos.gildongi.context.engine

import dev.klyves.pleos.vehicle.SignalStatus
import dev.klyves.pleos.vehicle.VehicleSignal
import org.junit.Assert.assertEquals
import org.junit.Test

// 범위: 누적기 하나에 수동 시각·차속을 전달한다. 실제 수집 세션·여정 변경에 따른 초기화와 Agent의 120분 기준까지 연결하지 않는다.
class ObservedDrivingTimeTest {
    // 검증: 새 이동 관측의 양 끝이 확인된 짧은 구간만 합산하고 중복 관측·8초 공백·정차를 끼운 구간은 더하지 않는다.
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

    // 검증: 같은 차속 캐시가 STALE로 바뀌면 누적을 끊고 이후 새 이동 관측 두 개가 모인 구간부터 다시 합산한다.
    @Test
    fun staleStatusBreaksTheCountingIntervalWithoutRewindingTime() {
        val time = ObservedDrivingTime()
        time.observe(speed(1_000), 1_000)
        time.observe(speed(2_000), 2_000)
        assertEquals(1_000L, time.millis)
        time.observe(speed(2_000).copy(status = SignalStatus.STALE), 3_000)
        time.observe(speed(4_000), 4_000)
        assertEquals(1_000L, time.millis)
        time.observe(speed(5_000), 5_000)
        assertEquals(2_000L, time.millis)
    }

    // 검증: NaN 차속이 끼어든 양쪽 구간을 제외하고 유효한 새 이동 관측 사이의 시간만 다시 누적한다.
    @Test
    fun invalidSpeedBreaksTheCountingIntervalWithoutRewindingTime() {
        val time = ObservedDrivingTime()
        time.observe(speed(1_000), 1_000)
        time.observe(speed(2_000), 2_000)
        time.observe(speed(3_000, Float.NaN), 3_000)
        time.observe(speed(4_000), 4_000)
        assertEquals(1_000L, time.millis)
        time.observe(speed(5_000), 5_000)
        assertEquals(2_000L, time.millis)
    }

    // 검증: AVAILABLE이어도 원본 시각이 3,001ms 지난 관측은 누적하지 않으며 이후 신선한 이동 구간부터 다시 합산한다.
    @Test
    fun expiredObservationBreaksTheCountingIntervalWithoutRewindingTime() {
        val time = ObservedDrivingTime()
        time.observe(speed(1_000), 1_000)
        time.observe(speed(2_000), 2_000)
        time.observe(speed(3_000), 6_001)
        assertEquals(1_000L, time.millis)
        time.observe(speed(6_500), 6_500)
        assertEquals(1_000L, time.millis)
        time.observe(speed(7_000), 7_000)
        assertEquals(1_500L, time.millis)
    }

    private fun speed(at: Long, value: Float = 10f) =
        VehicleSignal(value, SignalStatus.AVAILABLE, at)
}
