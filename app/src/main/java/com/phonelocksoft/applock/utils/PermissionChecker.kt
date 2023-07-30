package com.phonelocksoft.applock.utils

import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

fun Context.isPermissionUsageStatsEnabled(): Boolean {
    return try {
        val packageManager = packageManager
        val applicationInfo = packageManager.getApplicationInfo(packageName, 0)
        val appOpsManager =
            getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOpsManager.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            applicationInfo.uid,
            applicationInfo.packageName
        )
        mode == AppOpsManager.MODE_ALLOWED
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }
}

fun Context.isPermissionOverlayEnabled(): Boolean = Settings.canDrawOverlays(this)