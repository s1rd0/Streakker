package pl.streakker.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AccountFlowTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val id = "8820d15f-8aa7-45fc-8762-5d532dbae918"
    private val name = "streakker-auth-test"
    private val mail = "test@example.invalid"
    private val saved = SavedStateHandle()
    private val habit = Habit("Rower", "cloud-test", setOf(LocalDate.now().minusDays(1)))
    private val api = object : AccountService {
        var sent = 0
        var fetched = 0
        var signedOut = false
        var row = CloudRow("a", listOf(habit))
        override suspend fun sendCode(email: String) {
            assertEquals(mail, email)
            sent++
        }
        override suspend fun verify(email: String, code: String): Session {
            if (code != "00123456") throw ApiFailure(403, "otp_expired")
            return Session(id, email, "test-access", "test-refresh", System.currentTimeMillis() / 1000 + 500)
        }
        override suspend fun logout(session: Session) { signedOut = true }
        override suspend fun renew(session: Session): Session = error("Unexpected renewal")
        override suspend fun fetch(session: Session): CloudRow {
            fetched++
            return row
        }
        override suspend fun write(session: Session, revision: String?, habits: List<Habit>): Boolean {
            delay(10)
            assertEquals(row.revision, revision)
            row = CloudRow("b", habits)
            return true
        }
    }
    private var language by mutableStateOf("pl")
    private lateinit var model: AccountModel
    private fun clearFixture() {
        for (file in listOf(name, "${name}_account", "${name}_$id")) {
            ui.activity.getSharedPreferences(file, 0).edit().clear().commit()
        }
    }

    @Before fun arrange() {
        clearFixture()
        val local = TrackerStore(ui.activity, name)
        local.save(Tracker(listOf(Habit("Czytanie", "book", setOf(LocalDate.now()))),
            haptics = false, reduceMotion = true))
        model = AccountModel(ui.activity.application, api, name, saved)
        ui.setContent { TestLocale(language) { StreakkerRoot(model) } }
    }

    @Test fun loginErrorAndCodeFormRelocalizeWithoutNewRequest() {
        ui.runOnIdle { language = "en" }
        ui.onNodeWithText("Swipe up").performClick()
        ui.onNodeWithText("Sign in with email").performClick()
        ui.onNodeWithTag("email").performTextInput(mail)
        ui.onNodeWithText("Send code").performClick()
        ui.onNodeWithText("Enter your code").assertIsDisplayed()
        ui.onNodeWithTag("otp").performTextInput("123456")
        ui.onNodeWithText("Sign in").performClick()
        ui.onNodeWithText("That code is incorrect", substring = true).assertExists()
        ui.runOnIdle { language = "pl" }
        ui.onNodeWithText("Kod jest błędny", substring = true).assertExists()
        ui.onNodeWithText("Wpisz kod").assertIsDisplayed()
        ui.onNodeWithTag("otp").performTextReplacement("00123456")
        ui.onNodeWithText("Zaloguj się").performClick()
        ui.waitUntil(10000) { model.stage == Stage.Home && model.syncState == SyncState.Synced }
        ui.runOnIdle { language = "en" }
        ui.onNodeWithText("Rower").assertIsDisplayed()
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Synced").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Account").performScrollTo().performClick()
        ui.onNodeWithText("Sync now").assertIsDisplayed()
        ui.onNodeWithText("Copy guest streaks").assertIsDisplayed()
        assertEquals(1, api.sent)
        assertEquals(mail, model.email)
    }

    @Test fun mailAppReturnRestoresFormWithoutSendingAgain() {
        ui.onNodeWithTag("swipe").performClick()
        ui.onNodeWithText("Zaloguj się e-mailem").performClick()
        ui.onNodeWithTag("email").performTextInput(mail)
        ui.onNodeWithText("Wyślij kod").performClick()
        ui.onNodeWithTag("otp").performTextInput("001234")
        val restored = ui.runOnIdle {
            AccountModel(ui.activity.application, api, name, saved)
        }
        assertEquals(Stage.Login, restored.stage)
        assertEquals(mail, restored.sentTo)
        assertEquals(1, api.sent)
        assertEquals(setOf("requested", "address", "retryAt"), saved.keys())
        ui.onNodeWithText("Wejdź jako gość").performClick()
        assertTrue(saved.keys().isEmpty())
    }
    @After fun finish() {
        ui.runOnIdle { if (model.email != null) model.logout() }
        clearFixture()
    }

    @Test fun anExistingCodeRequiresServerVerificationWithoutSendingAnotherEmail() {
        ui.onNodeWithTag("swipe").performClick()
        ui.onNodeWithText("Zaloguj się e-mailem").performClick()
        ui.onNodeWithText("Mam już kod").performClick()
        ui.onNodeWithText("Wpisz poprawny adres e-mail.").assertIsDisplayed()
        ui.onNodeWithTag("email").performTextInput(mail)
        ui.onNodeWithText("Mam już kod").performClick()
        ui.onNodeWithTag("otp").performTextInput("123456")
        ui.onNodeWithText("Zaloguj się").performClick()
        ui.onNodeWithText("Kod jest błędny", substring = true).assertExists()
        assertTrue(model.isGuest)
        assertEquals(0, api.sent)
        val restored = ui.runOnIdle { AccountModel(ui.activity.application, api, name, saved) }
        assertEquals(mail, restored.sentTo)
        assertEquals(0L, restored.retryAt)
        ui.onNodeWithTag("otp").performTextReplacement("00123456")
        ui.onNodeWithText("Zaloguj się").performClick()
        ui.waitUntil(10000) { model.stage == Stage.Home && model.syncState == SyncState.Synced }
        assertEquals(0, api.sent)
        assertEquals(mail, model.email)
        assertTrue(saved.keys().isEmpty())
        ui.onNodeWithText("Rower").assertIsDisplayed()
    }

    @Test fun smallPullCancelsSwipeAndGuestKeepsOldDataWithoutCallingServer() {
        ui.onNodeWithTag("welcome").performTouchInput {
            swipe(center, center.copy(y = center.y - height * .04f), 250)
        }
        ui.onNodeWithTag("welcome").assertIsDisplayed().performTouchInput { swipeUp() }
        ui.onNodeWithText("Wejdź jako gość").assertIsDisplayed().performClick()
        ui.onNodeWithText("Czytanie").assertIsDisplayed()
        ui.onNodeWithText("Dziś zaliczone").assertIsDisplayed()
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Tryb gościa").performScrollTo().performClick()
        ui.onNodeWithText("Wróć do trybu gościa").performClick()
        ui.onNodeWithText("Czytanie").assertIsDisplayed()
        val fresh = AccountModel(ui.activity.application, api, name, SavedStateHandle())
        assertEquals(Stage.Home, fresh.stage)
        assertEquals("Czytanie",fresh.store.tracker.selected.name)
        assertEquals(0, api.sent)
        assertEquals(0, api.fetched)
    }

    @Test fun codeFlowWrongCodeRetryIsolationEncryptedSessionImportAndLogout() {
        ui.onNodeWithTag("swipe").performClick()
        ui.onNodeWithText("Zaloguj się e-mailem").performClick()
        ui.onNodeWithTag("email").performTextInput("abc")
        ui.onNodeWithText("Wyślij kod").performClick()
        ui.onNodeWithText("Wpisz poprawny adres e-mail.").assertIsDisplayed()
        assertEquals(0, api.sent)
        ui.onNodeWithTag("email").performTextReplacement(mail)
        ui.onNodeWithText("Wyślij kod").performClick()
        ui.onNodeWithTag("otp").performTextInput("123456")
        ui.onNodeWithText("Zaloguj się").performClick()
        ui.onNodeWithText("Kod jest błędny", substring = true).assertExists()
        ui.onNodeWithTag("otp").performTextReplacement("00123456")
        ui.onNodeWithText("Zaloguj się").performClick()
        ui.waitUntil(10000) { model.stage == Stage.Home && model.syncState == SyncState.Synced }
        ui.onNodeWithText("Rower").assertIsDisplayed()
        assertEquals(1, api.sent)
        assertEquals(1, model.store.tracker.habits.size)
        assertEquals("Czytanie", model.guest.tracker.selected.name)
        val prefs = ui.activity.getSharedPreferences("${name}_account", 0)
        val envelope = prefs.getString("session", null)!!
        assertFalse(envelope.contains(mail) || envelope.contains("test-refresh"))
        val session = runBlocking { SessionVault(ui.activity, name).read() }
        assertEquals(mail, session.email)
        assertEquals("test-refresh",session.refresh)
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Konto").performScrollTo().performClick()
        ui.onNodeWithText("Skopiuj serie gościa").performClick()
        ui.onNodeWithText("Skopiuj serie").performClick()
        ui.waitUntil(5000) { api.row.habits.size == 2 }
        assertEquals(habit, api.row.habits.first())
        ui.onNodeWithText("Wyloguj się").performClick()
        ui.waitUntil(5000) { api.signedOut && model.stage == Stage.Login }
        assertFalse(prefs.contains("session"))
        ui.onNodeWithText("Wejdź jako gość").performClick()
        ui.onNodeWithText("Czytanie").assertIsDisplayed()
        assertEquals(1, model.store.tracker.habits.size)
        assertEquals("Rower", TrackerStore(ui.activity, "${name}_$id", true).tracker.selected.name)
    }
}
