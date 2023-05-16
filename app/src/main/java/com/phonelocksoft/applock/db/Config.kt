package com.phonelocksoft.applock.db

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.Settings


private fun Context.querySettingPkgName(): String {
    val intent = Intent(Settings.ACTION_SETTINGS)
    val resolveInfos: List<ResolveInfo> =
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
    return if (resolveInfos.isEmpty()) {
        ""
    } else resolveInfos[0].activityInfo.packageName
}

private fun Context.queryDetailsPkgName(): String {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    val uri = Uri.fromParts("package", packageName, null)
    intent.data = uri
    val resolveInfos: List<ResolveInfo> =
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
    return if (resolveInfos.isEmpty()) {
        ""
    } else resolveInfos[0].activityInfo.packageName
}

private fun Context.queryAdminPkgName(): String {
    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
    val resolveInfos: List<ResolveInfo> =
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
    return if (resolveInfos.isEmpty()) {
        ""
    } else resolveInfos[0].activityInfo.packageName
}

fun Context.getDefaultLockedApps() = listOf(
    querySettingPkgName(),
    queryDetailsPkgName(),
    queryAdminPkgName(),
    "com.google.android.packageinstaller",
    "com.miui.securitycenter"
)