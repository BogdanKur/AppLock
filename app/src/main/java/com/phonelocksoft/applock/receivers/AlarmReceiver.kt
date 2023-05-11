package com.phonelocksoft.applock.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.phonelocksoft.applock.services.ServiceManager

class AlarmReceiver : BroadcastReceiver() {
    private val TAG = "AlarmReceiver"
    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive: ")
        val sm = ServiceManager(context)
        sm.startServiceIfNeeded()
    }
}