package com.phonelocksoft.applock.services

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.util.Log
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
import com.phonelocksoft.applock.db.queryHomePkgName
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.views.LockView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import java.util.*
import java.util.concurrent.TimeUnit
import javax.inject.Inject


@AndroidEntryPoint
class FService : LifecycleService() {
    private val TAG = "FService"

    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var wm: WindowManager
    private var homeName = ""

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var config: ServiceConfig

    private val notificationBuilder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)

    private var job: Job? = null
    private var lockView: LockView? = null
    private var contentAllowed: Boolean = true
    private var needShowLockView = true

    companion object {
        const val START_SERVICE = "START_SERVICE"
        const val STOP_SERVICE = "STOP_SERVICE"
        const val NOTIFICATION_CHANNEL_ID = "CHANNEL ID"
        const val NOTIFICATION_ID = 1
    }

    private val closeViewReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            closeView()
        }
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
        registerReceiver(closeViewReceiver, IntentFilter(LockActivity.ACTION_CLOSE_VIEW))
        homeName = queryHomePkgName()

        val brand = Build.BRAND.lowercase()
        needShowLockView = brand != "google"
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

    private var lastShowTime = 0L
    private fun start() {
        if (job?.isActive == true) {
            return
        }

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
        job = CoroutineScope(Dispatchers.Default).launch {
            while (true) {
                val topPackages = topPackageNameObservable()
                if (packageName in topPackages) {
                    contentAllowed = true
                } else {
                    val lockedApps = localDatabase.getLockedApps()
                    val checkApps = topPackages.filter { it in lockedApps }

                    config.allowedApps =
                        config.allowedApps.filter { it in checkApps }
                    config.pendingApps =
                        config.pendingApps.filter { it in checkApps }

                    val pending = config.pendingApps.toMutableSet()
                    pending.addAll(checkApps)
                    config.pendingApps = pending.toList()
                    contentAllowed =
                        config.allowedApps.sorted() == checkApps.sorted() || config.allowedAll
                }
                if (needShowLockView) {
                    if (!contentAllowed) {
                        if (lockView == null) {
                            withContext(Dispatchers.Main) {
                                showView()
                            }
                        }
                    }
                    if (contentAllowed && (packageName !in topPackages) || (topPackages.sorted() == listOf(
                            packageName,
                            homeName
                        ).sorted())
                    ) {
                        withContext(Dispatchers.Main) {
                            closeView()
                        }
                    }
                }
                if (!contentAllowed) {
                    if (System.currentTimeMillis() - lastShowTime >= 200) {
                        startActivity()
                        lastShowTime = System.currentTimeMillis()
                    }
                }
            }
        }

        config.onMainActivityStarted.observe(this) {
            closeView()
        }
    }

    private fun startActivity() {
        Log.d(TAG, "startActivity: ")
        if (needShowLockView) {
            startActivity(Intent(this, LockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                putExtra(MainActivity.LOCKED_PACKAGE, config.pendingApps.first())
                putExtra(MainActivity.ACTION_LOCK, true)
            })
        } else {
            startActivity(Intent(this, AppLockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                putExtra(MainActivity.LOCKED_PACKAGE, config.pendingApps.first())
                putExtra(MainActivity.ACTION_LOCK, true)
            })
        }
    }

    private fun getStatusBarHeight(): Int {
        var result = 0
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resourceId > 0) {
            result = resources.getDimensionPixelSize(resourceId)
        }
        return result
    }

    private fun getNavigationBarHeight(): Int {
        var result = 0
        val resourceId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        if (resourceId > 0) {
            result = resources.getDimensionPixelSize(resourceId)
        }
        return result
    }

    private fun showView() {
        closeView()
        Log.d(TAG, "showView")
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR

        val params: WindowManager.LayoutParams
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
            )
        } else {
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                flags,
                PixelFormat.TRANSLUCENT
            )
        }

        val configuration: Configuration = resources.configuration
        configuration.locale = Locale(localDatabase.getLanguage())
        resources.updateConfiguration(
            configuration,
            resources.displayMetrics
        )

        val binding = LayoutLockBinding.inflate(
            LayoutInflater.from(
                ContextThemeWrapper(
                    this,
                    R.style.Theme_AppLock
                )
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            binding.root.addOnUnhandledKeyEventListener { v, event ->
                Log.d(TAG, "showView: Unhandled key")
                handleKeyEvent(event)
                true
            }
        }
        binding.root.setOnKeyListener { v, keyCode, event ->
            Log.d(TAG, "showView: key $event")
            handleKeyEvent(event)
            true
        }
        binding.root.requestFocus()

        wm.addView(binding.root, params)
        binding.root.doOnPreDraw {
            val loc = IntArray(2)
            it.getLocationOnScreen(loc)
            if (loc[1] == 0) {
                binding.passwordLayout.updatePadding(top = getStatusBarHeight())
                binding.alertLayout.updatePadding(top = getStatusBarHeight())
                binding.forgotPasswordLayout.updatePadding(top = getStatusBarHeight())
            }
        }
        config.isLockViewShown.value = true

        lockView = LockView(
            binding,
            localDatabase,
            lifecycleScope,
            config.pendingApps.firstOrNull() ?: packageName,
            null,
            {
                config.allowedApps = config.pendingApps
                config.pendingApps = emptyList()
                config.isLockViewShown.value = false
                closeView()
            },
            {
                startActivity(Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.ACTION_RESET, true)
                    this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                })
                config.isLockViewShown.value = false
            }
        )
        Log.d(TAG, "showView: call init")
        lockView?.init()
    }

    private fun handleKeyEvent(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == KeyEvent.KEYCODE_BACK) {
            sendBroadcast(Intent(LockActivity.ACTION_CLOSE))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        closeView()
        unregisterReceiver(closeViewReceiver)
    }

    private fun closeView() {
        lockView?.let {
            it.close()
            wm.removeView(it.binding.root)
            lockView = null
            config.isLockViewShown.value = false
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
        //Log.d(TAG, "topPackageNameObservable: ${topPackageNames.joinToString(", ")}")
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