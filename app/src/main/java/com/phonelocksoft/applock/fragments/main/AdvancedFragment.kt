package com.phonelocksoft.applock.fragments.main

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentAdvancedBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.ActivatedFragment
import com.phonelocksoft.applock.fragments.IntrudersFragment
import com.phonelocksoft.applock.fragments.settings.FakeErrorFragment
import com.phonelocksoft.applock.fragments.settings.IntruderErrorsCountFragment
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBottomNavigation
import com.phonelocksoft.applock.utils.showAds
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class AdvancedFragment : Fragment() {
    private lateinit var binding: FragmentAdvancedBinding

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) {
                binding.selfieSwitch.isChecked = true
                adsManager.currentBannerKey = "banner_ads_activation_intruder"
                adsManager.currentInterstitialKey = "ads_activation_intruder"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
                localDatabase.setIntruderSelfieEnabled(true)

                if (localDatabase.isAppActivated()) {
                    serviceManager.startService()
                }
            } else {
                startSettingsScreen()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentAdvancedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        findFragmentNavigator().rootFragments = listOf(
            AppListFragment::class.java.name,
            SettingsFragment::class.java.name,
            AdvancedFragment::class.java.name
        )
        adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }

        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        setupBottomNavigation(binding.bottomNavigation)

        binding.fakeErrorSwitch.isChecked = localDatabase.getFakeErrorEnabled()
        binding.fakeErrorSwitch.setOnClickListener {
            binding.fakeErrorSwitch.isChecked = localDatabase.getFakeErrorEnabled()
            findFragmentNavigator().navigate(FakeErrorFragment(), slideAnim = true)
        }
        binding.fakeErrorCard.setOnClickListener {
            findFragmentNavigator().navigate(FakeErrorFragment(), slideAnim = true)
        }

        binding.retriesText.text = localDatabase.getIntruderErrorsCount().toString()
        updateSelfieSwitch()
        binding.selfieSwitch.setOnClickListener {
            if (ContextCompat.checkSelfPermission(
                    requireContext(), Manifest.permission.CAMERA
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                binding.selfieSwitch.isChecked = false
                serviceConfig.allowedAll = true
                try {
                    cameraLauncher.launch(Manifest.permission.CAMERA)
                } catch (e: Exception) {
                    e.printStackTrace()
                    startSettingsScreen()
                }
            } else {
                val isChecked = binding.selfieSwitch.isChecked
                if (isChecked) {
                    adsManager.currentBannerKey = "banner_ads_activation_intruder"
                    adsManager.currentInterstitialKey = "ads_activation_intruder"
                    findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
                }
                localDatabase.setIntruderSelfieEnabled(isChecked)
            }
        }

        binding.setRetriesBtn.setOnClickListener {
            findFragmentNavigator().navigate(IntruderErrorsCountFragment(), slideAnim = true)
        }
        binding.seeIntrudersBtn.setOnClickListener {
            findFragmentNavigator().navigate(IntrudersFragment(), slideAnim = true)
        }
        checkScrolling()
    }

    private fun startSettingsScreen() {
        serviceConfig.allowedAll = true
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        val uri = Uri.fromParts("package", requireContext().packageName, null)
        intent.data = uri
        startActivity(intent)
    }

    private fun updateSelfieSwitch() {
        binding.selfieSwitch.isChecked =
            localDatabase.getIntruderSelfieEnabled() && ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onResume() {
        super.onResume()
        updateSelfieSwitch()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            requireActivity().window.statusBarColor =
                ContextCompat.getColor(requireContext(), R.color.app_screen_bg)
            adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }

            binding.fakeErrorSwitch.isChecked = localDatabase.getFakeErrorEnabled()
            binding.retriesText.text = localDatabase.getIntruderErrorsCount().toString()
            updateSelfieSwitch()
            checkScrolling()
        }
    }

    private fun checkScrolling() {
        binding.root.doOnPreDraw {
            val intruderScrollNeed = arguments?.getBoolean(SCROLL_TO_INTRUDER) == true
            if (intruderScrollNeed) {
                requireArguments().putBoolean(SCROLL_TO_INTRUDER, false)
                binding.scrollView.scrollTo(0, binding.selfieCard.y.toInt())
            }
        }
    }

    companion object {
        const val SCROLL_TO_INTRUDER = "SCROLL_TO_INTRUDER"
    }
}