package com.phonelocksoft.applock.fragments

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.addCallback
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.phonelocksoft.applock.App
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.AppLockActivity
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentLockBinding
import com.phonelocksoft.applock.databinding.FragmentLockEmptyBinding
import com.phonelocksoft.applock.databinding.LayoutLockBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.init.CreatePasswordFragment
import com.phonelocksoft.applock.fragments.main.AppListFragment
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.views.LockView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class LockFragment : Fragment() {
    private val TAG = "LockFragment"
    private lateinit var binding: FragmentLockBinding
    private lateinit var bindingEmpty: FragmentLockEmptyBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var config: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    private val model: MainViewModel by activityViewModels()

    private var lockView: LockView? = null
    lateinit var callback: OnBackPressedCallback

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return if (requireActivity() !is AppLockActivity) {
            binding = FragmentLockBinding.inflate(inflater, container, false)
            binding.root
        } else {
            bindingEmpty = FragmentLockEmptyBinding.inflate(inflater, container, false)

            val view = config.mainView!!
            try {
                (view.root.parent as ViewGroup).removeView(view.root)
            } catch (e: Exception) {
            }
            bindingEmpty.root.addView(
                view.root,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            bindingEmpty.root
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.white)

        if (requireActivity() !is AppLockActivity) {
            binding.root.doOnApplyWindowInsets { view, insets, rect ->
                view.updatePadding(
                    top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                    bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
                )
                insets
            }
        } else {
            bindingEmpty.root.doOnApplyWindowInsets { view, insets, rect ->
                view.updatePadding(
                    top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                    bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
                )
                insets
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Log.d(TAG, "onStart: Add back callback")
        callback = requireActivity().onBackPressedDispatcher.addCallback(enabled = false) {
            lockView?.initPasswordLayout()
        }
        if (requireActivity() is AppLockActivity) {
            (requireActivity() as AppLockActivity).needBack = false
            (requireActivity() as AppLockActivity).backQuestionCallback = {
                lockView?.initPasswordLayout()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val lockLayout = if (requireActivity() !is AppLockActivity) {
            binding.lockLayout
        } else {
            LayoutLockBinding.bind(bindingEmpty.root.getChildAt(0))
        }

        lockView = LockView(
            lockLayout,
            localDatabase,
            viewLifecycleOwner.lifecycleScope,
            model.lockedPackage,
            requireActivity(),
            adsManager,
            {
                onUnlock()
            },
            {
                onPasswordReset()
            },
            {
                Log.d(TAG, "Change callback state $it")
                callback.isEnabled = it
                try {
                    if (requireActivity() is AppLockActivity) {
                        (requireActivity() as AppLockActivity).needBack = it
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        )
        lockView?.init()
    }

    override fun onPause() {
        super.onPause()
        lockView?.close()
    }

    private fun onUnlock() {
        try {
            config.unlock()
            if (requireActivity().intent.getBooleanExtra(MainActivity.ACTION_LOCK, false)) {
                requireActivity().moveTaskToBack(true)
                requireActivity().overridePendingTransition(0, 0)
            } else {
                localDatabase.updateLastLockTime()
                findFragmentNavigator().navigate(AppListFragment(), true)
                adsManager.showInterstitial("after_unlock_applock_app", requireActivity())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun onPasswordReset() {
        try {
            localDatabase.resetPassword()
            if (requireActivity() is MainActivity) {
                (requireActivity() as MainActivity).showNotification(getString(R.string.correct_answer))
                findFragmentNavigator().navigate(CreatePasswordFragment(), true)
            } else {
                startActivity(Intent(requireContext(), MainActivity::class.java).apply {
                    putExtra(MainActivity.ACTION_RESET, true)
                    flags = Intent.FLAG_ACTIVITY_NO_ANIMATION
                })
                requireActivity().overridePendingTransition(0, 0)
                requireActivity().finish()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    companion object {

    }
}