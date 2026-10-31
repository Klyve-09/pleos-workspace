package dev.pleosws.llmprobe

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Debug
import android.os.SystemClock
import android.util.Log
import android.widget.TextView
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalApi
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import org.json.JSONObject
import kotlin.concurrent.thread

private const val TAG = "LlmProbe"

private const val SYSTEM = "너는 가족 여행 차량의 AI 비서다. 차량 상황을 보고 다음 정차 계획을 JSON 객체 하나로만 답한다. " +
    "다른 말은 쓰지 않는다. 형식: {\"stop\": 정차할 휴게소 이름, \"reason\": 이유 한 문장, " +
    "\"actions\": [정차해서 할 일 목록], \"speak\": 운전자에게 소리로 읽어 줄 짧은 한 문장}"

private const val SITUATION = "상황: 가족 5명 탑승, 강릉까지 남은 거리 180km, 주행 가능 거리 150km, 배터리 41%, " +
    "경로 위 휴게소: 횡성(40km 앞, 급속충전 있음), 평창(95km 앞, 충전 없음), 현재 14:10. 다음에 어디서 멈춰야 하나?"

private const val SCHEMA = """{"type":"object","properties":{"stop":{"type":"string"},"reason":{"type":"string"},"actions":{"type":"array","items":{"type":"string"}},"speak":{"type":"string"}},"required":["stop","reason","actions","speak"]}"""

class MainActivity : Activity() {
    @Volatile private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "LLM Probe: adb shell am start ... --es model <path>" })
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    @OptIn(ExperimentalApi::class)
    private fun handle(intent: Intent) {
        if (intent.getBooleanExtra("net", false)) { thread(name = "net") { FcProbe.net() }; return }
        intent.getStringExtra("fc")?.let { fcModel ->
            if (running) { Log.w(TAG, "busy"); return }
            running = true
            thread(name = "fc") {
                try { FcProbe.run(fcModel, intent.getStringExtra("cases")!!, intent.getIntExtra("threads", 4), filesDir, cacheDir.path) }
                catch (t: Throwable) { Log.e("FcProbe", "FAIL ${t.javaClass.name}: ${t.message}", t) }
                finally { running = false }
            }
            return
        }
        val model = intent.getStringExtra("model") ?: return
        if (running) { Log.w(TAG, "busy"); return }
        val runs = intent.getIntExtra("runs", 5)
        val json = intent.getBooleanExtra("json", true)
        val noThink = intent.getBooleanExtra("nothink", false)
        val threads = intent.getIntExtra("threads", 4)
        running = true
        thread(name = "llm") {
            try {
                ExperimentalFlags.enableBenchmark = true
                Log.i(TAG, "START model=$model runs=$runs json=$json nothink=$noThink threads=$threads pssKb=${Debug.getPss()}")
                val t0 = SystemClock.elapsedRealtime()
                val engine = Engine(EngineConfig(
                    modelPath = model,
                    backend = Backend.CPU(threadCount = threads),
                    cacheDir = cacheDir.path,
                    maxNumTokens = 1024,
                ))
                engine.initialize()
                val loadMs = SystemClock.elapsedRealtime() - t0
                Log.i(TAG, "LOADED ms=$loadMs pssKb=${Debug.getPss()}")
                var valid = 0
                var chose = 0
                for (i in 1..runs) {
                    val config = ConversationConfig(
                        systemInstruction = Contents.of(SYSTEM),
                        samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7, seed = i),
                        thinkingConfig = if (noThink) ThinkingConfig(enableThinking = false) else null,
                        enableResponseFormat = json,
                    )
                    engine.createConversation(config).use { conv ->
                        val t1 = SystemClock.elapsedRealtime()
                        val reply = conv.sendMessage(SITUATION, responseFormat = if (json) ResponseFormat.json(SCHEMA) else null)
                        val wall = SystemClock.elapsedRealtime() - t1
                        val b = conv.getBenchmarkInfo()
                        val text = reply.toString()
                        val parsed = runCatching { JSONObject(text.substring(text.indexOf('{'), text.lastIndexOf('}') + 1)) }.getOrNull()
                        val stop = parsed?.optString("stop").orEmpty()
                        if (parsed != null && parsed.has("stop") && parsed.has("actions")) valid++
                        if (stop.contains("횡성")) chose++
                        Log.i(TAG, "RUN $i wallMs=$wall ttft=${"%.2f".format(b.timeToFirstTokenInSecond)}s prefill=${b.lastPrefillTokenCount}tok@${"%.1f".format(b.lastPrefillTokensPerSecond)}/s decode=${b.lastDecodeTokenCount}tok@${"%.2f".format(b.lastDecodeTokensPerSecond)}/s validJson=${parsed != null} stop=$stop pssKb=${Debug.getPss()}")
                        Log.i(TAG, "OUT $i ${text.replace("\n", "\\n")}")
                    }
                }
                Log.i(TAG, "DONE valid=$valid/$runs choseHoengseong=$chose/$runs pssKb=${Debug.getPss()}")
                engine.close()
            } catch (t: Throwable) {
                Log.e(TAG, "FAIL ${t.javaClass.name}: ${t.message}", t)
            } finally {
                running = false
            }
        }
    }
}
