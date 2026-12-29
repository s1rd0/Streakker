package pl.streakker.app

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MilestoneDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val today = LocalDate.now()
    private val filename = "streakker-milestones-test"
    private val store by lazy { TrackerStore(ui.activity, filename) }

    @After fun reset() {
        ui.activity.getSharedPreferences(filename, 0).edit().clear().commit()
    }

    private fun habit(n: Int, last: LocalDate = today, name: String = "Czytanie") =
        Habit(name, days = (0L until n.toLong()).map(last::minusDays).toSet())

    private fun open(vararg habits: Habit, language: String = "pl") {
        store.save(Tracker(habits.toList(), haptics = false, reduceMotion = true))
        ui.setContent { TestLocale(language) { App(store) } }
        ui.onNodeWithTag("flame").assertIsDisplayed()
    }

    private fun finishHold(expectedBadge: String) {
        // Dismissing the badge details and returning focus are separate window events.
        // The real flame cannot start a hold while the activity is in the background.
        ui.waitUntil(5000L) { ui.activity.hasWindowFocus() }
        ui.waitForIdle()
        ui.onNodeWithTag("flame").performSemanticsAction(SemanticsActions.OnClick)
        ui.onNodeWithTag("charge").assertIsDisplayed()
        ui.mainClock.advanceTimeBy(5200)
        ui.waitUntil(7500L) { ui.onNodeWithTag(expectedBadge).isDisplayed() }
        ui.onNodeWithTag("charge").assertDoesNotExist()
    }

    private fun rainbow(tag: String) = ui.onNodeWithTag(tag, useUnmergedTree = true)
        .captureToImage().asAndroidBitmap().hasRainbow()

    private fun goldCounter(): Boolean {
        val bitmap = ui.onNodeWithTag("count", useUnmergedTree = true).captureToImage().asAndroidBitmap()
        var gold = 0
        for (x in 0 until bitmap.width step 2) for (y in 0 until bitmap.height step 2) {
            val p = bitmap.getPixel(x, y)
            if (Color.red(p) > 205 && Color.green(p) > 132 && Color.blue(p) < 144) gold++
        }
        return gold > 15 && !bitmap.hasRainbow()
    }

    @Test fun shakingMovesOnlyTheDrawingAndLeavesNoOffsetOnExit() {
        val clock = mutableLongStateOf(0L)
        val showing = mutableStateOf(true)
        ui.setContent {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(120.dp).testTag("scene")) {
                    MilestoneStage {
                        if (showing.value) PresentMilestoneShake(Milestone.Gold, clock, 0L, null)
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(24.dp).background(Ink).testTag("target"))
                        }
                    }
                }
            }
        }
        fun edge(): Int {
            val bitmap = ui.onNodeWithTag("scene").captureToImage().asAndroidBitmap()
            return (0 until bitmap.width).first { Color.red(bitmap.getPixel(it, bitmap.height / 2)) > 200 }
        }
        val target = ui.onNodeWithTag("target")
        val bounds = target.fetchSemanticsNode().boundsInRoot
        val left = edge()
        ui.runOnIdle { clock.longValue = 160L }
        val early = edge() - left
        assertTrue(early > 0)
        assertEquals(bounds, target.fetchSemanticsNode().boundsInRoot)
        ui.runOnIdle { clock.longValue = 4525L }
        assertTrue(left - edge() > early)
        assertEquals(bounds, target.fetchSemanticsNode().boundsInRoot)
        ui.runOnIdle { showing.value = false }
        assertEquals(left, edge())
    }

    @Test fun firstThousandUnlocksOnceAndStaysWithTheRightHabit() {
        val reading = habit(999, today.minusDays(1))
        val running = habit(7, name = "Bieganie")
        open(reading, running)
        assertFalse(goldCounter())
        ui.onNodeWithContentDescription("999 dni z rzędu").assertIsDisplayed()
        finishHold("new-badge")
        ui.onNodeWithTag("new-badge").assertIsDisplayed()
        ui.onNodeWithTag("phoenix-flight").assertDoesNotExist()
        ui.onNodeWithText("Złoty feniks").assertIsDisplayed()
        ui.onNodeWithText("Dalej").performScrollTo().performClick()
        ui.onNodeWithContentDescription("1000 dni z rzędu").assertIsDisplayed()
        ui.onNodeWithTag("flame").assertIsNotEnabled()
        assertTrue(goldCounter())
        ui.onNodeWithText("Serie").performClick()
        ui.onNodeWithText("Bieganie").performClick()
        assertFalse(goldCounter())
        ui.onNodeWithText("Serie").performClick()
        ui.onNodeWithText("Czytanie").performClick()
        ui.onNodeWithTag("new-badge").assertDoesNotExist()
        assertTrue(goldCounter())
        assertEquals(1000, store.read().selected.best)
        assertEquals(running, store.read().habits.last())
    }

    @Test fun badgeDetailsWithoutPreviewHaveNoTrialOrCelebrationButton() {
        val reading = habit(7)
        val tracker = Tracker(listOf(reading), haptics = false, reduceMotion = true)
        ui.setContent {
            TestLocale("pl") {
                TouchProvider(tracker) { AchievementPage(reading, today, preview = null, close = {}) }
            }
        }
        for (days in listOf(7, 1000)) {
            ui.onNodeWithTag("badge-$days").performScrollTo().performClick()
            ui.onNodeWithTag("badge-info").assertIsDisplayed()
            ui.onNodeWithText("Wypróbuj efekt").assertDoesNotExist()
            ui.onNodeWithText("Dalej").assertDoesNotExist()
            ui.onNodeWithContentDescription(ui.activity.inLanguage("pl").getString(R.string.close)).performClick()
        }
    }

    @Test fun previewIsIsolatedAndBackReturnsToTheCollection() {
        open(habit(2))
        val old = store.read()
        ui.onNodeWithContentDescription("Osiągnięcia").performClick()
        ui.onNodeWithTag("badge-total").assertTextEquals("0 / 12")
        ui.onNodeWithTag("badge-1000").performScrollTo().performClick()
        ui.onNodeWithText("Złoty feniks").assertIsDisplayed()
        ui.onNodeWithText("Wypróbuj efekt").performScrollTo().performClick()
        ui.onNodeWithContentDescription("999 dni z rzędu").assertIsDisplayed()
        finishHold("badge-preview")
        ui.onNodeWithTag("badge-preview").assertIsDisplayed()
        ui.onNodeWithText("Nowa odznaka").assertDoesNotExist()
        ui.onNodeWithTag("new-badge").assertDoesNotExist()
        ui.onNodeWithText("Dalej").performScrollTo().performClick()
        ui.onNodeWithText("Próba zakończona").assertIsDisplayed()
        assertTrue(goldCounter())
        ui.onNodeWithText("Spróbuj ponownie").performClick()
        ui.onNodeWithContentDescription("999 dni z rzędu").assertIsDisplayed()
        assertFalse(goldCounter())
        ui.onNodeWithContentDescription("Wróć do osiągnięć").performClick()
        ui.onNodeWithTag("badge-total").assertTextEquals("0 / 12")
        ui.onNodeWithContentDescription("Wróć na Start").performClick()
        ui.onNodeWithContentDescription("2 dni z rzędu").assertIsDisplayed()
        assertEquals(old, store.read())
    }

    @Test fun releaseBeforeFiveSecondsNeverStartsThePhoenix() {
        val original = habit(999, today.minusDays(1))
        open(original)
        ui.onNodeWithTag("flame").performSemanticsAction(SemanticsActions.OnClick)
        ui.mainClock.advanceTimeBy(900)
        ui.onNodeWithTag("charge").assertIsDisplayed()
        ui.onNodeWithTag("flame").performSemanticsAction(SemanticsActions.OnClick)
        ui.mainClock.advanceTimeBy(11000)
        ui.onNodeWithTag("charge").assertDoesNotExist()
        ui.onNodeWithTag("new-badge").assertDoesNotExist()
        ui.onNodeWithContentDescription("999 dni z rzędu").assertIsDisplayed()
        assertEquals(original, store.read().selected)
    }

    @Test fun crownTrialNeverUnlocksAnAwardOrStartsThePhoenix() {
        open(habit(2), language = "en")
        val before = store.read()
        ui.onNodeWithTag("achievements").performClick()
        ui.onNodeWithTag("badge-2000").performScrollTo().performClick()
        ui.onNodeWithText("Rainbow crown").assertIsDisplayed()
        ui.onNodeWithText(ui.activity.inLanguage("en").getString(R.string.badge_preview))
            .performScrollTo().performClick()
        ui.onNodeWithContentDescription("1999 days in a row").assertIsDisplayed()
        assertTrue(goldCounter())
        finishHold("badge-preview")
        ui.onNodeWithTag("phoenix-flight").assertDoesNotExist()
        ui.onNodeWithTag("badge-preview").assertIsDisplayed()
        ui.onNodeWithText("Rainbow crown").assertIsDisplayed()
        ui.onNodeWithText(ui.activity.inLanguage("en").getString(R.string.badge_continue))
            .performScrollTo().performClick()
        ui.onNodeWithContentDescription("2000 days in a row").assertIsDisplayed()
        assertTrue(rainbow("count"))
        assertTrue(rainbow("flame"))
        ui.onNodeWithText(ui.activity.inLanguage("en").getString(R.string.try_again)).performClick()
        ui.onNodeWithContentDescription("1999 days in a row").assertIsDisplayed()
        assertTrue(goldCounter())
        assertFalse(rainbow("flame"))
        assertEquals(before, store.read())
    }

    @Test fun restoredAndSyncedAwardsAreImmediatelyAvailableWithoutReplaying() {
        open(habit(365, today.minusDays(3), "Walking"), language = "en")
        ui.onNodeWithContentDescription("No streak").assertIsDisplayed()
        ui.onNodeWithContentDescription("Achievements").performClick()
        ui.onNodeWithTag("badge-total").assertTextEquals("8 / 12")
        ui.onNodeWithTag("badge-365").performScrollTo().performClick()
        ui.onNodeWithText("Silver laurels").assertIsDisplayed()
        ui.onNodeWithText("Earned ", substring = true).assertIsDisplayed()
        ui.onNodeWithContentDescription("Close").performClick()
        val remote = store.tracker.selected.copy(days = habit(2000).days)
        ui.runOnIdle { store.acknowledge(listOf(remote), store.tracker.withHabits(listOf(remote))) }
        ui.onNodeWithTag("badge-total").assertTextEquals("12 / 12")
        ui.onNodeWithText("All badges earned").performScrollTo().assertIsDisplayed()
        ui.onNodeWithContentDescription("Back to Home").performClick()
        ui.onNodeWithContentDescription("2000 days in a row").assertIsDisplayed()
        ui.onNodeWithTag("new-badge").assertDoesNotExist()
        assertTrue(rainbow("count"))
        assertTrue(rainbow("flame"))
    }

    @Test fun crownReplacesGoldOnLandingAndAppliesOnlyToTheEarnedHabit() {
        val reading = habit(1999, today.minusDays(1))
        val running = habit(1000, name = "Bieganie")
        open(reading, running)
        assertTrue(goldCounter())
        finishHold("new-badge")
        ui.onNodeWithTag("new-badge").assertIsDisplayed()
        ui.onNodeWithText("Tęczowa korona").assertIsDisplayed()
        assertTrue(ui.onNodeWithText("2000 dni z rzędu").captureToImage().asAndroidBitmap().hasRainbow())
        ui.onNodeWithText("Dalej").performScrollTo().performClick()
        ui.onNodeWithContentDescription("2000 dni z rzędu").assertIsDisplayed()
        assertTrue(rainbow("count"))
        assertTrue(rainbow("flame"))
        ui.onNodeWithText("Serie").performClick()
        ui.onNodeWithText("Bieganie").performClick()
        assertTrue(goldCounter())
        assertFalse(rainbow("flame"))
        assertEquals(2000, store.read().habits.first().best)
        assertEquals(running, store.read().selected)
    }
}
