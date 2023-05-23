package com.phonelocksoft.applock.activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.phonelocksoft.applock.databinding.ActivityLockBinding
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LockActivity : AppCompatActivity() {
    private val TAG = "LockActivity"
    private lateinit var binding: ActivityLockBinding

    @Inject
    lateinit var serviceConfig: ServiceConfig

    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            moveTaskToBack(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: ")
        binding = ActivityLockBinding.inflate(layoutInflater)
        setContentView(binding.root)

        registerReceiver(broadcastReceiver, IntentFilter(ACTION_CLOSE))
        CoroutineScope(Dispatchers.Default).launch {
            while (true) {
                if (!serviceConfig.needLockActivity) {
                    Log.d(TAG, "onCreate: STOP")
                    moveTaskToBack(true)
                    break
                }
                delay(50L)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(broadcastReceiver)
    }

    companion object {
        const val ACTION_CLOSE = "ACTION_CLOSE"
    }
}