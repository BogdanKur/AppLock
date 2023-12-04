package com.phonelocksoft.applock.fragments

import android.content.Context
import android.net.ConnectivityManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.bumptech.glide.Glide
import com.bumptech.glide.load.MultiTransformation
import com.bumptech.glide.request.RequestOptions
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentIntruderDetailsBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText
import dagger.hilt.android.AndroidEntryPoint
import jp.wasabeef.glide.transformations.CropSquareTransformation
import jp.wasabeef.glide.transformations.RoundedCornersTransformation
import jp.wasabeef.glide.transformations.gpu.PixelationFilterTransformation
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class IntruderDetailsFragment : Fragment() {
    private lateinit var binding: FragmentIntruderDetailsBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var subManager: SubManager

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            initUi()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentIntruderDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    private fun initUi() {
        val currentUuid = requireArguments().getString(
            INTRUDER_UUID
        )
        val intruder = localDatabase.getIntruders().first {
            it.uuid == currentUuid
        }

        val density = resources.displayMetrics.density
        val multi = if (!requireArguments().getBoolean(INTRUDER_UNLOCKED) && !intruder.unlocked) {
            MultiTransformation(
                CropSquareTransformation(),
                PixelationFilterTransformation(20.0f),
                RoundedCornersTransformation(
                    (15 * density).toInt(),
                    0,
                    RoundedCornersTransformation.CornerType.ALL
                )
            )
        } else {
            MultiTransformation(
                CropSquareTransformation(),
                RoundedCornersTransformation(
                    (15 * density).toInt(),
                    0,
                    RoundedCornersTransformation.CornerType.ALL
                )
            )
        }
        Glide.with(binding.image).load(intruder.image)
            .apply(RequestOptions.bitmapTransform(multi))
            .into(binding.image)

        Glide.with(binding.appIcon).load(intruder.appIcon).into(binding.appIcon)

        binding.appNameText.text = intruder.appName
        binding.countText.text = intruder.count.toString()

        val date =
            SimpleDateFormat(
                "dd MMMM yyyy",
                Locale.getDefault()
            ).format(intruder.timestamp)

        val time =
            SimpleDateFormat(
                "HH:mm:ss",
                Locale.getDefault()
            ).format(intruder.timestamp)

        binding.dateText.text = date
        binding.timeText.text = time

        binding.seeBtn.isVisible =
            !requireArguments().getBoolean(INTRUDER_UNLOCKED) && !intruder.unlocked
        binding.adHint.isVisible = !subManager.hasProAccess() && binding.seeBtn.isVisible

        binding.unlockInProBtn.isVisible = !subManager.hasProAccess() && binding.seeBtn.isVisible
        binding.seeBtn.updateLayoutParams<ConstraintLayout.LayoutParams> {
            bottomMargin = if (!subManager.hasProAccess()) {
                0
            } else {
                (35 * resources.displayMetrics.density).toInt()
            }
        }

        if (requireArguments().getBoolean(INTRUDER_UNLOCKED)) {
            unlockIntruder()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.backText.doOnPreDraw {
            setupBackText(binding.backText, binding.headerTitle)
        }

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

        binding.unlockInProBtn.setOnClickListener {
            subManager.showSubscriptionFragment(findFragmentNavigator(), false)
        }

        binding.seeBtn.setOnClickListener {
            if (subManager.hasProAccess()) {
                unlockImage()
            } else {
                if (requireContext().isNetworkConnected()) {
                    if (adsManager.hasRewarded("ads_for_show_intruder")) {
                        adsManager.showRewarded("ads_for_show_intruder", requireActivity(), true) {
                            unlockImage()
                        }
                    } else {
                        unlockImage()
                    }
                } else {
                    showNoInternetConnection()
                }
            }
        }

        val currentUuid = requireArguments().getString(
            INTRUDER_UUID
        )
        binding.actionText.setOnClickListener {
            localDatabase.setIntruders(
                localDatabase.getIntruders().filter { it.uuid != currentUuid })
            findFragmentNavigator().popBackStack()
        }

        initUi()
    }

    private fun unlockImage() {
        val density = resources.displayMetrics.density
        val currentUuid = requireArguments().getString(
            INTRUDER_UUID
        )
        val intruder = localDatabase.getIntruders().first {
            it.uuid == currentUuid
        }

        binding.seeBtn.isVisible = false
        binding.unlockInProBtn.isVisible = false
        binding.adHint.isVisible = false

        val multiClear = MultiTransformation(
            CropSquareTransformation(),
            RoundedCornersTransformation(
                (15 * density).toInt(),
                0,
                RoundedCornersTransformation.CornerType.ALL
            )
        )
        Glide.with(binding.image).load(intruder.image)
            .apply(RequestOptions.bitmapTransform(multiClear))
            .into(binding.image)
        unlockIntruder()
    }

    private fun unlockIntruder() {
        val currentUuid = requireArguments().getString(
            INTRUDER_UUID
        )
        val intruder = localDatabase.getIntruders().first {
            it.uuid == currentUuid
        }
        localDatabase.setIntruders(
            localDatabase.getIntruders().filter { it.uuid != currentUuid } + listOf(
                intruder.copy(
                    unlocked = true
                )
            ))
    }

    private fun showNoInternetConnection() {
        TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
        binding.noInternetLayout.isVisible = true
        binding.yesTextAlert.setOnClickListener {
            TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
            binding.noInternetLayout.isVisible = false
        }
    }

    companion object {
        const val INTRUDER_UUID = "INTRUDER_UUID"
        const val INTRUDER_UNLOCKED = "INTRUDER_UNLOCKED"

        fun Context.isNetworkConnected(): Boolean {
            val cm =
                getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?
            return cm!!.activeNetworkInfo != null && cm.activeNetworkInfo!!.isConnected
        }
    }
}