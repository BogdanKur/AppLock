package com.phonelocksoft.applock.activities

import android.annotation.SuppressLint
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.util.Log
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.navigation.findNavController
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityAppLockBinding
import com.phonelocksoft.applock.databinding.ActivityLockBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AppLockActivity : AppCompatActivity() {
    private val TAG = "AppLockActivity"
    private lateinit var binding: ActivityAppLockBinding

    private val model: MainViewModel by viewModels()
    var backQuestionCallback: () -> Unit = {}
    var needBack: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: ")
        updateImage(intent)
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
                    try {
                        val intent = Intent("android.intent.action.MAIN")
                        intent.addCategory("android.intent.category.HOME")
                        startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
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