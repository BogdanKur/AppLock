package com.phonelocksoft.applock.fragments

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentSettingsBinding
import com.phonelocksoft.applock.utils.setupBottomNavigation
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SettingsFragment : Fragment() {
    private lateinit var binding: FragmentSettingsBinding

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupBottomNavigation(binding.bottomNavigation)

        binding.languageCard.setOnClickListener {
            findNavController().navigate(R.id.choose_language_fragment)
        }
    }
}