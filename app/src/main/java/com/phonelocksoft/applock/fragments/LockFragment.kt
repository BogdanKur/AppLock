package com.phonelocksoft.applock.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.NavGraphDirections
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.databinding.FragmentLockBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.views.LockView
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class LockFragment : Fragment() {
    private lateinit var binding: FragmentLockBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var config: ServiceConfig

    private val model: MainViewModel by activityViewModels()

    private lateinit var lockView: LockView

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentLockBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.white)
        lockView = LockView(
            binding.lockLayout,
            localDatabase,
            viewLifecycleOwner.lifecycleScope,
            model.lockedPackage,
            requireActivity(),
            {
                onUnlock()
            },
            {
                onPasswordReset()
            }
        )
        lockView.init()
    }

    private fun onUnlock() {
        findNavController().popBackStack()
        findNavController().navigate(R.id.app_list_fragment)
    }

    private fun onPasswordReset() {
        localDatabase.resetPassword()
        (requireActivity() as MainActivity).showNotification(getString(R.string.correct_answer))
        findNavController().popBackStack()
        findNavController().navigate(NavGraphDirections.startCreatePasswordFragment())
    }
}