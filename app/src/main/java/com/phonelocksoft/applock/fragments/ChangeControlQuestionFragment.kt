package com.phonelocksoft.applock.fragments

import android.content.Context
import android.os.Bundle
import android.os.Vibrator
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.adapters.ControlQuestionAdapter
import com.phonelocksoft.applock.databinding.FragmentChangeControlQuestionBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.hideKeyboard
import com.phonelocksoft.applock.utils.onActionDone
import com.phonelocksoft.applock.utils.vibrate
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ChangeControlQuestionFragment : Fragment() {
    private lateinit var binding: FragmentChangeControlQuestionBinding

    lateinit var questions: List<String>
    lateinit var current: String

    @Inject
    lateinit var localDatabase: LocalDatabase

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentChangeControlQuestionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)
        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.forgotBackBtn.setOnClickListener {
            findNavController().popBackStack()
        }

        questions = requireContext().resources.getStringArray(R.array.control_questions).toList()
        current = questions[0]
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

        binding.saveBtn.setOnClickListener {
            localDatabase.setControlQuestion(current, binding.questionText.text.toString())
            (requireActivity() as MainActivity).showNotification(getString(R.string.answer_saved))
            findNavController().popBackStack()
        }
        updateContinueBtn()
    }

    private fun openQuestion() {
        binding.questionPickCard.isVisible = true
        binding.questionPickCard.updateLayoutParams<ConstraintLayout.LayoutParams> {
            val location = IntArray(2)
            binding.questionUnderline.getLocationOnScreen(location)
            val location2 = IntArray(2)
            binding.root.getLocationOnScreen(location2)
            topMargin = location[1] - location2[1]
        }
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

            requireContext().vibrate(500L)

            binding.questionErrorCard.isVisible = true
            viewLifecycleOwner.lifecycleScope.launch {
                delay(1000L)
                binding.questionErrorCard.isVisible = false
            }
        }
    }

    private fun updateContinueBtn() {
        binding.saveBtn.isEnabled = binding.questionText.text!!.toString().length >= 3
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