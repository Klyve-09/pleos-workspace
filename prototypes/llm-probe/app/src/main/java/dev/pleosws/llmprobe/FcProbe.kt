package dev.pleosws.llmprobe

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.tool
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val TAG = "FcProbe"

private class Fn(private val json: String) : OpenApiTool {
    override fun getToolDescriptionJsonString() = json
    override fun execute(paramsJsonString: String) = "{\"ok\":true}"
}

private fun fn(name: String, desc: String, params: String = "", required: String = "") = Fn(
    """{"name":"$name","description":"$desc","parameters":{"type":"object","properties":{$params},"required":[$required]}}"""
)

private val TOOLS = listOf(
    fn("select_stop", "Choose the rest area or stop where the car will stop next.",
        "\"name\":{\"type\":\"string\",\"description\":\"Name of the rest area or stop\"}", "\"name\""),
    fn("skip_stop", "Skip the next planned stop and keep driving."),
    fn("add_checklist_item", "Add an item to the stop checklist.",
        "\"item\":{\"type\":\"string\",\"description\":\"Checklist item to add\"}", "\"item\""),
    fn("start_navigation", "Start route guidance to a destination.",
        "\"destination\":{\"type\":\"string\",\"description\":\"Destination name\"}", "\"destination\""),
    fn("read_summary", "Read aloud the trip summary: remaining time, distance and next stop."),
    fn("set_charge_target", "Set the target battery charge percentage for the next charging stop.",
        "\"percent\":{\"type\":\"integer\",\"description\":\"Target battery percent, 50 to 100\"}", "\"percent\""),
    fn("dismiss_card", "Close the card currently shown on the screen."),
)

private val CALL = Regex("<start_function_call>(?:call:)?(\\w+)\\{(.*?)\\}<end_function_call>")
private val STRICT = Regex("<start_function_call>call:\\w+\\{.*?\\}<end_function_call>")

private const val SYSTEM = "You are a model that can do function calling with the following functions"

object FcProbe {
    @OptIn(ExperimentalApi::class)
    fun run(model: String, casesPath: String, threads: Int, filesDir: File, cacheDir: String) {
        ExperimentalFlags.enableBenchmark = true
        Log.i(TAG, "START model=$model cases=$casesPath threads=$threads pssKb=${Debug.getPss()}")
        val t0 = SystemClock.elapsedRealtime()
        val engine = Engine(EngineConfig(modelPath = model, backend = Backend.CPU(threadCount = threads),
            cacheDir = cacheDir, maxNumTokens = 1024))
        engine.initialize()
        Log.i(TAG, "LOADED ms=${SystemClock.elapsedRealtime() - t0} pssKb=${Debug.getPss()}")
        val cases = File(casesPath).readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split('\t') }
        val st5 = mutableMapOf<String, Int>()
        val stats = mutableMapOf<String, IntArray>() // lang -> [total, nameOk, argOk, noCall, broken]
        var totalWall = 0L
        var decodeRates = mutableListOf<Double>()
        var ttfts = mutableListOf<Double>()
        for ((idx, c) in cases.withIndex()) {
            val (lang, utt, expName, expArg) = c
            val st = stats.getOrPut(lang) { IntArray(5) }
            st[0]++
            val cfg = ConversationConfig(
                systemInstruction = Contents.of(SYSTEM),
                tools = TOOLS.map { tool(it) },
                samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                automaticToolCalling = false,
            )
            engine.createConversation(cfg).use { conv ->
                val t1 = SystemClock.elapsedRealtime()
                val reply = runCatching { conv.sendMessage(utt) }
                val wall = SystemClock.elapsedRealtime() - t1
                totalWall += wall
                val b = runCatching { conv.getBenchmarkInfo() }.getOrNull()
                b?.let { decodeRates += it.lastDecodeTokensPerSecond; ttfts += it.timeToFirstTokenInSecond }
                val msg = reply.getOrNull()
                val calls = msg?.toolCalls.orEmpty()
                val text = msg?.toString()?.replace("\n", "\\n") ?: "ERR ${reply.exceptionOrNull()}"
                val raw = msg?.toString() ?: ""
                // LiteRT-LM 0.16.1 leaves FunctionGemma calls as text, so parse the documented format ourselves.
                val m = CALL.find(raw)
                val call = calls.firstOrNull()
                val gotName = call?.name ?: m?.groupValues?.get(1) ?: ""
                val gotArgs = call?.arguments?.values?.joinToString("|") { it.toString() }
                    ?: m?.groupValues?.get(2)?.replace("<escape>", "") ?: ""
                val strict = STRICT.matches(raw.trim())
                if (strict) st5[lang] = (st5[lang] ?: 0) + 1
                val nameOk = gotName == expName
                val argOk = nameOk && (expArg == "-" || gotArgs.lowercase().contains(expArg.lowercase()))
                if (nameOk) st[1]++
                if (argOk) st[2]++
                if (gotName.isEmpty()) st[3]++
                if (raw.contains("function_call") && !strict) st[4]++
                Log.i(TAG, "CASE ${idx + 1} lang=$lang wallMs=$wall ttft=${b?.let { "%.2f".format(it.timeToFirstTokenInSecond) }} decode=${b?.lastDecodeTokenCount}tok@${b?.let { "%.1f".format(it.lastDecodeTokensPerSecond) }}/s exp=$expName($expArg) got=$gotName($gotArgs) nameOk=$nameOk argOk=$argOk strict=$strict utt=$utt")
                Log.i(TAG, "OUT ${idx + 1} $text")
            }
        }
        for ((lang, st) in stats) Log.i(TAG, "SUMMARY lang=$lang total=${st[0]} nameOk=${st[1]} argOk=${st[2]} noCall=${st[3]} notStrictSingleCall=${st[4]} strictSingleCall=${st5[lang] ?: 0}")
        Log.i(TAG, "TIMING meanWallMs=${totalWall / cases.size} meanTtft=${"%.2f".format(ttfts.average())} meanDecode=${"%.1f".format(decodeRates.average())}tok/s pssKb=${Debug.getPss()}")
        Log.i(TAG, "DONE")
        File(filesDir, "fc-done").writeText("done")
        Thread.sleep(60_000) // keep engine alive for dumpsys meminfo
        engine.close()
    }

    fun net() {
        try {
            val c = URL("https://huggingface.co").openConnection() as HttpsURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 10_000
            val code = c.responseCode
            Log.i(TAG, "NET https://huggingface.co code=$code cipher=${c.cipherSuite} bytes=${c.inputStream.readBytes().size}")
            c.disconnect()
        } catch (t: Throwable) {
            Log.e(TAG, "NET FAIL ${t.javaClass.name}: ${t.message}", t)
        }
    }
}
