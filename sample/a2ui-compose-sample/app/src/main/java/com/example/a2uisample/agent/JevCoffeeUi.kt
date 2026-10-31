package com.example.a2uisample.agent

import android.content.res.Resources
import com.example.a2uisample.R
import org.json.JSONArray
import org.json.JSONObject

/** The application owns the UI and advice text; Jev only selects typed classifications. */
internal class JevCoffeeUi(private val resources: Resources) {
    private val examples = TroubleshooterExamples(resources)

    fun start(prompt: Int = R.string.brew_start_prompt, problem: String = ""): List<String> {
        val messages = JSONArray(examples.start)
        messages.getJSONObject(0).getJSONObject("updateDataModel").getJSONObject("value")
            .put("prompt", resources.getString(prompt))
            .put("problem", problem)
        return messages.strings()
    }

    fun clarify(method: BrewMethod, taste: BrewTaste): List<String> {
        val messages = JSONArray(examples.clarify)
        messages.getJSONObject(0).getJSONObject("updateDataModel")
            .put("value", resources.getString(R.string.jev_clarify_prompt))
        messages.getJSONObject(1).getJSONObject("updateDataModel").getJSONObject("value")
            .put("method", JSONArray(if (method == BrewMethod.UNKNOWN) emptyList() else listOf(method.id)))
            .put("taste", JSONArray(if (taste == BrewTaste.UNKNOWN) emptyList() else listOf(taste.id)))
        val components = messages.getJSONObject(2).getJSONObject("updateComponents").getJSONArray("components")
        repeat(components.length()) {
            val component = components.getJSONObject(it)
            if (component.optString("id") == "taste_picker") {
                component.getJSONArray("options").put(
                    JSONObject().put("label", resources.getString(R.string.brew_result_balanced)).put("value", "balanced"),
                )
            }
        }
        return messages.strings()
    }

    fun diagnose(method: BrewMethod, taste: BrewTaste, shotTime: Int): List<String> {
        require(method != BrewMethod.UNKNOWN && taste != BrewTaste.UNKNOWN)
        val balanced = taste == BrewTaste.BALANCED
        val (diagnosisTitle, diagnosisBody) =
            when (taste) {
                BrewTaste.SOUR -> R.string.jev_sour_title to R.string.jev_sour_body
                BrewTaste.BITTER, BrewTaste.ASTRINGENT -> R.string.jev_bitter_title to R.string.jev_bitter_body
                BrewTaste.WEAK -> R.string.jev_weak_title to R.string.jev_weak_body
                BrewTaste.FLAT -> R.string.jev_flat_title to R.string.jev_flat_body
                BrewTaste.BALANCED -> R.string.brew_result_balanced to R.string.jev_balanced_prompt
                BrewTaste.UNKNOWN -> error("A diagnosis needs a known taste")
            }
        val rootChildren = mutableListOf("title", "prompt", "diagnosis_card", "recipe_card")
        if (!balanced) {
            rootChildren += "result_intro"
            if (method == BrewMethod.ESPRESSO) rootChildren += "shot_time_slider"
            rootChildren += listOf("result_taste", "result_send")
        }
        rootChildren += "start_over"
        val components = mutableListOf(
            component("root", "Column", "children" to JSONArray(rootChildren)),
            component("title", "Text", "text" to text(R.string.brew_title), "variant" to "h2"),
            component("prompt", "Text", "text" to path("/prompt")),
            component("diagnosis_card", "Card", "child" to "diagnosis_column"),
            component("diagnosis_column", "Column", "children" to JSONArray(listOf("diagnosis_title", "diagnosis_body"))),
            component("diagnosis_title", "Text", "text" to text(diagnosisTitle), "variant" to "h4"),
            component("diagnosis_body", "Text", "text" to text(diagnosisBody)),
            component("recipe_card", "Card", "child" to "recipe_column"),
            component("recipe_column", "Column", "children" to JSONArray(listOf("recipe_title", "recipe_body", "recipe_note"))),
            component("recipe_title", "Text", "text" to resources.getString(R.string.jev_recipe_title, methodLabel(method)), "variant" to "h4"),
            component("recipe_body", "Text", "text" to text(recipe(method, taste))),
            component("recipe_note", "Text", "text" to text(R.string.jev_recipe_note), "variant" to "caption"),
        )
        if (!balanced) {
            components += component("result_intro", "Text", "text" to text(R.string.brew_result_intro), "variant" to "caption")
            val context = JSONObject().put("taste", path("/result/taste"))
            if (method == BrewMethod.ESPRESSO) {
                components += component(
                    "shot_time_slider", "Slider", "label" to text(R.string.brew_shot_time),
                    "min" to 10, "max" to 60, "value" to path("/result/shotTime"),
                )
                context.put("shotTime", path("/result/shotTime"))
            }
            val tasteLabels = linkedMapOf(
                BrewTaste.BALANCED to R.string.brew_result_balanced,
                BrewTaste.SOUR to R.string.brew_taste_sour,
                BrewTaste.BITTER to R.string.brew_taste_bitter,
                BrewTaste.WEAK to R.string.brew_taste_weak,
                BrewTaste.ASTRINGENT to R.string.brew_taste_astringent,
                BrewTaste.FLAT to R.string.brew_taste_flat,
            )
            components += component(
                "result_taste", "ChoicePicker", "label" to text(R.string.brew_result_taste_label),
                "variant" to "multipleSelection", "displayStyle" to "chips",
                "options" to JSONArray(tasteLabels.map { (option, label) ->
                    JSONObject().put("label", text(label)).put("value", option.id)
                }),
                "value" to path("/result/taste"),
            )
            components += button("result_send", R.string.brew_report_result, "reportResult", context)
        }
        components += button("start_over", R.string.action_start_over, "startOver", JSONObject())
        return listOf(
            setData("/prompt", text(if (balanced) R.string.jev_balanced_prompt else R.string.jev_diagnosis_ready)),
            setData("/result", JSONObject().put("shotTime", shotTime.coerceIn(10, 60)).put("taste", JSONArray())),
            message("updateComponents", "components" to JSONArray(components)),
        )
    }

    private fun recipe(method: BrewMethod, taste: BrewTaste): Int =
        when (taste) {
            BrewTaste.WEAK -> R.string.jev_recipe_weak
            BrewTaste.FLAT -> R.string.jev_recipe_flat
            BrewTaste.BALANCED -> R.string.jev_recipe_balanced
            else -> {
                val sour = taste == BrewTaste.SOUR
                when (method) {
                    BrewMethod.ESPRESSO -> if (sour) R.string.jev_recipe_espresso_sour else R.string.jev_recipe_espresso_bitter
                    BrewMethod.POUR_OVER, BrewMethod.DRIP ->
                        if (sour) R.string.jev_recipe_filter_sour else R.string.jev_recipe_filter_bitter
                    BrewMethod.FRENCH_PRESS, BrewMethod.COLD_BREW ->
                        if (sour) R.string.jev_recipe_immersion_sour else R.string.jev_recipe_immersion_bitter
                    BrewMethod.UNKNOWN -> error("A recipe needs a known method")
                }
            }
        }

    private fun methodLabel(method: BrewMethod): String =
        text(
            when (method) {
                BrewMethod.ESPRESSO -> R.string.brew_method_espresso
                BrewMethod.POUR_OVER -> R.string.brew_method_pour_over
                BrewMethod.FRENCH_PRESS -> R.string.brew_method_french_press
                BrewMethod.DRIP -> R.string.brew_method_drip
                BrewMethod.COLD_BREW -> R.string.brew_method_cold_brew
                BrewMethod.UNKNOWN -> error("Unknown method")
            },
        )

    private fun text(id: Int): String = resources.getString(id)

    private fun path(value: String): JSONObject = JSONObject().put("path", value)

    private fun component(id: String, type: String, vararg properties: Pair<String, Any>): JSONObject =
        JSONObject().put("id", id).put("component", type).apply {
            properties.forEach { (name, value) -> put(name, value) }
        }

    private fun button(id: String, label: Int, event: String, context: JSONObject): List<JSONObject> =
        listOf(
            component(
                id, "Button", "child" to id + "_label",
                "variant" to if (event == "startOver") "borderless" else "primary",
                "action" to JSONObject().put("event", JSONObject().put("name", event).put("context", context)),
            ),
            component(id + "_label", "Text", "text" to text(label)),
        )

    private fun JSONArray.strings(): List<String> = List(length()) { getJSONObject(it).toString(2) }
}
