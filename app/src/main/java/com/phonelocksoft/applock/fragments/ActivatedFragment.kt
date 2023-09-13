package com.phonelocksoft.applock.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.google.android.gms.ads.AdView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentActivatedBinding
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ActivatedFragment : Fragment() {
    private lateinit var binding: FragmentActivatedBinding

    @Inject
    lateinit var adsManager: AdsManager
    private var adView: AdView? = null

    @Inject
    lateinit var serviceConfig: ServiceConfig

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentActivatedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.backBtn.setOnClickListener {
            findFragmentNavigator().popBackStack()
        }

        adsManager.getBannerAds(adsManager.currentBannerKey)?.let {
            it.parent?.let { parent ->
                (parent as ViewGroup).removeView(it)
            }

            adView = it
            it.id = View.generateViewId()

            val set = ConstraintSet()
            binding.rootLayout.addView(
                it
            )
            set.clone(binding.rootLayout)
            set.connect(
                it.id,
                ConstraintSet.TOP,
                binding.activatedText.id,
                ConstraintSet.BOTTOM,
                requireContext().dpToPx(80)
            )
            set.connect(
                it.id,
                ConstraintSet.START,
                binding.rootLayout.id,
                ConstraintSet.START,
                0
            )
            set.connect(
                it.id,
                ConstraintSet.END,
                binding.rootLayout.id,
                ConstraintSet.END,
                0
            )
            set.applyTo(binding.rootLayout)
        }

        adsManager.showInterstitial(adsManager.currentInterstitialKey, requireActivity())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (adView != null) {
            binding.rootLayout.removeView(adView)
        }
    }

    private fun Context.dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}