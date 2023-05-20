package com.phonelocksoft.applock.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentChooseLanguageBinding
import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class ChooseLanguageFragment : Fragment() {
    private lateinit var binding: FragmentChooseLanguageBinding

    private val default = "ru"
    private val languages = listOf(
        Pair("ru", "Русский"),
        Pair("en", "English")
    )

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentChooseLanguageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        binding.backBtn.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.saveBtn.setOnClickListener {
            (requireActivity() as MainActivity).showNotification(getString(R.string.language_changed))
            findNavController().popBackStack()
        }
    }
}