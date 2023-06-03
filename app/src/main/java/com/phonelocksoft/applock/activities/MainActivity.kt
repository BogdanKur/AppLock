package com.phonelocksoft.applock.activities

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.*
import androidx.lifecycle.lifecycleScope
import androidx.navigation.findNavController
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.NavGraphDirections
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityMainBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.ChooseLanguageFragment
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val TAG = "MainActivity"
    private lateinit var binding: ActivityMainBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    private val model: MainViewModel by viewModels()

    private var needToast = false
    private var toastMessage: String = ""
    private var lastToast: Toast? = null

    private var needWaitPermission = false
    private var checkPermissionBody: (Context) -> Boolean = { false }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        model.lockedPackage = packageName
        ChooseLanguageFragment.setLocale(this, localDatabase.getLanguage())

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

        val navController = findNavController(R.id.nav_host_fragment)
        onBackPressedDispatcher.addCallback(this) {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            } else {
                finish()
            }
        }

        if (localDatabase.getPasswordType() != null && localDatabase.getControlQuestion().first.isNotEmpty()) {
            navController.popBackStack()
            navController.navigate(R.id.lock_fragment)
        }

        model.loadApps(this)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        serviceManager.startServiceIfNeeded()
    }

    @SuppressLint("MissingSuperCall")
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        intent?.let {
            handleIntent(it)
        }
    }

    private fun handleIntent(intent: Intent) {
        this.intent = intent
        val navController = findNavController(R.id.nav_host_fragment)
        if (intent.getBooleanExtra(ACTION_RESET, false)) {
            showNotification(getString(R.string.correct_answer))
            navController.popBackStack()
            navController.navigate(NavGraphDirections.startCreatePasswordFragment())
        }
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
        needToast = false
        needWaitPermission = false
        lastToast?.cancel()

        if (localDatabase.getPasswordType() != null
            && localDatabase.getControlQuestion().first.isNotEmpty()
            && !intent.getBooleanExtra(
                ACTION_RESET,
                false
            ) && !serviceConfig.allowedAll
        ) {
            val navController = findNavController(R.id.nav_host_fragment)
            navController.navigate(NavGraphDirections.startLockFragmentClear())
        }

        serviceConfig.allowedAll = false
        serviceConfig.onMainActivityStarted.postValue(Unit)
    }

    override fun onPause() {
        super.onPause()
        Log.d(TAG, "onPause: ")
        if (!serviceConfig.allowedAll) {
            finish()
        }
    }

    override fun onStop() {
        super.onStop()
        Log.d(TAG, "onStop: ")
        showPermissionToast()

        lifecycleScope.launch {
            while (needWaitPermission) {
                if (checkPermissionBody(this@MainActivity)) {
                    startActivity(Intent(this@MainActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                    })
                    break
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
        needToast = true
        toastMessage = message
    }

    fun waitForPermission(body: (Context) -> Boolean) {
        needWaitPermission = true
        checkPermissionBody = body
    }

    companion object {
        const val ACTION_LOCK = "ACTION_LOCK"
        const val LOCKED_PACKAGE = "LOCKED_PACKAGE"
        const val ACTION_RESET = "ACTION_RESET"
    }
}