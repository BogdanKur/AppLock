package com.phonelocksoft.applock.views

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.animation.Animation
import android.view.animation.Animation.AnimationListener
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.hardware.fingerprint.FingerprintManagerCompat
import androidx.core.os.CancellationSignal
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.LifecycleOwner
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.itsxtt.patternlock.PatternLockView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.AppLockActivity
import com.phonelocksoft.applock.activities.LockActivity
import com.phonelocksoft.applock.adapters.AppListAdapter
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.LayoutLockBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.IntruderDetailsFragment.Companion.isNetworkConnected
import com.phonelocksoft.applock.model.Intruder
import com.phonelocksoft.applock.model.LockType
import com.phonelocksoft.applock.utils.ONE_TIME_ERROR_LONG
import com.phonelocksoft.applock.utils.ONE_TIME_VIBRATION_LONG
import com.phonelocksoft.applock.utils.isFingerprintAvailable
import com.phonelocksoft.applock.utils.setupBackText
import com.phonelocksoft.applock.utils.vibrate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors


class LockView(
    val binding: LayoutLockBinding,
    private val localDatabase: LocalDatabase,
    private val lifecycleScope: CoroutineScope,
    private val packageName: String,
    private val activity: FragmentActivity?,
    private val adsManager: AdsManager,
    private val lifecycleOwner: LifecycleOwner,
    private val onUnlock: () -> Unit,
    private val onPasswordReset: () -> Unit,
    private val onBackPressStateChanged: (Boolean) -> Unit = {},
    private val onShowInterstitial: () -> Unit = {},
    private val onGetProAccess: () -> Unit = {}
) {
    private val TAG = "LockView"

    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService

    private val context = binding.root.context
    private var currentInput = ""
    private var failsCount = 0
    var isShown = false
    private var needStartBackgroundScan = false

    private var cancellationSignal: CancellationSignal? = null
    private var currentIntruderUuid = ""
    private var cameraProvider: ProcessCameraProvider? = null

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

    private fun stopBackgroundScan() {
        Log.d(TAG, "stopBackgroundScan: ")
        needStartBackgroundScan = false
        try {
            cancellationSignal?.cancel()
            cancellationSignal = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setScanFingerText(text: String) {
        Handler(Looper.getMainLooper()).post {
            try {
                binding.scanFingerText?.text = text
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private var fingerprintErrorJob: Job? = null
    private fun markFingerprintError(text: String, permanent: Boolean = false) {
        binding.icFingerprint?.setColorFilter(
            ContextCompat.getColor(
                context,
                R.color.error_graphic_color
            )
        )
        binding.scanFingerText?.setTextColor(
            ContextCompat.getColor(
                context,
                R.color.error_graphic_color
            )
        )

        setScanFingerText(text)

        val shake = AnimationUtils.loadAnimation(context, R.anim.shake)
        binding.icFingerprint?.clearAnimation()
        binding.icFingerprint?.startAnimation(shake)

        fingerprintErrorJob?.cancel()
        if (!permanent) {
            fingerprintErrorJob = lifecycleScope.launch {
                delay(1000L)
                binding.icFingerprint?.setColorFilter(
                    ContextCompat.getColor(
                        context,
                        R.color.primary
                    )
                )
                binding.scanFingerText?.setTextColor(
                    ContextCompat.getColor(
                        context,
                        R.color.scan_finger_color
                    )
                )
                binding.scanFingerText?.text = ""
            }
        }
    }

    @SuppressLint("RestrictedApi")
    fun startBackgroundScan() {
        if (binding.lockedNTimesContainer.isVisible) {
            needStartBackgroundScan = true
            return
        }

        try {
            Log.d(TAG, "startBackgroundScan: ")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && localDatabase.isUseBiometric() && context.isFingerprintAvailable() && isShown && cancellationSignal == null) {
                Log.d(TAG, "startBackgroundScan: SUCCESS")
                cancellationSignal = CancellationSignal()
                FingerprintManagerCompat.from(context).authenticate(
                    null,
                    0,
                    cancellationSignal,
                    object : FingerprintManagerCompat.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: FingerprintManagerCompat.AuthenticationResult) {
                            Log.d(TAG, "onAuthenticationSucceeded: ")
                            super.onAuthenticationSucceeded(result)
                            trackLockTimes()
                            onUnlock()
                        }

                        override fun onAuthenticationFailed() {
                            super.onAuthenticationFailed()
                            Log.d(TAG, "onAuthenticationFailed: ")
                            markFingerprintError(context.getString(R.string.not_recognized))
                        }

                        override fun onAuthenticationError(
                            errMsgId: Int,
                            errString: CharSequence
                        ) {
                            Log.d(TAG, "onAuthenticationError: $errMsgId $errString")
                            if (errMsgId != 5) {
                                markFingerprintError(errString.toString(), permanent = true)
                            }
                            super.onAuthenticationError(errMsgId, errString)
                            cancellationSignal = null
                        }

                        override fun onAuthenticationHelp(
                            helpMsgId: Int,
                            helpString: CharSequence
                        ) {
                            Log.d(TAG, "onAuthenticationHelp: $helpMsgId $helpString")
                            markFingerprintError(helpString.toString())
                            super.onAuthenticationHelp(helpMsgId, helpString)
                        }
                    }, null
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun close() {
        isShown = false
        stopBackgroundScan()
        stopCamera()
        initAds()
    }

    fun init() {
        Log.d(TAG, "init")
        currentIntruderUuid = UUID.randomUUID().toString()
        isShown = true

        initPasswordLayout()
        handleLockedNTimesScreen()

        if (activity != null) {
            startBackgroundScan()
        }

        initFakeError()

        if (binding.bannerContainer.childCount == 0) {
            CoroutineScope(Dispatchers.Main).launch {
                delay(200L)
                initAds()
            }
        }

        val listener = ViewTreeObserver.OnPreDrawListener {
            setupBackText(binding.backText, binding.headerTitle)
            true
        }
        binding.backText.viewTreeObserver.addOnPreDrawListener(listener)

        binding.forgotPasswordText.setOnClickListener {
            initResetLayout()
        }

        try {
            val lockedPackage = packageName
            val drawable =
                context.packageManager.getApplicationIcon(lockedPackage)
            val bitmap = AppListAdapter.drawableToBitmap(drawable)
            binding.appLogo.setImageBitmap(bitmap)
        } catch (e: Exception) {
            e.printStackTrace()
            binding.appLogo.setImageResource(R.drawable.logo)
        }

        binding.icFingerprint?.isVisible =
            localDatabase.isUseBiometric() && context.isFingerprintAvailable()
        binding.scanFingerText?.isVisible =
            localDatabase.isUseBiometric() && context.isFingerprintAvailable()
        binding.promptLayout.isVisible = false

        binding.scanFingerText?.text = ""
        binding.icFingerprint?.setColorFilter(ContextCompat.getColor(context, R.color.primary))
        binding.scanFingerText?.setTextColor(
            ContextCompat.getColor(
                context,
                R.color.scan_finger_color
            )
        )

        binding.icFingerprint?.setOnClickListener {
            TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
            binding.promptLayout.isVisible = true
        }

        binding.closePromptText.setOnClickListener {
            TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
            binding.promptLayout.isVisible = false
        }
    }

    private fun initFakeError() {
        binding.fakeErrorLayout.isVisible =
            (activity == null || activity is AppLockActivity) && localDatabase.getFakeErrorEnabled()

        binding.errorCardBtn.setOnClickListener {
            binding.root.context.sendBroadcast(Intent(LockActivity.ACTION_CLOSE))
        }

        binding.errorCardBtn.setOnLongClickListener {
            TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
            binding.fakeErrorLayout.isVisible = false
            activity?.window?.statusBarColor = ContextCompat.getColor(context, R.color.white)
            true
        }

        if (binding.fakeErrorLayout.isVisible) {
            activity?.window?.statusBarColor =
                ContextCompat.getColor(context, R.color.fake_error_bg)
        }
    }

    fun initAds() {
        adsManager.addInitializeListener {
            adsManager.getBannerAds("main_page_banner")?.let {
                it.parent?.let { parent ->
                    (parent as ViewGroup).removeView(it)
                }

                it.id = View.generateViewId()

                val set = ConstraintSet()
                binding.bannerContainer.removeAllViews()
                binding.bannerContainer.addView(
                    it
                )
                set.clone(binding.bannerContainer)
                set.connect(
                    it.id,
                    ConstraintSet.TOP,
                    binding.bannerContainer.id,
                    ConstraintSet.TOP,
                    0
                )
                set.connect(
                    it.id,
                    ConstraintSet.START,
                    binding.bannerContainer.id,
                    ConstraintSet.START,
                    0
                )
                set.connect(
                    it.id,
                    ConstraintSet.END,
                    binding.bannerContainer.id,
                    ConstraintSet.END,
                    0
                )
                set.applyTo(binding.bannerContainer)
            }
        }
    }

    private fun onFail() {
        failsCount++
        if (failsCount == 3) {
            activity?.window?.statusBarColor =
                ContextCompat.getColor(context, R.color.forgot_password_dim)
            TransitionManager.beginDelayedTransition(binding.root, AutoTransition())

            binding.alertLayout.isVisible = true
            binding.cancelTextAlert.setOnClickListener {
                binding.alertLayout.isVisible = false
                activity?.window?.statusBarColor = ContextCompat.getColor(context, R.color.white)
            }
            binding.yesTextAlert.setOnClickListener {
                binding.alertLayout.isVisible = false
                initResetLayout()
            }
        }

        if (localDatabase.getIntruderSelfieEnabled() && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            if (failsCount == localDatabase.getIntruderErrorsCount()) {
                startCamera()
            } else if (failsCount > localDatabase.getIntruderErrorsCount()) {
                takePhoto()
            }
        }
    }

    fun initPasswordLayout() {
        activity?.window?.statusBarColor = ContextCompat.getColor(context, R.color.white)
        if (binding.forgotPasswordLayout.isVisible) {
            binding.forgotPasswordLayout.startAnimation(
                AnimationUtils.loadAnimation(
                    context,
                    R.anim.exit_to_right
                ).apply {
                    setAnimationListener(object : AnimationListener {
                        override fun onAnimationStart(animation: Animation?) {}
                        override fun onAnimationEnd(animation: Animation?) {
                            binding.forgotPasswordLayout.isVisible = false
                        }

                        override fun onAnimationRepeat(animation: Animation?) {}
                    })
                }
            )
        }
        binding.passwordLayout.isVisible = true

        if (localDatabase.getPasswordType() == LockType.KEY) {
            initGraphicKeyLayout()
        } else {
            initPinLayout()
        }

        onBackPressStateChanged(false)
    }

    fun canGoBack() = binding.forgotPasswordLayout.isVisible

    private fun initResetLayout() {
        activity?.window?.statusBarColor = ContextCompat.getColor(context, R.color.app_screen_bg)
        binding.passwordLayout.isVisible = false
        binding.forgotPasswordLayout.isVisible = true

        binding.forgotPasswordLayout.startAnimation(
            AnimationUtils.loadAnimation(
                context,
                R.anim.enter_from_right
            )
        )

        binding.forgotBackBtn.setOnClickListener {
            initPasswordLayout()
        }

        val controlQuestion = localDatabase.getControlQuestion()
        binding.questionTitle.text = controlQuestion.first
        binding.questionText.setText("")

        binding.questionErrorCard.isVisible = false

        binding.questionText.addTextChangedListener {
            updateError()
            updateContinueBtn()
            updateCount()
        }

        binding.continueBtn.setOnClickListener {
            if (binding.questionText.text!!.toString().lowercase()
                    .trim() == controlQuestion.second.lowercase().trim()
            ) {
                onPasswordReset()
            } else {
                showError()
            }
        }

        updateCount()

        onBackPressStateChanged(true)
    }

    private fun updateError() {
        if (binding.questionText.text!!.toString().length > 20) {
            binding.questionText.setText(binding.questionText.text!!.toString().substring(0, 20))
            binding.questionText.setSelection(20)
        }
    }

    private var notificationJob: Job? = null
    private fun showError() {
        Log.d(TAG, "showError: ")
        if (localDatabase.getPasswordErrorVibration()) {
            context.vibrate(ONE_TIME_ERROR_LONG)
        }

        binding.questionErrorCard.isVisible = true
        binding.questionErrorCard.alpha = 0f

        binding.questionErrorCard.clearAnimation()
        notificationJob?.cancel()

        binding.questionErrorCard.animate()
            .alpha(1f)
            .setDuration(600L)
            .withEndAction {
                notificationJob?.cancel()
                notificationJob = lifecycleScope.launch {
                    delay(1000L)
                    binding.questionErrorCard.animate()
                        .alpha(0f)
                        .setDuration(600L)
                        .withEndAction {
                            binding.questionErrorCard.isVisible = false
                        }
                        .start()
                }
            }.start()

        binding.questionText.setTextColor(
            ContextCompat.getColor(
                context,
                R.color.count_text_error
            )
        )
        lifecycleScope.launch {
            delay(1000L)
            binding.questionText.setTextColor(
                ContextCompat.getColor(
                    context,
                    R.color.black
                )
            )
        }
    }

    private fun updateContinueBtn() {
        binding.continueBtn.isEnabled = binding.questionText.text!!.toString().isNotEmpty()
    }

    private fun updateCount() {
        val count = binding.questionText.text!!.toString().length
        binding.charCountText.text = "($count/20)"
        binding.charCountText.setTextColor(
            ContextCompat.getColor(
                context,
                if (count == 20) R.color.count_text_error else R.color.question_underline
            )
        )
    }

    private fun showGraphicError(message: String) {
        //binding.passwordErrorCard.isVisible = true
        binding.passwordErrorText.text = message

        if (localDatabase.getPasswordErrorVibration()) {
            context.vibrate(ONE_TIME_ERROR_LONG)
        }

        lifecycleScope.launch {
            delay(1000L)
            binding.passwordErrorCard.isVisible = false
        }
    }

    private fun initGraphicKeyLayout() {
        binding.pinCodeLayout.isVisible = false
        binding.graphicKeyLayout.isVisible = true
        binding.dotsLayout.isVisible = false

        if (localDatabase.getInvisibleLinesEnabled()) {
            binding.patternLockView.enableSecureMode()
        } else {
            binding.patternLockView.disableSecureMode()
        }

        binding.patternLockView.setOnPatternListener(object : PatternLockView.OnPatternListener {
            override fun onComplete(ids: ArrayList<Int>): Boolean {
                Log.d(TAG, "onComplete: ${ids.joinToString(" ")}")
                if (ids.size <= 3 || ids != localDatabase.getGraphicKey()) {
                    showGraphicError(context.getString(R.string.wrong_password))
                    onFail()
                    return false
                }
                trackLockTimes()
                onUnlock()
                return true
            }

            override fun onProgress(ids: java.util.ArrayList<Int>) {
                super.onProgress(ids)
                if (localDatabase.getPasswordVibration()) {
                    context.vibrate(ONE_TIME_VIBRATION_LONG)
                }
            }
        })

        binding.passwordErrorCard.isVisible = false
    }

    private fun handlePinUpdate(char: String) {
        if (localDatabase.getPasswordVibration()) {
            context.vibrate(ONE_TIME_VIBRATION_LONG)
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
            trackLockTimes()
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
        TransitionManager.beginDelayedTransition(binding.dotsLayout, AutoTransition().apply {
            duration = 150L
            interpolator = DecelerateInterpolator()
        })
        dots.withIndex().forEach {
            it.value.isVisible = it.index < currentInput.length
        }
    }

    private fun showPinError(message: String) {
        //binding.passwordErrorCard.isVisible = true
        binding.passwordErrorText.text = message
        binding.dotsLayout.isVisible = true

        if (localDatabase.getPasswordErrorVibration()) {
            context.vibrate(ONE_TIME_ERROR_LONG)
        }

        val shake = AnimationUtils.loadAnimation(context, R.anim.shake)
        showErrorDots()
        updatePinChars()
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
        binding.dotsLayout.isVisible = true

        binding.passwordErrorCard.isVisible = false
        updateDots()
        updatePinChars()

        binding.btn0.setOnClickListener {
            handlePinUpdate(binding.text0.text.toString())
        }
        binding.btn1.setOnClickListener {
            handlePinUpdate(binding.text1.text.toString())
        }
        binding.btn2.setOnClickListener {
            handlePinUpdate(binding.text2.text.toString())
        }
        binding.btn3.setOnClickListener {
            handlePinUpdate(binding.text3.text.toString())
        }
        binding.btn4.setOnClickListener {
            handlePinUpdate(binding.text4.text.toString())
        }
        binding.btn5.setOnClickListener {
            handlePinUpdate(binding.text5.text.toString())
        }
        binding.btn6.setOnClickListener {
            handlePinUpdate(binding.text6.text.toString())
        }
        binding.btn7.setOnClickListener {
            handlePinUpdate(binding.text7.text.toString())
        }
        binding.btn8.setOnClickListener {
            handlePinUpdate(binding.text8.text.toString())
        }
        binding.btn9.setOnClickListener {
            handlePinUpdate(binding.text9.text.toString())
        }
        binding.backImage.setOnClickListener {
            handlePinUpdate("")
        }
    }

    private fun updatePinChars() {
        if (localDatabase.getRandomKeyboardEnabled()) {
            val chars = mutableListOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9")
            chars.shuffle()
            binding.text0.text = chars[0]
            binding.text1.text = chars[1]
            binding.text2.text = chars[2]
            binding.text3.text = chars[3]
            binding.text4.text = chars[4]
            binding.text5.text = chars[5]
            binding.text6.text = chars[6]
            binding.text7.text = chars[7]
            binding.text8.text = chars[8]
            binding.text9.text = chars[9]
        } else {
            binding.text0.text = "0"
            binding.text1.text = "1"
            binding.text2.text = "2"
            binding.text3.text = "3"
            binding.text4.text = "4"
            binding.text5.text = "5"
            binding.text6.text = "6"
            binding.text7.text = "7"
            binding.text8.text = "8"
            binding.text9.text = "9"
        }
    }

    private fun startCamera() {
        cameraExecutor = Executors.newSingleThreadExecutor()

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            imageCapture = ImageCapture.Builder()
                .build()
            try {
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    lifecycleOwner, cameraSelector, imageCapture
                )
                takePhoto()
            } catch (exc: Exception) {
                Log.e(TAG, "Use case binding failed", exc)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun stopCamera() {
        cameraProvider?.unbindAll()
        cameraProvider = null
    }

    private fun takePhoto() {
        try {
            // Get a stable reference of the modifiable image capture use case
            val imageCapture = imageCapture ?: return

            val file = File(context.filesDir, "photo_${currentIntruderUuid}.jpeg")
            val stream = FileOutputStream(file)

            val outputOptions = ImageCapture.OutputFileOptions
                .Builder(stream)
                .build()

            imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onError(exc: ImageCaptureException) {
                        Log.e(TAG, "Photo capture failed: ${exc.message}", exc)
                    }

                    override fun
                            onImageSaved(output: ImageCapture.OutputFileResults) {
                        Log.d(TAG, "onImageSaved: ")
                        saveIntruder(file)
                    }
                }
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun saveIntruder(imageFile: File) {
        Log.d(TAG, "saveIntruder: ${imageFile.absolutePath}")

        val pm = context.packageManager
        val ai: ApplicationInfo? = try {
            pm.getApplicationInfo(packageName, 0)
        } catch (e: NameNotFoundException) {
            null
        }
        val applicationName =
            (if (ai != null) pm.getApplicationLabel(ai) else context.getString(R.string.app_name)) as String

        val bitmap = try {
            val drawable =
                context.packageManager.getApplicationIcon(packageName)
            AppListAdapter.drawableToBitmap(drawable)
        } catch (e: Exception) {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo)
        }

        val bitmapFile = File(context.filesDir, "appIcon_${currentIntruderUuid}.png")
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, FileOutputStream(bitmapFile))

        val intruder = Intruder(
            uuid = currentIntruderUuid,
            image = imageFile.absolutePath,
            appIcon = bitmapFile.absolutePath,
            appName = applicationName,
            timestamp = System.currentTimeMillis(),
            count = failsCount,
            unlocked = false
        )

        localDatabase.setIntruders(
            localDatabase.getIntruders()
                .filter { it.uuid != currentIntruderUuid } + listOf(intruder))
        localDatabase.setIntruderDialogEnabled(true)
        localDatabase.setIntruderGalleryEnabled(true)
    }

    private fun trackLockTimes() {
        if (packageName != "com.phonelocksoft.applock") {
            localDatabase.increaseLockTimes()
        }
    }

    private fun handleLockedNTimesScreen() {
        val lockPeriod = Firebase.remoteConfig.getLong("count_for_ad_after_n_lockout_notifications")
        if (packageName != "com.phonelocksoft.applock"
            && Firebase.remoteConfig.getBoolean("n_lockout_notifications_show")
            && localDatabase.getLockedTimesLastCount() + 1 >= lockPeriod
            && !adsManager.subManager.hasProAccess()
            && binding.root.context.isNetworkConnected()
        ) {
            binding.lockedNTimesLayout.title.text = binding.root.context.getString(
                R.string.locked_n_times,
                localDatabase.getLockedTimesCount()
            )

            binding.lockedNTimesContainer.isVisible = true
            binding.lockedNTimesLayout.card.translationY = 500f
            binding.lockedNTimesLayout.card.animate()
                .translationY(0f)
                .setDuration(500L)
                .start()
            adsManager.loadLockedNTimes()

            binding.lockedNTimesLayout.continueWithAdsBtn.setOnClickListener {
                localDatabase.dropLockTimes()
                TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
                binding.lockedNTimesContainer.isVisible = false

                if (needStartBackgroundScan) {
                    startBackgroundScan()
                }

                if (adsManager.hasInterstitial("ad_after_n_lockout_notifications")) {
                    onShowInterstitial()
                }
            }
            binding.lockedNTimesLayout.goToProBtn.setOnClickListener {
                localDatabase.dropLockTimes()
                TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
                binding.lockedNTimesContainer.isVisible = false

                if (needStartBackgroundScan) {
                    startBackgroundScan()
                }

                onGetProAccess()
            }
        } else {
            binding.lockedNTimesContainer.isVisible = false
        }
    }
}