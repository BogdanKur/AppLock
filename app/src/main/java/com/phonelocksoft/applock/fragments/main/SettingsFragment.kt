package com.phonelocksoft.applock.fragments.main

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextPaint
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.activities.overlay.XiaomiOptimizationHintActivity
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentSettingsBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.ActivatedFragment
import com.phonelocksoft.applock.fragments.init.CreatePasswordFragment
import com.phonelocksoft.applock.fragments.settings.BlockFrequencyFragment
import com.phonelocksoft.applock.fragments.settings.ChangeControlQuestionFragment
import com.phonelocksoft.applock.fragments.settings.ChooseLanguageFragment
import com.phonelocksoft.applock.model.LockType
import com.phonelocksoft.applock.receivers.MyDeviceAdminReceiver
import com.phonelocksoft.applock.services.FService
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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

    @Inject
    lateinit var subManager: SubManager

    private lateinit var permissionPrefs: SharedPreferences
    private lateinit var dpm: DevicePolicyManager
    private lateinit var mDeviceAdminSample: ComponentName
    private var firstPermissionLaunch = true

    private val pushPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) {
                checkPermissions()
            } else {
                startNotificationScreen(true)
            }
        }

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
            listOf(
                AppListFragment::class.java.name,
                SettingsFragment::class.java.name,
                AdvancedFragment::class.java.name
            )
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
            findFragmentNavigator().navigate(ChooseLanguageFragment(), slideAnim = true)
        }
        binding.lockFrequencyCard.setOnClickListener {
            findFragmentNavigator().navigate(BlockFrequencyFragment(), slideAnim = true)
        }

        updateLockLayout()

        binding.fingerprintCard.isVisible = requireContext().isFingerprintAvailable()
        binding.biometricSwitch.isChecked = localDatabase.isUseBiometric()
        binding.biometricSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "fingerprint_banner"
                adsManager.currentInterstitialKey = "fingerprint"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            }
            localDatabase.setUseBiometric(isChecked)
        }

        binding.newAppLockSwitch.isChecked = localDatabase.getAutoLockNewApps()
        binding.newAppLockSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "auto_block_apps_banner"
                adsManager.currentInterstitialKey = "auto_block_apps"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            }
            localDatabase.setAutoLockNewApps(isChecked)
        }

        binding.passwordVibrationSwitch.isChecked = localDatabase.getPasswordVibration()
        binding.passwordVibrationSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "password_vibration_banner"
                adsManager.currentInterstitialKey = "password_vibration"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            }
            localDatabase.setPasswordVibration(isChecked)
        }

        binding.passwordErrorVibrationSwitch.isChecked = localDatabase.getPasswordErrorVibration()
        binding.passwordErrorVibrationSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isChecked) {
                adsManager.currentBannerKey = "password_error_vibration_banner"
                adsManager.currentInterstitialKey = "password_error_vibration"
                findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
            }
            localDatabase.setPasswordErrorVibration(isChecked)
        }

        if (!subManager.hasProAccess()) {
            binding.hideShowIconTitle.doOnPreDraw {
                val textShader: Shader = LinearGradient(
                    0f,
                    0f,
                    binding.hideShowIconTitle.width.toFloat(),
                    0f,
                    intArrayOf(Color.parseColor("#EF6161"), Color.parseColor("#F1AC44")),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                binding.hideShowIconTitle.paint.shader = textShader
            }
            binding.hideShowIconCrystal.isVisible = true
        } else {
            binding.hideShowIconTitle.paint.shader = null
            binding.hideShowIconCrystal.isVisible = false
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

        binding.passwordSettingsSwitch.setOnCheckedChangeListener { _, _ -> }

        localDatabase.setInvisibleLinesEnabled(localDatabase.getInvisibleLinesEnabled() && subManager.hasProAccess())
        localDatabase.setRandomKeyboardEnabled(localDatabase.getRandomKeyboardEnabled() && subManager.hasProAccess())

        if (lockType == LockType.KEY) {
            binding.passwordSettingsTitle.text = getString(R.string.invisible_lines)
            binding.passwordSettingsDesc.text = getString(R.string.invisible_lines_desc)
            binding.passwordSettingsSwitch.isChecked = localDatabase.getInvisibleLinesEnabled()
            binding.passwordSettingsSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
                if (!subManager.hasProAccess() && isChecked) {
                    binding.passwordSettingsSwitch.isChecked = false
                    subManager.showSubscriptionFragment(findFragmentNavigator(), false)
                } else {
                    localDatabase.setInvisibleLinesEnabled(isChecked)
                }
            }
        } else {
            binding.passwordSettingsTitle.text = getString(R.string.random_keyboard)
            binding.passwordSettingsDesc.text = getString(R.string.random_keyboard_desc)
            binding.passwordSettingsSwitch.isChecked = localDatabase.getRandomKeyboardEnabled()
            binding.passwordSettingsSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
                if (!subManager.hasProAccess() && isChecked) {
                    binding.passwordSettingsSwitch.isChecked = false
                    subManager.showSubscriptionFragment(findFragmentNavigator(), false)
                } else {
                    localDatabase.setRandomKeyboardEnabled(isChecked)
                }
            }
        }

        if (!subManager.hasProAccess()) {
            val paint: TextPaint = binding.passwordSettingsTitle.paint
            val width = paint.measureText(binding.passwordSettingsTitle.text.toString())
            val textShader: Shader = LinearGradient(
                0f,
                0f,
                width,
                0f,
                intArrayOf(Color.parseColor("#EF6161"), Color.parseColor("#F1AC44")),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            binding.passwordSettingsTitle.paint.shader = textShader
            binding.passwordSettingsCrystal.isVisible = true
        } else {
            binding.passwordSettingsTitle.paint.shader = null
            binding.passwordSettingsCrystal.isVisible = false
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            requireActivity().window.statusBarColor =
                ContextCompat.getColor(requireContext(), R.color.app_screen_bg)
            adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }
            updateLockLayout()
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    private fun startNotificationScreen(blockedPermission: Boolean) {
        val nowStatus = isNotificationsEnabled()
        (requireActivity() as MainActivity).waitForPermission {
            return@waitForPermission if (nowStatus) {
                !isNotificationsEnabled()
            } else {
                isNotificationsEnabled()
            }
        }

        serviceConfig.allowedAll = true
        serviceConfig.permissionScreenMain = false

        if (blockedPermission) {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            val uri = Uri.fromParts("package", requireContext().packageName, null)
            intent.data = uri
            startActivity(intent)
        } else {
            goToNotificationSettings(FService.NOTIFICATION_CHANNEL_ID, requireContext())
        }
    }

    private fun checkPermissions() {
        var isMiui = false
        CoroutineScope(Dispatchers.Default).launch {
            isMiui = FService.isMiui(requireContext().packageManager)
        }

        val isHideSwitchActive = isNotificationsEnabled()

        if (isHideSwitchActive && !firstPermissionLaunch && !binding.hideNotificationSwitch.isChecked) {
            adsManager.currentBannerKey = "hide_icon_banner"
            adsManager.currentInterstitialKey = "hide_icon"
            findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
        }

        binding.hideNotificationSwitch.isChecked = isHideSwitchActive
        binding.hideNotificationSwitch.setOnClickListener {
            val nowStatus = isNotificationsEnabled()
            binding.hideNotificationSwitch.isChecked =
                nowStatus

            if (subManager.hasProAccess()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(
                        requireContext(),
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    serviceConfig.allowedAll = true
                    serviceConfig.permissionScreenMain = false
                    pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    startNotificationScreen(false)
                }
            } else {
                subManager.showSubscriptionFragment(findFragmentNavigator(), false)
            }
        }

        if (!localDatabase.getAdminConfigured()) {
            localDatabase.setAdminConfigured(true)
            localDatabase.setAdminEnabled(dpm.isAdminActive(mDeviceAdminSample))
        }

        updateAdminHintAnim()

        val isAdminEnabled = isPermissionAdminEnabled()
        if (isAdminEnabled && !firstPermissionLaunch && !binding.adminSwitch.isChecked) {
            adsManager.currentBannerKey = "delete_security_banner"
            adsManager.currentInterstitialKey = "delete_security"
            findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
        }

        binding.adminSwitch.isChecked = isAdminEnabled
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
            findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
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
            findFragmentNavigator().navigate(ActivatedFragment(), slideAnim = true)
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
                    if (isMiui) {
                        XiaomiOptimizationHintActivity.showView(requireActivity() as MainActivity)
                    }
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
            binding.adminHint.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.light_green
                )
            )
        } else {
            binding.adminHint.startAnimation(
                AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.alpha_anim
                )
            )
            binding.adminHint.setTextColor(Color.parseColor("#EF6161"))
        }
    }

    private fun updateAutoStartHintAnim() {
        if (isPermission5Enabled()) {
            binding.autoStartHint.clearAnimation()
            binding.autoStartHint.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.light_green
                )
            )
        } else {
            binding.autoStartHint.startAnimation(
                AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.alpha_anim
                )
            )
            binding.autoStartHint.setTextColor(Color.parseColor("#EF6161"))
        }
    }

    private fun updateOptimizationHintAnim() {
        if (isPermission4Enabled()) {
            binding.disableOptimizationHint.clearAnimation()
            binding.disableOptimizationHint.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    R.color.light_green
                )
            )
        } else {
            binding.disableOptimizationHint.startAnimation(
                AnimationUtils.loadAnimation(
                    requireContext(),
                    R.anim.alpha_anim
                )
            )
            binding.disableOptimizationHint.setTextColor(Color.parseColor("#EF6161"))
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

    private fun goToNotificationSettings(channel: String?, context: Context) {
        val intent = Intent()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (channel != null) {
                intent.action = Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
                intent.putExtra(Settings.EXTRA_CHANNEL_ID, channel)
            } else {
                intent.action = Settings.ACTION_APP_NOTIFICATION_SETTINGS
            }
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            intent.action = "android.settings.APP_NOTIFICATION_SETTINGS"
            intent.putExtra("app_package", context.packageName)
            intent.putExtra("app_uid", context.applicationInfo.uid)
        }
        context.startActivity(intent)
    }

    private fun isNotificationsEnabled(): Boolean {
        val channelEnabled =
            isNotificationChannelEnabled(requireContext(), FService.NOTIFICATION_CHANNEL_ID)
        val pushEnabled =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        return channelEnabled && pushEnabled
    }

    private fun isNotificationChannelEnabled(context: Context, channelId: String?): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!TextUtils.isEmpty(channelId)) {
                val manager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = manager.getNotificationChannel(channelId)
                return channel?.importance != NotificationManager.IMPORTANCE_NONE
            }
            false
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
}