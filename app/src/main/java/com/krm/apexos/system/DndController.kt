package com.krm.apexos.system

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.krm.apexos.data.DndFilterMode

object DndController {
    private const val PREFS = "apex_dnd_prefs"
    private const val KEY_SAVED_FILTER = "saved_filter"
    private const val KEY_HAS_SAVED = "has_saved"

    fun isAccessGranted(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun currentMode(context: Context): DndFilterMode {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return DndFilterMode.OFF
        return when (nm.currentInterruptionFilter) {
            NotificationManager.INTERRUPTION_FILTER_NONE -> DndFilterMode.NONE
            NotificationManager.INTERRUPTION_FILTER_ALARMS -> DndFilterMode.ALARMS
            NotificationManager.INTERRUPTION_FILTER_PRIORITY -> DndFilterMode.PRIORITY
            else -> DndFilterMode.OFF
        }
    }

    fun openPolicySettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun applyDnd(context: Context, mode: DndFilterMode): Pair<Boolean, String> {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false to "NotificationManager bulunamadı."

        if (!nm.isNotificationPolicyAccessGranted) {
            return false to "Rahatsız Etme (DND) izni gerekli. 'İzin Ver' butonuna dokun."
        }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        val targetFilter = if (mode == DndFilterMode.OFF) {
            val restore = if (prefs.getBoolean(KEY_HAS_SAVED, false)) {
                prefs.getInt(KEY_SAVED_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            prefs.edit().putBoolean(KEY_HAS_SAVED, false).apply()
            restore
        } else {
            if (!prefs.getBoolean(KEY_HAS_SAVED, false)) {
                prefs.edit()
                    .putInt(KEY_SAVED_FILTER, nm.currentInterruptionFilter)
                    .putBoolean(KEY_HAS_SAVED, true)
                    .apply()
            }
            when (mode) {
                DndFilterMode.NONE -> NotificationManager.INTERRUPTION_FILTER_NONE
                DndFilterMode.PRIORITY -> NotificationManager.INTERRUPTION_FILTER_PRIORITY
                DndFilterMode.ALARMS -> NotificationManager.INTERRUPTION_FILTER_ALARMS
                DndFilterMode.OFF -> NotificationManager.INTERRUPTION_FILTER_ALL
            }
        }

        nm.setInterruptionFilter(targetFilter)
        val msg = if (mode == DndFilterMode.OFF) {
            "Telefon normal ses/bildirim moduna döndürüldü."
        } else {
            "Telefon sessize alındı: ${mode.trLabel}"
        }
        return true to msg
    }
}
