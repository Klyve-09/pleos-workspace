package dev.klyves.pleos.gildongi.recommendation

import android.content.Context
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber

internal class RecommendationModels private constructor(
    private val jevKey: String,
    private val jevModel: String,
    private val claudeKey: String?,
    private val claudeModel: String,
) {
    val hasClaude: Boolean get() = claudeKey != null

    suspend fun select(kind: PlaceRequest, places: List<VerifiedPlace>): String? {
        val contextual = kind == PlaceRequest.CONTEXTUAL
        val criteria = JSONObject().put("none", "No acceptable candidate").put("defer", "Uncertain")
        val options = JSONArray()
        places.forEachIndexed { index, option ->
            val id = "p$index"
            val meters = option.detour?.meters ?: option.road.meters
            val seconds = option.detour?.seconds ?: option.road.seconds
            val state = JSONObject().put("id", id).put("meters", meters).put("seconds", seconds)
            val days = option.place.tour?.event?.daysUntilStart
            val timing = when (days) {
                null -> ""
                0 -> " Its event dates include today."
                else -> " The event starts in $days days."
            }
            if (days != null) state.put("daysUntilEvent", days)
            val fit = if (contextual) {
                state.put(
                    "category",
                    option.category.name,
                ).put("matchesContext", option.matchesContext)
                " Category: ${option.category.name}. Journey priority: ${option.matchesContext}."
            } else {
                ""
            }
            criteria.put(
                id,
                "Verified candidate $id: $seconds seconds and $meters meters.$fit$timing",
            )
            options.put(state)
        }
        val instructions = when {
            kind == PlaceRequest.EVENT ->
                "Prefer events whose dates include today, then the soonest upcoming event. " +
                    "For equal dates, prefer the shortest verified driving time, then distance."
            kind == PlaceRequest.LODGING ->
                "Select nearby lodging by shortest verified driving time, then distance. " +
                    "Every listed option passed the road access checks."
            places.firstOrNull()?.category?.commute == true ->
                "Select the verified candidate with the least extra driving time, then least extra distance."
            contextual ->
                "Select a verified option marked for the journey when one is available. " +
                    "When comparing events, prefer an event whose dates include today, " +
                    "then the soonest upcoming event. For otherwise comparable options, " +
                    "prefer shorter verified driving time, then distance."
            else ->
                "Select the verified candidate with the shortest driving time, then shortest distance."
        }
        val body = JSONObject()
            .put("model", jevModel)
            .put("state", JSONObject().put("candidates", options))
            .put(
                "questions",
                JSONObject().put(
                    "selection",
                    JSONObject().put("type", "choice").put("instructions", instructions)
                        .put("criteria", criteria),
                ),
            )
        val response = post(
            "jev",
            Request.Builder().url("https://api.typesafe.ai/v1/systemone")
                .header("Authorization", "Bearer $jevKey"),
            body,
        )
        if (response.optString("model") != jevModel) return null
        val answer = response.optJSONObject("answers")?.optJSONObject("selection") ?: return null
        val confidence = answer.opt("confidence") as? Number ?: return null
        val choice = answer.opt("choice") as? String ?: return null
        Timber.tag("GildongiRecommendation").i(
            "jevConfidence=%.3f validChoice=%s",
            confidence.toDouble(),
            criteria.has(choice),
        )
        return choice.takeIf {
            answer.optString("type") == "choice" &&
                confidence.toDouble() in 0.70..1.0 &&
                criteria.has(choice)
        }
    }

    suspend fun selectBreakLookup(): PlaceRequest? {
        val key = claudeKey ?: return null
        val kinds = listOf(PlaceRequest.CAFE, PlaceRequest.RESTAURANT, PlaceRequest.ATTRACTION)
        val schema = JSONObject().put("type", "object")
            .put("required", JSONArray().put("kind"))
            .put("additionalProperties", false)
            .put(
                "properties",
                JSONObject().put(
                    "kind",
                    JSONObject().put("type", "string")
                        .put("enum", JSONArray(kinds.map { it.name })),
                ),
            )
        val body = JSONObject().put("model", claudeModel).put("max_tokens", 300)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject().put("role", "user").put(
                        "content",
                        "Choose a lookup category for a short driving break. Prefer a café when no other preference is given.",
                    ),
                ),
            )
            .put(
                "tool_choice",
                JSONObject().put("type", "auto").put("disable_parallel_tool_use", true),
            )
            .put(
                "tools",
                JSONArray().put(
                    JSONObject().put("name", "find_nearby_places")
                        .put("description", "Choose one allowed place category to look up nearby.")
                        .put("input_schema", schema),
                ),
            )
        val response = post(
            "claude",
            Request.Builder().url("https://api.anthropic.com/v1/messages")
                .header("x-api-key", key).header("anthropic-version", "2023-06-01"),
            body,
        )
        if (response.optString("stop_reason") != "tool_use") return null
        val content = response.optJSONArray("content") ?: return null
        val tool = (0 until content.length()).mapNotNull(content::optJSONObject)
            .filter { it.optString("type") == "tool_use" }.singleOrNull() ?: return null
        if (tool.optString("name") != "find_nearby_places") return null
        val input = tool.optJSONObject("input")?.takeIf { it.length() == 1 } ?: return null
        return kinds.firstOrNull { it.name == input.opt("kind") }
    }

    private suspend fun post(
        provider: String,
        request: Request.Builder,
        json: JSONObject,
    ): JSONObject = suspendCancellableCoroutine { continuation ->
        val body = RequestBody.create(MediaType.get("application/json"), json.toString())
        val call = client.newCall(request.post(body).build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(RecommendationProviderError(provider))
            }

            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        Timber.tag(
                            "GildongiRecommendation",
                        ).i("%s HTTP %d", provider, it.code())
                        if (!it.isSuccessful) {
                            throw RecommendationProviderError(
                                provider,
                                it.code(),
                            )
                        }
                        val source =
                            it.body()?.source() ?: throw RecommendationProviderError(provider)
                        if (source.request(65_537)) throw RecommendationProviderError(provider)
                        JSONObject(source.readUtf8())
                    }
                }
                continuation.resumeWith(
                    result.recoverCatching { error ->
                        throw when (error) {
                            is RecommendationProviderError -> error
                            is IOException, is JSONException -> RecommendationProviderError(
                                provider,
                            )
                            else -> error
                        }
                    },
                )
            }
        })
    }

    companion object {
        private val client = OkHttpClient.Builder()
            .callTimeout(4, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        suspend fun load(context: Context): RecommendationModels? {
            val properties = loadRecommendationSettings(context) ?: return null
            fun setting(name: String) =
                properties.getProperty(name)?.trim()?.takeIf(String::isNotEmpty)
            val jevKey = properties.recommendationKey("TYPESAFE_API_KEY") ?: return null
            return RecommendationModels(
                jevKey,
                setting("TYPESAFE_MODEL") ?: "jev-1.14.0",
                properties.recommendationKey("ANTHROPIC_API_KEY"),
                setting("ANTHROPIC_MODEL") ?: "claude-haiku-4-5",
            )
        }
    }
}
