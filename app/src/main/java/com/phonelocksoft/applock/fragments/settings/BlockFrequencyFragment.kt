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
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.main.SettingsFragment
import com.phonelocksoft.applock.model.LockFrequency
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BlockFrequencyFragment : Fragment() {
    private lateinit var binding: FragmentBlockFrequencyBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    private var frequency: LockFrequency = LockFrequency.AFTER_EXIT

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentBlockFrequencyBinding.inflate(inflater, container, false)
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

        frequency = localDatabase.getLockFrequency()

        updateUi()

        binding.autoLayout.setOnClickListener {
            frequency = LockFrequency.AFTER_EXIT
            updateUi()
        }
        binding.afterScreenLockLayout.setOnClickListener {
            frequency = LockFrequency.AFTER_LOCK
            updateUi()
        }
        binding.second30Layout.setOnClickListener {
            frequency = LockFrequency.SECONDS_30
            updateUi()
        }
        binding.minute1Layout.setOnClickListener {
            frequency = LockFrequency.MINUTE_1
            updateUi()
        }
        binding.minute5Layout.setOnClickListener {
            frequency = LockFrequency.MINUTES_5
            updateUi()
        }
        binding.minute10Layout.setOnClickListener {
            frequency = LockFrequency.MINUTES_10
            updateUi()
        }
        binding.minute15Layout.setOnClickListener {
            frequency = LockFrequency.MINUTES_15
            updateUi()
        }

        binding.saveBtn.setOnClickListener {
            localDatabase.setLockFrequency(frequency)
            (requireActivity() as MainActivity).showNotification(
                getString(R.string.frequency_changed),
                true
            )
            findFragmentNavigator().navigate(SettingsFragment(), true)
        }
    }

    private fun updateUi() {
        binding.autoBox.setImageResource(if (frequency == LockFrequency.AFTER_EXIT) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.afterScreenLockBox.setImageResource(if (frequency == LockFrequency.AFTER_LOCK) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.second30Box.setImageResource(if (frequency == LockFrequency.SECONDS_30) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.minute1Box.setImageResource(if (frequency == LockFrequency.MINUTE_1) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.minute5Box.setImageResource(if (frequency == LockFrequency.MINUTES_5) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.minute10Box.setImageResource(if (frequency == LockFrequency.MINUTES_10) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.minute15Box.setImageResource(if (frequency == LockFrequency.MINUTES_15) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
    }
}