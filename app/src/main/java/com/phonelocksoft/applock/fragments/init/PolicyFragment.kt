package com.phonelocksoft.applock.fragments.init

import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.navigation.fragment.findNavController
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.phonelocksoft.applock.NavGraphDirections
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentPolicyBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PolicyFragment : Fragment() {
    private lateinit var binding: FragmentPolicyBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentPolicyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.white)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.desc1.movementMethod = LinkMovementMethod()
        binding.desc2.movementMethod = LinkMovementMethod()

        binding.desc1.translationX = -500f
        binding.desc1.alpha = 0f

        binding.desc2.translationX = 500f
        binding.desc2.alpha = 0f

        binding.desc3.translationX = -500f
        binding.desc3.alpha = 0f

        binding.startBtn.translationY = 100f
        binding.startBtn.alpha = 0f

        binding.desc1.animate()
            .translationX(0f)
            .alpha(1f)
            .setDuration(666L)
            .withEndAction {
                binding.desc2.animate()
                    .translationX(0f)
                    .alpha(1f)
                    .setDuration(666L)
                    .withEndAction {
                        binding.desc3.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(666L)
                            .withEndAction {
                                binding.startBtn.animate()
                                    .translationY(0f)
                                    .alpha(1f)
                                    .setDuration(666L)
                                    .start()
                            }.start()
                    }.start()
            }.start()

        binding.startBtn.setOnClickListener {
            findFragmentNavigator().navigate(CreatePasswordFragment(), true)
            localDatabase.setInitCompleted()
        }

        Firebase.analytics.logEvent("vtoroy_ekran_posle_ustanovki", null)
        Log.d("Analytics", "Log event: vtoroy_ekran_posle_ustanovki")
    }
}