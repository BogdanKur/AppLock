package com.phonelocksoft.applock.fragments.paywall

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.text.underline
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.marginStart
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentPayWall3Binding
import com.phonelocksoft.applock.fragments.paywall.PayWall1Fragment.Companion.calculateOverlayBtnOffset
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class PayWall3Fragment : Fragment() {
    private val TAG = "PayWall3Fragment"
    private lateinit var binding: FragmentPayWall3Binding

    @Inject
    lateinit var subManager: SubManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentPayWall3Binding.inflate(inflater, container, false)
        return binding.root
    }

    private var selectedPeriod = 0

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor = Color.TRANSPARENT

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }
        binding.icClose.setOnClickListener {
            subManager.closeSubscriptionFragment(findFragmentNavigator())
            if (subManager.afterLockedNTimes) {
                adsManager.showInterstitial(
                    "ad_after_n_lockout_notifications",
                    requireActivity(),
                    false,
                    lockAfter = true
                )
            } else {
                adsManager.showInterstitial(
                    "ad_show_after_paywall",
                    requireActivity(),
                    lockAfter = true
                )
            }
        }

        selectedPeriod = Firebase.remoteConfig.getLong("pay_wall_3_default_card").toInt()

        if (subManager.monthOffering != null && subManager.yearOffering != null && subManager.weekOffering != null) {
            syncCards()
        } else {
            subManager.closeSubscriptionFragment(findFragmentNavigator())
            return
        }

        binding.scrollView.viewTreeObserver.addOnScrollChangedListener {
            updateContinueBtn()
        }

        binding.restorePurchaseText.text = SpannableStringBuilder().underline {
            append(getString(R.string.restore_purchase))
        }
        binding.restorePurchaseTextOverlay.text = SpannableStringBuilder().underline {
            append(getString(R.string.restore_purchase))
        }
        binding.restorePurchaseText.setOnClickListener {
            Purchases.sharedInstance.restorePurchasesWith {
                subManager.updateCustomerInfo(it)
                if (subManager.hasProAccess()) {
                    subManager.closeSubscriptionFragment(findFragmentNavigator())
                }
            }
        }
        binding.restorePurchaseTextOverlay.setOnClickListener {
            Purchases.sharedInstance.restorePurchasesWith {
                subManager.updateCustomerInfo(it)
                if (subManager.hasProAccess()) {
                    subManager.closeSubscriptionFragment(findFragmentNavigator())
                }
            }
        }
        binding.continueBtn.setOnClickListener {
            purchase()
        }
        binding.continueBtnOverlay.setOnClickListener {
            purchase()
        }

        binding.root.doOnPreDraw {
            binding.continueBtnOverlay.updateLayoutParams<ConstraintLayout.LayoutParams> {
                bottomMargin = calculateOverlayBtnOffset(binding.root)
            }
            binding.continueBtnOverlay.doOnPreDraw {
                updateContinueBtn()
                initScroll()
            }
            val width = listOf(
                binding.text1,
                binding.text2,
                binding.text3,
                binding.text4,
                binding.text5,
            ).maxOf { it.width } + binding.acceptIcon1.width + binding.text1.marginStart
            val screenWidth = resources.displayMetrics.widthPixels
            val percent = (screenWidth - width).toFloat() / screenWidth / 2f
            binding.vertLine.updateLayoutParams<ConstraintLayout.LayoutParams> {
                guidePercent = percent
            }
        }

        binding.continueBtn.text =
            if (Firebase.remoteConfig.getLong("pay_wall_button_text_type") == 1L) getString(R.string.continue_text) else getString(
                R.string.start_trial_period
            )
        binding.continueBtnOverlay.text =
            if (Firebase.remoteConfig.getLong("pay_wall_button_text_type") == 1L) getString(R.string.continue_text) else getString(
                R.string.start_trial_period
            )
    }

    private fun initScroll() {
        val loc = IntArray(2)
        binding.continueBtn.getLocationOnScreen(loc)

        val loc2 = IntArray(2)
        binding.continueBtnOverlay.getLocationOnScreen(loc2)

        binding.scrollView.scrollBy(0, loc[1] - loc2[1])

        binding.scrollContainer.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top + loc[1] - loc2[1]
            )
            insets
        }
    }

    private fun purchase() {
        serviceConfig.allowedAll = true
        Purchases.sharedInstance.purchaseWith(
            PurchaseParams.Builder(
                requireActivity(),
                when (selectedPeriod) {
                    1 -> subManager.weekOffering!!.googlePackage
                    2 -> subManager.monthOffering!!.googlePackage
                    else -> subManager.yearOffering!!.googlePackage
                }
            ).build(),
            onSuccess = { _, customerInfo ->
                subManager.updateCustomerInfo(customerInfo)
                subManager.logPurchaseCreated()
                if (subManager.hasProAccess()) {
                    subManager.closeSubscriptionFragment(findFragmentNavigator())
                }

                Firebase.analytics.logEvent("made_any_subscription", null)
                Log.d("Analytics", "Log event: made_any_subscription")

                when (selectedPeriod) {
                    1 -> {
                        Firebase.analytics.logEvent("made_1_week_subscription", null)
                        Log.d("Analytics", "Log event: made_1_week_subscription")

                        Firebase.analytics.logEvent("made_1_week_subscription_paywall_3", null)
                        Log.d("Analytics", "Log event: made_1_week_subscription_paywall_3")
                    }
                    2 -> {
                        Firebase.analytics.logEvent("made_1_year_subscription", null)
                        Log.d("Analytics", "Log event: made_1_year_subscription")

                        Firebase.analytics.logEvent("made_1_year_subscription_paywall_3", null)
                        Log.d("Analytics", "Log event: made_1_year_subscription_paywall_3")
                    }
                    else -> {
                        Firebase.analytics.logEvent("made_1_month_subscription", null)
                        Log.d("Analytics", "Log event: made_1_month_subscription")

                        Firebase.analytics.logEvent("made_1_month_subscription_paywall_3", null)
                        Log.d("Analytics", "Log event: made_1_month_subscription_paywall_3")
                    }
                }
            }
        )
    }

    private fun updateContinueBtn() {
        val loc = IntArray(2)
        binding.continueBtn.getLocationOnScreen(loc)

        val loc2 = IntArray(2)
        binding.continueBtnOverlay.getLocationOnScreen(loc2)

        if (loc[1] > loc2[1]) {
            binding.continueBtnOverlay.visibility = View.VISIBLE
            binding.continueGradientOverlay.visibility = View.VISIBLE
            binding.restorePurchaseTextOverlay.visibility = View.VISIBLE
            binding.descriptionOverlay.visibility = View.VISIBLE
            binding.backgroundOverlay.visibility = View.VISIBLE
            binding.continueBtn.visibility = View.INVISIBLE
        } else {
            binding.continueBtnOverlay.visibility = View.INVISIBLE
            binding.continueGradientOverlay.visibility = View.INVISIBLE
            binding.restorePurchaseTextOverlay.visibility = View.INVISIBLE
            binding.descriptionOverlay.visibility = View.INVISIBLE
            binding.backgroundOverlay.visibility = View.INVISIBLE
            binding.continueBtn.visibility = View.VISIBLE
        }
    }

    private fun syncCards() {
        val desc = when (selectedPeriod) {
            1 -> {
                "${getDaysDesc(subManager.weekOffering!!.freeDays)}, ${
                    getString(
                        R.string.then
                    )
                } ${subManager.weekOffering!!.priceString} ${getString(R.string.per_week)}"
            }
            2 -> {
                "${getDaysDesc(subManager.monthOffering!!.freeDays)}, ${
                    getString(
                        R.string.then
                    )
                } ${subManager.monthOffering!!.priceString} ${getString(R.string.per_month)}"
            }

            else -> {
                "${getDaysDesc(subManager.yearOffering!!.freeDays)}, ${
                    getString(
                        R.string.then
                    )
                } ${subManager.yearOffering!!.priceString} ${getString(R.string.per_year)}"
            }
        } + "\n" + getString(R.string.cancel_anytime)
        binding.subDesc.text = desc

        val isThreeDaysTrial = selectedPeriod == 1 && subManager.weekOffering!!.freeDays == 3
                || selectedPeriod == 2 && subManager.monthOffering!!.freeDays == 3
                || selectedPeriod == 3 && subManager.yearOffering!!.freeDays == 3

        binding.description.text =
            if (isThreeDaysTrial) {
                getString(R.string.three_days_purchase_description)
            } else {
                getString(R.string.seven_days_purchase_description)
            }
        binding.descriptionOverlay.text =
            if (isThreeDaysTrial) {
                getString(R.string.three_days_purchase_description)
            } else {
                getString(R.string.seven_days_purchase_description)
            }
    }

    private fun getDaysDesc(days: Int) = when (days) {
        3 -> getString(R.string.three_days_trial)
        else -> getString(R.string.seven_days_trial)
    }
}