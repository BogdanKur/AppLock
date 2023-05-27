package com.phonelocksoft.applock.db

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony

fun Context.queryHomePkgName(): String {
    val intent = Intent("android.intent.action.MAIN")
    intent.addCategory("android.intent.category.HOME")
    val resolveInfos: List<ResolveInfo> =
        packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
    return if (resolveInfos.isEmpty()) {
        ""
    } else resolveInfos[0].activityInfo.packageName
}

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

private fun Context.getPackageForGallery(): List<String> {
    val mainIntent = Intent(Intent.ACTION_PICK)
    mainIntent.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
    val pkgAppsList: List<ResolveInfo> =
        packageManager
            .queryIntentActivities(mainIntent, PackageManager.GET_RESOLVED_FILTER)
    return pkgAppsList.map { it.activityInfo.packageName }
}

fun Context.getDefaultLockedApps() = listOf(
    querySettingPkgName(),
    queryDetailsPkgName(),
    queryAdminPkgName(),
    Telephony.Sms.getDefaultSmsPackage(this),
    "com.miui.securitycenter",
    "com.android.chrome",
    "com.instagram.android",
    "com.facebook.katana",
    "com.google.android.gm",
    "com.android.vending",
    "com.viber.voip",
    "org.telegram.messenger",
    "com.whatsapp",
    "com.letv.android.letvsafe",
    "com.asus.mobilemanager",
    "com.huawei.systemmanager",
    "com.coloros.safecenter",
    "com.iqoo.secure",
    "com.evenwell.powersaving.g3"
) + getPackageForGallery()