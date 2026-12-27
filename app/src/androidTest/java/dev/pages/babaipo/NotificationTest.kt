package dev.pages.babaipo

import android.app.Notification
import android.app.NotificationManager
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import dev.pages.babaipo.data.DueReminder
import dev.pages.babaipo.data.SampleIpoRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTest {
    @Test fun reminderShowsTheIpoAndWhatIsNext() {
        val test = InstrumentationRegistry.getInstrumentation()
        val context = test.targetContext
        if (Build.VERSION.SDK_INT >= 33) {
            test.uiAutomation.grantRuntimePermission(context.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        val ipo = runBlocking { SampleIpoRepository().load() }.ipos.first()
        try {
            context.notify(DueReminder(ipo, "Closes tomorrow", emptySet()))
            var shown = manager.activeNotifications
            repeat(20) { if (shown.isEmpty()) { Thread.sleep(100); shown = manager.activeNotifications } }
            val extras = shown.single().notification.extras
            assertEquals("Example Labtech", extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Closes tomorrow", extras.getString(Notification.EXTRA_TEXT))
        } finally {
            manager.cancelAll()
        }
    }
}
