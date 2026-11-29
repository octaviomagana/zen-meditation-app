package com.example

import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.VectorDrawable
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.example.model.TimerPhase
import com.example.service.MeditationTimerService
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MeditationTimerServiceTest {

    private lateinit var app: ZazenBellApp

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runBlocking {
            app.repository.clearSessionLogs()
        }
    }

    @After
    fun tearDown() {
        app.bellSynthesizer.stopAll()
        val cleanupController = Robolectric.buildService(MeditationTimerService::class.java).create()
        cleanupController.get().onStartCommand(
            Intent(app, MeditationTimerService::class.java).setAction(MeditationTimerService.ACTION_DISMISS_COMPLETED),
            0,
            99
        )
        ShadowLooper.idleMainLooper()
        cleanupController.destroy()
    }

    @Test
    fun actionStartWithMissingPreset_callsStartForegroundSynchronouslyWithMediaPlaybackTypeAndBellIcon() {
        val controller = Robolectric.buildService(MeditationTimerService::class.java).create()
        val service = controller.get()

        val startIntent = Intent(app, MeditationTimerService::class.java).apply {
            action = MeditationTimerService.ACTION_START
            putExtra(MeditationTimerService.EXTRA_PRESET_ID, 999_999L)
        }

        // Must enter foreground synchronously inside onStartCommand before async preset lookup finishes
        service.onStartCommand(startIntent, 0, 1)

        val shadowService = shadowOf(service)
        val notification = shadowService.lastForegroundNotification
        assertNotNull("Expected foreground notification synchronously on ACTION_START", notification)
        assertEquals(MeditationTimerService.NOTIFICATION_ID, shadowService.lastForegroundNotificationId)
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            service.foregroundServiceType
        )
        assertEquals(R.drawable.ic_notification_bell, notification.smallIcon.resId)
        assertNotEquals(R.drawable.ic_launcher_foreground, notification.smallIcon.resId)

        val iconDrawable = ContextCompat.getDrawable(app, R.drawable.ic_notification_bell)
        assertTrue(
            "Notification icon must be a transparent monochrome VectorDrawable",
            iconDrawable is VectorDrawable
        )

        // Wait for async missing preset lookup to resolve and stop the service cleanly
        waitUntil(timeoutMs = 5_000L) {
            ShadowLooper.idleMainLooper()
            shadowService.isStoppedBySelf
        }
        assertTrue("Service should stop itself after missing preset lookup", shadowService.isStoppedBySelf)
        controller.destroy()
    }

    @Test
    fun stopSessionEarly_persistsSessionLogOnAppScopeEvenAfterImmediateServiceDestruction() {
        assertTrue("ZazenBellApp.appScope must be exposed and active", app.appScope.isActive)

        val controller = Robolectric.buildService(MeditationTimerService::class.java).create()
        val service = controller.get()

        val startIntent = Intent(app, MeditationTimerService::class.java).apply {
            action = MeditationTimerService.ACTION_START
            putExtra(MeditationTimerService.EXTRA_QUICK_MINUTES, 5)
            putExtra(MeditationTimerService.EXTRA_QUICK_SETTLE, 0)
        }
        service.onStartCommand(startIntent, 0, 1)

        waitUntil(timeoutMs = 5_000L) {
            ShadowLooper.idleMainLooper()
            MeditationTimerService.timerState.value.phase == TimerPhase.MEDITATING
        }

        // Advance meditation elapsed time to 2 minutes so stopSessionEarly logs a partial session
        ShadowSystemClock.advanceBy(Duration.ofMinutes(2))
        ShadowLooper.idleMainLooper(250L, TimeUnit.MILLISECONDS)

        // Stop early and immediately destroy the service (which cancels serviceScope)
        service.onStartCommand(
            Intent(app, MeditationTimerService::class.java).setAction(MeditationTimerService.ACTION_STOP),
            0,
            2
        )
        controller.destroy()

        waitUntil(timeoutMs = 5_000L) {
            runBlocking { app.repository.allSessionLogs.first().isNotEmpty() }
        }

        val logs = runBlocking { app.repository.allSessionLogs.first() }
        assertEquals(1, logs.size)
        assertEquals("Quick Meditation", logs.first().presetName)
        assertEquals(5, logs.first().plannedMinutes)
        assertTrue("Expected at least 2 completed minutes", logs.first().completedMinutes >= 2)
        assertEquals(false, logs.first().wasCompletedFully)
    }

    @Test
    fun completeSession_persistsSessionLogOnAppScopeEvenAfterImmediateServiceDestruction() {
        val controller = Robolectric.buildService(MeditationTimerService::class.java).create()
        val service = controller.get()

        val startIntent = Intent(app, MeditationTimerService::class.java).apply {
            action = MeditationTimerService.ACTION_START
            putExtra(MeditationTimerService.EXTRA_QUICK_MINUTES, 1)
            putExtra(MeditationTimerService.EXTRA_QUICK_SETTLE, 0)
        }
        service.onStartCommand(startIntent, 0, 1)

        waitUntil(timeoutMs = 5_000L) {
            ShadowLooper.idleMainLooper()
            MeditationTimerService.timerState.value.phase == TimerPhase.MEDITATING
        }

        // Advance to full 1-minute duration so ticker calls completeSession()
        ShadowSystemClock.advanceBy(Duration.ofMinutes(1))
        ShadowLooper.idleMainLooper(250L, TimeUnit.MILLISECONDS)

        assertEquals(TimerPhase.COMPLETED, MeditationTimerService.timerState.value.phase)

        // Immediately destroy service (cancelling serviceScope) right after completion
        controller.destroy()

        waitUntil(timeoutMs = 5_000L) {
            runBlocking { app.repository.allSessionLogs.first().isNotEmpty() }
        }

        val logs = runBlocking { app.repository.allSessionLogs.first() }
        assertEquals(1, logs.size)
        assertEquals("Quick Meditation", logs.first().presetName)
        assertEquals(1, logs.first().plannedMinutes)
        assertEquals(1, logs.first().completedMinutes)
        assertEquals(true, logs.first().wasCompletedFully)
    }

    private fun waitUntil(timeoutMs: Long, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            Thread.sleep(25L)
        }
        assertTrue("Timed out after ${timeoutMs}ms waiting for condition", predicate())
    }
}
