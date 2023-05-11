package com.phonelocksoft.applock.views

import android.content.Context
import android.os.Vibrator
import android.util.Log
import android.view.animation.AnimationUtils
import android.widget.ImageView
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.itsxtt.patternlock.PatternLockView
import com.phonelocksoft.applock.MainActivity
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.LayoutLockBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.LockType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

class LockView(
    private val binding: LayoutLockBinding,
    private val localDatabase: LocalDatabase,
    private val lifecycleScope: CoroutineScope,
    private val activity: MainActivity,
    private val onUnlock: () -> Unit,
    private val onPasswordReset: () -> Unit
) {
    private val TAG = "LockView"

    private val context = binding.root.context
    private val lockType = localDatabase.getPasswordType()!!
    private var currentInput = ""
    private var failsCount = 0

    private lateinit var executor: Executor
    private lateinit var biometricPrompt: BiometricPrompt
    private lateinit var promptInfo: BiometricPrompt.PromptInfo

    private val dots: List<ImageView> = listOf(
        binding.circle1,
        binding.circle2,
        binding.circle3,
        binding.circle4,
        binding.circle5,
        binding.circle6,
        binding.circle7,
        binding.circle8,
    )

    fun init() {
        initPasswordLayout()
        binding.forgotPasswordText.setOnClickListener {
            initResetLayout()
        }

        binding.scanFingerText.isVisible = localDatabase.isUseBiometric()
        binding.icFingerprint.isVisible = localDatabase.isUseBiometric()

        binding.icFingerprint.setOnClickListener {
            executor = ContextCompat.getMainExecutor(context)
            biometricPrompt = BiometricPrompt(activity, executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence
                    ) {
                        super.onAuthenticationError(errorCode, errString)
                        Log.d(TAG, "onAuthenticationError: ")
                    }

                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult
                    ) {
                        super.onAuthenticationSucceeded(result)
                        Log.d(TAG, "onAuthenticationSucceeded: ")
                        onUnlock()
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        Log.d(TAG, "onAuthenticationFailed: ")
                    }
                })

            promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Вход в Топливо ПЛЮС с помощью Touch-ID")
                .setNegativeButtonText("Использовать пароль аккаунта")
                .build()
            biometricPrompt.authenticate(promptInfo)
        }
    }

    private fun onFail() {
        failsCount++
        if (failsCount == 3) {
            binding.alertLayout.isVisible = true
            binding.cancelTextAlert.setOnClickListener {
                binding.alertLayout.isVisible = false
            }
            binding.yesTextAlert.setOnClickListener {
                binding.alertLayout.isVisible = false
                initResetLayout()
            }
        }
    }

    private fun initPasswordLayout() {
        binding.forgotPasswordLayout.isVisible = false
        binding.passwordLayout.isVisible = true

        if (localDatabase.getPasswordType() == LockType.KEY) {
            initGraphicKeyLayout()
        } else {
            initPinLayout()
        }
    }

    private fun initResetLayout() {
        binding.passwordLayout.isVisible = false
        binding.forgotPasswordLayout.isVisible = true

        binding.forgotBackBtn.setOnClickListener {
            initPasswordLayout()
        }
    }

    private fun showGraphicError(message: String) {
        binding.passwordErrorCard.isVisible = true
        binding.passwordErrorText.text = message

        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        v.vibrate(500L)

        lifecycleScope.launch {
            delay(1000L)
            binding.passwordErrorCard.isVisible = false
        }
    }

    private fun initGraphicKeyLayout() {
        binding.pinCodeLayout.isVisible = false
        binding.graphicKeyLayout.isVisible = true
        binding.dotsLayout.isVisible = false

        binding.patternLockView.setOnPatternListener(object : PatternLockView.OnPatternListener {
            override fun onComplete(ids: ArrayList<Int>): Boolean {
                Log.d(TAG, "onComplete: ${ids.joinToString(" ")}")
                if (ids.size <= 3 || ids != localDatabase.getGraphicKey()) {
                    showGraphicError(context.getString(R.string.wrong_password))
                    onFail()
                    return false
                }
                onUnlock()
                return true
            }
        })

        binding.passwordErrorCard.isVisible = false
    }

    private fun handlePinUpdate(char: String) {
        if (currentInput.isNotEmpty()) {
            return
        }

        if (char.isEmpty()) {
            if (currentInput.isNotEmpty()) {
                currentInput = currentInput.substring(0, currentInput.length - 1)
            }
        }

        if (currentInput.length == 8) {
            return
        }
        currentInput += char

        updateDots()
        if (currentInput == localDatabase.getPinCode()) {
            onUnlock()
        } else if (currentInput.length == 8) {
            showPinError(context.getString(R.string.wrong_password))
            onFail()
        }
    }

    private fun showRegularDots() {
        dots.forEach {
            it.setColorFilter(ContextCompat.getColor(context, R.color.primary))
        }
    }

    private fun showErrorDots() {
        dots.forEach {
            it.setColorFilter(ContextCompat.getColor(context, R.color.error_graphic_color))
        }
    }

    private fun updateDots() {
        dots.withIndex().forEach {
            it.value.isVisible = it.index < currentInput.length
        }
    }

    private fun showPinError(message: String) {
        binding.passwordErrorCard.isVisible = true
        binding.passwordErrorText.text = message
        binding.dotsLayout.isVisible = true

        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        v.vibrate(500L)

        val shake = AnimationUtils.loadAnimation(context, R.anim.shake)
        showErrorDots()
        dots.forEach {
            it.startAnimation(shake)
        }
        lifecycleScope.launch {
            delay(1000L)
            binding.passwordErrorCard.isVisible = false
            currentInput = ""

            updateDots()
            showRegularDots()
        }
    }

    private fun initPinLayout() {
        currentInput = ""

        binding.pinCodeLayout.isVisible = true
        binding.graphicKeyLayout.isVisible = false

        binding.passwordErrorCard.isVisible = false
        updateDots()

        binding.btn0.setOnClickListener {
            handlePinUpdate("0")
        }
        binding.btn1.setOnClickListener {
            handlePinUpdate("1")
        }
        binding.btn2.setOnClickListener {
            handlePinUpdate("2")
        }
        binding.btn3.setOnClickListener {
            handlePinUpdate("3")
        }
        binding.btn4.setOnClickListener {
            handlePinUpdate("4")
        }
        binding.btn5.setOnClickListener {
            handlePinUpdate("5")
        }
        binding.btn6.setOnClickListener {
            handlePinUpdate("6")
        }
        binding.btn7.setOnClickListener {
            handlePinUpdate("7")
        }
        binding.btn8.setOnClickListener {
            handlePinUpdate("8")
        }
        binding.btn9.setOnClickListener {
            handlePinUpdate("9")
        }
        binding.backImage.setOnClickListener {
            handlePinUpdate("")
        }
    }
}