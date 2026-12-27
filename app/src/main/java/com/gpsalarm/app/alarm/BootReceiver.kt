package com.gpsalarm.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android cancels all AlarmManager alarms and geofences on reboot, so every enabled alarm must
 * be re-registered from Room.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmReconciler.reregisterAllEnabled(appContext, "Phone restarted")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
