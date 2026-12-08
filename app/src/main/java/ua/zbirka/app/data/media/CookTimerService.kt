package ua.zbirka.app.data.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import ua.zbirka.app.MainActivity
import ua.zbirka.app.R
import ua.zbirka.app.ui.components.formatCountdown
import java.util.UUID

enum class CookTimerStatus {
    RUNNING,
    PAUSED,
    FINISHED,
}

data class CookTimer(
    val id: String,
    val label: String,
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val status: CookTimerStatus,
)

data class TimerTickResult(
    val updatedTimers: List<CookTimer>,
    val newlyFinished: List<CookTimer>,
)

/**
 * Pure, deterministic parallel timer state reducer (unit-testable on JVM).
 */
object CookTimerEngine {

    fun addTimer(
        timers: List<CookTimer>,
        label: String,
        durationSeconds: Int,
        id: String = UUID.randomUUID().toString(),
    ): List<CookTimer> {
        val safeDuration = durationSeconds.coerceAtLeast(1)
        val timer = CookTimer(
            id = id,
            label = label.ifBlank { "Timer" },
            totalSeconds = safeDuration,
            remainingSeconds = safeDuration,
            status = CookTimerStatus.RUNNING,
        )
        return timers + timer
    }

    fun pauseTimer(timers: List<CookTimer>, id: String): List<CookTimer> =
        timers.map { if (it.id == id && it.status == CookTimerStatus.RUNNING) it.copy(status = CookTimerStatus.PAUSED) else it }

    fun resumeTimer(timers: List<CookTimer>, id: String): List<CookTimer> =
        timers.map { if (it.id == id && it.status == CookTimerStatus.PAUSED) it.copy(status = CookTimerStatus.RUNNING) else it }

    fun dismissTimer(timers: List<CookTimer>, id: String): List<CookTimer> =
        timers.filterNot { it.id == id }

    fun tick(timers: List<CookTimer>, elapsedSeconds: Int = 1): TimerTickResult {
        if (elapsedSeconds <= 0) return TimerTickResult(timers, emptyList())
        val finishedNow = mutableListOf<CookTimer>()
        val updated = timers.map { timer ->
            if (timer.status != CookTimerStatus.RUNNING) {
                timer
            } else {
                val nextRemaining = (timer.remainingSeconds - elapsedSeconds).coerceAtLeast(0)
                if (nextRemaining == 0) {
                    val done = timer.copy(remainingSeconds = 0, status = CookTimerStatus.FINISHED)
                    finishedNow += done
                    done
                } else {
                    timer.copy(remainingSeconds = nextRemaining)
                }
            }
        }
        return TimerTickResult(updatedTimers = updated, newlyFinished = finishedNow)
    }
}

/**
 * Process-scoped reactive store for parallel cooking timers that survive Cook Mode exit.
 */
object CookTimerStore {
    private val _timers = MutableStateFlow<List<CookTimer>>(emptyList())
    val timers: StateFlow<List<CookTimer>> = _timers.asStateFlow()

    fun startTimer(context: Context, label: String, durationSeconds: Int) {
        _timers.value = CookTimerEngine.addTimer(_timers.value, label, durationSeconds)
        CookTimerService.syncService(context)
    }

    fun pauseTimer(context: Context, timerId: String) {
        _timers.value = CookTimerEngine.pauseTimer(_timers.value, timerId)
        CookTimerService.syncService(context)
    }

    fun resumeTimer(context: Context, timerId: String) {
        _timers.value = CookTimerEngine.resumeTimer(_timers.value, timerId)
        CookTimerService.syncService(context)
    }

    fun dismissTimer(context: Context, timerId: String) {
        _timers.value = CookTimerEngine.dismissTimer(_timers.value, timerId)
        CookTimerService.syncService(context)
    }

    internal fun applyTick(elapsedSeconds: Int = 1): List<CookTimer> {
        val result = CookTimerEngine.tick(_timers.value, elapsedSeconds)
        _timers.value = result.updatedTimers
        return result.newlyFinished
    }
}

/**
 * Foreground service keeping parallel cooking timers alive across screen exits,
 * posting live countdown notifications and sound/vibration alerts on completion.
 */
class CookTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val currentTimers = CookTimerStore.timers.value
        if (currentTimers.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildOngoingNotification(currentTimers)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID_ONGOING,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID_ONGOING, notification)
        }

        startTickerIfNeeded()
        return START_STICKY
    }

    private fun startTickerIfNeeded() {
        if (tickerJob?.isActive == true) return
        tickerJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)
                val finished = CookTimerStore.applyTick(1)
                val current = CookTimerStore.timers.value

                if (finished.isNotEmpty()) {
                    finished.forEach { notifyTimerFinished(it) }
                    triggerCompletionFeedback()
                }

                if (current.isEmpty()) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                } else {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(NOTIFICATION_ID_ONGOING, buildOngoingNotification(current))
                }
            }
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val ongoingChannel = NotificationChannel(
            CHANNEL_ID_ONGOING,
            getString(R.string.timer_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        )
        val alertChannel = NotificationChannel(
            CHANNEL_ID_ALERTS,
            getString(R.string.timer_notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            enableVibration(true)
        }
        manager.createNotificationChannel(ongoingChannel)
        manager.createNotificationChannel(alertChannel)
    }

    private fun buildOngoingNotification(timers: List<CookTimer>): Notification {
        val running = timers.filter { it.status == CookTimerStatus.RUNNING }
        val next = running.minByOrNull { it.remainingSeconds } ?: timers.first()
        val contentText = getString(
            R.string.timer_notification_running,
            running.size.coerceAtLeast(1),
            next.label,
            formatCountdown(next.remainingSeconds),
        )

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID_ONGOING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.timer_notification_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    private fun notifyTimerFinished(timer: CookTimer) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val alert = NotificationCompat.Builder(this, CHANNEL_ID_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.timer_notification_title))
            .setContentText(getString(R.string.timer_notification_finished, timer.label))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(timer.id.hashCode(), alert)
    }

    private fun triggerCompletionFeedback() {
        runCatching {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(applicationContext, alarmUri)?.play()
        }
        runCatching {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vibrator?.vibrate(effect)
            }
        }
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID_ONGOING = "zbirka_cook_timers_ongoing"
        private const val CHANNEL_ID_ALERTS = "zbirka_cook_timers_alerts"
        private const val NOTIFICATION_ID_ONGOING = 4001

        fun syncService(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, CookTimerService::class.java)
            if (CookTimerStore.timers.value.isEmpty()) {
                appContext.stopService(intent)
            } else {
                runCatching {
                    ContextCompat.startForegroundService(appContext, intent)
                }
            }
        }
    }
}
