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
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.NavGraphDirections
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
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

    private lateinit var permissionPrefs: SharedPreferences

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

        updateLockLayout()

        binding.fingerprintCard.isVisible = requireContext().isFingerprintAvailable()
        binding.biometricSwitch.isChecked = localDatabase.isUseBiometric()
        binding.biometricSwitch.setOnClickListener {
            localDatabase.setUseBiometric(!localDatabase.isUseBiometric())
            binding.biometricSwitch.isChecked = localDatabase.isUseBiometric()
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
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    private fun checkPermissions() {
        binding.adminSwitch.isChecked = isPermission2Enabled()
        binding.adminPermissionLayout.setOnClickListener {
            val mDeviceAdminSample =
                ComponentName(requireContext(), MyDeviceAdminReceiver::class.java)
            if (!isPermission2Enabled()) {
                (requireActivity() as MainActivity).showToastHint(getString(R.string.give_admin_permission))
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermission2Enabled()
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
                val mDPM =
                    requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                mDPM.removeActiveAdmin(mDeviceAdminSample)
                binding.adminSwitch.isChecked = false
            }
        }

        binding.autostartSwitch.isChecked = isPermission5Enabled()
        binding.autostartPermissionLayout.setOnClickListener {
            if (!isPermission5Enabled()) {
                permissionPrefs.edit { putBoolean("autoStartSet", true) }
                val helper = AutoStartHelper.getInstance()
                helper.getAutoStartPermission(requireContext(), false)
                helper.readyIntent?.let {
                    allowIntent(it)
                }
                helper.getAutoStartPermission(requireContext(), true)
            } else {
                permissionPrefs.edit { putBoolean("autoStartSet", false) }
            }
            checkPermissions()
        }

        binding.optimizationSwitch.isChecked = isPermission4Enabled()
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
                }
            } else {
                permissionPrefs.edit { putBoolean("optimizationSet", false) }
            }
            checkPermissions()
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

    private fun isPermission2Enabled(): Boolean {
        val dpm =
            requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val list = dpm.activeAdmins ?: return false
        return list.any { it.packageName == requireContext().packageName }
    }

    private fun isPermission4Enabled(): Boolean {
        return permissionPrefs.getBoolean("optimizationSet", false)
    }

    private fun isPermission5Enabled() = permissionPrefs.getBoolean("autoStartSet", false)
}