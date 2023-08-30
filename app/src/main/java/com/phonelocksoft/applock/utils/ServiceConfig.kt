package com.phonelocksoft.applock.utils

import android.content.Context
import androidx.lifecycle.MutableLiveData
import com.phonelocksoft.applock.databinding.LayoutLockBinding
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServiceConfig @Inject constructor() {
    var allowedApps: List<String> = emptyList()
    var pendingApps: List<String> = emptyList()
    var allowedAll = false
    val onMainActivityStarted = MutableLiveData<Unit>()
    val isLockViewShown = MutableLiveData(false)

    var mainView: LayoutLockBinding? = null

    var checkPermissionBody: (Context) -> Boolean = { false }
    var needWaitPermission = false
    var permissionScreenMain = true

    var wasLocked = false

    val unlockedAppsInSession = mutableListOf<String>()
    val lastAppLockTimes = hashMapOf<String, Long>()

    fun updateUnlockedAppsInfo(apps: List<String>) {
        unlockedAppsInSession.addAll(apps)
        for (app in apps) {
            lastAppLockTimes[app] = System.currentTimeMillis()
        }
    }

    fun unlock() {
        allowedApps = pendingApps
        updateUnlockedAppsInfo(pendingApps)
        pendingApps = emptyList()
    }
}