package dev.sample.pleos.design.demo

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import dev.klyves.pleos.designsystem.components.actions.PleosButton
import dev.klyves.pleos.designsystem.theme.PleosTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PleosButtonContractTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loadingBlocksInputUntilCallerClearsIt() {
        val loading = mutableStateOf(true)
        var callbacks = 0
        compose.setContent {
            PleosTheme {
                PleosButton("저장", { callbacks++ }, Modifier.testTag("button"), loading = loading.value)
            }
        }
        compose.onNodeWithTag("button").assertIsNotEnabled().performClick()
        compose.runOnIdle {
            assertEquals(0, callbacks)
            loading.value = false
        }
        compose.onNodeWithTag("button").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, callbacks) }
    }
}
