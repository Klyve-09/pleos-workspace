package com.example.a2uisample.agent

import android.content.res.Resources
import com.example.a2uisample.R
import org.json.JSONArray
import org.json.JSONObject

/** Resolves the examples' @string references before the renderer or Claude sees the JSON. */
internal class TroubleshooterExamples(private val resources: Resources) {
    val start: String = load("start")
    val clarify: String = load("clarify")
    val diagnose: String = load("diagnose")

    private fun load(name: String): String {
        val template =
            checkNotNull(javaClass.getResource("/troubleshooter/$name.json")) {
                "Missing example $name.json"
            }.readText(Charsets.UTF_8)
        val messages = JSONArray(template)
        resolve(messages)
        return messages.toString(2)
    }

    // Work on parsed values so quotes, newlines and non-ASCII translations remain valid JSON.
    private fun resolve(value: Any): Any =
        when (value) {
            is JSONObject ->
                value.apply {
                    keys().forEach { key -> put(key, resolve(get(key))) }
                }

            is JSONArray ->
                value.apply {
                    repeat(length()) { index -> put(index, resolve(get(index))) }
                }

            is String -> {
                if (value.startsWith("@string/")) {
                    val name = value.removePrefix("@string/")
                    resources.getString(checkNotNull(STRING_RESOURCES[name]) { "Unknown string: $value" })
                } else {
                    value
                }
            }
            else -> value
        }

    private companion object {
        // Explicit IDs keep references checked by the compiler and visible to resource shrinking.
        val STRING_RESOURCES = mapOf(
            "action_next" to R.string.action_next,
            "action_start_over" to R.string.action_start_over,
            "brew_clarify_prompt" to R.string.brew_clarify_prompt,
            "brew_diagnose" to R.string.brew_diagnose,
            "brew_diagnosis_body" to R.string.brew_diagnosis_body,
            "brew_diagnosis_prompt" to R.string.brew_diagnosis_prompt,
            "brew_diagnosis_title" to R.string.brew_diagnosis_title,
            "brew_method_cold_brew" to R.string.brew_method_cold_brew,
            "brew_method_drip" to R.string.brew_method_drip,
            "brew_method_espresso" to R.string.brew_method_espresso,
            "brew_method_french_press" to R.string.brew_method_french_press,
            "brew_method_label" to R.string.brew_method_label,
            "brew_method_pour_over" to R.string.brew_method_pour_over,
            "brew_problem_label" to R.string.brew_problem_label,
            "brew_recipe_step_1" to R.string.brew_recipe_step_1,
            "brew_recipe_step_2" to R.string.brew_recipe_step_2,
            "brew_recipe_step_3" to R.string.brew_recipe_step_3,
            "brew_recipe_title" to R.string.brew_recipe_title,
            "brew_report_result" to R.string.brew_report_result,
            "brew_result_balanced" to R.string.brew_result_balanced,
            "brew_result_bitter" to R.string.brew_result_bitter,
            "brew_result_intro" to R.string.brew_result_intro,
            "brew_result_sour" to R.string.brew_result_sour,
            "brew_result_taste_label" to R.string.brew_result_taste_label,
            "brew_result_weak" to R.string.brew_result_weak,
            "brew_shot_time" to R.string.brew_shot_time,
            "brew_start_prompt" to R.string.brew_start_prompt,
            "brew_taste_astringent" to R.string.brew_taste_astringent,
            "brew_taste_bitter" to R.string.brew_taste_bitter,
            "brew_taste_flat" to R.string.brew_taste_flat,
            "brew_taste_label" to R.string.brew_taste_label,
            "brew_taste_sour" to R.string.brew_taste_sour,
            "brew_taste_weak" to R.string.brew_taste_weak,
            "brew_title" to R.string.brew_title,
        )
    }
}
