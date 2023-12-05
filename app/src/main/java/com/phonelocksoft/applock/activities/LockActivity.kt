package com.phonelocksoft.applock.activities

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.ActivityLockBinding
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LockActivity : AppCompatActivity() {
    private val TAG = "LockActivity"
    private lateinit var binding: ActivityLockBinding

    @Inject
    lateinit var serviceConfig: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            performBack()
        }
    }

    private val showInterstitialReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            adsManager.showInterstitial(
                "ad_after_n_lockout_notifications",
                this@LockActivity,
                false,
                lockAfter = true
            )
            finish()
        }
    }

    private var currentViewId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: ")
        binding = ActivityLockBinding.inflate(layoutInflater)
        setContentView(binding.root)

        onBackPressedDispatcher.addCallback(this) {
            Log.d(TAG, "onCreate: BACK")
            performBack()
        }

        serviceConfig.isLockViewShown.observe(this) {
            if (!it) {
                finish()
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(broadcastReceiver, IntentFilter(ACTION_CLOSE), Context.RECEIVER_EXPORTED)
            registerReceiver(showInterstitialReceiver, IntentFilter(ACTION_SHOW_INTERSTITIAL), Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(broadcastReceiver, IntentFilter(ACTION_CLOSE))
            registerReceiver(showInterstitialReceiver, IntentFilter(ACTION_SHOW_INTERSTITIAL))
        }

        currentViewId = intent.getIntExtra(LOCK_VIEW_ID, 0)
        sendBroadcast(Intent(LOCK_ACTIVITY_CREATED))
    }

    @SuppressLint("MissingSuperCall")
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        currentViewId = intent.getIntExtra(LOCK_VIEW_ID, 0)
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(broadcastReceiver)

        sendBroadcast(Intent(ACTION_CLOSE_VIEW).apply {
            putExtra(LOCK_VIEW_ID, currentViewId)
        })
    }

    private fun performBack() {
        Log.d(TAG, "performBack: ")
        val intent = Intent("android.intent.action.MAIN")
        intent.addCategory("android.intent.category.HOME")
        startActivity(intent)
        finish()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        Log.d(TAG, "onKeyDown: $keyCode")
        return super.onKeyDown(keyCode, event)
    }

    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        Log.d(TAG, "dispatchKeyEvent: $event")
        return super.dispatchKeyEvent(event)
    }

    companion object {
        const val ACTION_CLOSE_VIEW = "ACTION_CLOSE_VIEW"
        const val ACTION_CLOSE = "ACTION_CLOSE"
        const val LOCK_VIEW_ID = "LOCK_VIEW_ID"
        const val LOCK_ACTIVITY_CREATED = "LOCK_ACTIVITY_CREATED"
        const val ACTION_SHOW_INTERSTITIAL = "ACTION_SHOW_INTERSTITIAL"
    }
}