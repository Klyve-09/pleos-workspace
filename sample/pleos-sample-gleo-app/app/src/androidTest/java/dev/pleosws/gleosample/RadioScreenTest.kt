package dev.pleosws.gleosample

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.pleosws.gleosample.radio.RadioStore
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RadioScreenTest {
    private val store get() = RadioStore(InstrumentationRegistry.getInstrumentation().targetContext)
    @Before fun reset() { store.reset() }
    @After fun restore() { store.reset() }

    @Test fun localBandControlsUpdateTheScreenWithoutPretendingToBeAGleoConversation() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.band_am)).perform(scrollTo(), click())
            onView(withId(R.id.current_frequency)).check(matches(withText("810")))
            assertEquals("AM", store.state().band.name)
            val event = store.events().getJSONObject(0)
            assertEquals("LOCAL", event.getString("origin"))
            assertFalse(event.getBoolean("callbackDispatched"))
        }
    }

    @Test fun tuneAndStopControlsUseTheSameStateAndSurviveActivityRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.frequency_input)).perform(scrollTo(), replaceText("95.9"), closeSoftKeyboard())
            onView(withId(R.id.tune_button)).perform(scrollTo(), click())
            onView(withId(R.id.current_frequency)).check(matches(withText("95.9")))
            assertTrue(store.state().playing)
            scenario.recreate()
            assertEquals(95.9, store.state().frequency, .0001)
            onView(withId(R.id.stop_button)).perform(scrollTo(), click())
            assertFalse(store.state().playing)
        }
    }

    @Test fun searchAndExpandableDiagnosticsWorkFromTheScreen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.search_input)).perform(scrollTo(), click(), replaceText("91.9"), closeSoftKeyboard())
            onView(withId(R.id.search_input)).check(matches(withText("91.9")))
            onView(withId(R.id.search_button)).perform(scrollTo(), click())
            assertEquals(store.diagnostics().toString(), "91.9", store.state().searchTerm)
            onView(withId(R.id.events_toggle)).perform(click())
            onView(withId(R.id.events_detail)).check(matches(isDisplayed()))
        }
    }

    @Test fun callbackSettingsDoNotDiscardAnUnsubmittedSearchAfterFocusChanges() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            onView(withId(R.id.search_input)).perform(scrollTo(), click(), replaceText("뉴스"), closeSoftKeyboard())
            scenario.onActivity { activity ->
                activity.findViewById<android.widget.EditText>(R.id.search_input).clearFocus()
            }
            onView(withId(R.id.mode_silent)).perform(scrollTo(), click())
            onView(withId(R.id.search_input)).check(matches(withText("뉴스")))
            onView(withId(R.id.search_button)).perform(scrollTo(), click())
            assertEquals(store.diagnostics().toString(), "뉴스", store.state().searchTerm)
        }
    }
}
