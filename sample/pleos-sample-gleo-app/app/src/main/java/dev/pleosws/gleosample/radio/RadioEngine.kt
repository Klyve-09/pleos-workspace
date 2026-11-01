package dev.pleosws.gleosample.radio

import java.math.BigDecimal
import java.util.Locale
import kotlin.math.abs

enum class Band(val unit: String) { FM("MHz"), AM("kHz") }
enum class CallbackStatus(val wireValue: String) {
    SUCCESS("success"), ASKING("asking"), FAIL("fail")
}
enum class CallbackMode(val wireValue: String, val label: String) {
    VOICE("voice", "음성"), BEEP("beep", "효과음"), SILENT("silent", "무음")
}

data class Station(val band: Band, val frequency: Double, val name: String) {
    val frequencyLabel: String get() = frequencyText(frequency) + " " + band.unit
    fun asData(): Map<String, Any> = mapOf(
        "frequencyBand" to band.name, "frequency" to frequency,
        "unit" to band.unit, "stationName" to name, "simulation" to true
    )
}

data class RadioState(
    val band: Band = Band.FM,
    val frequency: Double = 91.9,
    val playing: Boolean = false,
    val searchTerm: String = ""
) {
    val station: Station get() = DemoStations.all.firstOrNull {
        it.band == band && abs(it.frequency - frequency) < 0.0001
    } ?: Station(band, frequency, "사용자 주파수")
}

object DemoStations {
    val all = listOf(
        Station(Band.FM, 91.9, "샘플 음악"),
        Station(Band.FM, 95.9, "샘플 뉴스"),
        Station(Band.FM, 107.7, "샘플 드라이브"),
        Station(Band.AM, 810.0, "샘플 AM 뉴스"),
        Station(Band.AM, 1000.0, "샘플 AM 음악")
    )

    fun search(term: String): List<Station> {
        val query = term.trim().lowercase(Locale.ROOT).replace(" ", "")
        return all.filter { station ->
            station.name.lowercase(Locale.ROOT).replace(" ", "").contains(query) ||
                station.band.name.lowercase(Locale.ROOT) == query ||
                station.frequencyLabel.lowercase(Locale.ROOT).replace(" ", "").contains(query) ||
                (station.band == Band.FM && frequencyText(station.frequency * 1000) == query)
        }
    }
}

object RadioActions {
    const val SWITCH_BAND = "SWITCH_SAMPLE_BAND"
    const val SEARCH_STATION = "SEARCH_SAMPLE_STATION"
    const val PLAY_FREQUENCY = "PLAY_SAMPLE_FREQUENCY"
    val all = setOf(SWITCH_BAND, SEARCH_STATION, PLAY_FREQUENCY)
    val parameters = mapOf(
        SWITCH_BAND to setOf("band"),
        SEARCH_STATION to setOf("searchTerm"),
        PLAY_FREQUENCY to setOf("frequency")
    )

    fun normalize(raw: String?, packageName: String): String? {
        val value = raw?.removePrefix(packageName + ".") ?: return null
        return value.takeIf { it in all }
    }
}

data class RadioResult(
    val status: CallbackStatus,
    val message: String,
    val summary: String,
    val state: RadioState,
    val data: List<Map<String, Any>> = emptyList()
)

/** Pure application behavior shared by local controls and external Gleo Actions. */
class RadioEngine {
    fun execute(action: String, parameters: Map<String, Any?>, state: RadioState): RadioResult =
        when (action) {
            RadioActions.SWITCH_BAND -> switchBand(parameters, state)
            RadioActions.SEARCH_STATION -> search(parameters, state)
            RadioActions.PLAY_FREQUENCY -> tune(parameters, state)
            else -> fail(state, "The requested sample action is not supported.", "지원하지 않는 Action입니다.")
        }

    private fun switchBand(input: Map<String, Any?>, state: RadioState): RadioResult {
        val value = input["band"] ?: return asking(state, "Please specify FM or AM.", "FM 또는 AM을 알려 주세요.")
        val band = (value as? String)?.trim()?.uppercase(Locale.ROOT)
            ?.let { name -> Band.entries.firstOrNull { it.name == name } }
            ?: return fail(state, "The band must be FM or AM.", "밴드는 FM 또는 AM이어야 합니다.")
        val next = RadioState(band, DemoStations.all.first { it.band == band }.frequency)
        return RadioResult(CallbackStatus.SUCCESS,
            "Switched the Sample Radio demonstration to the " + band.name + " band.",
            band.name + "으로 전환했습니다.", next, listOf(next.station.asData()))
    }

    private fun search(input: Map<String, Any?>, state: RadioState): RadioResult {
        val value = input["searchTerm"]
        if (value == null || (value is String && value.isBlank())) {
            return asking(state, "Please provide a station name, band, or frequency.", "찾을 방송국이나 주파수를 알려 주세요.")
        }
        val term = (value as? String)?.trim()
            ?: return fail(state, "The search term must be text.", "검색어는 문자열이어야 합니다.")
        if (term.length > 120) return fail(state, "The search term is too long.", "검색어는 120자 이내로 입력해 주세요.")
        val matches = DemoStations.search(term)
        return RadioResult(if (matches.size > 1) CallbackStatus.ASKING else CallbackStatus.SUCCESS,
            if (matches.size > 1) "Multiple demonstration stations match. Please choose a frequency."
            else "Found " + matches.size + " matching demonstration stations. No broadcast audio is played.",
            "방송국 " + matches.size + "개를 찾았습니다." + if (matches.size > 1) " 주파수를 골라 주세요." else "",
            state.copy(searchTerm = term),
            matches.map { it.asData() })
    }

    private fun tune(input: Map<String, Any?>, state: RadioState): RadioResult {
        val value = input["frequency"]
            ?: return asking(state, "Please specify a radio frequency.", "선택할 주파수를 알려 주세요.")
        val frequency = when (value) {
            is Number -> value.toDouble()
            is String -> value.trim().toDoubleOrNull()
            else -> null
        }
        if (frequency == null || !frequency.isFinite()) {
            return fail(state, "The frequency must be a finite number.", "올바른 숫자 주파수를 입력해 주세요.")
        }
        val (band, normalized) = when (frequency) {
            in 87.5..108.0 -> Band.FM to frequency
            in 87500.0..108000.0 -> Band.FM to frequency / 1000
            in 531.0..1602.0 -> Band.AM to frequency
            else -> return fail(state,
                "The demonstration supports FM 87.5 to 108 MHz or AM 531 to 1602 kHz.",
                "데모 범위는 FM 87.5–108 MHz, AM 531–1602 kHz입니다.")
        }
        val next = RadioState(band, normalized, playing = true)
        return RadioResult(CallbackStatus.SUCCESS,
            "Selected " + next.station.frequencyLabel + " in the Sample Radio demonstration. No broadcast audio is played.",
            next.station.frequencyLabel + " 데모 재생을 시작했습니다.",
            next, listOf(next.station.asData() + ("playing" to true)))
    }

    private fun asking(state: RadioState, message: String, summary: String) =
        RadioResult(CallbackStatus.ASKING, message, summary, state)
    private fun fail(state: RadioState, message: String, summary: String) =
        RadioResult(CallbackStatus.FAIL, message, summary, state)
}

fun frequencyText(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
