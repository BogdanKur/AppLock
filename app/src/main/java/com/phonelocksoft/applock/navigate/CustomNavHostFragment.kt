package com.phonelocksoft.applock.navigate

import androidx.navigation.Navigator
import androidx.navigation.fragment.FragmentNavigator
import androidx.navigation.fragment.NavHostFragment
import com.phonelocksoft.applock.R

class CustomNavHostFragment: NavHostFragment() {
    override fun createFragmentNavigator(): Navigator<out FragmentNavigator.Destination> {
        return CustomFragmentNavigator(requireContext(), childFragmentManager, R.id.nav_host_fragment)
    }
}