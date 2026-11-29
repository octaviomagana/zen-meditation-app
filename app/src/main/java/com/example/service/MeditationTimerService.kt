package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.ZazenBellApp
import com.example.model.ActiveTimerState
import com.example.model.BellTone
import com.example.model.MeditationPreset
import com.example.model.TimelineCue
import com.example.model.TimelineCueType
import com.example.model.TimerPhase
import com.example.model.computeTimelineCues
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MeditationTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var startJob: Job? = null
    private var tickerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var activePreset: MeditationPreset? = null
    private var timelineCues: List<TimelineCue> = emptyList()
    private val triggeredCueMinutes = mutableSetOf<Int>()

    private var phase: TimerPhase = TimerPhase.IDLE
    private var isPaused: Boolean = false
    private var prepDurationMs: Long = 0L
    private var prepElapsedMs: Long = 0L
    private var meditationElapsedMs: Long = 0L
    private var totalMeditationMs: Long = 0L
    private var lastTickRealtimeMs: Long = 0L
    private var lastNotifSecond: Long = -1L
    private var hasLoggedCurrentSession: Boolean = false

    private val app: ZazenBellApp
        get() = application as ZazenBellApp

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                // Promote to foreground synchronously before async preset lookup so
                // missing/slow presets cannot trigger ForegroundServiceDidNotStartInTimeException.
                startForegroundCompat(buildNotification())

                val presetId = intent.getLongExtra(EXTRA_PRESET_ID, -1L)
                val quickMinutes = intent.getIntExtra(EXTRA_QUICK_MINUTES, 0)
                val quickSettle = intent.getIntExtra(EXTRA_QUICK_SETTLE, 10)
                val quickStartTone = BellTone.fromId(intent.getStringExtra(EXTRA_QUICK_START_BELL))
                val quickEndTone = BellTone.fromId(intent.getStringExtra(EXTRA_QUICK_END_BELL))

                startJob?.cancel()
                startJob = serviceScope.launch {
                    val preset = if (presetId > 0L) {
                        app.repository.getPresetById(presetId)
                    } else if (quickMinutes > 0) {
                        MeditationPreset(
                            id = 0L,
                            name = "Quick Meditation",
                            totalMinutes = quickMinutes,
                            settleInSeconds = quickSettle,
                            startBellTone = quickStartTone,
                            endBellTone = quickEndTone,
                            intervals = emptyList()
                        )
                    } else null

                    if (preset != null) {
                        beginSession(preset)
                    } else {
                        stopSelfSafely()
                    }
                }
            }

            ACTION_PAUSE -> pauseSession()
            ACTION_RESUME -> resumeSession()
            ACTION_STOP -> stopSessionEarly()
            ACTION_DISMISS_COMPLETED -> resetToIdle()
        }
        return START_NOT_STICKY
    }

    private fun beginSession(preset: MeditationPreset) {
        tickerJob?.cancel()
        app.bellSynthesizer.stopAll()

        activePreset = preset
        timelineCues = preset.computeTimelineCues()
        triggeredCueMinutes.clear()
        hasLoggedCurrentSession = false

        totalMeditationMs = preset.totalMinutes.coerceAtLeast(1) * 60_000L
        prepDurationMs = preset.settleInSeconds.coerceAtLeast(0) * 1_000L
        prepElapsedMs = 0L
        meditationElapsedMs = 0L
        isPaused = false
        lastNotifSecond = -1L

        acquireWakeLock(totalMeditationMs + prepDurationMs + 30_000L)

        if (prepDurationMs > 0L) {
            phase = TimerPhase.SETTLING_IN
        } else {
            phase = TimerPhase.MEDITATING
            triggerStartBell()
        }

        lastTickRealtimeMs = SystemClock.elapsedRealtime()
        publishState(endBellStrike = 0)
        startForegroundCompat(buildNotification())
        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (phase == TimerPhase.SETTLING_IN || phase == TimerPhase.MEDITATING) {
                if (!isPaused) {
                    val now = SystemClock.elapsedRealtime()
                    val delta = (now - lastTickRealtimeMs).coerceAtLeast(0L)
                    lastTickRealtimeMs = now

                    if (phase == TimerPhase.SETTLING_IN) {
                        prepElapsedMs += delta
                        if (prepElapsedMs >= prepDurationMs) {
                            val overflow = prepElapsedMs - prepDurationMs
                            prepElapsedMs = prepDurationMs
                            phase = TimerPhase.MEDITATING
                            meditationElapsedMs = overflow
                            triggerStartBell()
                            checkIntervalCues()
                        }
                    } else if (phase == TimerPhase.MEDITATING) {
                        meditationElapsedMs = (meditationElapsedMs + delta).coerceAtMost(totalMeditationMs)
                        checkIntervalCues()
                        if (meditationElapsedMs >= totalMeditationMs) {
                            completeSession()
                            break
                        }
                    }

                    publishState(endBellStrike = 0)
                    maybeUpdateNotification()
                }
                delay(200L)
            }
        }
    }

    private fun triggerStartBell() {
        val preset = activePreset ?: return
        triggeredCueMinutes.add(0)
        app.bellSynthesizer.playSingle(preset.startBellTone)
    }

    private fun checkIntervalCues() {
        val elapsedMinutes = meditationElapsedMs / 60_000L
        for (cue in timelineCues) {
            if (cue.minuteMark > 0 &&
                cue.type != TimelineCueType.END_TRIPLE &&
                elapsedMinutes >= cue.minuteMark &&
                triggeredCueMinutes.add(cue.minuteMark)
            ) {
                app.bellSynthesizer.playSingle(cue.bellTone)
            }
        }
    }

    private fun completeSession() {
        val preset = activePreset ?: return
        phase = TimerPhase.COMPLETED
        isPaused = false
        publishState(endBellStrike = 1)
        updateNotificationNow()

        if (!hasLoggedCurrentSession) {
            hasLoggedCurrentSession = true
            app.appScope.launch {
                app.repository.logSession(
                    presetName = preset.name,
                    plannedMinutes = preset.totalMinutes,
                    completedMinutes = preset.totalMinutes,
                    wasCompletedFully = true
                )
            }
        }

        // Sound the closing Tibetan bell 3 times with calm natural spacing
        app.bellSynthesizer.playTripleEndSequence(preset.endBellTone) { strike ->
            serviceScope.launch {
                if (phase == TimerPhase.COMPLETED) {
                    publishState(endBellStrike = strike)
                }
                if (strike == 3) {
                    delay(4_500L)
                    releaseWakeLock()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                }
            }
        }
    }

    private fun pauseSession() {
        if (phase != TimerPhase.SETTLING_IN && phase != TimerPhase.MEDITATING) return
        if (isPaused) return
        isPaused = true
        publishState(endBellStrike = 0)
        updateNotificationNow()
    }

    private fun resumeSession() {
        if (phase != TimerPhase.SETTLING_IN && phase != TimerPhase.MEDITATING) return
        if (!isPaused) return
        isPaused = false
        lastTickRealtimeMs = SystemClock.elapsedRealtime()
        publishState(endBellStrike = 0)
        updateNotificationNow()
    }

    private fun stopSessionEarly() {
        startJob?.cancel()
        tickerJob?.cancel()
        app.bellSynthesizer.stopAll()

        val preset = activePreset
        val completedMins = (meditationElapsedMs / 60_000L).toInt()
        if (preset != null && !hasLoggedCurrentSession && completedMins >= 1) {
            hasLoggedCurrentSession = true
            app.appScope.launch {
                app.repository.logSession(
                    presetName = preset.name,
                    plannedMinutes = preset.totalMinutes,
                    completedMinutes = completedMins,
                    wasCompletedFully = false
                )
            }
        }
        resetToIdle()
    }

    private fun resetToIdle() {
        startJob?.cancel()
        tickerJob?.cancel()
        app.bellSynthesizer.stopAll()
        phase = TimerPhase.IDLE
        isPaused = false
        activePreset = null
        timelineCues = emptyList()
        triggeredCueMinutes.clear()
        prepElapsedMs = 0L
        meditationElapsedMs = 0L
        totalMeditationMs = 0L
        _timerState.value = ActiveTimerState()
        stopSelfSafely()
    }

    private fun publishState(endBellStrike: Int) {
        val preset = activePreset
        val remainingPrepSec = if (phase == TimerPhase.SETTLING_IN) {
            ((prepDurationMs - prepElapsedMs + 999L) / 1000L).toInt().coerceAtLeast(0)
        } else 0

        val currentCue = findCurrentCue()
        val nextCue = findNextCue()

        _timerState.value = ActiveTimerState(
            phase = phase,
            preset = preset,
            remainingPrepSeconds = remainingPrepSec,
            elapsedMillis = meditationElapsedMs,
            totalMillis = totalMeditationMs,
            isPaused = isPaused,
            currentIntervalTitle = when (phase) {
                TimerPhase.SETTLING_IN -> getString(R.string.label_settling_in)
                TimerPhase.MEDITATING -> currentCue?.label ?: preset?.name.orEmpty()
                TimerPhase.COMPLETED -> getString(R.string.label_completed_title)
                TimerPhase.IDLE -> ""
            },
            nextBellMinuteMark = nextCue?.minuteMark,
            nextBellLabel = nextCue?.label,
            endBellStrikeIndex = endBellStrike
        )
    }

    private fun findCurrentCue(): TimelineCue? {
        val elapsedMins = (meditationElapsedMs / 60_000L).toInt()
        return timelineCues
            .filter { it.type != TimelineCueType.END_TRIPLE && it.minuteMark <= elapsedMins }
            .maxByOrNull { it.minuteMark }
    }

    private fun findNextCue(): TimelineCue? {
        val elapsedMins = (meditationElapsedMs / 60_000L).toInt()
        return timelineCues.firstOrNull { it.minuteMark > elapsedMins }
    }

    private fun maybeUpdateNotification() {
        val currentSec = if (phase == TimerPhase.SETTLING_IN) {
            (prepDurationMs - prepElapsedMs) / 1000L
        } else {
            (totalMeditationMs - meditationElapsedMs) / 1000L
        }
        if (currentSec != lastNotifSecond) {
            lastNotifSecond = currentSec
            updateNotificationNow()
        }
    }

    private fun updateNotificationNow() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val state = _timerState.value
        val presetName = state.preset?.name ?: getString(R.string.app_name)
        val contentText = when (state.phase) {
            TimerPhase.SETTLING_IN -> "Settling in · ${state.remainingPrepSeconds}s"
            TimerPhase.MEDITATING -> {
                val remSec = ((state.totalMillis - state.elapsedMillis).coerceAtLeast(0L) + 999L) / 1000L
                val mm = remSec / 60
                val ss = remSec % 60
                val statusPrefix = if (state.isPaused) "Paused · " else ""
                "$statusPrefix${state.currentIntervalTitle} · %02d:%02d remaining".format(mm, ss)
            }
            TimerPhase.COMPLETED -> getString(R.string.label_completed_subtitle)
            TimerPhase.IDLE -> getString(R.string.app_name)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(presetName)
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(state.phase == TimerPhase.SETTLING_IN || state.phase == TimerPhase.MEDITATING)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (state.phase == TimerPhase.SETTLING_IN || state.phase == TimerPhase.MEDITATING) {
            val toggleActionIntent = Intent(this, MeditationTimerService::class.java).apply {
                action = if (state.isPaused) ACTION_RESUME else ACTION_PAUSE
            }
            val togglePendingIntent = PendingIntent.getService(
                this,
                1,
                toggleActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                getString(if (state.isPaused) R.string.notif_action_resume else R.string.notif_action_pause),
                togglePendingIntent
            )

            val stopActionIntent = Intent(this, MeditationTimerService::class.java).apply {
                action = ACTION_STOP
            }
            val stopPendingIntent = PendingIntent.getService(
                this,
                2,
                stopActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, getString(R.string.notif_action_stop), stopPendingIntent)
        }

        return builder.build()
    }

    private fun startForegroundCompat(notification: Notification) {
        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            foregroundServiceType
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setSound(null, null)
                enableVibration(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        releaseWakeLock()
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ZazenBell::TimerWakeLock").apply {
            setReferenceCounted(false)
            acquire(timeoutMs.coerceAtLeast(60_000L))
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
        wakeLock = null
    }

    private fun stopSelfSafely() {
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        startJob?.cancel()
        tickerJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "zazen_meditation_timer"
        internal const val NOTIFICATION_ID = 1008

        const val ACTION_START = "com.example.action.START_MEDITATION"
        const val ACTION_PAUSE = "com.example.action.PAUSE_MEDITATION"
        const val ACTION_RESUME = "com.example.action.RESUME_MEDITATION"
        const val ACTION_STOP = "com.example.action.STOP_MEDITATION"
        const val ACTION_DISMISS_COMPLETED = "com.example.action.DISMISS_COMPLETED"

        const val EXTRA_PRESET_ID = "extra_preset_id"
        const val EXTRA_QUICK_MINUTES = "extra_quick_minutes"
        const val EXTRA_QUICK_SETTLE = "extra_quick_settle"
        const val EXTRA_QUICK_START_BELL = "extra_quick_start_bell"
        const val EXTRA_QUICK_END_BELL = "extra_quick_end_bell"

        private val _timerState = MutableStateFlow(ActiveTimerState())
        val timerState: StateFlow<ActiveTimerState> = _timerState.asStateFlow()

        fun startPreset(context: Context, presetId: Long) {
            val intent = Intent(context, MeditationTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PRESET_ID, presetId)
            }
            dispatchServiceIntent(context, intent, asForeground = true)
        }

        fun startQuick(
            context: Context,
            minutes: Int,
            settleSeconds: Int,
            startBell: BellTone,
            endBell: BellTone
        ) {
            val intent = Intent(context, MeditationTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_QUICK_MINUTES, minutes)
                putExtra(EXTRA_QUICK_SETTLE, settleSeconds)
                putExtra(EXTRA_QUICK_START_BELL, startBell.id)
                putExtra(EXTRA_QUICK_END_BELL, endBell.id)
            }
            dispatchServiceIntent(context, intent, asForeground = true)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, MeditationTimerService::class.java).apply {
                this.action = action
            }
            dispatchServiceIntent(context, intent, asForeground = false)
        }

        private fun dispatchServiceIntent(
            context: Context,
            intent: Intent,
            asForeground: Boolean
        ) {
            if (asForeground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
