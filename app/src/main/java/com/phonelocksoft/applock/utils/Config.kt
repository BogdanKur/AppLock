package com.phonelocksoft.applock.utils

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Config @Inject constructor() {
    var allowedApps: List<String> = emptyList()
    var pendingApps: List<String> = emptyList()
}