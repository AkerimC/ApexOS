package com.krm.apexos.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.krm.apexos.data.TimeWindowItem
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs

object ScheduleAlarmScheduler {

    fun scheduleNext7Days(context: Context, templates: List<TimeWindowItem>): Int {
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return 0
        val today = LocalDate.now()
        val nowMillis = System.currentTimeMillis()
        var count = 0

        for (offset in 0L..6L) {
            val day = today.plusDays(offset)
            val ymd = day.toString()
            val wd = day.dayOfWeek.value

            val items = templates.filter {
                it.notifyEnabled && (if (it.specificDate != null) it.specificDate == ymd else it.weekday == wd)
            }

            for (item in items) {
                val time = runCatching { LocalTime.parse(item.startTime) }.getOrNull() ?: continue
                val triggerDt = LocalDateTime.of(day, time).minusMinutes(item.notifyLeadMinutes.toLong())
                val triggerMs = triggerDt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (triggerMs <= nowMillis + 5000L) continue

                val reqCode = abs("$ymd-${item.id}".hashCode())
                val intent = Intent(context, AlarmReceiver::class.java).apply {
                    action = AlarmReceiver.ACTION_REMINDER
                    putExtra(AlarmReceiver.EXTRA_NOTIF_ID, reqCode)
                    putExtra(AlarmReceiver.EXTRA_TITLE, item.title)
                    putExtra(
                        AlarmReceiver.EXTRA_BODY,
                        if (item.notifyLeadMinutes > 0)
                            "${item.notifyLeadMinutes} dk sonra başlıyor (${item.startTime}–${item.endTime})"
                        else
                            "Şimdi başlıyor (${item.startTime}–${item.endTime})"
                    )
                    putExtra(AlarmReceiver.EXTRA_AUTO_DND, item.autoDnd)
                    putExtra(AlarmReceiver.EXTRA_DND_MODE, item.dndMode.name)
                }

                val pi = PendingIntent.getBroadcast(
                    context,
                    reqCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmMgr.canScheduleExactAlarms()
                if (canExact) {
                    alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                } else {
                    alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
                }
                count++
            }
        }
        return count
    }
}
