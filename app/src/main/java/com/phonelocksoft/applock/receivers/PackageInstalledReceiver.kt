package com.phonelocksoft.applock.receivers

import android.content.Context
import android.content.Intent
import com.phonelocksoft.applock.activities.overlay.NewAppInstalledActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class PackageInstalledReceiver : HiltBroadcastReceiver() {
    private val TAG = "PackageInstalled"
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)

        val uid = intent.getIntExtra(Intent.EXTRA_UID, -1)
        val packageName = context.packageManager.getNameForUid(uid) ?: ""
        val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        val isInstalled = NewAppInstalledActivity.isPackageInstalled(packageName, context.packageManager)

        if (uid != -1 && packageName.isNotEmpty() && !replacing && isInstalled) {
            NewAppInstalledActivity.showNewApp(context, packageName)
        }
    }
}