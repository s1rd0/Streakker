package pl.streakker.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguageTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val file = "streakker-languages-test"

    @After fun reset() {
        ui.activity.getSharedPreferences(file, 0).edit().clear().commit()
    }

    @Test fun bothCountersUseDurationsAndSeparateEmptyStates() {
        val pl = ui.activity.inLanguage("pl-PL").resources
        val en = ui.activity.inLanguage("en-GB").resources
        assertEquals("Brak serii", pl.streakLabel(0))
        assertEquals("Brak serii", pl.streakLength(0))
        assertEquals("No streak", en.streakLabel(0))
        assertEquals("No streak", en.streakLength(0))
        assertEquals("0 dni", pl.dayCount(0))
        assertEquals("0 days", en.dayCount(0))
        assertEquals("1 dzień z rzędu", pl.streakLabel(1))
        assertEquals("1 day in a row", en.streakLabel(1))
        for (n in listOf(2, 5, 11, 12, 21, 22, 101, 111, 121, 1001, 9999)) {
            assertEquals("$n dni z rzędu", pl.streakLabel(n))
            assertEquals("$n dni", pl.streakLength(n))
            assertEquals("$n days in a row", en.streakLabel(n))
            assertEquals("$n days", en.streakLength(n))
        }
    }

    @Test fun languageChangesPreserveSelectionDatesAndPreferences() {
        val today = LocalDate.now()
        val store = TrackerStore(ui.activity, file)
        val habit = Habit("Nauka włoskiego", "italian", (0L..20L).map(today::minusDays).toSet())
        val initial = Tracker(listOf(Habit("Reading"), habit), habit.id, reduceMotion = true,
            intensity = Intensity.Strong, hapticStyle = HapticStyle.Deep, interfaceHaptics = false)
        store.save(initial)
        var language by mutableStateOf("en")
        ui.setContent { TestLocale(language) { App(store) } }
        ui.onNodeWithText(habit.name).assertIsDisplayed()
        ui.onNodeWithContentDescription("21 days in a row").assertIsDisplayed()
        ui.onNodeWithText("days in a row", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("Done today").assertIsDisplayed()
        ui.onNodeWithContentDescription("Streak history").performClick()
        ui.onNodeWithText("Best").assertIsDisplayed()
        ui.onNodeWithText("Mon").assertIsDisplayed()
        ui.onNodeWithContentDescription("Previous month").assertIsEnabled()
        ui.runOnIdle { language = "pl" }
        ui.onNodeWithText("Rekord").assertIsDisplayed()
        ui.onNodeWithText("Pn").assertIsDisplayed()
        ui.onNodeWithContentDescription("Zamknij").performClick()
        ui.onNodeWithContentDescription("21 dni z rzędu").assertIsDisplayed()
        ui.runOnIdle { language = "en" }
        ui.onNodeWithText("Streaks").performClick()
        ui.onNodeWithContentDescription("Edit streak ${habit.name}").assertIsDisplayed()
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Haptics").performClick()
        ui.onNodeWithText("Strong").assertIsSelected()
        ui.onNodeWithText("Deep").assertIsDisplayed()
        ui.onNodeWithText("Interface haptics").performScrollTo().assertIsOff()
        ui.onNodeWithText("Flame preview").performScrollTo().performClick()
        ui.onNodeWithContentDescription("1 day in a row").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back to haptics").performClick()
        ui.onNodeWithContentDescription("Back to settings").performClick()
        ui.onNodeWithText("App language").performClick()
        ui.onNodeWithTag("language-system").assertIsDisplayed()
        ui.onNodeWithTag("language-pl").assertTextEquals("Polski")
        ui.onNodeWithTag("language-en").assertTextEquals("English")
        assertEquals(initial, store.read())
    }

    @Test fun calendarDescriptionsFollowTheLanguageIncludingPolishMonthInflection() {
        val date = LocalDate.of(2026, 12, 26)
        val pl = ui.activity.inLanguage("pl").resources
        val en = ui.activity.inLanguage("en").resources
        assertEquals("sobota, 26 grudnia zaliczono", pl.calendarDate(date, true))
        assertEquals("Saturday, December 26 completed", en.calendarDate(date, true))
        assertEquals("Saturday, December 26", en.calendarDate(date, false))
    }
}
