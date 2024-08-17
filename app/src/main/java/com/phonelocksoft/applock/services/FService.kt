package com.phonelocksoft.applock.services

import android.Manifest
import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Parcel
import android.os.PowerManager
import android.util.DisplayMetrics
import android.util.Log
import android.util.SparseIntArray
import android.view.Display
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.appcompat.view.ContextThemeWrapper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.AppLockActivity
import com.phonelocksoft.applock.activities.LockActivity
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.LayoutLockBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.db.queryHomePkgName
import com.phonelocksoft.applock.db.querySettingPkgName
import com.phonelocksoft.applock.fragments.settings.ChooseLanguageFragment
import com.phonelocksoft.applock.model.LockFrequency
import com.phonelocksoft.applock.receivers.PackageInstalledReceiver
import com.phonelocksoft.applock.utils.CompatUtils
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.views.LockView
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject


@AndroidEntryPoint
class FService : LifecycleService() {
    private val TAG = "FService"

    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var wm: WindowManager
    private lateinit var displayManager: DisplayManager
    private var homeName = ""

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var config: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    private val notificationBuilder = NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)

    lateinit var mainView: LayoutLockBinding
    private var job: Job? = null
    private var lockView: LockView? = null
    private var contentAllowed: Boolean = true
    private var needShowLockView = false
    private var isMiui = false
    private var homeLastTimeUsed = 0L
    private var homeChanged = false
    private var wasLocked = false

    private var settingsPackage = ""
    private var viewLanguage: String = ""
    private var currentViewId = 0

    private var lastSwipeTime = 0L

    companion object {
        const val START_SERVICE = "START_SERVICE"
        const val STOP_SERVICE = "STOP_SERVICE"
        const val NOTIFICATION_CHANNEL_ID = "CHANNEL ID"
        const val NOTIFICATION_ID = 1

        fun isMiui(packageManager: PackageManager): Boolean {
            val apps = packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
                .map {
                    it.applicationInfo.packageName!!
                }
            for (packageName in apps) {
                if (packageName.startsWith("com.miui.")) {
                    return true
                }
            }
            return false
        }

        fun isMiuiHiddenActivityExists(packageManager: PackageManager): Boolean {
            val intent = Intent()
            intent.setComponent(
                ComponentName(
                    "com.miui.powerkeeper",
                    "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                )
            )
            val list: List<ResolveInfo> = packageManager.queryIntentActivities(
                intent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            return list.isNotEmpty()
        }
    }

    private val closeViewReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent) {
            if (intent.getIntExtra(LockActivity.LOCK_VIEW_ID, 0) == currentViewId) {
                Log.d(TAG, "close view from receiver")
                closeView()
            } else {
                Log.d(TAG, "onReceive: invalid close view")
            }
        }
    }

    private val languageChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            inflateView()
            showNotification()
        }
    }

    private val lockActivityCreatedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (lockView?.isShown == true) {
                Log.d(TAG, "onReceive: startScanFromReceiver")
                lockView?.startBackgroundScan()
            }
        }
    }

    private val packageInstalledReceiver = PackageInstalledReceiver()

    override fun onCreate() {
        super.onCreate()
        wm = applicationContext
            .getSystemService(WINDOW_SERVICE) as WindowManager
        displayManager = getSystemService(DISPLAY_SERVICE) as DisplayManager

        ContextCompat.registerReceiver(
            this,
            closeViewReceiver,
            IntentFilter(LockActivity.ACTION_CLOSE_VIEW),
            ContextCompat.RECEIVER_EXPORTED
        )
        ContextCompat.registerReceiver(
            this,
            languageChangedReceiver,
            IntentFilter(ChooseLanguageFragment.ACTION_LANGUAGE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )
        ContextCompat.registerReceiver(
            this,
            lockActivityCreatedReceiver,
            IntentFilter(LockActivity.LOCK_ACTIVITY_CREATED),
            ContextCompat.RECEIVER_EXPORTED
        )

        homeName = queryHomePkgName()
        settingsPackage = querySettingPkgName()

        CoroutineScope(Dispatchers.Default).launch {
            isMiui = isMiui(packageManager)
            Log.d(TAG, "onCreate: isMiui - $isMiui")
        }

        inflateView()

        config.onMainActivityStarted.observe(this) {
            Log.d(TAG, "close view from onMainActivityStarted")
            closeView()
        }

        val intentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addDataScheme("package")
        }
        intentFilter.priority = 999

        ContextCompat.registerReceiver(
            this, packageInstalledReceiver, intentFilter,
            ContextCompat.RECEIVER_EXPORTED
        )

        showNotification()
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

    private fun showNotification() {
        val startIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(this, 0, startIntent, PendingIntent.FLAG_IMMUTABLE)

        val notification = notificationBuilder.setOngoing(true)
            .setContentTitle(getString(R.string.foreground_service_desc))
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOnlyAlertOnce(true)
            .setSmallIcon(R.drawable.ic_shield_active)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()

        val flags = if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }

        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            flags
        )
    }

    private fun start() {
        showNotification()
        acquireCPUWakeLock()

        val km =
            getSystemService(KEYGUARD_SERVICE) as KeyguardManager

        var prevKeyguardState = km.isDeviceLocked
        job?.cancel()
        job = CoroutineScope(Dispatchers.IO).launch {
            while (true) {
                val screenOn = isScreenOn()
                val nowKmState = km.isDeviceLocked
                if (!screenOn) {
                    wasLocked = true
                    if (config.allowedApps.isNotEmpty()) {
                        config.allowedApps = emptyList()
                    }
                }
                if (screenOn) {
                    processLock()
                }
                if (!screenOn && config.unlockedAppsInSession.isNotEmpty()) {
                    config.unlockedAppsInSession.clear()
                }
                if (!nowKmState && prevKeyguardState) {
                    lockView?.startBackgroundScan()
                }
                prevKeyguardState = nowKmState
                delay(100L)
            }
        }
    }

    private var prevPackages = listOf<String>()
    private suspend fun processLock() {
        try {
            val topPackages = topPackageNameObservable()
            if (topPackages == prevPackages && !homeChanged && !wasLocked) {
                return
            }
            prevPackages = topPackages
            Log.d(TAG, "processLock: $topPackages")

            if (homeName in topPackages
                && CompatUtils.getNavigationBarInteractionMode(this) == CompatUtils.NAVIGATION_BAR_INTERACTION_MODE_GESTURE) {
                lastSwipeTime = System.currentTimeMillis()
            }

            if (homeName in topPackages && config.allowedAll) {
                config.allowedAll = false
            }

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

                if (!contentAllowed && config.pendingApps.all { checkAppAllowed(it) }) {
                    config.allowedApps = config.pendingApps
                    config.pendingApps = emptyList()
                    contentAllowed = true
                }
            }
            needShowLockView =
                isMiui || settingsPackage !in config.pendingApps && settingsPackage !in config.allowedApps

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
                        Log.d(TAG, "close view from processLock")
                        closeView()
                    }
                }
            }
            if (!contentAllowed) {
                startActivity()
            }
            homeChanged = false
            wasLocked = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun checkAppAllowed(app: String): Boolean {
        val frequency = localDatabase.getLockFrequency()
        val lastLockTime = config.lastAppLockTimes[app] ?: 0L

        return when (frequency) {
            LockFrequency.AFTER_EXIT -> false
            LockFrequency.AFTER_LOCK -> config.unlockedAppsInSession.contains(app)
            LockFrequency.SECONDS_30 -> System.currentTimeMillis() <= lastLockTime + 30 * 1000
            LockFrequency.MINUTE_1 -> System.currentTimeMillis() <= lastLockTime + 60 * 1000
            LockFrequency.MINUTES_5 -> System.currentTimeMillis() <= lastLockTime + 5 * 60 * 1000
            LockFrequency.MINUTES_10 -> System.currentTimeMillis() <= lastLockTime + 10 * 60 * 1000
            LockFrequency.MINUTES_15 -> System.currentTimeMillis() <= lastLockTime + 15 * 60 * 1000
        }
    }

    private fun isScreenOn(): Boolean {
        for (display in displayManager.displays) {
            if (display.state != Display.STATE_OFF) {
                return true
            }
        }
        return false
    }

    private fun startActivity() {
        Log.d(TAG, "startActivity: ")
        if (needShowLockView) {
            startActivity(Intent(this, LockActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                putExtra(
                    MainActivity.LOCKED_PACKAGE,
                    config.pendingApps.firstOrNull() ?: packageName
                )
                putExtra(LockActivity.LOCK_VIEW_ID, currentViewId)
                putExtra(MainActivity.ACTION_LOCK, true)
            })
        } else {
            startActivity(Intent(this, AppLockActivity::class.java).apply {
                flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                putExtra(
                    MainActivity.LOCKED_PACKAGE,
                    config.pendingApps.firstOrNull() ?: packageName
                )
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

    private fun inflateView() {
        viewLanguage = localDatabase.getLanguage()
        val configuration: Configuration = resources.configuration
        configuration.locale = Locale(viewLanguage)
        resources.updateConfiguration(
            configuration,
            resources.displayMetrics
        )

        mainView = LayoutLockBinding.inflate(
            LayoutInflater.from(
                ContextThemeWrapper(
                    this,
                    R.style.Theme_AppLock
                )
            )
        )
    }

    private fun showView() {
        Log.d(TAG, "close view from showView")
        closeView()
        Log.d(TAG, "showView")
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR or WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS

        val displayMetrics = DisplayMetrics()
        wm.defaultDisplay.getMetrics(displayMetrics)

        val height = displayMetrics.heightPixels
        val navBarHeight = getNavigationBarHeight()
        val statusBarHeight = getStatusBarHeight()
        val hardcodedHeight = (height * 1.5).toInt()

        val params: WindowManager.LayoutParams
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                hardcodedHeight,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
            )
        } else {
            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                hardcodedHeight,
                WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                flags,
                PixelFormat.TRANSLUCENT
            )
        }
        Log.d(TAG, "showView: params")

        if (localDatabase.getLanguage() != viewLanguage) {
            inflateView()
        }
        val binding = mainView
        Log.d(TAG, "showView: inflated")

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

        try {
            wm.addView(binding.root, params)
        } catch (e: Exception) {
            e.printStackTrace()
            needShowLockView = false
            try {
                wm.removeView(binding.root)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            return
        }

        binding.root.doOnPreDraw {
            val loc = IntArray(2)
            it.getLocationOnScreen(loc)
            val topPadding = getStatusBarHeight() - loc[1]
            val bottomPadding = -loc[1]
            binding.passwordLayout.updatePadding(
                top = topPadding,
                bottom = bottomPadding
            )
            binding.alertLayout.updatePadding(
                top = topPadding,
                bottom = bottomPadding
            )
            binding.forgotPasswordLayout.updatePadding(
                top = topPadding,
                bottom = bottomPadding
            )
            binding.promptContainer.updatePadding(
                bottom = bottomPadding
            )
        }
        config.isLockViewShown.value = true

        lockView = LockView(
            binding,
            localDatabase,
            lifecycleScope,
            config.pendingApps.firstOrNull() ?: packageName,
            null,
            adsManager,
            this,
            {
                config.unlock()
                config.isLockViewShown.value = false
                Log.d(TAG, "close view from onUnlock")
                closeView()
            },
            {
                startActivity(Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.ACTION_RESET, true)
                    this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                })
                config.isLockViewShown.value = false
            },
            onShowInterstitial = {
                sendBroadcast(Intent(LockActivity.ACTION_SHOW_INTERSTITIAL))
            },
            onGetProAccess = {
                startActivity(Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.ACTION_SHOW_PAYWALL, true)
                    this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION
                })
                config.isLockViewShown.value = false
            }
        )
        Log.d(TAG, "showView: call init")
        lockView?.init()
        currentViewId++
    }

    private fun handleKeyEvent(event: KeyEvent) {
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (lockView?.canGoBack() == true) {
                lockView?.initPasswordLayout()
            } else {
                sendBroadcast(Intent(LockActivity.ACTION_CLOSE))
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "close view from onDestroy")
        closeView()
        unregisterReceiver(closeViewReceiver)
        unregisterReceiver(packageInstalledReceiver)
        unregisterReceiver(languageChangedReceiver)
        unregisterReceiver(lockActivityCreatedReceiver)
    }

    private fun closeView() {
        Log.d(TAG, "closeView: ")
        lockView?.let {
            it.close()
            wm.removeView(it.binding.root)
            lockView = null
            config.isLockViewShown.value = false
        }
    }

    private fun hasForegroundActivity(mActivities: SparseIntArray): Boolean {
        val size: Int = mActivities.size()
        for (i in 0 until size) {
            if (mActivities.valueAt(i) == UsageEvents.Event.ACTIVITY_RESUMED) {
                return true
            }
        }
        return false
    }

    private fun hasForegroundActivityForUsageStats(usageStats: UsageStats): Boolean {
        val parcel = Parcel.obtain()
        usageStats.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)

        val mPackageName = parcel.readString()
        val mBeginTimeStamp = parcel.readLong()
        val mEndTimeStamp = parcel.readLong()
        val mLastTimeUsed = parcel.readLong()
        val mLastTimeVisible = parcel.readLong()
        val mLastTimeComponentUsed = parcel.readLong()
        val mLastTimeForegroundServiceUsed = parcel.readLong()
        val mTotalTimeInForeground = parcel.readLong()
        val mTotalTimeVisible = parcel.readLong()
        val mTotalTimeForegroundServiceUsed = parcel.readLong()
        val mLaunchCount = parcel.readInt()
        val mAppLaunchCount = parcel.readInt()
        val mLastEvent = parcel.readInt()
        parcel.readBundle()

        val spareIntArray = SparseIntArray()
        val size: Int = parcel.readInt()
        for (i in 0 until size) {
            val key: Int = parcel.readInt()
            val value: Int = parcel.readInt()
            spareIntArray.put(key, value)
        }

        return hasForegroundActivity(spareIntArray)
    }

    private fun topPackageNameObservable(): List<String> {
        var topPackageNames = mutableListOf<String>()
        var lastTime = 0L
        try {
            val mUsageStatsManager =
                getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
            val stats =
                mUsageStatsManager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    System.currentTimeMillis() - TimeUnit.HOURS.toMillis(1),
                    System.currentTimeMillis() + TimeUnit.HOURS.toMillis(1)
                )
            if (stats != null) {
                val sorted = stats.sortedByDescending { usageStats -> usageStats.lastTimeUsed }
                Log.d(
                    TAG,
                    "topPackageNameObservable: ${CompatUtils.getNavigationBarInteractionMode(this)}"
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && sorted.size >= 2 &&
                    sorted.subList(0, 2)
                        .any { it.packageName == packageName } && sorted[0].lastTimeUsed == sorted[1].lastTimeUsed
                ) {
                    // обработка смаха жестом на 14 андроид, ничего не делаем
                    Log.d(TAG, "swipe sdk 14")
                } else {

                }

                for (usageStats in sorted) {
                    if (usageStats.lastTimeUsed >= lastTime) {

                        var launchCountDifferent = true
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && CompatUtils.getNavigationBarInteractionMode(
                                this
                            ) == CompatUtils.NAVIGATION_BAR_INTERACTION_MODE_GESTURE && usageStats.packageName != packageName && usageStats.packageName != homeName
                        ) {
                            val homeStats = sorted.firstOrNull { it.packageName == homeName }
                            if (homeStats != null) {
                                val homeStatsVisible = hasForegroundActivityForUsageStats(homeStats)
                                Log.d(TAG, "topPackageNameObservable: HOME ${homeStatsVisible}")
                                if (homeStatsVisible) {
                                    launchCountDifferent = false
                                }
                            }
                        }
                        if (launchCountDifferent) {
                            topPackageNames.add(usageStats.packageName)
                            lastTime = usageStats.lastTimeUsed
                        }
                    } else {
                        break
                    }
                }

                if (homeName in topPackageNames) {
                    homeLastTimeUsed = lastTime
                } else {
                    val homeUsedTime =
                        sorted.firstOrNull { it.packageName == homeName }?.lastTimeUsed ?: 0L
                    if (homeLastTimeUsed != homeUsedTime) {
                        Log.d(TAG, "topPackageNameObservable: HOME CHANGED")
                        config.allowedApps = emptyList()
                        homeLastTimeUsed = homeUsedTime
                        homeChanged = true
                    }
                }

            } else {
                topPackageNames = mutableListOf(packageName)
            }
        } catch (e: java.lang.Exception) {
            e.printStackTrace()
        }
        Log.d(TAG, "topPackageNameObservableRes: ${topPackageNames.joinToString(", ")}")
        return topPackageNames.map {
            if (it != "android") it else packageName
        }.sorted()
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