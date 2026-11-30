package com.krm.apexos.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.krm.apexos.data.ApexRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val repo = ApexRepository.getInstance(context)
            ScheduleAlarmScheduler.scheduleNext7Days(context, repo.state.value.scheduleTemplates)
        }
    }
}
