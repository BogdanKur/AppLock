package com.phonelocksoft.applock.activities

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.navigation.findNavController
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityAppLockBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AppLockActivity : AppCompatActivity() {
    private val TAG = "AppLockActivity"
    private lateinit var binding: ActivityAppLockBinding

    private val model: MainViewModel by viewModels()
    var backQuestionCallback: () -> Unit = {}
    var needBack: Boolean = false

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            performBack()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: ")
        updateImage(intent)

        WindowCompat.setDecorFitsSystemWindows(
            window,
            false
        )

        binding = ActivityAppLockBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Log.d(TAG, "onCreate: Add back callback")
        val navController = findNavController(R.id.nav_host_fragment)
        onBackPressedDispatcher.addCallback(this) {
            Log.d(TAG, "onCreate: BACK")
            if (needBack) {
                backQuestionCallback()
            } else {
                if (navController.previousBackStackEntry != null) {
                    navController.popBackStack()
                } else {
                    performBack()
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                closeReceiver,
                IntentFilter(LockActivity.ACTION_CLOSE),
                Context.RECEIVER_EXPORTED
            )
        } else {
            registerReceiver(closeReceiver, IntentFilter(LockActivity.ACTION_CLOSE))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(closeReceiver)
    }

    private fun performBack() {
        try {
            val intent = Intent("android.intent.action.MAIN")
            intent.addCategory("android.intent.category.HOME")
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @SuppressLint("MissingSuperCall")
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        updateImage(intent)
        Log.d(TAG, "onNewIntent: ")
    }

    private fun updateImage(intent: Intent) {
        try {
            model.lockedPackage = intent.getStringExtra(MainActivity.LOCKED_PACKAGE)!!
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}