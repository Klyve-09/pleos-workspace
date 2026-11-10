package dev.klyves.pleos.gildongi.recommendation

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject

/** A separate client. Provider keys are confined to their API URL; images carry no credentials. */
internal class RecommendationHttp(private val client: OkHttpClient = defaultClient) {
    data class Body(val bytes: ByteArray, val type: String)
    private data class Reply(val redirect: String? = null, val body: Body? = null)

    suspend fun json(url: HttpUrl): JSONObject =
        JSONObject(get(url, WIKIMEDIA_HOSTS, 64 * 1024).bytes.toString(Charsets.UTF_8))

    suspend fun tourJson(url: HttpUrl): JSONObject =
        JSONObject(get(url, TOUR_HOSTS, 64 * 1024, requests = 1).bytes.toString(Charsets.UTF_8))

    suspend fun image(url: String): ByteArray? = withTimeoutOrNull(5_000) {
        val parsed = HttpUrl.parse(url) ?: return@withTimeoutOrNull null
        val body = get(parsed, IMAGE_HOSTS, 2 * 1024 * 1024)
        body.bytes.takeIf {
            body.type in setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
        }
    }

    private suspend fun get(
        initial: HttpUrl,
        hosts: Set<String>,
        limit: Int,
        requests: Int = 4,
    ): Body {
        var url = initial
        repeat(requests) {
            if (!allowed(url, hosts)) throw IOException("Recommendation host is not supported")
            val reply = execute(url, limit)
            if (reply.redirect != null) {
                url = url.resolve(reply.redirect)
                    ?: throw IOException("Invalid recommendation redirect")
            } else {
                return reply.body ?: throw IOException("Missing recommendation body")
            }
        }
        throw IOException("Recommendation redirect limit exceeded")
    }

    private suspend fun execute(url: HttpUrl, limit: Int): Reply =
        suspendCancellableCoroutine { pending ->
            val call = client.newCall(
                Request.Builder().url(url)
                    .header("User-Agent", "GildongiApp/0.1 (Android automotive recommendations)")
                    .build(),
            )
            pending.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    pending.resumeWith(Result.failure(IOException("Recommendation request failed")))
                }

                override fun onResponse(call: Call, response: Response) {
                    // Read on OkHttp's worker while cancellation is still wired to Call.cancel().
                    pending.resumeWith(
                        runCatching {
                            response.use {
                                if (it.code() in setOf(301, 302, 303, 307, 308)) {
                                    Reply(
                                        redirect = it.header("Location")
                                            ?: throw IOException("Missing redirect"),
                                    )
                                } else {
                                    if (!it.isSuccessful) {
                                        throw IOException(
                                            "Recommendation request failed",
                                        )
                                    }
                                    val body =
                                        it.body()
                                            ?: throw IOException("Missing recommendation body")
                                    if (body.contentLength() >
                                        limit
                                    ) {
                                        throw IOException("Recommendation response too large")
                                    }
                                    val source = body.source()
                                    if (source.request(limit.toLong() + 1)) {
                                        throw IOException("Recommendation response too large")
                                    }
                                    Reply(
                                        body = Body(
                                            source.readByteArray(),
                                            body.contentType()?.let { type ->
                                                "${type.type()}/${type.subtype()}"
                                            }.orEmpty(),
                                        ),
                                    )
                                }
                            }
                        },
                    )
                }
            })
        }

    companion object {
        private val WIKIMEDIA_HOSTS = setOf("ko.wikipedia.org", "commons.wikimedia.org")
        private val TOUR_HOSTS = setOf("apis.data.go.kr")
        private val IMAGE_HOSTS =
            setOf("upload.wikimedia.org", "thumb.wikimedia.org", "tong.visitkorea.or.kr")
        private val defaultClient = OkHttpClient.Builder()
            .callTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        fun allowed(url: HttpUrl, hosts: Set<String>): Boolean = url.isHttps &&
            url.port() == 443 &&
            url.host() in hosts &&
            url.username().isEmpty() &&
            url.password().isEmpty()
    }
}
