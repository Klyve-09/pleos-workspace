package com.example.a2uisample.agent

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Interceptors return fixtures without making any external API calls. */
@RunWith(AndroidJUnit4::class)
class TypeSafeJevClientTest {
    @Test
    fun sendsBearerAuthenticatedSystemOneRequest() = runBlocking {
        val capturedRequest = AtomicReference<Request>()
        val capturedBody = AtomicReference<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            capturedRequest.set(request)
            val body = Buffer()
            request.body!!.writeTo(body)
            capturedBody.set(body.readUtf8())
            response(request, 200, jevResponse().toString())
        }.build()
        try {
            val decision = TypeSafeJevClient("test-key", "jev-1.14.0", client).decide(JSONObject().put("problem", "신맛"))
            val request = capturedRequest.get()
            assertEquals("https://api.typesafe.ai/v1/systemone", request.url.toString())
            assertEquals("POST", request.method)
            assertEquals("Bearer test-key", request.header("Authorization"))
            val body = JSONObject(capturedBody.get())
            assertEquals("jev-1.14.0", body.getString("model"))
            assertEquals("신맛", body.getJSONObject("state").getString("problem"))
            assertEquals(BrewTaste.SOUR, decision.taste.value)
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun reportsHttpStatusWithoutReturningServerErrorBody() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            response(chain.request(), 401, """{"detail":"private server detail"}""")
        }.build()
        try {
            val result = runCatching { TypeSafeJevClient("test-key", "jev-1.14.0", client).decide(JSONObject()) }
            val error = result.exceptionOrNull()
            assertTrue(error is JevApiException)
            assertEquals(401, (error as JevApiException).statusCode)
            assertTrue(!error.message.orEmpty().contains("private server detail"))
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    @Test
    fun coroutineCancellationCancelsTheOkHttpCall() = runBlocking {
        val started = CompletableDeferred<Call>()
        val stopped = CompletableDeferred<Unit>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            started.complete(chain.call())
            try {
                val deadline = System.nanoTime() + 5_000_000_000L
                while (!chain.call().isCanceled() && System.nanoTime() < deadline) Thread.sleep(10)
                throw IOException("Cancelled fixture")
            } finally {
                stopped.complete(Unit)
            }
        }.build()
        try {
            val job = launch { TypeSafeJevClient("test-key", "jev-1.14.0", client).decide(JSONObject()) }
            val call = withTimeout(5_000) { started.await() }
            job.cancelAndJoin()
            assertTrue(call.isCanceled())
            withTimeout(5_000) { stopped.await() }
        } finally {
            client.dispatcher.executorService.shutdown()
        }
    }

    private fun response(request: Request, status: Int, body: String): Response =
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status).message("Fixture")
            .body(body.toResponseBody("application/json".toMediaType())).build()
}
