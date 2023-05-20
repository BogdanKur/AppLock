package com.phonelocksoft.applock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.phonelocksoft.applock.services.ServiceManager

class BootReceiver3 : BroadcastReceiver() {
    private val TAG = "BootReceiver3"
    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive")
        if (context.getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)
                .getBoolean("autoStartSet", false)
        ) {
            val sm = ServiceManager(context)
            sm.startServiceIfNeeded()
        }
    }
}