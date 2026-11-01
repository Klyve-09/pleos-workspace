package dev.pleosws.gleosample.radio

import org.junit.Assert.*
import org.junit.Test

class RadioEngineTest {
    private val engine = RadioEngine()

    @Test fun switchingBandChoosesAValidStationAndStopsThePreviousDemo() {
        val result = engine.execute(RadioActions.SWITCH_BAND, mapOf("band" to " am "),
            RadioState(playing = true, searchTerm = "음악"))
        assertEquals(CallbackStatus.SUCCESS, result.status)
        assertEquals(RadioState(Band.AM, 810.0), result.state)
    }

    @Test fun missingRequiredParametersAskForInputWithoutChangingState() {
        val state = RadioState(Band.AM, 1000.0, true)
        RadioActions.all.forEach { action ->
            val result = engine.execute(action, emptyMap(), state)
            assertEquals(action, CallbackStatus.ASKING, result.status)
            assertEquals(state, result.state)
        }
    }

    @Test fun invalidBandDoesNotFallBackToFm() {
        val state = RadioState(Band.AM, 810.0)
        val result = engine.execute(RadioActions.SWITCH_BAND, mapOf("band" to "DAB"), state)
        assertEquals(CallbackStatus.FAIL, result.status)
        assertEquals(state, result.state)
    }

    @Test fun fmKilohertzInputIsConvertedToMegahertz() {
        val result = engine.execute(RadioActions.PLAY_FREQUENCY, mapOf("frequency" to 91900), RadioState())
        assertEquals(CallbackStatus.SUCCESS, result.status)
        assertEquals(91.9, result.state.frequency, .0001)
        assertEquals(Band.FM, result.state.band)
        assertTrue(result.state.playing)
    }

    @Test fun amFrequencySelectsTheAmBandWithoutDependingOnThePreviousBand() {
        val result = engine.execute(RadioActions.PLAY_FREQUENCY, mapOf("frequency" to 810.0), RadioState())
        assertEquals(Band.AM, result.state.band)
        assertEquals("샘플 AM 뉴스", result.state.station.name)
    }

    @Test fun numericTextFromIntentExtrasIsAccepted() {
        val result = engine.execute(RadioActions.PLAY_FREQUENCY, mapOf("frequency" to " 95.9 "), RadioState())
        assertEquals(CallbackStatus.SUCCESS, result.status)
        assertEquals(95.9, result.state.frequency, .0001)
    }

    @Test fun invalidAndNonFiniteFrequenciesNeverMutateTheRadio() {
        val state = RadioState(Band.AM, 1000.0, true)
        listOf<Any>(true, "not-a-number", Double.NaN, Double.POSITIVE_INFINITY, -1, 20000).forEach { value ->
            val result = engine.execute(RadioActions.PLAY_FREQUENCY, mapOf("frequency" to value), state)
            assertEquals(value.toString(), CallbackStatus.FAIL, result.status)
            assertEquals(state, result.state)
        }
    }

    @Test fun multipleMatchesAskForASelectionAndReturnTheCandidateStations() {
        val result = engine.execute(RadioActions.SEARCH_STATION, mapOf("searchTerm" to "뉴스"), RadioState())
        assertEquals(CallbackStatus.ASKING, result.status)
        assertEquals(2, result.data.size)
        assertEquals("뉴스", result.state.searchTerm)
        assertFalse(result.state.playing)
    }

    @Test fun emptyResultsAreASuccessfulSearchWithAnEmptyResultList() {
        val result = engine.execute(RadioActions.SEARCH_STATION, mapOf("searchTerm" to "없는 방송국"), RadioState())
        assertEquals(CallbackStatus.SUCCESS, result.status)
        assertTrue(result.data.isEmpty())
    }

    @Test fun aSearchCanFindAFrequencyGivenInKilohertz() {
        val result = engine.execute(RadioActions.SEARCH_STATION, mapOf("searchTerm" to "91900"), RadioState())
        assertEquals(1, result.data.size)
        assertEquals("샘플 음악", result.data.single()["stationName"])
    }

    @Test fun actionNamesAcceptOnlyBareOrThisApplicationPackagePrefixes() {
        assertEquals(RadioActions.SWITCH_BAND,
            RadioActions.normalize("dev.sample." + RadioActions.SWITCH_BAND, "dev.sample"))
        assertEquals(RadioActions.SWITCH_BAND, RadioActions.normalize(RadioActions.SWITCH_BAND, "dev.sample"))
        assertNull(RadioActions.normalize("another.package." + RadioActions.SWITCH_BAND, "dev.sample"))
        assertNull(RadioActions.normalize("UNKNOWN", "dev.sample"))
    }

    @Test fun unsupportedActionsCannotChangeTheRadio() {
        val state = RadioState(Band.AM, 810.0)
        val result = engine.execute("UNKNOWN", mapOf("band" to "FM"), state)
        assertEquals(CallbackStatus.FAIL, result.status)
        assertEquals(state, result.state)
    }

    @Test fun customFrequenciesAreRepresentedWithoutInventingAStation() {
        val result = engine.execute(RadioActions.PLAY_FREQUENCY, mapOf("frequency" to 100.55), RadioState())
        assertEquals("사용자 주파수", result.state.station.name)
        assertEquals("100.55", frequencyText(result.state.frequency))
    }
}
