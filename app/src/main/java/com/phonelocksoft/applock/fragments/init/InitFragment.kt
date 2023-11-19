package com.phonelocksoft.applock.fragments.init

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentInitBinding
import com.phonelocksoft.applock.fragments.paywall.PayWall1Fragment
import com.phonelocksoft.applock.fragments.paywall.PayWall2Fragment
import com.phonelocksoft.applock.fragments.paywall.PayWall3Fragment
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class InitFragment : Fragment() {
    private lateinit var binding: FragmentInitBinding

    private val model: MainViewModel by activityViewModels()
    private var bottomInset = 0

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentInitBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.white)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            bottomInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            insets
        }

        binding.startBtn.setOnClickListener {
            findFragmentNavigator().navigate(PolicyFragment(), true)
        }

        Firebase.analytics.logEvent("pervyy_ekran_posle_ustanovk", null)
        Log.d("Analytics", "Log event: pervyy_ekran_posle_ustanovk")

        binding.root.doOnPreDraw {
            val loc = IntArray(2)
            binding.startBtn.getLocationOnScreen(loc)
            model.offerBtnBottomMargin =
                binding.root.height - (loc[1] + binding.startBtn.height) - bottomInset
            animate()
        }
    }

    private fun animate() {
        binding.logo.alpha = 0f

        binding.title.translationY = -100f
        binding.title.alpha = 0f

        binding.desc1.translationX = -500f
        binding.desc1.alpha = 0f

        binding.desc2.translationX = 500f
        binding.desc2.alpha = 0f

        binding.startBtn.translationY = 100f
        binding.startBtn.alpha = 0f

        binding.logo.animate()
            .alpha(1f)
            .setDuration(666L)
            .withEndAction {
                binding.title.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(666L)
                    .withEndAction {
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
                                        binding.startBtn.animate()
                                            .translationY(0f)
                                            .alpha(1f)
                                            .setDuration(666L)
                                            .start()
                                    }.start()
                            }.start()
                    }.start()
            }.start()
    }
}