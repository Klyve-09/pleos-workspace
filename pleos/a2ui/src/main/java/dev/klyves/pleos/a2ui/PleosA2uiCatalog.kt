package dev.klyves.pleos.a2ui

import androidx.a2ui.compose.ui.A2uiCatalog
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.model.protocol.A2uiExecutionContext
import androidx.compose.material3.a2ui.catalog.MaterialA2uiBasicCatalogV1Defaults
import androidx.compose.material3.a2ui.catalog.materialA2uiBasicCatalogV1
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

const val PleosA2uiCatalogId = "urn:dev.klyves.pleos:a2ui:catalog:v1"

/** The host owns asset lookup, network policy and image loading. No loader is bundled. */
fun interface PleosA2uiImageRenderer {
    @Composable
    fun Image(source: String, description: String?, scale: ContentScale, modifier: Modifier, onError: (Throwable?) -> Unit)
}

/** A versioned subset of Basic Catalog v0.9.1. Extensions require a host-owned catalog ID. */
fun pleosA2uiCatalog(
    catalogId: String = PleosA2uiCatalogId,
    imageRenderer: PleosA2uiImageRenderer? = null,
    additionalComponents: List<A2uiComponent> = emptyList(),
): A2uiCatalog {
    require(additionalComponents.isEmpty() || catalogId != PleosA2uiCatalogId) {
        "Extended schemas require a distinct catalog ID."
    }
    // Obtain the versioned AndroidX functions and layouts through its alpha02 public API.
    // Unimplemented media are excluded from the resulting catalog and its exported schema.
    val basic = materialA2uiBasicCatalogV1(
        image = MaterialA2uiBasicCatalogV1Defaults.image { source, description, scale, modifier, onError ->
            imageRenderer?.Image(source, description, scale, modifier, onError)
        },
        video = MaterialA2uiBasicCatalogV1Defaults.video { _, _, _ -> },
        audioPlayer = MaterialA2uiBasicCatalogV1Defaults.audioPlayer { _, _, _, _ -> },
        functions = object : A2uiBasicCatalogV1.Functions {
            override fun openUrl(url: String, executionContext: A2uiExecutionContext) =
                error("External URL functions are not registered in the Pleos catalog.")
        },
        card = PleosA2uiCard,
        button = PleosA2uiButton,
        textField = PleosA2uiTextField,
        checkBox = PleosA2uiCheckbox,
        slider = PleosA2uiSlider,
        tabs = PleosA2uiTabs,
        list = PleosA2uiList,
    )
    val names = setOf("Text", "Icon", "Row", "Column", "List", "Card", "Tabs", "Divider", "Button", "TextField", "CheckBox", "Slider") +
        if (imageRenderer != null) setOf("Image") else emptySet()
    return A2uiCatalog(
        catalogId = catalogId,
        components = basic.components.filter { it.name in names } + additionalComponents,
        functions = basic.functions.filter { it.definition.name != "openUrl" },
    )
}
