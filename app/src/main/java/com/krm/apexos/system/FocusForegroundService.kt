package com.krm.apexos.system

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
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.krm.apexos.MainActivity
import com.krm.apexos.R
import com.krm.apexos.data.ApexRepository
import com.krm.apexos.data.DndFilterMode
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
import kotlin.math.max

data class FocusTimerUiState(
    val running: Boolean = false,
    val title: String = "Derin Çalışma / Ders Odağı",
    val totalMinutes: Int = 50,
    val remainingSec: Int = 50 * 60,
    val dndMode: DndFilterMode = DndFilterMode.ALARMS,
    val lastMessage: String = ""
)

class FocusForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels()

        when (intent?.action) {
            ACTION_STOP -> {
                stopFocusAndRestore(completedNaturally = false)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Odak Oturumu"
                val minutes = intent.getIntExtra(EXTRA_MINUTES, 50).coerceAtLeast(1)
                val modeName = intent.getStringExtra(EXTRA_DND_MODE) ?: DndFilterMode.ALARMS.name
                val dndMode = runCatching { DndFilterMode.valueOf(modeName) }.getOrDefault(DndFilterMode.ALARMS)
                startFocusSession(title, minutes, dndMode)
            }
        }
        return START_STICKY
    }

    private fun startFocusSession(title: String, minutes: Int, dndMode: DndFilterMode) {
        timerJob?.cancel()
        val (_, dndMsg) = DndController.applyDnd(this, dndMode)
        val totalSec = minutes * 60

        _timerState.value = FocusTimerUiState(
            running = true,
            title = title,
            totalMinutes = minutes,
            remainingSec = totalSec,
            dndMode = dndMode,
            lastMessage = dndMsg
        )

        val notif = buildOngoingNotification(title, totalSec)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        timerJob = scope.launch {
            var left = totalSec
            while (left > 0) {
                delay(1000L)
                left -= 1
                _timerState.value = _timerState.value.copy(remainingSec = left)
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIF_ID, buildOngoingNotification(title, left))
            }
            stopFocusAndRestore(completedNaturally = true)
        }
    }

    private fun stopFocusAndRestore(completedNaturally: Boolean) {
        timerJob?.cancel()
        val cur = _timerState.value
        val elapsedMin = if (completedNaturally) {
            cur.totalMinutes
        } else {
            max(1, (cur.totalMinutes * 60 - cur.remainingSec) / 60)
        }

        val (_, restoreMsg) = DndController.applyDnd(this, DndFilterMode.OFF)
        if (completedNaturally || elapsedMin >= 5) {
            ApexRepository.getInstance(this).logFocusSession(cur.title, elapsedMin, cur.dndMode)
        }

        if (completedNaturally) {
            vibrateCompletion()
            postDoneNotification(cur.title, cur.totalMinutes)
        }

        _timerState.value = cur.copy(
            running = false,
            remainingSec = cur.totalMinutes * 60,
            lastMessage = if (completedNaturally) "Odak tamamlandı! $restoreMsg" else restoreMsg
        )

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildOngoingNotification(title: String, remainingSec: Int): Notification {
        val mm = (remainingSec / 60).toString().padStart(2, '0')
        val ss = (remainingSec % 60).toString().padStart(2, '0')

        val openIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            11,
            Intent(this, FocusForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Odak Aktif: $mm:$ss")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Bitir ve Sesi Aç", stopIntent)
            .build()
    }

    private fun postDoneNotification(title: String, mins: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val n = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Odak Tamamlandı ($mins dk)")
            .setContentText("$title bitti — Telefon normal sese döndürüldü.")
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_DONE_ID, n)
    }

    private fun vibrateCompletion() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                v.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun ensureChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_FOCUS) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_FOCUS, "Odak Kalkanı Sayacı", NotificationManager.IMPORTANCE_LOW)
            )
        }
        if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, "Odak Bitiş Uyarıları", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.krm.apexos.FOCUS_START"
        const val ACTION_STOP = "com.krm.apexos.FOCUS_STOP"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_MINUTES = "extra_minutes"
        const val EXTRA_DND_MODE = "extra_dnd_mode"
        private const val CHANNEL_FOCUS = "apex_focus_timer"
        private const val CHANNEL_DONE = "apex_focus_done"
        private const val NOTIF_ID = 4101
        private const val NOTIF_DONE_ID = 4102

        private val _timerState = MutableStateFlow(FocusTimerUiState())
        val timerState: StateFlow<FocusTimerUiState> = _timerState.asStateFlow()

        fun start(context: Context, title: String, minutes: Int, dndMode: DndFilterMode) {
            val intent = Intent(context, FocusForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_MINUTES, minutes)
                putExtra(EXTRA_DND_MODE, dndMode.name)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FocusForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
