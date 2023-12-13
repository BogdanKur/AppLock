package com.phonelocksoft.applock.fragments.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentFakeErrorBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.ActivatedFragment
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class FakeErrorFragment : Fragment() {
    private lateinit var binding: FragmentFakeErrorBinding

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var subManager: SubManager

    @Inject
    lateinit var localDatabase: LocalDatabase

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentFakeErrorBinding.inflate(inflater, container, false)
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

        binding.fakeErrorSwitch.isChecked = localDatabase.getFakeErrorEnabled()
        binding.fakeErrorSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                if (!subManager.hasProAccess()) {
                    binding.fakeErrorSwitch.isChecked = false
                    subManager.showSubscriptionFragment(findFragmentNavigator(), false)
                } else {
                    adsManager.currentBannerKey = "fake_error_banner"
                    adsManager.currentInterstitialKey = "fake_error"
                    findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
                    localDatabase.setFakeErrorEnabled(true)
                }
            } else {
                localDatabase.setFakeErrorEnabled(false)
            }
        }

        binding.errorCardBtn.setOnLongClickListener {
            if (!binding.fakeErrorSwitch.isChecked) {
                binding.fakeErrorSwitch.isChecked = true
            } else {
                adsManager.currentBannerKey = "fake_error_banner"
                adsManager.currentInterstitialKey = "fake_error"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            }
            true
        }
    }
}