package com.phonelocksoft.applock.services

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.app.NotificationCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.phonelocksoft.applock.MainActivity
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.LayoutPlaceholderBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject


@AndroidEntryPoint
class FService : LifecycleService() {
    private val TAG = "FService"

    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var wm: WindowManager

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var config: ServiceConfig

    private val notificationBuilder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)

    private var job: Job? = null
    private var binding: LayoutPlaceholderBinding? = null
    private var contentAllowed: Boolean = true

    companion object {
        const val START_SERVICE = "START_SERVICE"
        const val STOP_SERVICE = "STOP_SERVICE"
        const val NOTIFICATION_CHANNEL_ID = "CHANNEL ID"
        const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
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
            notificationManager.createNotificationChannel(channel)
        }
        wm = applicationContext
            .getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        Log.d(TAG, "onStartCommand: ")
        if (intent?.action == STOP_SERVICE) {
            stopService()
        } else {
            start()
        }
        return START_STICKY
    }

    private fun start() {
        if (job?.isActive == true) {
            return
        }
        showView()

        val notification = notificationBuilder.setOngoing(true)
            .setContentTitle(getString(R.string.app_name))
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .setSmallIcon(R.drawable.ic_shield_active)
            .build()
        startForeground(NOTIFICATION_ID, notification)

        acquireCPUWakeLock()

        job?.cancel()
        job = lifecycleScope.launch {
            while (true) {
                val topPackages = topPackageNameObservable()
                if (packageName in topPackages) {
                    contentAllowed = true
                } else {
                    synchronized(config.allowedApps) {
                        val lockedApps = localDatabase.getLockedApps()
                        val checkApps = topPackages.filter { it in lockedApps }

                        config.allowedApps =
                            config.allowedApps.filter { it in checkApps }
                        config.pendingApps =
                            config.pendingApps.filter { it in checkApps }

                        val pending = config.pendingApps.toMutableSet()
                        pending.addAll(checkApps)
                        config.pendingApps = pending.toList()
                        contentAllowed = config.allowedApps == checkApps || config.allowedAll
                    }
                }
                if (!contentAllowed) {
                    if (!started) {
                        startActivity()
                    }
                } else {
                    started = false
                    binding!!.root.isVisible = false
                }
                delay(100L)
            }
        }
    }

    private var started = false
    private fun startActivity() {
        Log.d(TAG, "startActivity: ")
        binding!!.root.isVisible = true
        binding!!.root.doOnPreDraw {
            startActivity(Intent(this, MainActivity::class.java).apply {
                flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(MainActivity.ACTION_LOCK, true)
                putExtra(MainActivity.LOCKED_PACKAGE, config.pendingApps.first())
            })
            started = true
        }
    }

    private fun showView() {
        closeView()
        Log.d(TAG, "showView: ")
        val params: WindowManager.LayoutParams
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
        } else {
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
        }

        binding = LayoutPlaceholderBinding.inflate(
            LayoutInflater.from(
                ContextThemeWrapper(
                    this,
                    R.style.Theme_AppLock
                )
            )
        )
        wm.addView(binding!!.root, params)
        binding!!.root.isVisible = false
    }

    override fun onDestroy() {
        super.onDestroy()
        closeView()
    }

    private fun closeView() {
        Log.d(TAG, "closeView: ")
        binding?.let {
            val wm = applicationContext
                .getSystemService(WINDOW_SERVICE) as WindowManager
            wm.removeView(it.root)
            binding = null
        }
    }

    private fun topPackageNameObservable(): List<String> {
        var topPackageNames = listOf("")
        val mActivityManager =
            getSystemService(ACTIVITY_SERVICE) as ActivityManager
        try {
            val mUsageStatsManager =
                getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
            val stats =
                mUsageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1),
                    System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1)
                )
            if (stats != null) {
                val mySortedMap: HashMap<Long, MutableSet<UsageStats>> = hashMapOf()
                for (usageStats in stats) {
                    mySortedMap[usageStats.lastTimeUsed] =
                        mySortedMap[usageStats.lastTimeUsed] ?: mutableSetOf()
                    mySortedMap[usageStats.lastTimeUsed]!!.add(usageStats)
                }
                if (mySortedMap.keys.isNotEmpty()) {
                    val apps = mySortedMap[mySortedMap.keys.max()]
                    topPackageNames = apps!!.map { it.packageName }.sorted()
                }
            } else {
                topPackageNames = listOf(mActivityManager.runningAppProcesses[0].processName)
            }
        } catch (e: java.lang.Exception) {
            e.printStackTrace()
        }
        Log.d(TAG, "topPackageNameObservable: $${topPackageNames.joinToString(", ")}")
        return topPackageNames
    }

    private fun stopService() {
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