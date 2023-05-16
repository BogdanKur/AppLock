package com.phonelocksoft.applock

import android.content.Intent
import android.os.Bundle
import androidx.activity.addCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.findNavController
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.phonelocksoft.applock.databinding.ActivityMainBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.services.ServiceManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navController = findNavController(R.id.nav_host_fragment)
        onBackPressedDispatcher.addCallback(this) {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            } else {
                val intent = Intent("android.intent.action.MAIN")
                intent.addCategory("android.intent.category.HOME")
                startActivity(intent)
                finish()
            }
        }

        if (localDatabase.getPasswordType() != null && localDatabase.getControlQuestion().first.isNotEmpty()) {
            navController.popBackStack()
            navController.navigate(R.id.lock_fragment)
        }

        serviceManager.startServiceIfNeeded()

        model.loadApps(this)
    }

    private var notificationJob: Job? = null
    fun showNotification(message: String) {
        binding.notificationText.text = message

        binding.notificationCard.translationY = 200f
        binding.notificationCard.alpha = 0f
        binding.notificationCard.isVisible = true

        binding.notificationCard.clearAnimation()
        notificationJob?.cancel()

        binding.notificationCard.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(300L)
            .withEndAction {
                notificationJob?.cancel()
                notificationJob = lifecycleScope.launch {
                    delay(1500L)
                    TransitionManager.beginDelayedTransition(
                        binding.notificationCard,
                        AutoTransition()
                    )
                    binding.notificationCard.isVisible = false
                }
            }.start()
    }

    companion object {
        const val ACTION_LOCK = "ACTION_LOCK"
    }
}