package com.phonelocksoft.applock.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentIntrudersBinding
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText


class IntrudersFragment : Fragment() {
    private lateinit var binding: FragmentIntrudersBinding

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentIntrudersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.backText.doOnPreDraw {
            setupBackText(binding.backText, binding.headerTitle)
        }

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.backBtn.setOnClickListener {
            findFragmentNavigator().popBackStack()
        }
    }
}