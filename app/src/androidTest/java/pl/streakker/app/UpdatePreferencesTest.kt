package pl.streakker.app

import android.content.Context
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdatePreferencesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = context.getSharedPreferences("test_updates_only", Context.MODE_PRIVATE)

    @Before @After fun reset() = file.edit { clear() }

    @Test fun preferencesAndAnnouncedVersionsSurviveARestartButBusyStateDoesNot() {
        val prefs = UpdatePreferences(file)
        assertEquals(UpdateState(), prefs.read())
        prefs.write(UpdateState(UpdateChannel.Nightly, automatic = false, notify = false,
            latest = AppRelease.parse("1.10.0-nightly.26", 26), checkedAt = 1234567L,
            announced = setOf(23, 26), checking = true, issue = UpdateIssue.Connection))
        val restored = UpdatePreferences(file).read()
        assertEquals(UpdateChannel.Nightly, restored.channel)
        assertFalse(restored.automatic)
        assertFalse(restored.notify)
        assertEquals(26, restored.latest?.code)
        assertEquals(1234567L, restored.checkedAt)
        assertEquals(setOf(23, 26), restored.announced)
        assertFalse(restored.checking)
        assertNull(restored.issue)
    }

    @Test fun unexpectedSettingsFallBackToStableAndDropAnIncompatibleCachedBuild() {
        file.edit {
            putString("channel", "invalid")
            putInt("code", 30)
            putString("version", "1.10.0-master.30")
            putLong("checked", 12000L)
        }
        assertEquals(UpdateState(), UpdatePreferences(file).read())
    }
}
