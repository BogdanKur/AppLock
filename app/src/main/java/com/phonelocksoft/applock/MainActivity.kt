package com.phonelocksoft.applock

import android.os.Bundle
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.navigation.findNavController
import com.phonelocksoft.applock.databinding.ActivityMainBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navController = findNavController(R.id.nav_host_fragment)
        onBackPressedDispatcher.addCallback(this) {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            } else {
                moveTaskToBack(true)
            }
        }
    }

    fun showNotification(message: String) {
        binding.notificationText.text = message

        binding.notificationCard.translationY = 500f
        binding.notificationCard.alpha = 0f
        binding.notificationCard.isVisible = true

        binding.notificationCard.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(200L)
            .withEndAction {
                lifecycleScope.launch {
                    delay(2000L)
                    binding.notificationCard.isVisible = false
                }
            }.start()
    }
}