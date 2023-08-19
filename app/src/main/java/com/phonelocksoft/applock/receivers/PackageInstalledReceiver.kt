package com.phonelocksoft.applock.receivers

import android.content.Context
import android.content.Intent
import android.util.Log
import com.phonelocksoft.applock.activities.overlay.NewAppInstalledActivity
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PackageInstalledReceiver : HiltBroadcastReceiver() {
    private val TAG = "PackageInstalled"
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        Log.d(TAG, "onReceive")
        NewAppInstalledActivity.checkNewApps(context, false)
    }
}