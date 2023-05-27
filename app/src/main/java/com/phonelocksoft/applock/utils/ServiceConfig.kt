package com.phonelocksoft.applock.utils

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
}