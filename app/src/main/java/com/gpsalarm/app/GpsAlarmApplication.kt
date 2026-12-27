package com.gpsalarm.app

import android.app.Application
import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.gpsalarm.app.alarm.AlarmReconciler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

class GpsAlarmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().apply {
            userAgentValue = packageName
            // Internal storage, not getExternalFilesDir: the FUSE-backed external storage on
            // modern Android denies the ioctl osmdroid's SQLite tile cache needs for locking.
            osmdroidBasePath = filesDir
            osmdroidTileCache = java.io.File(filesDir, "tiles")
        }
        reconcileAfterUpdateIfNeeded()
    }

    /**
     * Detects that this process is running under a different build than the one it last ran
     * under (an in-place update just installed over the previous version) and re-syncs every
     * enabled alarm's scheduled state against the current code — the same reconciliation
     * [com.gpsalarm.app.alarm.BootReceiver] does after a reboot, just triggered by an update
     * instead of a restart.
     *
     * An in-place update (same package, same signing key, equal-or-higher versionCode) already
     * keeps the Room database (alarms) and SharedPreferences (settings) completely untouched on
     * its own — Android does that automatically, nothing here changes it. This only re-asserts
     * the OS-level AlarmManager entries and geofences so nothing from the previous build's code
     * is left half-registered under the new one.
     */
    private fun reconcileAfterUpdateIfNeeded() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentVersionCode = PackageInfoCompat.getLongVersionCode(
            packageManager.getPackageInfo(packageName, 0),
        )
        val lastVersionCode = prefs.getLong(KEY_LAST_VERSION_CODE, -1L)
        if (lastVersionCode == currentVersionCode) return
        prefs.edit().putLong(KEY_LAST_VERSION_CODE, currentVersionCode).apply()
        if (lastVersionCode == -1L) return // fresh install, nothing to reconcile from

        CoroutineScope(Dispatchers.IO).launch {
            AlarmReconciler.reregisterAllEnabled(
                this@GpsAlarmApplication,
                "Updated from build $lastVersionCode to $currentVersionCode",
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "app_meta"
        private const val KEY_LAST_VERSION_CODE = "last_version_code"
    }
}
