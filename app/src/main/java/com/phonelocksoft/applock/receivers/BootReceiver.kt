package com.phonelocksoft.applock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.phonelocksoft.applock.services.ServiceManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (context.getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)
                .getBoolean("autoStartSet", false)
        ) {
            val sm = ServiceManager(context)
            sm.startServiceIfNeeded()
        }
    }
}