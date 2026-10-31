package com.example.a2uisample.agent

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject

internal fun interface JevDecisionProvider {
    suspend fun decide(state: JSONObject): JevDecision
}

internal class JevApiException(val statusCode: Int) : IOException("Jev API error $statusCode")

/** A single cancellable HTTPS request per turn; no accessibility service is needed. */
internal class TypeSafeJevClient(
    private val apiKey: String,
    private val model: String,
    private val client: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build(),
) : JevDecisionProvider {
    init {
        require(apiKey.isNotBlank()) { "TYPESAFE_API_KEY is required" }
        require(model.isNotBlank()) { "TYPESAFE_MODEL is required" }
    }

    override suspend fun decide(state: JSONObject): JevDecision {
        val request = Request.Builder()
            .url("https://api.typesafe.ai/v1/systemone")
            .header("Authorization", "Bearer $apiKey")
            .post(JevProtocol.request(state, model).toString().toRequestBody("application/json".toMediaType()))
            .build()
        val body = client.newCall(request).responseBody()
        return JevProtocol.parse(JSONObject(body))
    }
}

private suspend fun Call.responseBody(): String =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    try {
                        val body = response.use {
                            if (!it.isSuccessful) throw JevApiException(it.code)
                            it.body?.string() ?: throw IOException("Empty Jev response")
                        }
                        continuation.resume(body)
                    } catch (e: IOException) {
                        continuation.resumeWithException(e)
                    }
                }
            },
        )
    }
