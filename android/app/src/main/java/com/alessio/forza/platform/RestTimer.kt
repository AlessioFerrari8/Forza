package com.alessio.forza.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.alessio.forza.ForzaApp
import com.alessio.forza.MainActivity
import com.alessio.forza.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class RestState(val endAtMs: Long, val totalSeconds: Int)

// Rest timer. With the app in the foreground it vibrates directly; in the background an alarm (exact if allowed) starts [RestTimerReceiver], which
// posts a vibrating notification.
// During the rest, a silent notification shows the countdown
class RestTimer(private val context: Context, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<RestState?>(null)
    val state: StateFlow<RestState?> = _state.asStateFlow()
    private var job: Job? = null

    fun start(seconds: Int) {
        if (seconds <= 0) return stop()
        val s = RestState(System.currentTimeMillis() + seconds * 1000L, seconds)
        _state.value = s
        schedule(s)
    }

    // Adds or removes seconds from the running timer (the -15 / +15 button)
    fun add(deltaSeconds: Int) {
        val cur = _state.value ?: return
        val end = cur.endAtMs + deltaSeconds * 1000L
        if (end <= System.currentTimeMillis()) return stop()
        val s = RestState(end, (cur.totalSeconds + deltaSeconds).coerceAtLeast(1))
        _state.value = s
        schedule(s)
    }

    fun stop() {
        job?.cancel()
        _state.value = null
        alarmManager().cancel(alarmIntent())
        NotificationManagerCompat.from(context).cancel(NOTIF_ONGOING)
    }

    // Called by the receiver when the alarm triggers
    internal fun onFired() {
        // Foreground with no active timer: already handled by the internal job (or just canceled). In the background the state
        // may be empty because the process was recreated: notify anyway
        if (AppForeground.isForeground && _state.value == null) return
        finish(foreground = AppForeground.isForeground)
    }


    private fun finish(foreground: Boolean) {
        job?.cancel()
        _state.value = null
        alarmManager().cancel(alarmIntent())
        val nm = NotificationManagerCompat.from(context)
        nm.cancel(NOTIF_ONGOING)
        if (foreground) vibrate(context) else notifyDone()
    }

    private fun schedule(s: RestState) {
        job?.cancel()
        job = scope.launch {
            delay((s.endAtMs - System.currentTimeMillis()).coerceAtLeast(0))
            // In the foreground vibrate right away; otherwise the system alarm decides
            if (AppForeground.isForeground && _state.value == s) finish(foreground = true)
        }
        val am = alarmManager()
        val pi = alarmIntent()
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endAtMs, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, s.endAtMs, pi)
        notifyOngoing(s)
    }

    private fun alarmManager() = context.getSystemService(AlarmManager::class.java)

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 1, Intent(context, RestTimerReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 2, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun canNotify() = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notifyOngoing(s: RestState) {
        if (!canNotify()) return
        ensureChannels(context)
        val n = NotificationCompat.Builder(context, CH_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_forza)
            .setContentTitle(context.getString(R.string.rest_notif_running))
            .setWhen(s.endAtMs)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(openApp())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ONGOING, n) } catch (_: SecurityException) { }
    }

    private fun notifyDone() {
        if (!canNotify()) { vibrate(context); return }
        ensureChannels(context)
        val n = NotificationCompat.Builder(context, CH_DONE)
            .setSmallIcon(R.drawable.ic_stat_forza)
            .setContentTitle(context.getString(R.string.rest_notif_done_title))
            .setContentText(context.getString(R.string.rest_notif_done_text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(PATTERN)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setContentIntent(openApp())
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_DONE, n) } catch (_: SecurityException) { }
    }

    companion object {
        const val CH_ONGOING = "rest_running"
        const val CH_DONE = "rest_done"
        private const val NOTIF_ONGOING = 41
        private const val NOTIF_DONE = 42
        private val PATTERN = longArrayOf(0, 400, 150, 400, 150, 600)

        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CH_ONGOING, context.getString(R.string.rest_channel_running),
                NotificationManager.IMPORTANCE_LOW))
            nm.createNotificationChannel(NotificationChannel(CH_DONE, context.getString(R.string.rest_channel_done),
                NotificationManager.IMPORTANCE_HIGH).apply {
                    enableVibration(true)
                    vibrationPattern = PATTERN
            })
        }

        fun vibrate(context: Context) {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            v?.takeIf { it.hasVibrator() }?.vibrate(VibrationEffect.createWaveform(PATTERN, -1))
        }
    }
}

class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as ForzaApp).container.restTimer.onFired()
    }
}

// Foreground state, updated by MainActivity (onStart/onStop)
object AppForeground {
    @Volatile var isForeground: Boolean = false
}