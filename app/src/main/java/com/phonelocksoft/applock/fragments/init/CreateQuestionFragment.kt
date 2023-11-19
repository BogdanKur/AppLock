package com.phonelocksoft.applock.fragments.init

import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.text.color
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.adapters.ControlQuestionAdapter
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentCreateQuestionBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.main.AppListFragment
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class CreateQuestionFragment : Fragment() {
    private lateinit var binding: FragmentCreateQuestionBinding

    lateinit var questions: List<String>
    lateinit var current: String

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var subManager: SubManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentCreateQuestionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.white)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.title.text = try {
            SpannableStringBuilder()
                .append(getString(R.string.control)).append("\n")
                .color(
                    ContextCompat.getColor(
                        requireContext(),
                        R.color.primary
                    )
                ) { append(getString(R.string.question)) }
        } catch (e: Exception) {
            getString(R.string.control) + "\n" + getString(R.string.question)
        }

        questions = requireContext().resources.getStringArray(R.array.control_questions).toList()
        current = questions[questions.lastIndex]
        binding.questionTitle.text = current

        binding.questionLayout.setOnClickListener {
            if (!binding.questionPickCard.isVisible) {
                openQuestion()
            } else {
                closeQuestion()
            }
        }

        binding.questionText.addTextChangedListener {
            updateError()
            updateContinueBtn()
            updateCount()
        }
        updateCount()

        binding.questionText.onActionDone {
            binding.questionText.hideKeyboard()
        }

        binding.questionErrorCard.isVisible = false

        binding.continueBtn.setOnClickListener {
            localDatabase.setControlQuestion(current, binding.questionText.text.toString())
            (requireActivity() as MainActivity).showNotification(
                getString(R.string.answer_saved),
                true
            )
            subManager.showSubscriptionFragment(findFragmentNavigator(), true)
            adsManager.showInterstitial("after_security_question", requireActivity())
        }
        updateContinueBtn()

        Firebase.analytics.logEvent("ekran_kontrolnogo_voprosa", null)
        Log.d("Analytics", "Log event: ekran_kontrolnogo_voprosa")
    }

    private fun openQuestion() {
        binding.questionPickCard.isVisible = true
        binding.questionsRecycler.adapter = ControlQuestionAdapter(questions, current) {
            current = it
            binding.questionTitle.text = it
            closeQuestion()
        }
        updateArrow()
    }

    private fun closeQuestion() {
        binding.questionPickCard.isVisible = false
        updateArrow()
    }

    private fun updateArrow() {
        binding.arrow.rotation = if (binding.questionPickCard.isVisible) 180f else 0f
    }

    private fun updateError() {
        if (binding.questionText.text!!.toString().length > 20) {
            binding.questionText.setText(binding.questionText.text!!.toString().substring(0, 20))
            binding.questionText.setSelection(20)

            requireContext().vibrate(ONE_TIME_ERROR_LONG)

            binding.questionErrorCard.isVisible = true
            viewLifecycleOwner.lifecycleScope.launch {
                delay(1000L)
                binding.questionErrorCard.isVisible = false
            }
        }
    }

    private fun updateContinueBtn() {
        binding.continueBtn.isEnabled = binding.questionText.text!!.toString().length >= 3
    }

    private fun updateCount() {
        val count = binding.questionText.text!!.toString().length
        binding.charCountText.text = "($count/20)"
        binding.charCountText.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (count == 20) R.color.count_text_error else R.color.question_underline
            )
        )
    }
}