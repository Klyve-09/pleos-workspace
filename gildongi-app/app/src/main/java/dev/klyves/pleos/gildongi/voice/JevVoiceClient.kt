package dev.klyves.pleos.gildongi.voice

import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import org.json.JSONObject

enum class VoiceCommand { READ_SUMMARY, SKIP, CLOSE_CARD, UNKNOWN }
data class VoiceCommandEvent(val id: Long, val command: VoiceCommand)

/** Calls a relay only. The upstream API key and Jev request construction never enter the APK. */
class JevVoiceClient(private val baseUrl: String) : AutoCloseable {
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { task -> Thread(task, "GildongiVoice") }
    private var generation = 0L

    @Volatile private var connection: HttpURLConnection? = null

    fun checkAvailability(onResult: (Boolean) -> Unit) {
        val requestId = ++generation
        if (baseUrl.isBlank()) {
            onResult(false)
            return
        }
        worker.execute {
            val ready = runCatching {
                request("/health", null).optBoolean("ready")
            }.getOrDefault(false)
            handler.post { if (requestId == generation) onResult(ready) }
        }
    }

    fun interpret(text: String, commands: Set<VoiceCommand>, onResult: (VoiceCommand?) -> Unit) {
        val requestId = ++generation
        worker.execute {
            val command = runCatching {
                val response =
                    request(
                        "/voice/choice",
                        JSONObject().put("text", text).put(
                            "availableCommands",
                            org.json.JSONArray(
                                commands.map {
                                    it.name
                                },
                            ),
                        ),
                    )
                val confidence = response.optDouble("confidence", 0.0)
                if (confidence !in 0.6..1.0) {
                    VoiceCommand.UNKNOWN
                } else {
                    VoiceCommand.valueOf(response.getString("command")).takeIf {
                        it ==
                            VoiceCommand.UNKNOWN ||
                            it in commands
                    }
                }
            }.getOrNull()
            handler.post { if (requestId == generation) onResult(command) }
        }
    }

    private fun request(path: String, body: JSONObject?): JSONObject {
        val client = URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        connection = client
        return try {
            client.connectTimeout = 3_000
            client.readTimeout = 6_000
            if (body != null) {
                client.requestMethod = "POST"
                client.doOutput = true
                client.setRequestProperty("Content-Type", "application/json")
                client.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            check(client.responseCode == 200)
            val bytes = client.inputStream.use { stream ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(1024)
                while (output.size() <= 8192) {
                    val count = stream.read(buffer, 0, minOf(buffer.size, 8193 - output.size()))
                    if (count < 0) break
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            check(bytes.size <= 8_192)
            JSONObject(String(bytes, Charsets.UTF_8))
        } finally {
            client.disconnect()
            if (connection === client) connection = null
        }
    }

    fun cancel() {
        generation++
        connection?.disconnect()
    }
    override fun close() {
        cancel()
        worker.shutdownNow()
    }
}
