package pl.streakker.app

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StreakkerDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private lateinit var store: TrackerStore
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before fun arrange() {
        store = TrackerStore(ui.activity, "streakker-instrumented")
        store.save(Tracker(haptics = false, reduceMotion = true))
        ui.setContent { TestLocale("pl") { App(store) } }
        ui.onNodeWithTag("flame").assertIsDisplayed()
    }

    private fun touch(action: Int, anchor: Long, point: Offset) {
        val event = MotionEvent.obtain(anchor, SystemClock.uptimeMillis(), action, point.x, point.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            instrumentation.sendPointerSync(event)
        } finally { event.recycle() }
    }

    private fun holdFor(duration: Long, moveOut: Boolean = false) {
        val bounds = ui.onNodeWithTag("flame").fetchSemanticsNode().boundsInWindow
        val point = bounds.center
        val anchor = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, anchor, point)
        var at = point
        try {
            if (moveOut) {
                SystemClock.sleep(160)
                at = Offset(bounds.left + 1, bounds.top + 1)
                touch(MotionEvent.ACTION_MOVE, anchor, at)
            }
            SystemClock.sleep((duration - (SystemClock.uptimeMillis() - anchor)).coerceAtLeast(0))
        } finally {
            touch(MotionEvent.ACTION_UP, anchor, at)
        }
        ui.waitForIdle()
    }

    private fun SemanticsNodeInteraction.assertUnclippedText() {
        assertIsDisplayed()
        val result = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(result) }
        val layout = result.single()
        // The text node wraps its contents but Compose can lay the paragraph
        // out at the parent's full width. Check the actual line and its height.
        assertEquals(1, layout.lineCount)
        assertFalse("Clipped '${layout.layoutInput.text}'", layout.didOverflowHeight)
        assertTrue(layout.getLineRight(0) - layout.getLineLeft(0) <= layout.size.width + 1f)
    }

    @Test fun counterDisplaysTheSamePolishDurationItAnnounces() {
        val today = LocalDate.now()
        val initial = store.tracker
        val bounds = ui.onNodeWithTag("flame").fetchSemanticsNode().boundsInWindow
        for (n in listOf(0, 1, 2, 21, 99, 100, 101, 365, 999, 1000, 2000, 8888)) {
            val days = (0 until n).map { today.minusDays(it.toLong()) }.toSet()
            ui.runOnIdle { store.save(initial.copy(habits = listOf(initial.selected.copy(days = days)))) }
            val caption = if (n == 1) "dzień z rzędu" else "dni z rzędu"
            val label = if (n == 0) "Brak serii" else "$n $caption"
            ui.onNodeWithContentDescription(label).assertIsDisplayed()
            ui.onNodeWithTag("count", useUnmergedTree = true)
                .assertTextEquals(if (n == 0) "Brak serii" else n.toString()).assertUnclippedText()
            if (n == 0) {
                ui.onNodeWithText("dni z rzędu", useUnmergedTree = true).assertDoesNotExist()
                ui.onNodeWithText("dzień z rzędu", useUnmergedTree = true).assertDoesNotExist()
            } else ui.onNodeWithText(caption, useUnmergedTree = true).assertUnclippedText()
            assertEquals(bounds, ui.onNodeWithTag("flame").fetchSemanticsNode().boundsInWindow)
        }
    }

    @Test fun physicalHoldAndDailyLock() {
        ui.onNodeWithContentDescription("Brak serii").assertIsDisplayed()
        holdFor(4750)
        assertTrue(store.read().selected.days.isEmpty())
        ui.onNodeWithTag("charge").assertDoesNotExist()
        holdFor(5200)
        ui.onNodeWithContentDescription("1 dzień z rzędu").assertIsDisplayed()
        ui.onNodeWithText("Dziś zaliczone").assertIsDisplayed()
        ui.onNodeWithTag("flame").assertIsNotEnabled()
        assertEquals(setOf(LocalDate.now()), store.read().selected.days)
        assertEquals(1, store.read().selected.current(LocalDate.now()))
    }

    @Test fun firstBadgeNeedsAFullHoldAndCannotBeEarnedTwiceToday() {
        val today = LocalDate.now()
        val reading = Habit("Czytanie", days = setOf(today.minusDays(2), today.minusDays(1)))
        ui.runOnIdle { store.save(Tracker(listOf(reading), haptics = false, reduceMotion = true)) }
        ui.onNodeWithContentDescription("2 dni z rzędu").assertIsDisplayed()
        holdFor(550)
        ui.onNodeWithTag("new-badge").assertDoesNotExist()
        assertEquals(reading, store.read().selected)
        holdFor(5200)
        ui.onNodeWithTag("new-badge").assertIsDisplayed()
        ui.onNodeWithText("Pierwsza iskra").assertIsDisplayed()
        ui.onNodeWithText("Dalej").performScrollTo().performClick()
        ui.onNodeWithContentDescription("3 dni z rzędu").assertIsDisplayed()
        ui.onNodeWithTag("flame").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Osiągnięcia").performClick()
        ui.onNodeWithTag("badge-total").assertTextEquals("1 / 12")
        ui.onNodeWithContentDescription("Wróć na Start").performClick()
        ui.onNodeWithTag("new-badge").assertDoesNotExist()
        assertEquals(reading.days + today, store.read().selected.days)
    }

    @Test fun movingOutCancels() {
        holdFor(5100, moveOut = true)
        ui.onNodeWithTag("charge").assertDoesNotExist()
        ui.onNodeWithTag("flame").assertIsEnabled()
        assertTrue(store.read().selected.days.isEmpty())
    }

    // Auto-advance cancels Compose's infinite frame clock. Drive those frames
    // manually while letting the real touch and animation timestamps advance.
    private fun withMotion(block: () -> Unit) {
        ui.mainClock.autoAdvance = false
        try {
            ui.runOnIdle { store.save(store.tracker.copy(reduceMotion = false)) }
            ui.mainClock.advanceTimeBy(180L)
            block()
        } finally { ui.mainClock.autoAdvance = true }
    }

    @Test fun earlyReleaseRewindsThenClearsWithoutAwardingADay() = withMotion {
        val flame = ui.onNodeWithTag("flame")
        val bar = ui.onNodeWithTag("charge")
        val point = flame.fetchSemanticsNode().boundsInWindow.center
        // The displayed surface also runs the shader on supported devices.
        fun orangePixels(): Int {
            val image = flame.captureToImage().asAndroidBitmap()
            var count = 0
            for (y in image.height / 3 until image.height * 9 / 10 step 6) {
                for (x in image.width / 4 until image.width * 3 / 4 step 6) {
                    val pixel = image.getPixel(x, y)
                    if (android.graphics.Color.red(pixel) - android.graphics.Color.blue(pixel) > 85) count++
                }
            }
            return count
        }
        val anchor = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, anchor, point)
        val charged = try {
            ui.mainClock.advanceTimeBy(120L)
            SystemClock.sleep(2450)
            ui.mainClock.advanceTimeBy(100L)
            bar.assertIsDisplayed()
            orangePixels().also { assertTrue(it > 25) }
        } finally { touch(MotionEvent.ACTION_UP, anchor, point) }
        ui.mainClock.advanceTimeBy(48L)
        SystemClock.sleep(75)
        ui.mainClock.advanceTimeBy(80L)
        val retreat = orangePixels()
        assertTrue("The flame did not cool ($charged -> $retreat)", retreat < charged)
        SystemClock.sleep(320)
        ui.mainClock.advanceTimeBy(350L)
        bar.assertDoesNotExist()
        assertEquals(0, orangePixels())
        assertTrue(store.read().selected.days.isEmpty())
        flame.assertIsEnabled()
    }

    @Test fun touchingDuringRewindStartsASeparateFiveSecondHold() = withMotion {
        val point = ui.onNodeWithTag("flame").fetchSemanticsNode().boundsInWindow.center
        fun contact(length: Long) {
            val anchor = SystemClock.uptimeMillis()
            touch(MotionEvent.ACTION_DOWN, anchor, point)
            try {
                ui.mainClock.advanceTimeBy(80L)
                SystemClock.sleep(length)
                ui.mainClock.advanceTimeBy(48L)
            } finally { touch(MotionEvent.ACTION_UP, anchor, point) }
            ui.mainClock.advanceTimeBy(48L)
        }
        contact(3210)
        SystemClock.sleep(75)
        contact(2090)
        SystemClock.sleep(400)
        ui.mainClock.advanceTimeBy(420L)
        ui.onNodeWithTag("flame").assertIsEnabled()
        ui.onNodeWithTag("charge").assertDoesNotExist()
        ui.onNodeWithContentDescription("Brak serii").assertIsDisplayed()
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun hapticsHasItsOwnPageWithIndependentMasterSwitch() {
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithTag("haptics-switch").assertDoesNotExist()
        ui.onNodeWithText("Próba płomienia").assertDoesNotExist()
        ui.onNodeWithTag("haptics-section").performTouchInput { click() }
        ui.onNodeWithTag("haptics-page").assertIsDisplayed()
        ui.onNodeWithTag("tab-bar").assertDoesNotExist()
        ui.onNodeWithText("Ogranicz ruch").assertDoesNotExist()
        val toggle = ui.onNodeWithTag("haptics-switch")
        toggle.assertIsOff().performClick()
        ui.onNodeWithText("Mocna").assertIsDisplayed()
        ui.onNodeWithTag("flame-sample").assertIsDisplayed()
        toggle.assertIsOn().performTouchInput { click() }
        toggle.assertIsOff()
        ui.onNodeWithTag("flame-sample").assertDoesNotExist()
        ui.onNodeWithText("Próba płomienia").assertIsDisplayed()
        ui.onNodeWithContentDescription("Wróć do ustawień").performClick()
        ui.onNodeWithTag("haptics-section").assertIsDisplayed()
        ui.onNodeWithTag("haptics-switch").assertDoesNotExist()
        assertFalse(store.read().haptics)
    }

    @Test fun backFromPreviewRestoresHapticsThenSettingsWithMotion() {
        ui.runOnIdle { store.save(store.tracker.copy(reduceMotion = false, haptics = true)) }
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Haptyka").performClick()
        ui.onNodeWithText("Próba płomienia").performClick()
        ui.onNodeWithTag("flame").assertIsDisplayed()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithTag("flame-sample").assertIsDisplayed()
        ui.onNodeWithTag("haptics-switch").assertIsOn()
        ui.onNodeWithTag("flame-sample").performClick()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithTag("haptics-page").assertDoesNotExist()
        ui.onNodeWithText("Ogranicz ruch").assertIsDisplayed()
        ui.onNodeWithTag("haptics-section").assertIsDisplayed()
        assertTrue(store.read().haptics)
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun previewLeavesHistoryUntouched() {
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Haptyka").performClick()
        ui.onNodeWithText("Próba płomienia").performClick()
        ui.onNodeWithContentDescription("1 dzień z rzędu").assertIsDisplayed()
        holdFor(550)
        ui.onNodeWithContentDescription("1 dzień z rzędu").assertIsDisplayed()
        holdFor(5200)
        ui.onNodeWithContentDescription("2 dni z rzędu").assertIsDisplayed()
        ui.onNodeWithText("Próba zakończona").assertIsDisplayed()
        ui.onNodeWithText("Spróbuj ponownie").performClick()
        ui.onNodeWithContentDescription("1 dzień z rzędu").assertIsDisplayed()
        ui.onNodeWithTag("flame").assertIsEnabled()
        ui.onNodeWithContentDescription("Wróć do haptyki").performClick()
        ui.onNodeWithContentDescription("Wróć do ustawień").performClick()
        ui.onNodeWithText("Start").performClick()
        ui.onNodeWithContentDescription("Brak serii").assertIsDisplayed()
        ui.onNodeWithTag("flame").assertIsEnabled()
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun touchStylesSamplesAndInterfaceTogglePersist() {
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Haptyka").performClick()
        ui.onNodeWithTag("haptics-switch").performClick()
        ui.onNodeWithText("Styl wibracji").performClick()
        for (style in HapticStyle.entries) {
            ui.onNodeWithTag("style-${style.name}").performScrollTo().performClick()
            ui.onNodeWithTag("style-${style.name}").assertIsSelected()
            assertEquals(style, store.read().hapticStyle)
        }
        for (button in listOf("Zakładka", "Zapis", "Zapłon")) {
            ui.onNodeWithText(button).performScrollTo().performClick()
        }
        ui.onNodeWithContentDescription("Zamknij").performClick()
        ui.onNodeWithText("Wibracje interfejsu").performScrollTo().performClick()
        val tracker = TrackerStore(ui.activity, "streakker-instrumented").tracker
        assertTrue(tracker.haptics)
        assertFalse(tracker.interfaceHaptics)
        assertEquals(HapticStyle.Pulse, tracker.hapticStyle)
        assertTrue(tracker.selected.days.isEmpty())
    }

    @Test fun singleWaveSampleAndAbortedPreviewDoNotCompleteAHabit() {
        ui.runOnIdle {
            store.save(store.tracker.copy(haptics = true, interfaceHaptics = false))
        }
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Haptyka").performClick()
        ui.onNodeWithTag("flame-sample").performScrollTo().performClick()
        ui.onNodeWithTag("flame-sample").assertIsDisplayed()
        ui.onNodeWithText("Próba płomienia").performScrollTo().performClick()
        holdFor(1150)
        ui.onNodeWithContentDescription("1 dzień z rzędu").assertIsDisplayed()
        ui.onNodeWithTag("charge").assertDoesNotExist()
        val tracker = TrackerStore(ui.activity, "streakker-instrumented").tracker
        assertFalse(tracker.interfaceHaptics)
        assertTrue(tracker.selected.days.isEmpty())
    }

    @Test fun swipeDragAndDirectJumpsWithMotion() {
        ui.runOnIdle { store.save(store.tracker.copy(reduceMotion = false)) }
        ui.onNodeWithTag("tab-pages").performTouchInput {
            swipe(Offset(width * .86f, height * .21f), Offset(width * .14f, height * .21f), 310)
        }
        ui.onNodeWithContentDescription("Dodaj serię").assertIsDisplayed()
        ui.onNodeWithTag("tab-pages").performTouchInput { swipeLeft() }
        ui.onNodeWithText("Haptyka").assertIsDisplayed()
        ui.onNodeWithTag("tab-bar").performTouchInput {
            swipe(Offset(width * .84f, center.y), Offset(width * .16f, center.y), 480)
        }
        ui.onNodeWithTag("flame").assertIsDisplayed()
        ui.onNodeWithText("Start").assertIsSelected()
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Haptyka").assertIsDisplayed().performClick()
        ui.onNodeWithText("Próba płomienia").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Wróć do haptyki").performClick()
        ui.onNodeWithContentDescription("Wróć do ustawień").performClick()
        ui.onNodeWithText("Haptyka").assertIsDisplayed()
        ui.onNodeWithText("Start").performClick()
        ui.onNodeWithTag("flame").assertIsDisplayed()
        ui.onNodeWithText("Haptyka").assertDoesNotExist()
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun theTabBarStillScrubsAfterAHold() {
        ui.onNodeWithTag("tab-bar").performTouchInput {
            down(Offset(width * .16f, center.y))
            advanceEventTime(350)
            repeat(32) { moveBy(Offset(width * .021f, 0f), 38) }
            up()
        }
        ui.onNodeWithTag("haptics-section").assertIsDisplayed()
    }

    @Test fun movingAcrossAHeldSwitchDoesNotToggleScrollOrChangeTabs() {
        ui.onNodeWithText("Ustawienia").performClick()
        val row = ui.onNodeWithText("Ogranicz ruch").assertIsOn()
        val reference = ui.onNodeWithTag("haptics-section")
        val before = reference.fetchSemanticsNode().boundsInRoot
        row.performTouchInput {
            down(center)
            advanceEventTime(280)
            repeat(16) { moveBy(Offset(width * .012f, -height * .02f), 32) }
            up()
        }
        row.assertIsOn()
        assertEquals(before, reference.fetchSemanticsNode().boundsInRoot)
        ui.onNode(hasText("Ustawienia") and hasClickAction()).assertIsSelected()
        row.performTouchInput { click() }
        row.assertIsOff()
    }

    @Test fun inspectingAStreakRowLeavesTheListAndSelectionAlone() {
        val habits = List(12) { Habit("Seria $it") }
        ui.runOnIdle { store.save(Tracker(habits, haptics = false, reduceMotion = true)) }
        ui.onNodeWithText("Serie").performClick()
        val row = ui.onNodeWithText("Seria 1")
        val before = row.fetchSemanticsNode().boundsInRoot
        row.performTouchInput {
            down(center)
            advanceEventTime(280)
            repeat(8) { moveBy(Offset(0f, -height * .022f), 28) }
            up()
        }
        assertEquals(before, row.fetchSemanticsNode().boundsInRoot)
        assertEquals(habits.first().id, store.read().selectedId)
        ui.onNode(hasText("Serie") and hasClickAction()).assertIsSelected()
        row.performTouchInput { swipe(center, center.copy(y = -height * 1.2f), 250) }
        ui.onNodeWithText("Seria 0").assertIsNotDisplayed()
    }

    @Test fun verticalFlickAfterExploringSidewaysScrollsTheListInsteadOfChangingTabs() {
        val habits = List(12) { Habit("Seria $it") }
        ui.runOnIdle { store.save(Tracker(habits, haptics = false, reduceMotion = true)) }
        ui.onNodeWithText("Serie").performClick()
        val slop = android.view.ViewConfiguration.get(ui.activity).scaledTouchSlop.toFloat()
        ui.onNodeWithText("Seria 1").performTouchInput {
            down(Offset(width * .72f, center.y))
            advanceEventTime(300)
            repeat(24) { moveBy(Offset(-.02f * width, .1f * slop), 36) }
            advanceEventTime(180)
            // Reverse the small downward drift and cross the starting row again at speed.
            repeat(4) { moveBy(Offset(0f, -.7f * slop), 10) }
            repeat(17) { moveBy(Offset(0f, -slop), 15) }
            up()
        }
        ui.onNode(hasText("Serie") and hasClickAction()).assertIsSelected()
        ui.onNodeWithText("Seria 0").assertIsNotDisplayed()
        assertEquals(habits.first().id, store.read().selectedId)
    }

    @Test fun calendarCapturesHorizontalDragsUntilRelease() {
        ui.runOnIdle { store.save(store.tracker.copy(reduceMotion = false)) }
        val calendar = ui.onNodeWithContentDescription("Historia serii")
        val home = ui.onNodeWithTag("tab-pages")
        val widthPx = home.fetchSemanticsNode().boundsInRoot.width
        calendar.performTouchInput {
            down(center)
            advanceEventTime(620)
            moveTo(center.copy(x = center.x - widthPx * .72f), 110)
            up()
        }
        ui.onNodeWithTag("flame").assertIsDisplayed()
        ui.onNodeWithText("Rekord").assertDoesNotExist()
        calendar.performTouchInput { click() }
        ui.onNodeWithText("Rekord").assertIsDisplayed()
        ui.onNodeWithContentDescription("Zamknij").performClick()
        home.performTouchInput { swipeLeft() }
        ui.onNodeWithContentDescription("Dodaj serię").assertIsDisplayed()
    }

    private fun assertFlameAnimatesInPlace() {
        val flame = ui.onNodeWithTag("flame")
        val bounds = flame.fetchSemanticsNode().boundsInRoot
        val first = flame.captureToImage().asAndroidBitmap()
        // FireRitual reads uptime, independent of the Compose test clock.
        SystemClock.sleep(340L)
        ui.mainClock.advanceTimeBy(340L)
        val second = flame.captureToImage().asAndroidBitmap()
        assertEquals("The page itself must stay still", bounds, flame.fetchSemanticsNode().boundsInRoot)
        assertFalse("A stationary finger froze the visible flame", first.sameAs(second))
        ui.onNodeWithTag("charge").assertDoesNotExist()
    }

    @Test fun calendarHoldKeepsTheFlameAnimating() = withMotion {
        val calendar = ui.onNodeWithContentDescription("Historia serii")
        calendar.performTouchInput { down(center) }
        try {
            ui.mainClock.advanceTimeBy(170L)
            assertFlameAnimatesInPlace()
        } finally {
            calendar.performTouchInput { cancel() }
        }
        ui.mainClock.advanceTimeBy(120L)
        ui.onNodeWithText("Start").assertIsSelected()
    }

    @Test fun pausingAPartialTabSwipeKeepsTheVisibleFlameAlive() = withMotion {
        val pages = ui.onNodeWithTag("tab-pages")
        val flame = ui.onNodeWithTag("flame")
        val start = flame.fetchSemanticsNode().boundsInRoot.center.x
        pages.performTouchInput {
            down(Offset(width * .86f, height * .21f))
            moveBy(Offset(-width * .2f, 0f), 140)
        }
        try {
            ui.mainClock.advanceTimeBy(180L)
            val paused = flame.fetchSemanticsNode().boundsInRoot
            assertTrue("Start must actually be partway off screen", paused.center.x < start * .85f)
            flame.performSemanticsAction(SemanticsActions.OnClick)
            assertFlameAnimatesInPlace()
        } finally {
            pages.performTouchInput { cancel() }
        }
        ui.mainClock.advanceTimeBy(800L)
        ui.onNodeWithText("Start").assertIsSelected()
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun litFlameIsAlreadyMovingWhenSwipingBackToStart() = withMotion {
        ui.runOnIdle { store.save(store.tracker.mark(store.tracker.selectedId, LocalDate.now())) }
        ui.onNodeWithText("Serie").performClick()
        ui.mainClock.advanceTimeBy(900L)
        val pages = ui.onNodeWithTag("tab-pages")
        ui.onNodeWithTag("flame").assertDoesNotExist()
        pages.performTouchInput {
            down(Offset(width * .08f, height * .8f))
            moveBy(Offset(width * .78f, 0f), 250)
        }
        try {
            ui.mainClock.advanceTimeBy(180L)
            ui.onNodeWithTag("flame").assertIsNotEnabled()
            assertFlameAnimatesInPlace()
        } finally {
            pages.performTouchInput { up() }
        }
        ui.mainClock.advanceTimeBy(900L)
        ui.onNodeWithText("Start").assertIsSelected()
    }

    @Test fun calendarPreventsSwitchingTabsWithASecondFingerAndUnlocksOnCancel() {
        val calendar = ui.onNodeWithContentDescription("Historia serii").fetchSemanticsNode().boundsInRoot.center
        val tab = ui.onNodeWithText("Serie").fetchSemanticsNode().boundsInRoot.center
        ui.onRoot().performTouchInput { down(0, calendar) }
        ui.waitForIdle()
        ui.onRoot().performTouchInput {
            advanceEventTime(450)
            down(1, tab)
            advanceEventTime(100)
            up(1)
            cancel()
        }
        ui.onNodeWithTag("flame").assertIsDisplayed()
        ui.onNodeWithText("Start").assertIsSelected()
        ui.onNodeWithText("Rekord").assertDoesNotExist()
        ui.onNodeWithText("Serie").performClick()
        ui.onNodeWithContentDescription("Dodaj serię").assertIsDisplayed()
    }

    @Test fun navigationEditingAndCalendar() {
        ui.onNodeWithText("Serie").performClick()
        ui.onNodeWithContentDescription("Dodaj serię").performClick()
        ui.onNodeWithTag("habit-name").performTextInput("Czytanie")
        ui.onNodeWithText("Utwórz serię").performClick()
        ui.onNodeWithText("Czytanie").assertIsDisplayed()
        assertEquals("Czytanie", store.read().selected.name)
        ui.onNodeWithContentDescription("Historia serii").performClick()
        ui.onNodeWithText("Rekord").assertIsDisplayed()
        ui.onNodeWithContentDescription("Poprzedni miesiąc").performClick()
        ui.onNodeWithContentDescription("Następny miesiąc").assertIsEnabled().performClick()
        ui.onNodeWithContentDescription("Zamknij").performClick()
        ui.onNodeWithText("Serie").performClick()
        ui.onNodeWithContentDescription("Edytuj serię Czytanie").performClick()
        ui.onNodeWithTag("habit-name").performTextReplacement("Spacer")
        ui.onNodeWithText("Zapisz").performClick()
        assertEquals("Spacer", store.read().selected.name)
        ui.onNodeWithContentDescription("Edytuj serię Spacer").performClick()
        ui.onNodeWithText("Usuń serię").performClick()
        ui.onNodeWithText("Usuń serię").performClick()
        ui.waitForIdle()
        assertEquals("Moja seria", store.read().selected.name)
        assertEquals(1, store.read().habits.size)
    }

    @Test fun preferencesSurviveReload() {
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Haptyka").performClick()
        ui.onNodeWithTag("haptics-switch").performClick()
        ui.onNodeWithText("Mocna").performClick()
        ui.onNodeWithContentDescription("Wróć do ustawień").performClick()
        ui.onNodeWithText("Ogranicz ruch").performScrollTo().performClick()
        ui.waitForIdle()
        val snapshot = TrackerStore(ui.activity, "streakker-instrumented").read()
        assertTrue(snapshot.haptics)
        assertEquals(Intensity.Strong, snapshot.intensity)
        assertFalse(snapshot.reduceMotion)
    }

    @Test fun rapidRetargetAndCancelledSwipeDoNotChangeHistory() {
        ui.runOnIdle { store.save(store.tracker.copy(reduceMotion = false)) }
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        try {
            val bar = ui.onNodeWithTag("tab-bar")
            for (p in listOf(.84f, .5f, .84f, .16f)) {
                bar.performTouchInput { click(Offset(width * p, center.y)) }
                ui.mainClock.advanceTimeBy(80)
            }
        } finally { ui.mainClock.autoAdvance = true }
        ui.waitForIdle()
        ui.onNodeWithText("Start").assertIsSelected()
        ui.onNodeWithTag("flame").assertIsDisplayed()
        ui.onNodeWithTag("tab-pages").performTouchInput {
            swipe(Offset(width * .86f, height * .21f), Offset(width * .79f, height * .21f), 400)
        }
        ui.onNodeWithTag("flame").assertIsEnabled()
        ui.onNodeWithContentDescription("Dodaj serię").assertDoesNotExist()
        ui.onNodeWithText("Haptyka").assertDoesNotExist()
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun controlsOnNewPageAcceptFirstTapAfterTheSlide() {
        ui.runOnIdle { store.save(store.tracker.copy(reduceMotion = false)) }
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        try {
            ui.onNodeWithText("Ustawienia").performTouchInput { click() }
            ui.mainClock.advanceTimeBy(475)
            ui.onNodeWithText("Ogranicz ruch").performTouchInput { click() }
        } finally { ui.mainClock.autoAdvance = true }
        ui.waitForIdle()
        assertTrue(store.read().reduceMotion)
    }

    @Test fun secondFingerCancelsHoldAndAllowsAnotherAttempt() {
        ui.onNodeWithTag("flame").performTouchInput {
            down(0, center)
            advanceEventTime(400)
            down(1, center.copy(x = center.x + 10f))
            up(1)
            up(0)
        }
        ui.onNodeWithTag("charge").assertDoesNotExist()
        ui.onNodeWithTag("flame").assertIsEnabled()
        assertTrue(store.read().selected.days.isEmpty())
    }

    @Test fun physicalSecondFingerOutsideTheFlameCannotCompleteTheDay() {
        val bounds = ui.onNodeWithTag("flame").fetchSemanticsNode().boundsInWindow
        val point = bounds.center
        val anchor = SystemClock.uptimeMillis()
        val properties = Array(2) { index -> MotionEvent.PointerProperties().apply {
            id = index
            toolType = MotionEvent.TOOL_TYPE_FINGER
        } }
        val coords = Array(2) { index -> MotionEvent.PointerCoords().apply {
            x = if (index == 0) point.x else bounds.right + 30f
            y = point.y
            pressure = 1f
            size = 1f
        } }
        fun multi(action: Int) {
            val event = MotionEvent.obtain(anchor, SystemClock.uptimeMillis(),
                action or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, properties, coords,
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            try { instrumentation.sendPointerSync(event) } finally { event.recycle() }
        }
        touch(MotionEvent.ACTION_DOWN, anchor, point)
        try {
            SystemClock.sleep(370)
            multi(MotionEvent.ACTION_POINTER_DOWN)
            SystemClock.sleep(180)
            multi(MotionEvent.ACTION_POINTER_UP)
            SystemClock.sleep(4690)
        } finally { touch(MotionEvent.ACTION_UP, anchor, point) }
        ui.onNodeWithTag("charge").assertDoesNotExist()
        ui.onNodeWithTag("flame").assertIsEnabled()
        assertTrue(store.read().selected.days.isEmpty())
    }
}
