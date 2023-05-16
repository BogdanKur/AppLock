package com.phonelocksoft.applock.fragments

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.NavGraphDirections
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentSettingsBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.LockType
import com.phonelocksoft.applock.utils.setupBottomNavigation
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SettingsFragment : Fragment() {
    private lateinit var binding: FragmentSettingsBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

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
        requireActivity().window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        setupBottomNavigation(binding.bottomNavigation)

        binding.languageCard.setOnClickListener {
            findNavController().navigate(R.id.choose_language_fragment)
        }

        updateLockLayout()

        val biometricManager = BiometricManager.from(requireContext())
        val hasBiometric =
            biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL) ==
                    BiometricManager.BIOMETRIC_SUCCESS

        binding.fingerprintCard.isVisible = hasBiometric
        binding.biometricSwitch.setImageResource(if (localDatabase.isUseBiometric()) R.drawable.ic_switch_active else R.drawable.ic_switch_inactive)
        binding.biometricSwitch.setOnClickListener {
            localDatabase.setUseBiometric(!localDatabase.isUseBiometric())
            binding.biometricSwitch.setImageResource(if (localDatabase.isUseBiometric()) R.drawable.ic_switch_active else R.drawable.ic_switch_inactive)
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
                    findNavController().navigate(NavGraphDirections.startCreatePasswordFragment(LockType.PIN.value))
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
                    findNavController().navigate(NavGraphDirections.startCreatePasswordFragment(LockType.KEY.value))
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
            findNavController().navigate(
                NavGraphDirections.startCreatePasswordFragment(
                    lockType.value
                )
            )
        }
    }
}