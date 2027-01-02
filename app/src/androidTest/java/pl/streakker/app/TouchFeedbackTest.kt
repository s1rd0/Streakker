package pl.streakker.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TouchFeedbackTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private lateinit var scroll: ScrollState
    private lateinit var button: SemanticsNodeInteraction
    private var slop = 0f
    private var initial = 0
    private var clicks = 0

    @Before fun arrange() {
        initial = with(ui.density) { 140.dp.roundToPx() }
        ui.setContent {
            TouchProvider(Tracker(haptics = false)) {
                slop = LocalViewConfiguration.current.touchSlop
                scroll = rememberScrollState(initial)
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    Spacer(Modifier.height(220.dp))
                    Box(Modifier.fillMaxWidth().height(96.dp).testTag("button")
                        .touchClick { clicks++ }.background(Color.Black))
                    Spacer(Modifier.height(1400.dp))
                }
            }
        }
        button = ui.onNodeWithTag("button").assertIsDisplayed()
    }

    @Test fun smallHeldMovementKeepsTheHighlightAndListPosition() {
        button.performTouchInput {
            down(center)
            advanceEventTime(270)
            repeat(8) { moveBy(Offset(0f, .22f * slop), 28) }
        }
        try {
            ui.runOnIdle { assertEquals(initial, scroll.value) }
            val pixels = button.captureToImage().toPixelMap()
            val x = pixels.width / 2
            val y = pixels.height / 2
            assertTrue("The light should follow the fingertip",
                pixels[x, y + slop.toInt()].red > pixels[x, y - slop.toInt()].red)
        } finally {
            button.performTouchInput { up() }
        }
        ui.runOnIdle {
            assertEquals(initial, scroll.value)
            assertEquals(0, clicks)
        }
    }

    @Test fun aTapWithSlightDriftStillClicksExactlyOnce() {
        button.performTouchInput {
            down(center)
            advanceEventTime(280)
            moveBy(Offset(.25f * slop, -.45f * slop))
            up()
        }
        ui.runOnIdle {
            assertEquals(initial, scroll.value)
            assertEquals(1, clicks)
        }
    }

    @Test fun immediateSwipeScrollsWithoutClicking() {
        button.performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, -.55f * slop), 12) }
            up()
        }
        ui.runOnIdle {
            assertTrue(scroll.value > initial)
            assertEquals(0, clicks)
        }
    }

    @Test fun slowContinuousMovementFromTouchDownAlsoScrolls() {
        button.performTouchInput {
            down(center)
            // Cross touch slop after more than 200 ms, but never pause.
            repeat(16) { moveBy(Offset(0f, .14f * slop), 32) }
            up()
        }
        ui.runOnIdle {
            assertTrue(scroll.value < initial)
            assertEquals(0, clicks)
        }
    }

    @Test fun aShortFlickAfterHoldingStillScrolls() {
        button.performTouchInput {
            down(center)
            advanceEventTime(350)
            repeat(6) { moveBy(Offset(0f, -.48f * slop), 8) }
            up()
        }
        ui.runOnIdle {
            assertTrue(scroll.value > initial)
            assertEquals(0, clicks)
        }
    }

    @Test fun aHoldCanBecomeAScrollWithoutLiftingTheFinger() {
        button.performTouchInput {
            down(center)
            advanceEventTime(300)
            repeat(8) { moveBy(Offset(0f, .22f * slop), 28) }
            repeat(10) { moveBy(Offset(0f, slop), 14) }
            up()
        }
        ui.runOnIdle {
            assertTrue(scroll.value < initial)
            assertEquals(0, clicks)
        }
        button.performTouchInput { click() }
        ui.runOnIdle { assertEquals(1, clicks) }
    }
}
