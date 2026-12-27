package com.gpsalarm.app.alarm

import android.content.Context
import com.gpsalarm.app.data.AlarmRepository
import com.gpsalarm.app.data.AlarmType
import com.gpsalarm.app.data.AppDatabase
import com.gpsalarm.app.diagnostics.DiagnosticsLog
import com.gpsalarm.app.geofence.GeofenceManager

/**
 * Re-registers every enabled alarm's AlarmManager entry or geofence fresh against the current app
 * code. Used both after a reboot (AlarmManager entries and geofences don't survive that) and after
 * an in-place app update (they do survive an update on their own, but this keeps them from ever
 * silently drifting out of sync with whatever the new build actually expects). Only ever re-asserts
 * OS-level state derived from the alarms already in Room — it never touches the alarms or settings
 * themselves.
 */
object AlarmReconciler {
    suspend fun reregisterAllEnabled(context: Context, reason: String) {
        val repository = AlarmRepository(AppDatabase.getInstance(context).alarmDao())
        val scheduler = TimeAlarmScheduler(context)
        val geofenceManager = GeofenceManager(context)
        DiagnosticsLog.record(context, "$reason: re-registering enabled alarms")
        repository.getEnabledAlarms().forEach { alarm ->
            when (alarm.type) {
                AlarmType.TIME -> repository.getTimeDetails(alarm.id)?.let { details ->
                    scheduler.schedule(alarm.id, details.hour, details.minute, details.repeatDays)
                }
                AlarmType.LOCATION -> repository.getLocationDetails(alarm.id)?.let { details ->
                    geofenceManager.addGeofence(
                        alarm.id,
                        details.destinationLat,
                        details.destinationLng,
                        details.radiusMeters,
                        details.triggerOn,
                        alarm.label,
                    )
                }
            }
        }
    }
}
