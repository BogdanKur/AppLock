package com.phonelocksoft.applock.receivers

import android.content.Context
import android.content.Intent
import android.util.Log
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver1 : HiltBroadcastReceiver() {
    private val TAG = "BootReceiver1"

    @Inject
    lateinit var serviceManager: ServiceManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        Log.d(TAG, "onReceive")
        if (context.getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)
                .getBoolean("autoStartSet", false)
        ) {
            serviceManager.startServiceIfNeeded()
        }
        serviceConfig.wasLocked = true
    }
}