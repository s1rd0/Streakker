package pl.streakker.app

import android.app.Notification
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateNotificationTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun alertIsLocalizedAndSeparateFromDailyReminders() {
        val release = AppRelease.parse("1.10.0-alpha.1", 23)!!
        val notification = UpdateNotifications(app).notification(app.inLanguage("pl"), release)
        assertNotEquals(Reminders.CHANNEL, notification.channelId)
        assertNotEquals(Reminders.ID, UpdateNotifications.ID)
        assertEquals("Streakker 1.10.0 Alpha 1", notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.extras.getString(Notification.EXTRA_TEXT)!!.contains("Kanał Stable"))
        assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertNotNull(notification.contentIntent)
    }

    @Test fun englishPreviewIdentifiesTheBuildAndTier() {
        val release = AppRelease.parse("1.10.0-nightly.29", 29)!!
        val notification = UpdateNotifications(app).notification(app.inLanguage("en"), release)
        assertEquals("Streakker 1.10.0 Nightly 29", notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.extras.getString(Notification.EXTRA_TEXT)!!.contains("Nightly"))
    }
}
