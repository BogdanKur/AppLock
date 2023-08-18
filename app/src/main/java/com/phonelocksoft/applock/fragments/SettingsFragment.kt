package com.phonelocksoft.applock.fragments

import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentSettingsBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.init.CreatePasswordFragment
import com.phonelocksoft.applock.model.LockType
import com.phonelocksoft.applock.receivers.MyDeviceAdminReceiver
import com.phonelocksoft.applock.utils.*
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class SettingsFragment : Fragment() {
    private val TAG = "SettingsFragment"
    private lateinit var binding: FragmentSettingsBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceConfig: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    private lateinit var permissionPrefs: SharedPreferences
    private lateinit var dpm: DevicePolicyManager
    private lateinit var mDeviceAdminSample: ComponentName
    private var firstPermissionLaunch = true

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        findFragmentNavigator().rootFragments =
            listOf(AppListFragment::class.java.name, SettingsFragment::class.java.name)
        adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }

        dpm =
            requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        mDeviceAdminSample =
            ComponentName(requireContext(), MyDeviceAdminReceiver::class.java)

        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        permissionPrefs =
            requireContext().getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)

        setupBottomNavigation(binding.bottomNavigation)

        binding.languageCard.setOnClickListener {
            findFragmentNavigator().navigate(ChooseLanguageFragment())
        }
        binding.lockFrequencyCard.setOnClickListener {
            findFragmentNavigator().navigate(BlockFrequencyFragment())
        }

        updateLockLayout()

        binding.fingerprintCard.isVisible = requireContext().isFingerprintAvailable()
        binding.biometricSwitch.isChecked = localDatabase.isUseBiometric()
        binding.biometricSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "fingerprint_banner"
                adsManager.currentInterstitialKey = "fingerprint"
                findFragmentNavigator().navigate(ActivatedFragment())
            }
            localDatabase.setUseBiometric(isChecked)
        }

        binding.newAppLockSwitch.isChecked = localDatabase.getAutoLockNewApps()
        binding.newAppLockSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "auto_block_apps_banner"
                adsManager.currentInterstitialKey = "auto_block_apps"
                findFragmentNavigator().navigate(ActivatedFragment())
            }
            localDatabase.setAutoLockNewApps(isChecked)
        }

        binding.passwordVibrationSwitch.isChecked = localDatabase.getPasswordVibration()
        binding.passwordVibrationSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "password_vibration_banner"
                adsManager.currentInterstitialKey = "password_vibration"
                findFragmentNavigator().navigate(ActivatedFragment())
            }
            localDatabase.setPasswordVibration(isChecked)
        }

        binding.passwordErrorVibrationSwitch.isChecked = localDatabase.getPasswordErrorVibration()
        binding.passwordErrorVibrationSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "password_error_vibration_banner"
                adsManager.currentInterstitialKey = "password_error_vibration"
                findFragmentNavigator().navigate(ActivatedFragment())
            }
            localDatabase.setPasswordErrorVibration(isChecked)
        }
    }

    private fun updateLockLayout() {
        val lockType = localDatabase.getPasswordType()!!
        binding.pinCodeCard.strokeColor = ContextCompat.getColor(
            requireContext(),
            if (lockType == LockType.PIN) R.color.primary else R.color.inactive_lock_type_border
        )
        binding.pinStatusIcon.setImageResource(if (lockType == LockType.PIN) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.pinCodeCard.setOnClickListener {
            if (lockType == LockType.KEY) {
                if (!localDatabase.isPinExists()) {
                    val bundle = Bundle()
                    bundle.putString("changeTo", LockType.PIN.value)
                    findFragmentNavigator().navigate(CreatePasswordFragment(), arguments = bundle)
                } else {
                    localDatabase.setPinCode(localDatabase.getPinCode())
                    updateLockLayout()
                }
            }
        }

        binding.graphicKeyCard.strokeColor = ContextCompat.getColor(
            requireContext(),
            if (lockType == LockType.KEY) R.color.primary else R.color.inactive_lock_type_border
        )
        binding.keyStatusIcon.setImageResource(if (lockType == LockType.KEY) R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.graphicKeyCard.setOnClickListener {
            if (lockType == LockType.PIN) {
                if (!localDatabase.isGraphicKeyExists()) {
                    val bundle = Bundle()
                    bundle.putString("changeTo", LockType.KEY.value)
                    findFragmentNavigator().navigate(CreatePasswordFragment(), arguments = bundle)
                } else {
                    localDatabase.setGraphicKey(localDatabase.getGraphicKey())
                    updateLockLayout()
                }
            }
        }

        binding.changeText.text =
            getString(R.string.change) + " " + (if (lockType == LockType.KEY) getString(R.string.lock_type_key) else getString(
                R.string.lock_type_pin
            ))

        binding.changePasswordBtn.setOnClickListener {
            val bundle = Bundle()
            bundle.putString("changeTo", lockType.value)
            findFragmentNavigator().navigate(CreatePasswordFragment(), arguments = bundle)
        }

        binding.controlQuestionCard.setOnClickListener {
            findFragmentNavigator().navigate(ChangeControlQuestionFragment())
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            requireActivity().window.statusBarColor =
                ContextCompat.getColor(requireContext(), R.color.app_screen_bg)
            adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    private fun checkPermissions() {
        if (!localDatabase.getAdminConfigured()) {
            localDatabase.setAdminConfigured(true)
            localDatabase.setAdminEnabled(dpm.isAdminActive(mDeviceAdminSample))
        }

        updateAdminHintAnim()
        binding.adminSwitch.isChecked = isPermissionAdminEnabled()
        binding.adminPermissionLayout.setOnClickListener {
            if (!isPermissionAdminEnabled()) {
                localDatabase.setAdminEnabled(true)
                if (!dpm.isAdminActive(mDeviceAdminSample)) {
                    (requireActivity() as MainActivity).showToastHint(getString(R.string.give_admin_permission))
                    (requireActivity() as MainActivity).waitForPermission {
                        return@waitForPermission isPermissionAdminEnabled()
                    }
                    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, mDeviceAdminSample)
                        putExtra(
                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            getString(R.string.app_name)
                        )
                    }
                    allowIntent(intent)
                    startActivity(intent)
                } else {
                    checkPermissions()
                }
            } else {
                dpm.removeActiveAdmin(mDeviceAdminSample)
                localDatabase.setAdminEnabled(false)
                checkPermissions()
            }
        }

        updateAutoStartHintAnim()

        val isAutoStartEnabled = isPermission5Enabled()
        if (isAutoStartEnabled && !firstPermissionLaunch && !binding.autostartSwitch.isChecked) {
            adsManager.currentBannerKey = "applock_autoload_banner"
            adsManager.currentInterstitialKey = "applock_autoload"
            findFragmentNavigator().navigate(ActivatedFragment())
        }

        binding.autostartSwitch.isChecked = isAutoStartEnabled
        binding.autostartPermissionLayout.setOnClickListener {
            if (!isPermission5Enabled()) {
                permissionPrefs.edit { putBoolean("autoStartSet", true) }
                val helper = AutoStartHelper.getInstance()
                helper.getAutoStartPermission(requireContext(), false)

                if (helper.readyIntent != null) {
                    allowIntent(helper.readyIntent)
                    helper.getAutoStartPermission(requireContext(), true)
                } else {
                    checkPermissions()
                }
            } else {
                permissionPrefs.edit { putBoolean("autoStartSet", false) }
                checkPermissions()
            }
        }

        updateOptimizationHintAnim()

        val isOptimizationEnabled = isPermission4Enabled()
        if (isOptimizationEnabled && !firstPermissionLaunch && !binding.optimizationSwitch.isChecked) {
            adsManager.currentBannerKey = "disabling_optimization_banner"
            adsManager.currentInterstitialKey = "disabling_optimization"
            findFragmentNavigator().navigate(ActivatedFragment())
        }

        binding.optimizationSwitch.isChecked = isOptimizationEnabled
        binding.optimizationPermissionLayout.setOnClickListener {
            if (!isPermission4Enabled()) {
                permissionPrefs.edit { putBoolean("optimizationSet", true) }
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    intent.data = Uri.parse("package:${requireContext().packageName}")
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    allowIntent(intent)
                    startActivity(intent)
                } catch (e: Exception) {
                    e.printStackTrace()
                    checkPermissions()
                }
            } else {
                permissionPrefs.edit { putBoolean("optimizationSet", false) }
                checkPermissions()
            }
        }

        firstPermissionLaunch = false
    }

    private fun updateAdminHintAnim() {
        if (isPermissionAdminEnabled()) {
            binding.adminHint.clearAnimation()
        } else {
            binding.adminHint.startAnimation(
                AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.alpha_anim
                )
            )
        }
    }

    private fun updateAutoStartHintAnim() {
        if (isPermission5Enabled()) {
            binding.autoStartHint.clearAnimation()
        } else {
            binding.autoStartHint.startAnimation(
                AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.alpha_anim
                )
            )
        }
    }

    private fun updateOptimizationHintAnim() {
        if (isPermission4Enabled()) {
            binding.disableOptimizationHint.clearAnimation()
        } else {
            binding.disableOptimizationHint.startAnimation(
                AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.alpha_anim
                )
            )
        }
    }

    private fun allowIntent(intent: Intent) {
        val pName = requireContext().packageManager.queryIntentActivities(
            intent,
            PackageManager.MATCH_ALL
        ).map { it.activityInfo.packageName }
        if (pName.isNotEmpty()) {
            serviceConfig.allowedApps = pName
            serviceConfig.allowedAll = true
            serviceConfig.permissionScreenMain = false
        }
    }

    private fun isPermissionAdminEnabled(): Boolean {
        return dpm.isAdminActive(mDeviceAdminSample) && localDatabase.getAdminEnabled()
    }

    private fun isPermission4Enabled(): Boolean {
        return permissionPrefs.getBoolean("optimizationSet", false)
    }

    private fun isPermission5Enabled() = permissionPrefs.getBoolean("autoStartSet", false)
}