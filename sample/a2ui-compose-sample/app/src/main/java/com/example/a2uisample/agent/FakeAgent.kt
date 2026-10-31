package com.example.a2uisample.agent

import android.content.res.Resources
import androidx.a2ui.model.protocol.A2uiClientEventMessage
import com.example.a2uisample.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Stands in for an LLM-backed agent that walks the user through a coffee order, one step at a time.
 *
 * Like a real agent, it keeps no state between turns. Each button's event context carries the
 * user's current selections, and the agent decides from those alone which steps to show next. It
 * then re-sends the whole component tree for those steps, the way an LLM regenerates its output.
 */
class FakeAgent(private val resources: Resources) : Agent {
    /** The opening turn: create the surface, seed the data model, and ask the first question. */
    override fun connect(): Flow<String> =
        flow {
            emit(createSurface())
            delay(STREAM_DELAY_MS.milliseconds)
            emit(setData(path = null, value = initialData()))
            emit(render(listOf(Step.CoffeeType), Order.EMPTY))
        }

    /** One agent turn in response to a user action. */
    override fun respondTo(event: A2uiClientEventMessage): Flow<String> =
        flow {
            emit(setData("/prompt", resources.getString(R.string.status_thinking)))
            delay(THINKING_DELAY_MS.milliseconds)

            if (event.type == "startOver") {
                emit(setData(path = null, value = initialData()))
                emit(render(listOf(Step.CoffeeType), Order.EMPTY))
                return@flow
            }

            val order = Order.from(event.context)
            if (order.type == null) {
                emit(setData("/prompt", resources.getString(R.string.order_pick_type_prompt)))
                return@flow
            }

            when (event.type) {
                "chooseType" -> {
                    emit(setData("/order/addIns", JSONArray()))
                    emit(
                        setData("/prompt", resources.getString(R.string.order_add_ins_prompt, order.typeLabel(resources))),
                    )
                    emit(render(listOf(Step.CoffeeType, Step.AddIns), order))
                }

                "chooseAddIns" -> {
                    if (order.wantsSweetener) {
                        emit(setData("/prompt", resources.getString(R.string.order_sweetness_prompt)))
                        emit(render(listOf(Step.CoffeeType, Step.AddIns, Step.Sweetness), order))
                    } else {
                        emit(setData("/prompt", resources.getString(R.string.order_checkout_prompt)))
                        emit(render(listOf(Step.CoffeeType, Step.AddIns, Step.Checkout), order))
                    }
                }

                "chooseSweetness" -> {
                    emit(setData("/prompt", resources.getString(R.string.order_checkout_prompt)))
                    emit(render(order.stepsThroughCheckout(), order))
                }

                "placeOrder" -> {
                    emit(setData("/summary", order.describe(resources)))
                    emit(setData("/prompt", resources.getString(R.string.order_placed_prompt)))
                    emit(render(listOf(Step.Summary), order))
                }
            }
        }

    /** The user's selections, read from an event context where every binding is already resolved. */
    private data class Order(
        val type: String?,
        val addIns: List<String>,
        val sweetness: Int,
        val toGo: Boolean,
    ) {
        fun typeLabel(resources: Resources): String =
            resources.getString(if (type == HOT) R.string.order_hot else R.string.order_cold)

        val wantsSweetener: Boolean get() = SWEETENER in addIns

        fun stepsThroughCheckout(): List<Step> =
            listOfNotNull(
                Step.CoffeeType,
                Step.AddIns,
                Step.Sweetness.takeIf { wantsSweetener },
                Step.Checkout,
            )

        fun describe(resources: Resources): String {
            val labels =
                addIns.map { id ->
                    val label = resources.getString(addInOptions(type).getValue(id))
                    if (id == SWEETENER) {
                        resources.getString(R.string.order_add_in_sweetness, label, sweetness)
                    } else {
                        label
                    }
                }
            val addInsLabel =
                if (labels.isEmpty()) resources.getString(R.string.order_no_add_ins) else labels.joinToString(", ")
            val where = resources.getString(if (toGo) R.string.order_to_go else R.string.order_for_here)
            return resources.getString(R.string.order_summary, typeLabel(resources), addInsLabel, where)
        }

        companion object {
            val EMPTY = Order(type = null, addIns = emptyList(), sweetness = 0, toGo = false)

            fun from(context: Map<String, Any?>): Order {
                val type = (context["type"] as? List<*>)?.firstOrNull()?.toString()
                val validAddIns = addInOptions(type).keys
                return Order(
                    type = type,
                    // Drop add-ins left over from the other coffee type.
                    addIns =
                        (context["addIns"] as? List<*>).orEmpty().map(Any?::toString).filter {
                            it in
                                validAddIns
                        },
                    sweetness = (context["sweetness"] as? Number)?.toInt() ?: 0,
                    toGo = context["toGo"] == true,
                )
            }
        }
    }

    /** Each step is a group of components the agent can add to the root Column. */
    private enum class Step {
        CoffeeType,
        AddIns,
        Sweetness,
        Checkout,
        Summary,
    }

    private companion object {
        const val STREAM_DELAY_MS = 800L
        const val THINKING_DELAY_MS = 600L

        const val HOT = "hot"
        const val COLD = "cold"
        const val SWEETENER = "sweetener"

        fun addInOptions(type: String?): Map<String, Int> =
            when (type) {
                HOT -> mapOf("halfAndHalf" to R.string.order_half_and_half, "milk" to R.string.order_milk)
                COLD -> mapOf(SWEETENER to R.string.order_sweetener, "ice" to R.string.order_ice)
                else -> emptyMap()
            }
    }

    private fun initialData(): JSONObject =
        JSONObject()
            .put("prompt", resources.getString(R.string.order_start_prompt))
            .put(
                "order",
                JSONObject()
                    .put("type", JSONArray())
                    .put("addIns", JSONArray())
                    .put("sweetness", 2)
                    .put("toGo", false),
            ).put("summary", "")

    /** An `updateComponents` message holding the root Column plus every component for [steps]. */
    private fun render(
        steps: List<Step>,
        order: Order,
    ): String {
        val components =
            mutableListOf(
                component(
                    "root",
                    "Column",
                    "children" to
                        JSONArray(
                            listOf(
                                "title",
                                "prompt",
                            ) + steps.flatMap(::componentIds),
                        ),
                ),
                component("title", "Text", "text" to resources.getString(R.string.order_title), "variant" to "h2"),
                component("prompt", "Text", "text" to path("/prompt")),
            )
        steps.forEach { components += componentsFor(it, order) }
        return message("updateComponents", "components" to JSONArray(components))
    }

    private fun componentIds(step: Step): List<String> =
        when (step) {
            Step.CoffeeType -> listOf("type_picker", "type_next")
            Step.AddIns -> listOf("add_ins_picker", "add_ins_next")
            Step.Sweetness -> listOf("sweetness_slider", "sweetness_next")
            Step.Checkout -> listOf("divider", "to_go_checkbox", "order_button")
            Step.Summary -> listOf("summary", "new_order_button")
        }

    private fun componentsFor(
        step: Step,
        order: Order,
    ): List<JSONObject> =
        when (step) {
            Step.CoffeeType -> {
                listOf(
                    component(
                        "type_picker",
                        "ChoicePicker",
                        "label" to resources.getString(R.string.order_type_label),
                        "variant" to "mutuallyExclusive",
                        "options" to
                            options(
                                mapOf(
                                    HOT to resources.getString(R.string.order_hot),
                                    COLD to resources.getString(R.string.order_cold),
                                ),
                            ),
                        "value" to path("/order/type"),
                    ),
                ) + button("type_next", resources.getString(R.string.action_next), "chooseType", "type")
            }

            Step.AddIns -> {
                listOf(
                    component(
                        "add_ins_picker",
                        "ChoicePicker",
                        "label" to resources.getString(R.string.order_add_ins_label),
                        "variant" to "multipleSelection",
                        "displayStyle" to "chips",
                        "options" to options(addInOptions(order.type).mapValues { resources.getString(it.value) }),
                        "value" to path("/order/addIns"),
                    ),
                ) + button("add_ins_next", resources.getString(R.string.action_next), "chooseAddIns", "type", "addIns")
            }

            Step.Sweetness -> {
                listOf(
                    component(
                        "sweetness_slider",
                        "Slider",
                        "label" to resources.getString(R.string.order_sweetness_label),
                        "min" to 0,
                        "max" to 5,
                        "value" to path("/order/sweetness"),
                    ),
                ) +
                    button(
                        "sweetness_next",
                        resources.getString(R.string.action_next),
                        "chooseSweetness",
                        "type",
                        "addIns",
                        "sweetness",
                    )
            }

            Step.Checkout -> {
                listOf(
                    component("divider", "Divider"),
                    component(
                        "to_go_checkbox",
                        "CheckBox",
                        "label" to resources.getString(R.string.order_to_go),
                        "value" to path("/order/toGo"),
                    ),
                ) +
                    button(
                        "order_button",
                        resources.getString(R.string.order_place),
                        "placeOrder",
                        "type",
                        "addIns",
                        "sweetness",
                        "toGo",
                    )
            }

            Step.Summary -> {
                listOf(component("summary", "Text", "text" to path("/summary"))) +
                    button("new_order_button", resources.getString(R.string.order_start_new), "startOver")
            }
        }

    /** A Button (plus its label Text) whose event context reads [fields] from `/order`. */
    private fun button(
        id: String,
        label: String,
        event: String,
        vararg fields: String,
    ): List<JSONObject> {
        val context = JSONObject()
        fields.forEach { context.put(it, path("/order/$it")) }
        return listOf(
            component("${id}_label", "Text", "text" to label),
            component(
                id,
                "Button",
                "child" to "${id}_label",
                "variant" to "primary",
                "action" to
                    JSONObject().put(
                        "event",
                        JSONObject().put("name", event).put("context", context),
                    ),
            ),
        )
    }

    private fun component(
        id: String,
        type: String,
        vararg props: Pair<String, Any>,
    ): JSONObject =
        JSONObject().put("id", id).put("component", type).apply {
            props.forEach { (k, v) ->
                put(k, v)
            }
        }

    private fun path(path: String): JSONObject = JSONObject().put("path", path)

    private fun options(options: Map<String, String>): JSONArray =
        JSONArray(
            options.map { (value, label) ->
                JSONObject().put("label", label).put("value", value)
            },
        )
}
