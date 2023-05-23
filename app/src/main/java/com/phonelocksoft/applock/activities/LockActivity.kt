package com.phonelocksoft.applock.activities

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.phonelocksoft.applock.databinding.ActivityLockBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LockActivity : AppCompatActivity() {
    private val TAG = "LockActivity"
    private lateinit var binding: ActivityLockBinding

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
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(broadcastReceiver)
    }

    companion object {
        const val ACTION_CLOSE = "ACTION_CLOSE"
    }
}