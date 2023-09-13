package com.phonelocksoft.applock.fragments.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.databinding.FragmentBlockFrequencyBinding
import com.phonelocksoft.applock.databinding.FragmentIntruderErrorsCountBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.main.AdvancedFragment
import com.phonelocksoft.applock.fragments.main.SettingsFragment
import com.phonelocksoft.applock.model.LockFrequency
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class IntruderErrorsCountFragment : Fragment() {
    private lateinit var binding: FragmentIntruderErrorsCountBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    private var count = 3

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentIntruderErrorsCountBinding.inflate(inflater, container, false)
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

        count = localDatabase.getIntruderErrorsCount()

        updateUi()

        binding.oneLayout.setOnClickListener {
            count = 1
            updateUi()
        }
        binding.twoLayout.setOnClickListener {
            count = 2
            updateUi()
        }
        binding.threeLayout.setOnClickListener {
            count = 3
            updateUi()
        }
        binding.fourLayout.setOnClickListener {
            count = 4
            updateUi()
        }
        binding.fiveLayout.setOnClickListener {
            count = 5
            updateUi()
        }
        binding.saveBtn.setOnClickListener {
            localDatabase.setIntruderErrorsCount(count)
            (requireActivity() as MainActivity).showNotification(
                getString(R.string.number_of_attempts_changed),
                true
            )
            findFragmentNavigator().navigate(AdvancedFragment(), true)
        }
    }

    private fun updateUi() {
        binding.oneBox.setImageResource(if (count == 1) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.twoBox.setImageResource(if (count == 2) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.threeBox.setImageResource(if (count == 3) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.fourBox.setImageResource(if (count == 4) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.fiveBox.setImageResource(if (count == 5) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
    }
}