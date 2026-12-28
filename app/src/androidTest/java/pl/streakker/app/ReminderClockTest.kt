package pl.streakker.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderClockTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private var result: LocalTime? = null
    private var closed = false

    private fun open(initial: LocalTime, fullDay: Boolean) {
        val tracker = Tracker(haptics = false, reduceMotion = true)
        ui.setContent {
            TestLocale("en") {
                TouchProvider(tracker) {
                    ReminderTimeSheet(initial, close = { closed = true }, use24Hours = fullDay) { result = it }
                }
            }
        }
        ui.onNodeWithTag("wheel-hour").assertIsDisplayed()
    }

    private fun wheel(name: String) = ui.onNodeWithTag("wheel-$name")

    private fun SemanticsNodeInteraction.shows(value: String) =
        assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value))

    private fun SemanticsNodeInteraction.select(value: Int) =
        performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(value.toFloat())) }

    @Test fun wheelsWrapAndTheKeyboardKeepsTheSameSelection() {
        open(LocalTime.of(23, 59), true)
        wheel("period").assertDoesNotExist()
        for (name in listOf("hour", "minute")) {
            wheel(name).performTouchInput { click(Offset(centerX, height * .7f)) }
            wheel(name).shows("00")
        }
        ui.onNodeWithTag("clock-mode").performClick()
        ui.onNodeWithTag("wheel-hour").assertDoesNotExist()
        ui.onNodeWithTag("clock-mode").performClick()
        wheel("hour").shows("00")
        wheel("minute").shows("00")
        ui.onNodeWithText("Save").performClick()
        assertEquals(LocalTime.MIDNIGHT, result)
    }

    @Test fun noonAndMidnightAreDistinct() {
        open(LocalTime.MIDNIGHT, false)
        wheel("hour").shows("12")
        wheel("period").shows("AM").select(1)
        wheel("period").shows("PM")
        wheel("hour").shows("12")
        ui.onNodeWithText("Save").performClick()
        assertEquals(LocalTime.NOON, result)
    }

    @Test fun pmSurvivesHourChangesAndKeyboardSwitch() {
        open(LocalTime.of(20, 0), false)
        wheel("hour").shows("08").select(11)
        wheel("minute").select(43)
        ui.onNodeWithTag("clock-mode").performClick()
        ui.onNodeWithTag("clock-mode").performClick()
        wheel("hour").shows("11")
        wheel("minute").shows("43")
        wheel("period").shows("PM")
        ui.onNodeWithText("Save").performClick()
        assertEquals(LocalTime.of(23, 43), result)
    }

    @Test fun typingReplacesBothDigitsAndUpdatesTheWheels() {
        open(LocalTime.of(20, 0), false)
        ui.onNodeWithTag("clock-mode").performClick()
        ui.onNodeWithTag("input-hour").assertIsFocused().performTextInput("12")
        ui.onNodeWithTag("input-minute").assertIsFocused().performTextInput("59")
        ui.onNodeWithText("AM").performClick()
        ui.onNodeWithTag("clock-mode").performClick()
        wheel("hour").shows("12")
        wheel("minute").shows("59")
        wheel("period").shows("AM")
        ui.onNodeWithText("Save").performClick()
        assertEquals(LocalTime.of(0, 59), result)
    }

    @Test fun invalidInputBlocksSavingUntilCorrected() {
        open(LocalTime.of(20, 0), true)
        ui.onNodeWithTag("clock-mode").performClick()
        ui.onNodeWithTag("input-hour").performTextInput("24")
        ui.onNodeWithText("Save").assertIsNotEnabled()
        ui.onNodeWithTag("input-hour").performTextInput("23")
        ui.onNodeWithTag("input-minute").performTextInput("60")
        ui.onNodeWithText("Save").assertIsNotEnabled()
        ui.onNodeWithTag("input-minute").performTextInput("07")
        ui.onNodeWithText("Save").assertIsEnabled().performClick()
        assertEquals(LocalTime.of(23, 7), result)
    }

    @Test fun cancellingAfterScrollingNeverSaves() {
        open(LocalTime.of(20, 0), true)
        wheel("minute").performTouchInput { swipeUp() }
        assertNotEquals("00", wheel("minute").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        ui.onNodeWithContentDescription("Close").performClick()
        assertTrue(closed)
        assertNull(result)
    }

    @Test fun returningFromAndroidPermissionDialogDoesNotLoseSettingsTab() {
        val store = TrackerStore(ui.activity, "streakker-reminder-tab-test")
        store.save(Tracker(haptics = false, reduceMotion = true))
        ui.setContent { TestLocale("en") { App(store) } }
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithTag("reminder-switch").assertIsDisplayed().assertIsOff()
        ui.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        ui.waitForIdle()
        ui.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        ui.onNodeWithTag("reminder-switch").assertIsDisplayed().assertIsOff()
    }
}
