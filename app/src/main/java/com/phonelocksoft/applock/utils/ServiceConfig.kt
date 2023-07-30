package com.phonelocksoft.applock.utils

import android.content.Context
import androidx.lifecycle.MutableLiveData
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServiceConfig @Inject constructor() {
    var allowedApps: List<String> = emptyList()
    var pendingApps: List<String> = emptyList()
    var allowedAll = false
    val onMainActivityStarted = MutableLiveData<Unit>()
    val isLockViewShown = MutableLiveData(false)

    var checkPermissionBody: (Context) -> Boolean = { false }
    var needWaitPermission = false
    var permissionScreenMain = true

    var wasLocked = false
}