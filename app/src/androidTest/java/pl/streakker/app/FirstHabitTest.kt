package pl.streakker.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.IOException
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirstHabitTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val id = "40bacfca-6cb7-4546-91b5-b03871785176"
    private val name = "streakker-first-test"
    private val api = object : AccountService {
        var row: CloudRow? = null
        var online = true
        var writes = 0
        var fetches = 0
        override suspend fun sendCode(email: String) = Unit
        override suspend fun verify(email: String, code: String) =
            Session(id, email, "test-access", "test-refresh", System.currentTimeMillis() / 1000 + 500)
        override suspend fun logout(session: Session) = Unit
        override suspend fun renew(session: Session): Session = error("Unexpected renewal")
        override suspend fun fetch(session: Session): CloudRow? {
            fetches++
            if (!online) throw IOException()
            return row
        }
        override suspend fun write(session: Session, revision: String?, habits: List<Habit>): Boolean {
            writes++
            row = CloudRow("v$writes", habits)
            return true
        }
    }
    private var language by mutableStateOf("pl")
    private var active by mutableStateOf<AccountModel?>(null)
    private val model get() = checkNotNull(active)
    private fun reset() {
        for (file in listOf(name, "${name}_account", "${name}_$id")) {
            ui.activity.getSharedPreferences(file, 0).edit().clear().commit()
        }
    }

    @Before fun arrange() {
        reset()
        active = AccountModel(ui.activity.application, api, name, SavedStateHandle())
        ui.setContent { TestLocale(language) { StreakkerRoot(model) } }
        ui.onNodeWithTag("swipe").performClick()
    }
    @After fun finish() {
        ui.runOnIdle {
            if (model.email != null) model.logout()
            model.viewModelScope.cancel()
        }
        reset()
    }

    private fun signIn() {
        ui.onNodeWithText("Zaloguj się e-mailem").performClick()
        ui.onNodeWithTag("email").performTextInput("first@example.invalid")
        ui.onNodeWithText("Wyślij kod").performClick()
        ui.onNodeWithTag("otp").performTextInput("123456")
        ui.onNodeWithText("Zaloguj się").performClick()
    }

    private fun restart() {
        ui.runOnIdle {
            model.viewModelScope.cancel()
            active = AccountModel(ui.activity.application, api, name, SavedStateHandle())
        }
    }

    private val today = LocalDate.now()
    private val reading = Habit("Czytanie", "book", setOf(today.minusDays(8), today.minusDays(1), today))

    @Test fun englishGuestSetupPreservesTheChosenNameAfterChangingLanguage() {
        ui.runOnIdle { language = "en" }
        ui.onNodeWithText("Continue as a guest").performClick()
        ui.onNodeWithText("Name your\nfirst streak").assertIsDisplayed()
        ui.onNodeWithText("Create streak").assertIsNotEnabled()
        ui.onNodeWithText("Reading").performClick()
        ui.onNodeWithText("Create streak").performClick()
        ui.onNodeWithText("Reading").assertIsDisplayed()
        ui.onNodeWithContentDescription("No streak").assertIsDisplayed()
        ui.runOnIdle { language = "pl" }
        ui.onNodeWithText("Reading").assertIsDisplayed()
        ui.onNodeWithContentDescription("Brak serii").assertIsDisplayed()
        assertEquals("Reading", model.guest.read().selected.name)
        assertEquals(0, api.writes)
        assertEquals(0, api.fetches)
    }

    @Test fun existingGuestContinuesAfterLoginAndUpdateWithoutRenaming() {
        ui.onNodeWithText("Wejdź jako gość").performClick()
        ui.onNodeWithText("Czytanie").performClick()
        ui.onNodeWithText("Utwórz serię").performClick()
        val local = Tracker(listOf(reading), intensity = Intensity.Strong, interfaceHaptics = false)
        ui.runOnIdle { model.update(local) }
        ui.onNodeWithText("Ustawienia").performClick()
        ui.onNodeWithText("Tryb gościa").performScrollTo().performClick()
        signIn()
        ui.waitUntil(8000) { model.stage == Stage.GuestHabits }
        ui.onNodeWithTag("first-name").assertDoesNotExist()
        assertFalse(model.store.hasTracker)
        assertFalse(model.fromGuest)
        assertNull(runBlocking { visibleStreak(ui.activity, today, name) })
        assertEquals(0, api.writes)

        // Same state as an upgrade from 1.6 while the empty account was waiting for a name.
        restart()
        ui.waitUntil(8000) { model.stage == Stage.GuestHabits }
        ui.onNodeWithText("Twoja seria").assertIsDisplayed()
        ui.onNodeWithText("Czytanie", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("2 dni z rzędu", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("first@example.invalid").assertIsDisplayed()
        ui.onNodeWithTag("first-name").assertDoesNotExist()
        ui.runOnIdle { model.requestSync() }
        assertEquals(0, api.writes)
        assertFalse(model.store.hasTracker)
        ui.onNodeWithText("Zapisz na koncie").performScrollTo().performClick()
        ui.waitUntil(8000) { model.syncState == SyncState.Synced && api.row != null }
        ui.onNodeWithText("Czytanie").assertIsDisplayed()
        ui.onNodeWithText("Dziś zaliczone").assertIsDisplayed()
        assertEquals(local.habits, api.row!!.habits)
        assertEquals(WidgetStreak(2, Honors.None, true), runBlocking { visibleStreak(ui.activity, today, name) })
        assertEquals(local, model.guest.read())
        assertEquals(local, model.store.read())
        assertEquals(1, api.writes)
        restart()
        ui.waitUntil(8000) { model.stage == Stage.Home && model.syncState == SyncState.Synced }
        ui.onNodeWithTag("guest-habits").assertDoesNotExist()
        assertEquals(local, model.store.tracker)
        assertEquals(1, api.writes)
    }

    @Test fun importKeepsAllSeriesSelectionAndHistoryThroughOfflineRestart() {
        val local = Tracker(listOf(Habit("Rower"), reading, Habit("Woda"), Habit("Spacer")),
            selectedId = reading.id, reduceMotion = true, haptics = false)
        ui.runOnIdle { model.guest.save(local) }
        signIn()
        ui.waitUntil(8000) { model.stage == Stage.GuestHabits }
        ui.onNodeWithText("Pokaż pozostałe (1)").performScrollTo().performClick()
        ui.onNodeWithText("Spacer", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        api.online = false
        ui.onNodeWithText("Zapisz na koncie").performScrollTo().performClick()
        ui.waitUntil(8000) { model.syncState == SyncState.Offline }
        assertEquals(local, model.store.read())
        assertEquals(0, api.writes)
        api.online = true
        restart()
        ui.waitUntil(8000) { model.stage == Stage.Home && model.syncState == SyncState.Synced }
        assertEquals(local.habits, api.row!!.habits)
        assertEquals(reading, model.store.tracker.selected)
        assertEquals(1, api.writes)
        ui.runOnIdle { model.update(model.store.tracker.mark(reading.id, today.minusDays(2))) }
        ui.waitUntil(8000) { model.syncState == SyncState.Synced }
        assertEquals(local, model.guest.read())
        assertEquals(3, model.store.tracker.selected.current(today))
    }

    @Test fun startingFreshIsOptionalAndDoesNotUploadGuestData() {
        val local = Tracker(listOf(reading))
        ui.runOnIdle { model.guest.save(local) }
        signIn()
        ui.waitUntil(8000) { model.stage == Stage.GuestHabits }
        ui.onNodeWithText("Zacznij z nową serią").performScrollTo().performClick()
        ui.onNodeWithText("Trening").performClick()
        ui.onNodeWithContentDescription("Wstecz").performClick()
        ui.onNodeWithTag("guest-habits").assertIsDisplayed()
        assertFalse(model.store.hasTracker)
        assertEquals(0, api.writes)
        ui.onNodeWithText("Zacznij z nową serią").performScrollTo().performClick()
        ui.onNodeWithText("Spacer").performClick()
        ui.onNodeWithText("Utwórz serię").performClick()
        ui.waitUntil(8000) { api.row != null }
        assertEquals("Spacer", api.row!!.habits.single().name)
        assertTrue(api.row!!.habits.single().days.isEmpty())
        assertEquals(local, model.guest.read())
    }

    @Test fun namedButNotStartedGuestHabitCanBeKeptAndBackDoesNotUploadIt() {
        val local = Tracker(listOf(Habit("Moja seria")))
        ui.runOnIdle { model.guest.save(local) }
        signIn()
        ui.waitUntil(8000) { model.stage == Stage.GuestHabits }
        ui.onNodeWithText("Moja seria", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithText("Brak serii", useUnmergedTree = true).assertIsDisplayed()
        ui.onNodeWithContentDescription("Wstecz").performClick()
        ui.onNodeWithText("Moja seria").assertIsDisplayed()
        assertTrue(model.isGuest && model.fromGuest)
        assertFalse(SessionVault(ui.activity, name).hasSession)
        assertEquals(local, model.store.read())
        assertEquals(0, api.writes)
    }

    @Test fun accountCreatedElsewhereDuringChoiceKeepsBothHistories() {
        ui.runOnIdle { model.guest.save(Tracker(listOf(reading))) }
        signIn()
        ui.waitUntil(8000) { model.stage == Stage.GuestHabits }
        val other = Habit("Rower", "bike", setOf(today.minusDays(2)))
        api.row = CloudRow("other-device", listOf(other))
        ui.onNodeWithText("Zapisz na koncie").performScrollTo().performClick()
        ui.waitUntil(8000) { model.syncState == SyncState.Synced && api.writes == 1 }
        assertEquals(listOf(other, reading), api.row!!.habits)
        assertEquals(reading, model.store.read().selected)
        assertEquals(listOf(reading), model.guest.read().habits)
    }

    @Test fun guestCreatesExactlyOneNamedHabitAndKeepsItAfterRestart() {
        ui.onNodeWithText("Wejdź jako gość").performClick()
        ui.onNodeWithTag("first-habit").assertIsDisplayed()
        ui.onNodeWithText("Utwórz serię").assertIsNotEnabled()
        ui.onNodeWithTag("first-name").performTextInput("   ")
        ui.onNodeWithText("Utwórz serię").assertIsNotEnabled()
        ui.onNodeWithTag("first-name").performTextReplacement("a".repeat(Tracker.NAME_LIMIT + 1))
        ui.onNodeWithText("Utwórz serię").assertIsNotEnabled()
        ui.onNodeWithText("Skróć nazwę do 40 znaków.").assertIsDisplayed()
        ui.onNodeWithTag("first-name").performTextReplacement("  Nauka włoskiego  ")
        ui.onNodeWithTag("first-name").performImeAction()
        ui.onNodeWithText("Nauka włoskiego").assertIsDisplayed()
        ui.onNodeWithContentDescription("Brak serii").assertIsDisplayed()
        val restored = AccountModel(ui.activity.application, api, name, SavedStateHandle())
        assertEquals(Stage.Home, restored.stage)
        assertEquals("Nauka włoskiego", restored.store.tracker.habits.single().name)
        assertTrue(restored.store.tracker.selected.days.isEmpty())
        assertEquals(0, api.writes)
        assertEquals(0, api.fetches)
    }

    @Test fun leavingSetupDoesNotSaveAPhantomGuest() {
        ui.onNodeWithText("Wejdź jako gość").performClick()
        ui.onNodeWithText("Trening").performClick()
        ui.onNodeWithContentDescription("Wstecz").performClick()
        ui.onNodeWithText("Wejdź jako gość").assertIsDisplayed()
        assertFalse(model.fromGuest)
        assertFalse(model.guest.hasTracker)
        ui.onNodeWithText("Wejdź jako gość").performClick()
        ui.onNodeWithText("Spacer").performClick()
        ui.onNodeWithText("Utwórz serię").performClick()
        ui.onNodeWithText("Spacer").assertIsDisplayed()
        assertEquals("Spacer", model.guest.read().habits.single().name)
    }

    @Test fun newAccountDoesNotUploadThePlaceholder() {
        signIn()
        ui.waitUntil(8000) { model.stage == Stage.FirstHabit }
        assertEquals(0, api.writes)
        ui.onNodeWithText("Czytanie").performClick()
        ui.onNodeWithText("Utwórz serię").performClick()
        ui.waitUntil(8000) { model.syncState == SyncState.Synced && api.row != null }
        ui.onNodeWithText("Czytanie").assertIsDisplayed()
        assertEquals("Czytanie", api.row!!.habits.single().name)
        assertEquals(1, api.writes)
        assertFalse(model.guest.hasTracker)
    }

    @Test fun networkFailureCannotReplaceAnExistingHabit() {
        api.online = false
        api.row = CloudRow("old", listOf(Habit("Pływanie")))
        signIn()
        ui.waitUntil(8000) { model.syncState == SyncState.Offline }
        ui.onNodeWithTag("first-name").assertDoesNotExist()
        api.online = true
        ui.onNodeWithText("Spróbuj ponownie").performClick()
        ui.waitUntil(8000) { model.stage == Stage.Home }
        ui.onNodeWithText("Pływanie").assertIsDisplayed()
        assertEquals("Pływanie", model.store.read().habits.single().name)
        assertEquals(0, api.writes)
    }
}
