package pl.streakker.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateSettingsTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun optionsUseSingleSelectionAndKeepVersionStageSeparate() {
        var channel by mutableStateOf(UpdateChannel.Stable)
        ui.setContent {
            TestLocale("en") {
                TouchProvider(Tracker(haptics = false)) {
                    Column {
                        InstalledVersion(AppRelease.parse("1.10.0-alpha.1", 23)!!)
                        ChannelPicker(channel) { channel = it }
                    }
                }
            }
        }
        ui.onNodeWithText("Alpha 1").assertIsDisplayed()
        for (next in listOf("Stable", "Nightly", "Master", "Stable")) {
            ui.onNodeWithTag("channel-$next").performClick().assertIsSelected()
            ui.onAllNodes(isSelected()).assertCountEquals(1)
            assertEquals(next, channel.name)
        }
    }

    @Test fun updatesHaveTheirOwnPageAndBackReturnsToSettings() {
        val store = TrackerStore(ui.activity, "app-update-navigation-test")
        store.save(Tracker(haptics = false, reduceMotion = true))
        ui.setContent { TestLocale("pl") { App(store, initialTab = Tab.Settings) } }
        ui.onNodeWithTag("updates-section").performScrollTo().performClick()
        ui.onNodeWithText("Kanał aktualizacji").assertIsDisplayed()
        ui.onNodeWithTag("updates-page").assertIsDisplayed()
        ui.onNodeWithContentDescription(ui.activity.inLanguage("pl").getString(R.string.back_to_settings)).performClick()
        ui.onNodeWithTag("updates-section").assertIsDisplayed()
    }

    @Test fun mutingAlertsLeavesChecksOnAndSwitchingToManualDoesNotForgetTheChoice() {
        var automatic by mutableStateOf(true)
        var notify by mutableStateOf(true)
        ui.setContent {
            TestLocale("en") {
                TouchProvider(Tracker(haptics = false, reduceMotion = true)) {
                    UpdateSwitches(automatic, notify, R.string.update_alert_summary,
                        { automatic = it }, { notify = it })
                }
            }
        }
        ui.onNodeWithTag("updates-notifications").assertIsOn().performClick().assertIsOff()
        ui.onNodeWithTag("updates-auto").assertIsOn().performClick().assertIsOff()
        ui.onNodeWithTag("updates-notifications").assertDoesNotExist()
        ui.onNodeWithTag("updates-auto").performClick().assertIsOn()
        ui.onNodeWithTag("updates-notifications").assertIsOff()
    }

    @Test fun manualChecksWorkWithAutomaticChecksOffAndNeverOfferDowngrades() {
        val installed = AppRelease.parse("1.10.0-master.24", 24)!!
        var state by mutableStateOf(UpdateState(automatic = false))
        var checks = 0
        ui.setContent {
            TestLocale("pl") {
                TouchProvider(Tracker(haptics = false)) {
                    UpdateStatus(installed, state, check = { checks++ })
                }
            }
        }
        ui.onNodeWithText("Sprawdź teraz").performClick()
        assertEquals(1, checks)
        ui.runOnIdle { state = state.copy(checking = true) }
        ui.onNodeWithText("Sprawdzam…").assertIsNotEnabled()
        ui.runOnIdle { state = state.copy(checking = false, issue = UpdateIssue.Connection) }
        ui.onNodeWithText("Sprawdź połączenie", substring = true).assertIsDisplayed()
        ui.runOnIdle { state = state.copy(issue = null, latest = AppRelease.parse("1.10.0-alpha.1", 23)) }
        ui.onNodeWithText("Masz nowszą wersję", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Pobierz APK").assertDoesNotExist()
        ui.runOnIdle { state = state.copy(channel = UpdateChannel.Master, latest = installed) }
        ui.onNodeWithText("Masz najnowszą wersję").assertIsDisplayed()
        ui.onNodeWithText("Pobierz APK").assertDoesNotExist()
    }

    @Test fun availableBuildLinksToItsOwnSignedApkAndNotesOnlyOnTap() {
        val installed = AppRelease.parse("1.9.3", 14)!!
        val latest = AppRelease.parse("1.10.0-alpha.1", 23)!!
        val state = UpdateState(latest = latest, checkedAt = System.currentTimeMillis())
        val opened = mutableListOf<String>()
        ui.setContent {
            TestLocale("en") {
                TouchProvider(Tracker(haptics = false)) {
                    UpdateStatus(installed, state, check = {}, open = { opened.add(it) })
                }
            }
        }
        ui.onNodeWithText("1.10.0 Alpha 1 available").assertIsDisplayed()
        ui.onNodeWithText("Last checked", substring = true).assertIsDisplayed()
        assertTrue(opened.isEmpty())
        ui.onNodeWithText("What’s new").performClick()
        ui.onNodeWithText("Download APK").performClick()
        assertEquals(listOf(latest.page, latest.download), opened)
    }
}
