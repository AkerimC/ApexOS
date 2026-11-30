package com.krm.apexos.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.krm.apexos.MainActivity
import com.krm.apexos.R
import com.krm.apexos.data.DndFilterMode

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_ENGAGE_DND) {
            val modeName = intent.getStringExtra(EXTRA_DND_MODE) ?: DndFilterMode.ALARMS.name
            val mode = runCatching { DndFilterMode.valueOf(modeName) }.getOrDefault(DndFilterMode.ALARMS)
            DndController.applyDnd(context, mode)
            return
        }

        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, 2001)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "ApexOS Hatırlatıcı"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "Planlanan penceren başlıyor."
        val autoDnd = intent.getBooleanExtra(EXTRA_AUTO_DND, false)
        val dndMode = intent.getStringExtra(EXTRA_DND_MODE) ?: DndFilterMode.ALARMS.name

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Ders, Spor & Çalışma Bildirimleri", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val openPi = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPi)

        if (autoDnd && DndController.isAccessGranted(context)) {
            val dndPi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                Intent(context, AlarmReceiver::class.java).apply {
                    action = ACTION_ENGAGE_DND
                    putExtra(EXTRA_DND_MODE, dndMode)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Telefonu Sessize Al", dndPi)
        }

        nm.notify(notifId, builder.build())
    }

    companion object {
        const val ACTION_REMINDER = "com.krm.apexos.ACTION_REMINDER"
        const val ACTION_ENGAGE_DND = "com.krm.apexos.ACTION_ENGAGE_DND"
        const val EXTRA_NOTIF_ID = "notif_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_AUTO_DND = "auto_dnd"
        const val EXTRA_DND_MODE = "dnd_mode"
        private const val CHANNEL_ID = "apex_schedule"
    }
}
