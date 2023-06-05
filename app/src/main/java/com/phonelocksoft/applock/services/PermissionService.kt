package com.phonelocksoft.applock.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.app.NotificationCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.AppLockActivity
import com.phonelocksoft.applock.activities.LockActivity
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.databinding.LayoutLockBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.views.LockView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.util.*
import java.util.concurrent.TimeUnit
import javax.inject.Inject


@AndroidEntryPoint
class PermissionService : LifecycleService() {
    private val TAG = "PermissionService"

    private var wakeLock: PowerManager.WakeLock? = null

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var config: ServiceConfig

    private var job: Job? = null

    private val notificationBuilder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)

    companion object {
        const val START_SERVICE = "START_SERVICE"
        const val STOP_SERVICE = "STOP_SERVICE"
        const val NOTIFICATION_CHANNEL_ID = "PERMISSION_CHANNEL"
        const val NOTIFICATION_ID = 2
    }

    override fun onCreate() {
        Log.d(TAG, "onCreate: ")
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "User-specific notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Make sound"
            }
            channel.setShowBadge(false)
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        Log.d(TAG, "onStartCommand: Permission")
        if (intent?.action == STOP_SERVICE) {
            stopService()
        } else {
            start()
        }
        return START_STICKY
    }

    private fun start() {
        Log.d(TAG, "start: ")
        if (job?.isActive == true) {
            return
        }

        val notification = notificationBuilder.setOngoing(true)
            .setContentTitle(getString(R.string.app_name))
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setSmallIcon(R.drawable.ic_shield_active)
            .build()
        startForeground(NOTIFICATION_ID, notification)

        acquireCPUWakeLock()

        job?.cancel()
        job = CoroutineScope(Dispatchers.Default).launch {
            while (config.needWaitPermission) {
                if (config.checkPermissionBody(this@PermissionService)) {
                    Log.d(TAG, "start activity")
                    startActivity(Intent(this@PermissionService, MainActivity::class.java).apply {
                        flags =
                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(MainActivity.ACTION_APP_LIST, true)
                    })
                    break
                }
                delay(100L)
            }
            Log.d(TAG, "check end")
            stopService()
        }
    }

    private fun stopService() {
        Log.d(TAG, "stopService: ")
        job?.cancel()
        releaseCPUWakeLock()

        try {
            stopForeground(true)
            stopSelf()
        } catch (e: Exception) {
            Log.d(TAG, "Service stopped without being started: ${e.message}")
        }
    }

    private fun acquireCPUWakeLock() {
        releaseCPUWakeLock()
        wakeLock =
            (getSystemService(POWER_SERVICE) as PowerManager).run {
                newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FService::lock").apply {
                    acquire()
                }
            }
    }

    private fun releaseCPUWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
            }
        }
    }
}