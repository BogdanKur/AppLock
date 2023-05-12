package com.phonelocksoft.applock.utils

import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.NavGraphDirections
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.LayoutBottomNavigationBinding
import com.phonelocksoft.applock.fragments.AppListFragment
import com.phonelocksoft.applock.fragments.SettingsFragment

fun Fragment.setupBottomNavigation(binding: LayoutBottomNavigationBinding) {
    binding.mainIcon.setImageResource(if (this is AppListFragment) R.drawable.ic_lock_active else R.drawable.ic_lock_inactive)
    binding.mainText.setTextColor(
        ContextCompat.getColor(
            requireContext(),
            if (this is AppListFragment) R.color.primary else R.color.text_primary
        )
    )
    binding.mainLine.isVisible = this is AppListFragment
    if (this !is AppListFragment) {
        binding.mainBtn.setOnClickListener {
            findNavController().navigate(NavGraphDirections.startAppListFragmentClear())
        }
    }

    binding.securityIcon.setImageResource(if (this is SettingsFragment) R.drawable.ic_shield_active else R.drawable.ic_shield_inactive)
    binding.securityText.setTextColor(
        ContextCompat.getColor(
            requireContext(),
            if (this is SettingsFragment) R.color.primary else R.color.text_primary
        )
    )
    binding.securityLine.isVisible = this is SettingsFragment
    if (this !is SettingsFragment) {
        binding.securityBtn.setOnClickListener {
            findNavController().navigate(NavGraphDirections.startSettingsFragmentClear())
        }
    }
}