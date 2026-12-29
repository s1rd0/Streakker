package pl.streakker.app

import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class UpdateStoreTest {
    private val installed = AppRelease.parse("1.10.0-alpha.1", 23)!!
    private val newer = AppRelease.parse("1.10.0-beta.1", 32)!!
    private var saved = UpdateState()
    private var posts = 0
    private var active = false
    private var allowed = true
    private val alerts = object : UpdateAlerts {
        override fun post(release: AppRelease): Boolean {
            if (!allowed) return false
            active = true
            posts++
            return true
        }
        override fun dismiss() { active = false }
    }
    private fun store(feed: ReleaseFeed = ReleaseFeed { newer }) =
        UpdateStore(installed, saved, feed, alerts) { saved = it }

    @Test fun oneAlertPerBuildSurvivesProcessRestartAndChannelChanges() = runBlocking {
        val updates = store()
        assertEquals(UpdateChannel.Stable, updates.state.value.channel)
        updates.check(background = true)
        assertTrue(active)
        updates.select(UpdateChannel.Nightly)
        assertFalse(active)
        assertNull(updates.state.value.latest)
        val restored = store()
        assertEquals(UpdateChannel.Nightly, restored.state.value.channel)
        restored.check(background = true)
        assertEquals(1, posts)
    }

    @Test fun noSilentDowngradeNoAlertForTheInstalledApk() = runBlocking {
        for (latest in listOf(installed, AppRelease.parse("1.9.3", 14)!!)) {
            store { latest }.check(background = true)
            assertFalse(active)
        }
        assertEquals(0, posts)
    }

    @Test fun manualChecksStillWorkWithBothSwitchesOff() = runBlocking {
        var requests = 0
        val updates = store { requests++; newer }
        updates.notifications(false)
        updates.check(background = true)
        assertEquals(0, posts)
        assertEquals(newer, saved.latest)
        updates.automatic(false)
        updates.check(background = true)
        assertEquals(1, requests)
        updates.check(background = false)
        assertEquals(2, requests)
        assertEquals(0, posts)
    }

    @Test fun grantingAccessLaterCanAnnounceAnUpdateAndOptOutClearsIt() = runBlocking {
        val updates = store()
        allowed = false
        updates.check(background = true)
        assertEquals(0, posts)
        allowed = true
        updates.check(background = true)
        assertTrue(active)
        updates.notifications(false)
        assertFalse(active)
        assertEquals(1, posts)
    }

    @Test fun switchingBackDuringARequestCannotRestoreTheWrongResult() = runBlocking {
        val gate = CompletableDeferred<AppRelease>()
        val updates = store { gate.await() }
        val pending = launch(start = CoroutineStart.UNDISPATCHED) { updates.check(true) }
        assertTrue(updates.state.value.checking)
        updates.select(UpdateChannel.Master)
        updates.select(UpdateChannel.Stable)
        gate.complete(newer)
        pending.join()
        assertNull(saved.latest)
        assertEquals(0, posts)
        assertFalse(updates.state.value.checking)
    }

    @Test fun disablingDuringACheckCannotSendALateAlert() = runBlocking {
        val gate = CompletableDeferred<AppRelease>()
        val updates = store { gate.await() }
        val pending = launch(start = CoroutineStart.UNDISPATCHED) { updates.check(true) }
        updates.notifications(false)
        gate.complete(newer)
        pending.join()
        assertFalse(saved.notify)
        assertEquals(0, posts)
    }

    @Test fun connectionErrorsKeepTheLastResultAndOnlyNetworkErrorsAreRetried() = runBlocking {
        store().check(false)
        val offline = store { throw IOException() }
        assertFalse(offline.check(true))
        assertEquals(newer, offline.state.value.latest)
        assertEquals(UpdateIssue.Connection, offline.state.value.issue)
        val limited = store { throw UpdateLimit() }
        assertTrue(limited.check(true))
        assertEquals(UpdateIssue.Limit, limited.state.value.issue)
        assertEquals(0, posts)
    }

    @Test fun cancellationReleasesTheCheckAndRepeatedRequestsAreCoalesced() = runBlocking {
        var requests = 0
        val updates = store { requests++; awaitCancellation() }
        val pending = launch(start = CoroutineStart.UNDISPATCHED) { updates.check(true) }
        updates.check(false)
        assertEquals(1, requests)
        pending.cancelAndJoin()
        assertFalse(updates.state.value.checking)
    }
}
