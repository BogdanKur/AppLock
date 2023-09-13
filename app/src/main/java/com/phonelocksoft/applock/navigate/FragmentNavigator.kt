package com.phonelocksoft.applock.navigate

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import com.phonelocksoft.applock.R

class FragmentNavigator(private val activity: AppCompatActivity, private val container: Int) {
    private val TAG = "FragmentNavigator"
    private val fragmentManager = activity.supportFragmentManager
    private var currentFragmentName = ""

    var rootFragments = listOf<String>()

    fun navigate(
        fragment: Fragment,
        clear: Boolean = false,
        arguments: Bundle? = null,
        slideAnim: Boolean = false
    ) {
        val name = fragment::class.java.name
        if (currentFragmentName == name) {
            return
        }

        Log.d(TAG, "navigate: $name")
        if (clear) {
            clearBackStack()
        }

        val existFragment = fragmentManager.findFragmentByTag(name)

        if (existFragment != null && !clear) {
            fragmentManager.commit {
                if (slideAnim) {
                    setCustomAnimations(
                        R.anim.enter_from_right,
                        R.anim.exit_to_left,
                        R.anim.enter_from_left,
                        R.anim.exit_to_right
                    )
                } else {
                    setCustomAnimations(
                        R.anim.fade_in_custom,
                        R.anim.fade_out_custom,
                        R.anim.fade_in_custom,
                        R.anim.fade_out_custom
                    )
                }
                fragmentManager.findFragmentByTag(currentFragmentName)?.let {
                    hide(it)
                }
                arguments?.let {
                    existFragment.arguments = it
                }
                show(existFragment)
                addToBackStack(name)
                setReorderingAllowed(true)
            }
        } else {
            fragmentManager.commit {
                if (slideAnim) {
                    setCustomAnimations(
                        R.anim.enter_from_right,
                        R.anim.exit_to_left,
                        R.anim.enter_from_left,
                        R.anim.exit_to_right
                    )
                } else {
                    setCustomAnimations(
                        R.anim.fade_in_custom,
                        R.anim.fade_out_custom,
                        R.anim.fade_in_custom,
                        R.anim.fade_out_custom
                    )
                }
                fragmentManager.findFragmentByTag(currentFragmentName)?.let {
                    hide(it)
                }
                arguments?.let {
                    fragment.arguments = it
                }
                add(container, fragment, name)
                addToBackStack(name)
                setReorderingAllowed(true)
            }
        }
        currentFragmentName = name
    }

    private fun clearBackStack() {
        for (i in 0 until fragmentManager.backStackEntryCount) {
            fragmentManager.popBackStack()
        }
        currentFragmentName = ""
    }

    fun popBackStack() {
        fragmentManager.popBackStack()
        val current = fragmentManager.backStackEntryCount - 2
        currentFragmentName = if (current >= 0) {
            fragmentManager.getBackStackEntryAt(current).name!!
        } else {
            ""
        }
    }

    fun canPopBackStack(): Boolean {
        return fragmentManager.backStackEntryCount > 1 && currentFragmentName !in rootFragments
    }

//    fun canPopBackStack(): Boolean {
//        return getFragmentCount() > 0 && getCurrentFragment()!!::class.java.name !in rootFragments
//    }
//
//    fun getFragmentCount(): Int {
//        return fragmentManager.backStackEntryCount
//    }
//
//    fun getFragmentAt(index: Int): Fragment? {
//        return if (getFragmentCount() == 0) null else fragmentManager.findFragmentById(index.toString())
//    }
//
//    fun getCurrentFragment(): Fragment? {
//        return getFragmentAt(getFragmentCount() - 1)
//    }
}