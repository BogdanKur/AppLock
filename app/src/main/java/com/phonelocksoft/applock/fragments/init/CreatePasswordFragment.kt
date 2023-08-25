package com.phonelocksoft.applock.fragments.init

import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.text.color
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.itsxtt.patternlock.PatternLockView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentCreatePasswordBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.ActivatedFragment
import com.phonelocksoft.applock.fragments.main.AppListFragment
import com.phonelocksoft.applock.model.LockType
import com.phonelocksoft.applock.utils.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject


@AndroidEntryPoint
class CreatePasswordFragment : Fragment() {
    private val TAG = "CreatePasswordFragment"
    private lateinit var binding: FragmentCreatePasswordBinding

    var currentInput: String = ""
    var prevInput: String = ""
    var prevKey: List<Int>? = null

    lateinit var dots: List<ConstraintLayout>
    lateinit var dotsCircle: List<ImageView>
    lateinit var dotsText: List<TextView>

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var adsManager: AdsManager

    data class Args(var changeTo: String = "")
    private val args = Args()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentCreatePasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        arguments?.let {
            args.changeTo = it.getString("changeTo")!!
        }
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.white)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        when (args.changeTo) {
            "" -> {
                initGraphicKeyLayout()
            }
            LockType.KEY.value -> {
                initGraphicKeyLayout()
            }
            LockType.PIN.value -> {
                initPinLayout()
            }
        }

        binding.backBtn.isVisible = args.changeTo.isNotEmpty()
        binding.backBtn.setOnClickListener {
            findFragmentNavigator().popBackStack()
        }
    }

    private fun initGraphicKeyLayout() {
        prevKey = null
        binding.pinCodeLayout.isVisible = false
        binding.graphicKeyLayout.isVisible = true

        binding.graphicKeyTitle.text = try {
            SpannableStringBuilder()
                .append(getString(R.string.set)).append("\n")
                .color(ContextCompat.getColor(requireContext(), R.color.primary)) {
                    append(getString(R.string.graphic_key))
                }
        } catch (e: Exception) {
            getString(R.string.set) + "\n" + getString(R.string.graphic_key)
        }

        val subtitle = getString(R.string.connect_4_points).split("4")
        binding.graphicKeySubtitle.text = try {
            SpannableStringBuilder()
                .append(subtitle[0].trim())
                .color(ContextCompat.getColor(requireContext(), R.color.primary)) {
                    append(" 4 ")
                }.append(subtitle[1].trim())
        } catch (e: Exception) {
            subtitle[0].trim() + " 4 " + subtitle[1].trim()
        }

        binding.continueGraphicKeyBtn.isEnabled = false

        binding.patternLockView.unFreeze()
        binding.patternLockView.setOnPatternListener(object :
            PatternLockView.OnPatternListener {
            override fun onComplete(ids: ArrayList<Int>): Boolean {
                Log.d(TAG, "onComplete: ${ids.joinToString(" ")}")
                if (ids.size <= 3) {
                    showGraphicError(getString(R.string.connect_at_least_4_points))
                    return false
                }
                if (prevKey == null) {
                    prevKey = ids
                    binding.graphicKeySubtitle.text = getString(R.string.confirm_graphic_key)
                    binding.resetGraphicKeyText.isVisible = true
                    binding.changeToPinText.isVisible = false
                    (requireActivity() as MainActivity).showNotification(getString(R.string.confirm_graphic_key_notification))
                    Firebase.analytics.logEvent("ekran_podtverzhdeniya_graf_klyucha", null)
                    Log.d("Analytics", "Log event: ekran_podtverzhdeniya_graf_klyucha")
                    return true
                } else {
                    if (prevKey == ids) {
                        binding.continueGraphicKeyBtn.isEnabled = true
                        binding.patternLockView.freeze()
                        binding.graphicKeySubtitle.text = getString(R.string.password_confirmed)
                        (requireActivity() as MainActivity).showNotification(getString(R.string.password_confirmed))
                        return true
                    } else {
                        showGraphicError(getString(R.string.figure_not_match))
                        return false
                    }
                }
            }

            override fun onProgress(ids: java.util.ArrayList<Int>) {
                super.onProgress(ids)
                requireContext().vibrate(ONE_TIME_VIBRATION_LONG)
            }
        })

        binding.graphicErrorCard.isVisible = false

        binding.resetGraphicKeyText.isVisible = false
        binding.changeToPinText.isVisible = args.changeTo.isEmpty()

        binding.resetGraphicKeyText.setOnClickListener {
            initGraphicKeyLayout()
        }
        binding.changeToPinText.setOnClickListener {
            initPinLayout()
        }

        binding.continueGraphicKeyBtn.setOnClickListener {
            localDatabase.setGraphicKey(prevKey!!)
            navigateNext()
        }

        Firebase.analytics.logEvent("ekran_ustanovki_graficheskogo_klyucha", null)
        Log.d("Analytics", "Log event: ekran_ustanovki_graficheskogo_klyucha")
    }

    private fun showGraphicError(message: String) {
        binding.graphicErrorCard.isVisible = true
        binding.graphicErrorText.text = message
        requireContext().vibrate(ONE_TIME_ERROR_LONG)

        viewLifecycleOwner.lifecycleScope.launch {
            delay(1000L)
            binding.graphicErrorCard.isVisible = false
        }
    }

    private fun showPinError(message: String) {
        binding.pinErrorCard.isVisible = true
        binding.pinErrorText.text = message

        requireContext().vibrate(ONE_TIME_ERROR_LONG)

        val shake = AnimationUtils.loadAnimation(requireContext(), R.anim.shake)
        showErrorDots()
        dots.forEach {
            it.startAnimation(shake)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            delay(1000L)
            binding.pinErrorCard.isVisible = false
            currentInput = ""

            updateDots()
            showRegularDots()
        }
    }

    private fun showRegularDots() {
        dotsCircle.forEach {
            it.setColorFilter(ContextCompat.getColor(requireContext(), R.color.primary))
        }
        dotsText.forEach {
            it.setTextColor(ContextCompat.getColor(requireContext(), R.color.primary))
        }
    }

    private fun showErrorDots() {
        dotsCircle.forEach {
            it.setColorFilter(ContextCompat.getColor(requireContext(), R.color.error_graphic_color))
        }
        dotsText.forEach {
            it.setTextColor(ContextCompat.getColor(requireContext(), R.color.error_graphic_color))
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

    private fun showLastChar() {
        val char = currentInput.last()
        val index = currentInput.lastIndex
        dotsCircle[index].isVisible = false

        dotsText[index].isVisible = true
        dotsText[index].alpha = 1f
        dotsText[index].text = char.toString()

        viewLifecycleOwner.lifecycleScope.launch {
            delay(250L)
            dotsCircle[index].isVisible = true
            dotsCircle[index].alpha = 0f
            dotsCircle[index].animate()
                .alpha(1f)
                .setDuration(300L)
                .start()

            dotsText[index].animate()
                .alpha(0f)
                .setDuration(300L)
                .withEndAction {
                    dotsText[index].isVisible = false
                }.start()
        }
    }

    private fun initPinLayout() {
        currentInput = ""
        prevInput = ""

        binding.pinCodeLayout.isVisible = true
        binding.graphicKeyLayout.isVisible = false

        binding.pinCodeTitle.text = try {
            SpannableStringBuilder()
                .append(getString(R.string.set)).append(" ")
                .color(ContextCompat.getColor(requireContext(), R.color.primary)) {
                    append(getString(R.string.pin_code))
                }
        } catch (e: Exception) {
            getString(R.string.set) + " " + getString(R.string.pin_code)
        }

        val subtitle =
            getString(R.string.enter_4_8_points).split("4").map { it.split("8") }.flatten()

        binding.pinCodeSubtitle.text = try {
            SpannableStringBuilder()
                .append(subtitle[0].trim())
                .color(ContextCompat.getColor(requireContext(), R.color.primary)) {
                    append(" 4 ")
                }.append(subtitle[1].trim())
                .color(ContextCompat.getColor(requireContext(), R.color.primary)) {
                    append(" 8 ")
                }.append(subtitle[2].trim())
        } catch (e: Exception) {
            subtitle[0].trim() + " 4 " + subtitle[1].trim() + " 8 " + subtitle[2].trim()
        }

        binding.pinErrorCard.isVisible = false

        binding.continuePinCodeBtn.isEnabled = false

        dots = listOf(
            binding.circle1,
            binding.circle2,
            binding.circle3,
            binding.circle4,
            binding.circle5,
            binding.circle6,
            binding.circle7,
            binding.circle8,
        )
        dotsCircle = listOf(
            binding.circleImage1,
            binding.circleImage2,
            binding.circleImage3,
            binding.circleImage4,
            binding.circleImage5,
            binding.circleImage6,
            binding.circleImage7,
            binding.circleImage8,
        )
        dotsText = listOf(
            binding.circleText1,
            binding.circleText2,
            binding.circleText3,
            binding.circleText4,
            binding.circleText5,
            binding.circleText6,
            binding.circleText7,
            binding.circleText8,
        )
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

        binding.resetPinCodeText.isVisible = false
        binding.changeToGraphicKeyText.isVisible = args.changeTo.isEmpty()

        binding.resetPinCodeText.setOnClickListener {
            initPinLayout()
        }
        binding.changeToGraphicKeyText.setOnClickListener {
            initGraphicKeyLayout()
        }
        binding.continuePinCodeBtn.setOnClickListener {
            if (prevInput == "") {
                prevInput = currentInput
                currentInput = ""
                updateDots()
                updateResetBtn()
                binding.pinCodeSubtitle.text = getString(R.string.confirm_pin_code)
                it.isEnabled = false
                (requireActivity() as MainActivity).showNotification(getString(R.string.confirm_pin_code_message))
                Firebase.analytics.logEvent("ekran_podtverzhdeniya_PIN_koda", null)
                Log.d("Analytics", "Log event: ekran_podtverzhdeniya_PIN_koda")
            } else {
                localDatabase.setPinCode(currentInput)
                navigateNext()
            }
        }

        Firebase.analytics.logEvent("ekran_ustanovki_PIN_koda", null)
        Log.d("Analytics", "Log event: ekran_ustanovki_PIN_koda")
    }

    private fun navigateNext() {
        if (args.changeTo.isEmpty()) {
            (requireActivity() as MainActivity).showNotification(getString(R.string.password_saved))
            if (localDatabase.getControlQuestion().first.isNotEmpty()) {
                findFragmentNavigator().navigate(AppListFragment(), true)
            } else {
                findFragmentNavigator().navigate(CreateQuestionFragment(), true)
            }
        } else {
            (requireActivity() as MainActivity).showNotification(getString(R.string.password_changed), true)
            findFragmentNavigator().popBackStack()

            if (args.changeTo == LockType.KEY.value) {
                adsManager.currentBannerKey = "pattern_change_confirm_banner"
                adsManager.currentInterstitialKey = "pattern_change_confirm"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            } else if (args.changeTo == LockType.PIN.value) {
                adsManager.currentBannerKey = "pin_change_confirm_banner"
                adsManager.currentInterstitialKey = "pin_change_confirm"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            }
        }
    }

    private fun updateResetBtn() {
        binding.resetPinCodeText.isVisible = prevInput.isNotEmpty()
        binding.changeToGraphicKeyText.isVisible = prevInput.isEmpty() && args.changeTo.isEmpty()
    }

    private fun handlePinUpdate(char: String) {
        requireContext().vibrate(ONE_TIME_VIBRATION_LONG)

        if (currentInput.isNotEmpty() && prevInput == currentInput) {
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

        if (char.isNotEmpty()) {
            showLastChar()
        }
        updateDots()
        updateResetBtn()

        if (prevInput == "") {
            binding.continuePinCodeBtn.isEnabled = currentInput.length >= 4
        } else {
            if (prevInput.length == currentInput.length) {
                if (prevInput == currentInput) {
                    binding.continuePinCodeBtn.isEnabled = true
                    binding.pinCodeSubtitle.text = getString(R.string.pin_code_confirmed)
                    (requireActivity() as MainActivity).showNotification(getString(R.string.password_confirmed))
                } else {
                    showPinError(getString(R.string.pin_not_match))
                }
            }
        }
    }
}