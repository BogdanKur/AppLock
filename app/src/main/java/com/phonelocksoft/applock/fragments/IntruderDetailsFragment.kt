package com.phonelocksoft.applock.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.databinding.FragmentIntruderDetailsBinding
import com.phonelocksoft.applock.db.LocalDatabase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class IntruderDetailsFragment : Fragment() {
    private lateinit var binding: FragmentIntruderDetailsBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentIntruderDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    companion object {
        const val INTRUDER_UUID = "INTRUDER_UUID"
    }
}