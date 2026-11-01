package dev.pleosws.gleosample.radio

import android.annotation.SuppressLint
import android.content.Context
import android.util.AtomicFile
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Small, process-local demo state. diagnostics.json is readable through run-as in debug builds. */
class RadioStore(context: Context) {
    private val context = context.applicationContext
    val preferences = this.context.getSharedPreferences("sample_radio", Context.MODE_PRIVATE)

    fun state(): RadioState = runCatching {
        val band = Band.valueOf(preferences.getString("band", "FM")!!)
        RadioState(
            band = band,
            frequency = preferences.getString("frequency", "91.9")!!.toDouble().also { require(it.isFinite()) },
            playing = preferences.getBoolean("playing", false),
            searchTerm = preferences.getString("searchTerm", "")!!
        )
    }.getOrDefault(RadioState())

    fun mode(): CallbackMode = CallbackMode.entries.firstOrNull {
        it.wireValue == preferences.getString("mode", "voice")
    } ?: CallbackMode.VOICE

    @SuppressLint("ApplySharedPref")
    fun saveState(state: RadioState) {
        check(preferences.edit().putString("band", state.band.name)
            .putString("frequency", state.frequency.toString())
            .putBoolean("playing", state.playing)
            .putString("searchTerm", state.searchTerm).commit())
    }

    @SuppressLint("ApplySharedPref")
    fun setMode(mode: CallbackMode) {
        check(preferences.edit().putString("mode", mode.wireValue).commit())
        writeDiagnostics()
    }

    fun events(): JSONArray = runCatching {
        JSONArray(preferences.getString("events", "[]"))
    }.getOrDefault(JSONArray())

    @SuppressLint("ApplySharedPref")
    fun record(event: JSONObject) {
        val id = preferences.getLong("sequence", 0) + 1
        event.put("id", id).put("timestampMs", System.currentTimeMillis())
        val old = events()
        val next = JSONArray().put(event)
        for (index in 0 until minOf(old.length(), 19)) next.put(old.getJSONObject(index))
        check(preferences.edit().putLong("sequence", id).putString("events", next.toString()).commit())
        writeDiagnostics()
    }

    @SuppressLint("ApplySharedPref")
    fun reset() {
        check(preferences.edit().clear().commit())
        writeDiagnostics()
    }

    fun diagnostics(): JSONObject {
        val state = state()
        val history = events()
        return JSONObject().put("packageName", context.packageName)
            .put("state", JSONObject().put("band", state.band.name)
                .put("frequency", state.frequency).put("playing", state.playing)
                .put("searchTerm", state.searchTerm).put("stationName", state.station.name))
            .put("callbackMode", mode().wireValue)
            .put("sequence", preferences.getLong("sequence", 0))
            .put("lastEvent", history.optJSONObject(0) ?: JSONObject.NULL)
            .put("events", history)
    }

    fun writeDiagnostics() {
        val file = AtomicFile(File(context.filesDir, "diagnostics.json"))
        runCatching {
            val output = file.startWrite()
            try {
                output.write(diagnostics().toString(2).toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
            } catch (failure: Exception) {
                file.failWrite(output)
                throw failure
            }
        }.onFailure { Log.e("GleoSample", "Could not write the local diagnostic snapshot", it) }
    }
}
