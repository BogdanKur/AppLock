package com.phonelocksoft.applock.utils

import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.LayoutBottomNavigationBinding
import com.phonelocksoft.applock.fragments.main.AdvancedFragment
import com.phonelocksoft.applock.fragments.main.AppListFragment
import com.phonelocksoft.applock.fragments.main.SettingsFragment

fun Fragment.setupBottomNavigation(binding: LayoutBottomNavigationBinding) {
    val activity = requireActivity() as MainActivity
    val navigator = activity.fragmentNavigator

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
            navigator.navigate(AppListFragment())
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
            navigator.navigate(SettingsFragment())
        }
    }


    binding.advancedIcon.setImageResource(if (this is AdvancedFragment) R.drawable.ic_advanced_active else R.drawable.ic_advanced_inactive)
    binding.advancedText.setTextColor(
        ContextCompat.getColor(
            requireContext(),
            if (this is AdvancedFragment) R.color.primary else R.color.text_primary
        )
    )
    binding.advancedLine.isVisible = this is AdvancedFragment
    if (this !is AdvancedFragment) {
        binding.advancedBtn.setOnClickListener {
            navigator.navigate(AdvancedFragment())
        }
    }
}

fun Fragment.findFragmentNavigator() = (requireActivity() as MainActivity).fragmentNavigator

fun LayoutBottomNavigationBinding.showAds(adsManager: AdsManager) {
    val adview = adsManager.getBannerAds("menu_banner")
    adview?.let {
        it.parent?.let { parent ->
            (parent as ViewGroup).removeView(it)
        }
        it.id = View.generateViewId()
        bannerContainer.removeAllViews()
        bannerContainer.addView(
            it
        )
    }
    bannerBottomDivider.isVisible = adview != null
}