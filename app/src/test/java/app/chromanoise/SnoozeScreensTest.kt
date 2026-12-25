package app.chromanoise

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import app.chromanoise.alarm.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SnoozeScreensTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun next() = shadowOf(app).nextStartedService
    private fun buttons() = app.getSystemService(NotificationManager::class.java).activeNotifications
        .first { it.id == AlarmNotifications.RINGING_ID }.notification.actions.map { it.title.toString() }

    @Test fun plusChangesThisSnoozeOnly() {
        val store = AlarmStore.get(app)
        store.put(Alarm(id = 77, hour = 7, minute = 30, days = 31, snoozeMinutes = 10))
        AlarmRingService.ring(app, 77)
        val c = Robolectric.buildService(AlarmRingService::class.java, next()).create().startCommand(0, 1)
        assertEquals(10, AlarmRingService.ringing.value!!.snoozeMinutes)
        println("before: " + buttons())
        repeat(2) {
            AlarmRingService.setSnoozeMinutes(app, SnoozeLength.longer(AlarmRingService.ringing.value!!.snoozeMinutes))
            c.get().onStartCommand(next(), 0, 2)
        }
        println("after: " + buttons())
        assertTrue(buttons().contains("Snooze 20 min"))
        assertNotNull("still ringing", AlarmRingService.ringing.value)
        AlarmRingService.snooze(app)
        val t = System.currentTimeMillis()
        c.get().onStartCommand(next(), 0, 4)
        val a = store.find(77)!!
        assertEquals(20.0, (a.snoozedUntil!! - t) / 60_000.0, 0.05)
        assertEquals(a.snoozedUntil, a.nextAt)
        assertEquals("the alarm's own setting is untouched", 10, a.snoozeMinutes)
        assertNull(AlarmRingService.ringing.value)
        // Rings again after the snooze: back to the alarm's own length.
        AlarmRingService.ring(app, 77)
        val d = Robolectric.buildService(AlarmRingService::class.java, next()).create().startCommand(0, 1)
        assertEquals(10, AlarmRingService.ringing.value!!.snoozeMinutes)
        AlarmRingService.dismiss(app); d.get().onStartCommand(next(), 0, 2)
        assertNull(AlarmRingService.ringing.value)
    }
}
