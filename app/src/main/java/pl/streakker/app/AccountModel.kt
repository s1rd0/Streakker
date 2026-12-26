package pl.streakker.app

import android.app.Application
import android.os.SystemClock
import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.IOException

internal enum class Stage { Restoring, Welcome, Login, GuestHabits, FirstHabit, Home }
internal enum class SyncState(val label: String) {
    Pending("Czeka na synchronizację"), Syncing("Synchronizacja…"), Synced("Zsynchronizowano"),
    Offline("Brak połączenia. Serie są zapisane na telefonie."),
    Problem("Nie udało się zsynchronizować. Zmiany zostają na telefonie."),
}

internal class AccountModel(
    app: Application, private val api: AccountService, private val namespace: String,
    private val saved: SavedStateHandle,
) : AndroidViewModel(app) {
    constructor(app: Application, saved: SavedStateHandle) : this(app, Supabase(), "streakker", saved)

    private val vault = SessionVault(app, namespace)
    // The OS may reclaim our process while the user is in the mail app.
    // Save the address for this task only. The code is never persisted.
    private val requestedAt = saved.get<Long>("requested") ?: -1L
    private val age = SystemClock.elapsedRealtime() - requestedAt
    private val pendingAddress = saved.get<String>("address")?.takeIf {
        requestedAt >= 0L && age in 0L..3_600_000L && !vault.hasSession
    }
    val guest = TrackerStore(app, namespace)
    var store by mutableStateOf(guest)
        private set
    var stage by mutableStateOf(when {
        vault.hasSession -> Stage.Restoring
        pendingAddress != null -> Stage.Login
        vault.isGuest -> Stage.Home
        vault.sawIntro -> Stage.Login
        else -> Stage.Welcome
    })
        private set

    private var session by mutableStateOf<Session?>(null)
    val email: String? get() = session?.email
    val isGuest: Boolean get() = session == null
    val fromGuest: Boolean get() = vault.isGuest
    var sentTo by mutableStateOf(pendingAddress)
        private set
    var retryAt by mutableLongStateOf(if (pendingAddress == null) 0L else
        saved.get<Long>("retryAt") ?: (requestedAt + 60_000L))
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var syncState by mutableStateOf(SyncState.Pending)
        private set
    private var authJob: Job? = null
    private var syncJob: Job? = null
    private val syncRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        if (namespace == "streakker") viewModelScope.launch {
            snapshotFlow { if (stage == Stage.Home) store.tracker.selected else null }
                .collect { StreakWidget.refresh(app) }
        }
        if (stage == Stage.Restoring) viewModelScope.launch {
            try {
                openAccount(vault.read())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                expire()
            }
        }
    }

    private fun openAccount(value: Session) {
        val accountStore = TrackerStore(getApplication(), "${namespace}_${value.userId}", member = true)
        session = value
        store = accountStore
        forgetCode()
        error = null
        retryAt = 0L
        syncState = SyncState.Pending
        // A new installation may belong to a returning user. Check the server
        // before asking for a name or uploading a placeholder habit.
        stage = if (accountStore.hasTracker) Stage.Home else Stage.Restoring
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            for (event in syncRequests) {
                // A burst of UI changes or network callbacks needs just one fetch.
                delay(180)
                syncRequests.tryReceive()
                sync()
            }
        }
        requestSync()
    }

    // A queued retry must not replace the setup screen or upload an unconfirmed tracker.
    private val canSync get() = stage == Stage.Restoring || stage == Stage.Home

    fun requestSync() {
        if (session != null && canSync) syncRequests.trySend(Unit)
    }

    fun update(next: Tracker) {
        val changed = store.tracker.habits != next.habits
        store.save(next)
        if (!isGuest && changed) {
            syncState = SyncState.Pending
            requestSync()
        }
    }

    fun copyGuest() {
        if (isGuest || !guest.hasTracker) return
        if (stage == Stage.GuestHabits) {
            // The account is empty. Preserve IDs, selection and local preferences
            // without adding a starter habit or changing the guest's data.
            finishSetup(guest.tracker)
            return
        }
        if (stage != Stage.Home) return
        val current = store.tracker
        val result = importGuest(current.habits, guest.tracker.habits)
        if (result != current.habits) update(current.withHabits(result))
    }

    private suspend fun refresh(old: Session): Session? {
        return try {
            val result = api.renew(old)
            vault.save(result)
            session = result
            result
        } catch (failure: ApiFailure) {
            if (failure.status in listOf(400, 401, 403)) {
                expire()
                null
            } else throw failure
        }
    }

    private suspend fun loadOrSync(current: Session) {
        val local = store
        if (local.hasTracker) {
            reconcile(current, local, api)
            return
        }
        val row = api.fetch(current)
        if (local !== store) return
        if (row == null) {
            // Also covers a process restart after OTP verification. Saving the
            // session clears the guest flag, but not the guest's stored tracker.
            stage = if (guest.hasTracker) Stage.GuestHabits else Stage.FirstHabit
        } else {
            local.acknowledge(row.habits, local.tracker.withHabits(row.habits))
            stage = Stage.Home
        }
    }

    private suspend fun sync() {
        if (!canSync) return
        var current = session ?: return
        syncState = SyncState.Syncing
        try {
            if (current.expires <= System.currentTimeMillis() / 1000 + 90) current = refresh(current) ?: return
            try {
                loadOrSync(current)
            } catch (failure: ApiFailure) {
                if (failure.status != 401) throw failure
                current = refresh(current) ?: return
                loadOrSync(current)
            }
            syncState = SyncState.Synced
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            syncState = if (e is IOException && e !is ApiFailure) SyncState.Offline else SyncState.Problem
        }
    }

    private fun leaveAccount() {
        syncJob?.cancel()
        syncJob = null
        vault.clear()
        session = null
        store = guest
        forgetCode()
        error = null
        stage = Stage.Login
    }

    private fun expire() {
        leaveAccount()
        error = "Sesja wygasła. Zaloguj się ponownie, aby otworzyć swoje serie."
    }

    fun logout() {
        val old = session ?: return
        leaveAccount()
        // Local sign-out must also work offline. Do not log out other devices.
        viewModelScope.launch {
            try { api.logout(old) } catch (e: CancellationException) { throw e } catch (_: IOException) { }
        }
    }

    private fun cancelLogin() {
        authJob?.cancel()
        busy = false
        forgetCode()
        error = null
    }

    private fun forgetCode() {
        sentTo = null
        saved.remove<String>("address")
        saved.remove<Long>("requested")
        saved.remove<Long>("retryAt")
    }

    fun showLogin() {
        if (session != null) return
        cancelLogin()
        stage = Stage.Login
    }

    fun back() {
        when {
            stage == Stage.GuestHabits -> {
                logout()
                enterGuest()
            }
            stage == Stage.FirstHabit -> when {
                isGuest -> showLogin()
                guest.hasTracker -> stage = Stage.GuestHabits
                else -> logout()
            }
            sentTo != null || busy -> cancelLogin()
            stage == Stage.Login && vault.isGuest -> enterGuest()
            stage == Stage.Login -> {
                cancelLogin()
                stage = Stage.Welcome
            }
        }
    }

    fun enterGuest() {
        if (session != null) return
        cancelLogin()
        store = guest
        if (!guest.hasTracker && !vault.isGuest) {
            stage = Stage.FirstHabit
            return
        }
        vault.chooseGuest()
        stage = Stage.Home
    }

    fun startFresh() {
        if (stage == Stage.GuestHabits) stage = Stage.FirstHabit
    }

    fun nameFirstHabit(name: String) {
        if (stage != Stage.FirstHabit) return
        val original = store.tracker
        if (!original.validName(name, original.selectedId)) return
        finishSetup(original.saveName(name, original.selectedId))
    }

    private fun finishSetup(initial: Tracker) {
        store.save(initial)
        if (isGuest) vault.chooseGuest()
        stage = Stage.Home
        if (!isGuest) {
            syncState = SyncState.Pending
            requestSync()
        }
    }

    fun clearError() { error = null }

    private fun authenticate(verify: Boolean, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        authJob = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = when {
                    e is MissingConfig -> "Ta wersja aplikacji działa tylko w trybie gościa."
                    e is ApiFailure && e.status == 429 -> {
                        retryAt = SystemClock.elapsedRealtime() + 60_000
                        "Osiągnięto limit prób. Spróbuj ponownie później."
                    }
                    e is ApiFailure && verify && e.status in 400..499 ->
                        "Kod jest błędny lub wygasł. Sprawdź wiadomość albo poproś o nowy kod."
                    e is ApiFailure && e.code == "email_address_not_authorized" ->
                        "Ten adres nie ma jeszcze dostępu do wysyłki kodów w projekcie."
                    e is ApiFailure && e.code == "email_address_invalid" -> "Sprawdź adres e-mail."
                    e is ApiFailure -> "Logowanie jest teraz niedostępne. Spróbuj później."
                    e is IOException -> "Nie udało się połączyć. Sprawdź internet i spróbuj ponownie."
                    else -> "Nie udało się zapisać sesji. Spróbuj ponownie."
                }
            } finally { busy = false }
        }
    }

    private fun loginAddress(raw: String): String? {
        if (!isGuest || stage != Stage.Login || busy) return null
        val address = raw.trim()
        if (address.length > 254 || !Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            error = "Wpisz poprawny adres e-mail."
            return null
        }
        return address
    }

    private fun showCodeField(address: String, sentNow: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (sentNow) retryAt = now + 60_000L
        saved["address"] = address
        saved["requested"] = now
        saved["retryAt"] = retryAt
        error = null
        sentTo = address
    }

    // Accept a code already delivered on another device. Only confirm() can
    // establish a session, using the same server verification as a new code.
    fun useExistingCode(raw: String) {
        if (sentTo != null) return
        val address = loginAddress(raw) ?: return
        showCodeField(address, sentNow = false)
    }

    fun send(raw: String) {
        if (retryAt > SystemClock.elapsedRealtime()) return
        val address = loginAddress(raw) ?: return
        authenticate(verify = false) {
            api.sendCode(address)
            showCodeField(address, sentNow = true)
        }
    }

    fun confirm(code: String) {
        val address = sentTo ?: return
        if (!code.matches(Regex("[0-9]{6,10}"))) {
            error = "Wpisz cały kod z wiadomości."
            return
        }
        authenticate(verify = true) {
            val value = api.verify(address, code)
            vault.save(value)
            openAccount(value)
        }
    }
}
