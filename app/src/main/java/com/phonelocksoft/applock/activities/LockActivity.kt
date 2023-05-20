package com.phonelocksoft.applock.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.findNavController
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityLockBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LockActivity : AppCompatActivity() {
    private val TAG = "LockActivity"
    private lateinit var binding: ActivityLockBinding

    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: ")
        updateImage(intent)
        binding = ActivityLockBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navController = findNavController(R.id.nav_host_fragment)
        onBackPressedDispatcher.addCallback(this) {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            } else {
                val intent = Intent("android.intent.action.MAIN")
                intent.addCategory("android.intent.category.HOME")
                startActivity(intent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        updateImage(intent)
        Log.d(TAG, "onNewIntent: ")
    }

    override fun onStart() {
        super.onStart()
        Log.d(TAG, "onStart: ")
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume: ")
    }

    private fun updateImage(intent: Intent) {
        model.lockedPackage = intent.getStringExtra(MainActivity.LOCKED_PACKAGE)!!
    }
}