package com.phonelocksoft.applock.activities

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.*
import androidx.lifecycle.lifecycleScope
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.google.firebase.remoteconfig.ktx.remoteConfigSettings
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.ActivityMainBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.*
import com.phonelocksoft.applock.fragments.dialog.RatingFragment
import com.phonelocksoft.applock.fragments.init.CreatePasswordFragment
import com.phonelocksoft.applock.fragments.init.CreateQuestionFragment
import com.phonelocksoft.applock.fragments.init.InitFragment
import com.phonelocksoft.applock.fragments.main.AppListFragment
import com.phonelocksoft.applock.fragments.main.SettingsFragment
import com.phonelocksoft.applock.fragments.settings.ChooseLanguageFragment
import com.phonelocksoft.applock.model.LockFrequency
import com.phonelocksoft.applock.model.RatingStatus
import com.phonelocksoft.applock.navigate.FragmentNavigator
import com.phonelocksoft.applock.services.FService
import com.phonelocksoft.applock.services.PermissionService
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject


@AndroidEntryPoint
class MainActivity : AppCompatActivity(), UpdatedCustomerInfoListener {
    private val TAG = "MainActivity"
    private lateinit var binding: ActivityMainBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var subManager: SubManager

    private val model: MainViewModel by viewModels()

    private var needToast = false
    private var toastMessage: String = ""
    private var lastToast: Toast? = null

    lateinit var fragmentNavigator: FragmentNavigator

    private val finishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model.lockedPackage = packageName
        fragmentNavigator = FragmentNavigator(this, R.id.nav_host_fragment)
        ChooseLanguageFragment.setLocale(this, localDatabase.getLanguage())
        initRemoteConfig()
        adsManager.init(this)
        Firebase.remoteConfig.fetchAndActivate()

        WindowCompat.setDecorFitsSystemWindows(
            window,
            false
        )

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.notificationCardContainer.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        Log.d(TAG, "onCreate: Add back callback")
        onBackPressedDispatcher.addCallback(this) {
            if (fragmentNavigator.canPopBackStack()) {
                fragmentNavigator.popBackStack()
            } else {
                finish()
            }
        }

        model.loadApps(this)
        handleIntent(intent)

        Purchases.sharedInstance.updatedCustomerInfoListener = this
        subManager.syncOfferings()
        subManager.updateCustomerInfoManually()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(finishReceiver, IntentFilter(ACTION_FINISH), Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(finishReceiver, IntentFilter(ACTION_FINISH))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(finishReceiver)
    }

    private fun initRemoteConfig() {
        val remoteConfig: FirebaseRemoteConfig = Firebase.remoteConfig
        val configSettings = remoteConfigSettings {
            minimumFetchIntervalInSeconds = 0
        }
        remoteConfig.setConfigSettingsAsync(configSettings)
        remoteConfig.setDefaultsAsync(R.xml.remote_config_defaults)
    }

    fun updateConfigAndStartRatingTask() {
        Firebase.remoteConfig.fetchAndActivate()
            .addOnCompleteListener {
                startRatingTask()
            }
    }

    private var ratingJob: Job? = null
    private fun startRatingTask() {
        if (ratingJob?.isActive == true) {
            return
        }

        val firstTime = Firebase.remoteConfig.getLong("first_time_show_rating")
        val repeatTime = Firebase.remoteConfig.getLong("repeat_time_show_rating")
        val repeatFiveStarTime = Firebase.remoteConfig.getLong("five_star_repeat_time_show_rating")
        val sessionTime = Firebase.remoteConfig.getLong("session_time_show_rating")

        Log.d(TAG, "startRatingTask: firstTime $firstTime")
        Log.d(TAG, "startRatingTask: repeatTime $repeatTime")
        Log.d(TAG, "startRatingTask: repeatFiveStarTime $repeatFiveStarTime")
        Log.d(TAG, "startRatingTask: sessionTime $sessionTime")

        var lastShowTime = localDatabase.getRatingShowTime()
        if (lastShowTime == 0L) {
            localDatabase.updateRatingShowTime()
            lastShowTime = localDatabase.getRatingShowTime()
        }
        Log.d(TAG, "startRatingTask: lastShowTime ${System.currentTimeMillis() - lastShowTime}")

        val ratingStatus = localDatabase.getRatingStatus()
        Log.d(TAG, "startRatingTask: ratingStatus ${ratingStatus.value}")
        if (ratingStatus == RatingStatus.NOT_SHOW) {
            return
        }

        val time = when (ratingStatus) {
            RatingStatus.FIRST_SHOW -> firstTime
            RatingStatus.REPEAT_SHOW -> repeatTime
            else -> repeatFiveStarTime
        } * 1000

        Log.d(TAG, "startRatingTask: waitTime $time")

        var currentSessionTime = 0
        ratingJob = lifecycleScope.launch {
            while (true) {
                delay(1000L)
                currentSessionTime += 1

                if (currentSessionTime >= sessionTime && System.currentTimeMillis() >= lastShowTime + time && !model.ratingWasShown) {
                    try {
                        if (!isFinishing) {
                            RatingFragment().show(
                                supportFragmentManager,
                                RatingFragment::class.java.name
                            )
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    break
                }
            }
        }
    }

    private var lastResumeTime = 0L
    override fun onResume() {
        Log.d(TAG, "onResume: ")
        super.onResume()
        lastResumeTime = System.currentTimeMillis()
        serviceManager.startServiceIfNeeded()
    }

    @SuppressLint("MissingSuperCall")
    override fun onNewIntent(intent: Intent?) {
        Log.d(TAG, "onNewIntent: ")
        super.onNewIntent(intent)
        intent?.let {
            handleIntent(it)
        }
    }

    private fun handleIntent(intent: Intent) {
        this.intent = intent
        initNavigate()
    }

    private var notificationJob: Job? = null
    fun showNotification(message: String, bottom: Boolean = false) {
        binding.notificationLine.updateLayoutParams<ConstraintLayout.LayoutParams> {
            guidePercent = if (bottom) 0.9f else 0.8f
        }

        binding.notificationText.text = message

        binding.notificationCard.alpha = 0f
        binding.notificationCard.isVisible = true

        binding.notificationCard.clearAnimation()
        notificationJob?.cancel()

        binding.notificationCard.animate()
            .alpha(1f)
            .setDuration(600L)
            .withEndAction {
                notificationJob?.cancel()
                notificationJob = lifecycleScope.launch {
                    delay(1500L)
                    binding.notificationCard.animate()
                        .alpha(0f)
                        .setDuration(600L)
                        .withEndAction {
                            binding.notificationCard.isVisible = false
                        }
                        .start()
                }
            }.start()
    }

    override fun onStart() {
        super.onStart()
        Log.d(TAG, "onStart: ")
        needToast = false
        lastToast?.cancel()

        if (localDatabase.getPasswordType() != null
            && localDatabase.getControlQuestion().first.isNotEmpty()
            && !intent.getBooleanExtra(
                ACTION_RESET,
                false
            ) && !serviceConfig.allowedAll && !intent.getBooleanExtra(
                ACTION_APP_LIST,
                false
            ) && !intent.getBooleanExtra(ACTION_SHOW_PAYWALL, false)
        ) {
            startLockFragment()
            //processEnterLock()
        }

        serviceConfig.needWaitPermission = false
        serviceConfig.allowedAll = false
        serviceConfig.onMainActivityStarted.postValue(Unit)
    }

    private fun startLockFragment() {
        fragmentNavigator.navigate(LockFragment(), true)
    }

    private fun startAppList() {
        fragmentNavigator.navigate(AppListFragment(), true)
    }

    //Функция блокировки начального экрана
    private fun processEnterLock() {
        val lastLockTime = localDatabase.getLastLockTime()

        val needLock = when (localDatabase.getLockFrequency()) {
            LockFrequency.AFTER_EXIT -> true
            LockFrequency.AFTER_LOCK -> !ServiceManager.isServiceRunning(
                this,
                FService::class.java
            ) || serviceConfig.wasLocked

            LockFrequency.SECONDS_30 -> System.currentTimeMillis() - lastLockTime >= 30 * 1000
            LockFrequency.MINUTE_1 -> System.currentTimeMillis() - lastLockTime >= 60 * 1000
            LockFrequency.MINUTES_5 -> System.currentTimeMillis() - lastLockTime >= 5 * 60 * 1000
            LockFrequency.MINUTES_10 -> System.currentTimeMillis() - lastLockTime >= 10 * 60 * 1000
            LockFrequency.MINUTES_15 -> System.currentTimeMillis() - lastLockTime >= 15 * 60 * 1000
        }

        serviceConfig.wasLocked = false

        if (needLock) {
            startLockFragment()
        } else {
            startAppList()
        }
    }

    private fun initNavigate() {
        val passwordType = localDatabase.getPasswordType()
        val controlQuestion = localDatabase.getControlQuestion()

        if (!localDatabase.isInitCompleted()) {
            fragmentNavigator.navigate(InitFragment(), true)
        } else if (passwordType == null) {
            fragmentNavigator.navigate(CreatePasswordFragment(), true)
        } else if (controlQuestion.first.isEmpty()) {
            fragmentNavigator.navigate(CreateQuestionFragment(), true)
        } else if (intent.getBooleanExtra(ACTION_RESET, false)) {
            showNotification(getString(R.string.correct_answer))
            fragmentNavigator.navigate(CreatePasswordFragment(), true)
        } else if (intent.getBooleanExtra(ACTION_SHOW_PAYWALL, false)) {
            subManager.showSubscriptionFragment(fragmentNavigator, afterLockedNTimes = true)
            adsManager.showInterstitial("ad_after_n_lockout_notifications", this, false)
        } else if (intent.getBooleanExtra(
                ACTION_APP_LIST,
                false
            )
        ) {
            if (serviceConfig.permissionScreenMain) {
                fragmentNavigator.navigate(AppListFragment(), true)
            } else {
                fragmentNavigator.navigate(SettingsFragment(), true)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val notNeedLock = serviceConfig.allowedAll || intent.getBooleanExtra(
            ACTION_APP_LIST,
            false
        )
        val wasResumed = System.currentTimeMillis() - lastResumeTime <= 1000L
        if (wasResumed) {
            Log.d(TAG, "onPause: wasResumed")
            return
        }
        if (notNeedLock) {
            Log.d(TAG, "onPause: notNeedLock")
            return
        }
        Log.d(TAG, "onPause: finish")
        finish()
    }

    override fun onStop() {
        super.onStop()
        Log.d(TAG, "onStop: ")
        showPermissionToast()

        CoroutineScope(Dispatchers.Default).launch {
            while (serviceConfig.needWaitPermission) {
                if (serviceConfig.checkPermissionBody(this@MainActivity)) {
                    startActivity(Intent(this@MainActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(ACTION_APP_LIST, true)
                    })
                }
                delay(100L)
            }
        }
    }

    private fun showPermissionToast() {
//        lifecycleScope.launch {
//            while (needToast) {
//                lastToast = Toast.makeText(
//                    this@MainActivity,
//                    toastMessage,
//                    Toast.LENGTH_LONG
//                )
//                lastToast?.show()
//                delay(3500L)
//            }
//        }
    }

    fun showToastHint(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        needToast = true
        toastMessage = message
    }

    fun waitForPermission(body: (Context) -> Boolean) {
        serviceConfig.needWaitPermission = true
        serviceConfig.checkPermissionBody = body

        val intent = Intent(this, PermissionService::class.java)
        intent.action = PermissionService.START_SERVICE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    companion object {
        const val ACTION_LOCK = "ACTION_LOCK"
        const val LOCKED_PACKAGE = "LOCKED_PACKAGE"
        const val ACTION_RESET = "ACTION_RESET"
        const val ACTION_SHOW_PAYWALL = "ACTION_SHOW_PAYWALL"
        const val ACTION_APP_LIST = "ACTION_APP_LIST"
        const val ACTION_FINISH = "ACTION_FINISH"
    }

    override fun onReceived(customerInfo: CustomerInfo) {
        subManager.updateCustomerInfo(customerInfo)
    }
}