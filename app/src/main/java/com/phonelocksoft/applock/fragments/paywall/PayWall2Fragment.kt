package com.phonelocksoft.applock.fragments.paywall

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.text.underline
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentPayWall2Binding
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
class PayWall2Fragment : Fragment() {
    private val TAG = "PayWall2Fragment"
    private lateinit var binding: FragmentPayWall2Binding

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
        binding = FragmentPayWall2Binding.inflate(inflater, container, false)
        return binding.root
    }

    enum class SelectedSub {
        WEEK,
        MONTH,
        YEAR
    }

    private var selectedSub = SelectedSub.YEAR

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
        binding.scrollContainer.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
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

        selectedSub = when (Firebase.remoteConfig.getLong("pay_wall_2_default_card")) {
            1L -> SelectedSub.WEEK
            2L -> SelectedSub.MONTH
            else -> SelectedSub.YEAR
        }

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
            }
        }

        binding.continueBtn.text =
            if (Firebase.remoteConfig.getLong("pay_wall_button_text_type") == 1L || subManager.monthOffering!!.freeDays == 0 || subManager.yearOffering!!.freeDays == 0) getString(
                R.string.continue_text
            ) else getString(
                R.string.start_trial_period
            )
        binding.continueBtnOverlay.text =
            if (Firebase.remoteConfig.getLong("pay_wall_button_text_type") == 1L || subManager.monthOffering!!.freeDays == 0 || subManager.yearOffering!!.freeDays == 0) getString(
                R.string.continue_text
            ) else getString(
                R.string.start_trial_period
            )
    }

    private fun purchase() {
        serviceConfig.allowedAll = true
        Purchases.sharedInstance.purchaseWith(
            PurchaseParams.Builder(
                requireActivity(),
                when (selectedSub) {
                    SelectedSub.WEEK -> subManager.weekOffering!!.googlePackage
                    SelectedSub.MONTH -> subManager.monthOffering!!.googlePackage
                    SelectedSub.YEAR -> subManager.yearOffering!!.googlePackage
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

                when (selectedSub) {
                    SelectedSub.YEAR -> {
                        Firebase.analytics.logEvent("made_1_year_subscription", null)
                        Log.d("Analytics", "Log event: made_1_year_subscription")

                        Firebase.analytics.logEvent("made_1_year_subscription_paywall_2", null)
                        Log.d("Analytics", "Log event: made_1_year_subscription_paywall_2")
                    }

                    SelectedSub.MONTH -> {
                        Firebase.analytics.logEvent("made_1_month_subscription", null)
                        Log.d("Analytics", "Log event: made_1_month_subscription")

                        Firebase.analytics.logEvent("made_1_month_subscription_paywall_2", null)
                        Log.d("Analytics", "Log event: made_1_month_subscription_paywall_2")
                    }


                    SelectedSub.WEEK -> {
                        Firebase.analytics.logEvent("made_1_week_subscription", null)
                        Log.d("Analytics", "Log event: made_1_week_subscription")

                        Firebase.analytics.logEvent("made_1_week_subscription_paywall_2", null)
                        Log.d("Analytics", "Log event: made_1_week_subscription_paywall_2")
                    }

                    else -> {
                        Firebase.analytics.logEvent("made_lifetime_paywall_2", null)
                        Log.d("Analytics", "Log event: made_lifetime_paywall_2")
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
        val density = resources.displayMetrics.density
        val activeWidth = 4.5 * density

        val activePurchaseBorder =
            ContextCompat.getColor(requireContext(), R.color.pay_wall_2_active_border)
        val activePurchaseColor =
            ContextCompat.getColor(requireContext(), R.color.pay_wall_2_active_color)
        val activeSaveColor =
            ContextCompat.getColor(requireContext(), R.color.pay_wall_2_save_active_color)
        val activeSaveTextColor = Color.WHITE

        binding.yearCard.strokeWidth = activeWidth.toInt()
        binding.yearCard.strokeColor = activePurchaseBorder
        binding.yearCardBg.setImageDrawable(
            ColorDrawable(activePurchaseColor)
        )

        binding.yearHeaderImage.setImageResource(R.drawable.pay_wall_2_year_bg_active)

        val offering = when(selectedSub) {
            SelectedSub.WEEK -> subManager.weekOffering!!
            SelectedSub.MONTH -> subManager.monthOffering!!
            else -> subManager.yearOffering!!
        }

        binding.yearPrice.text = offering.priceString
        val savePercent = 35
        binding.yearSaveText.text = "SAVE ${savePercent}%"

        binding.yearSaveCard.setCardBackgroundColor(activeSaveColor)
        binding.yearSaveText.setTextColor(activeSaveTextColor)
        binding.yearDesc.text = when(selectedSub) {
            SelectedSub.WEEK -> getString(R.string.week)
            SelectedSub.MONTH -> getString(R.string.month)
            else -> getString(R.string.year)
        }

        if (subManager.monthOffering!!.freeDays != 0 && subManager.yearOffering!!.freeDays != 0 && subManager.weekOffering!!.freeDays != 0) {
            val desc = when (selectedSub) {
                SelectedSub.MONTH -> {
                    "${getDaysDesc(subManager.monthOffering!!.freeDays)}, ${
                        getString(
                            R.string.then
                        )
                    } ${subManager.monthOffering!!.priceString} ${getString(R.string.per_month)}" + "\n" + getString(
                        R.string.cancel_anytime
                    )
                }

                SelectedSub.YEAR -> {
                    "${getDaysDesc(subManager.yearOffering!!.freeDays)}, ${
                        getString(
                            R.string.then
                        )
                    } ${subManager.yearOffering!!.priceString} ${getString(R.string.per_year)}" + "\n" + getString(
                        R.string.cancel_anytime
                    )
                }

                SelectedSub.WEEK -> {
                    "${getDaysDesc(subManager.weekOffering!!.freeDays)}, ${
                        getString(
                            R.string.then
                        )
                    } ${subManager.weekOffering!!.priceString} ${getString(R.string.per_week)}" + "\n" + getString(
                        R.string.cancel_anytime
                    )
                }
            }
            binding.subDesc.text = desc
        } else {
            val desc = when (selectedSub) {
                SelectedSub.MONTH -> {
                    "${subManager.monthOffering!!.priceString} ${getString(R.string.per_month)}" + "\n" + getString(
                        R.string.cancel_anytime
                    )
                }

                SelectedSub.YEAR -> {
                    "${subManager.yearOffering!!.priceString} ${getString(R.string.per_year)}" + "\n" + getString(
                        R.string.cancel_anytime
                    )
                }

                SelectedSub.WEEK -> {
                    "${subManager.weekOffering!!.priceString} ${getString(R.string.per_week)}" + "\n" + getString(
                        R.string.cancel_anytime
                    )
                }
            }
            binding.subDesc.text = desc
        }

        val isThreeDaysTrial = selectedSub == SelectedSub.WEEK && subManager.weekOffering!!.freeDays == 3
                ||selectedSub == SelectedSub.MONTH && subManager.monthOffering!!.freeDays == 3
                || selectedSub == SelectedSub.YEAR && subManager.yearOffering!!.freeDays == 3

        val isSevenDaysTrial = selectedSub == SelectedSub.WEEK && subManager.weekOffering!!.freeDays == 7
                ||selectedSub == SelectedSub.MONTH && subManager.monthOffering!!.freeDays == 7
                || selectedSub == SelectedSub.YEAR && subManager.yearOffering!!.freeDays == 7

        val isZeroDaysTrial = selectedSub == SelectedSub.WEEK && subManager.weekOffering!!.freeDays == 0
                ||selectedSub == SelectedSub.MONTH && subManager.monthOffering!!.freeDays == 0
                || selectedSub == SelectedSub.YEAR && subManager.yearOffering!!.freeDays == 0

        binding.description.text =
            if (isThreeDaysTrial) {
                getString(R.string.three_days_purchase_description)
            } else if (isSevenDaysTrial) {
                getString(R.string.seven_days_purchase_description)
            } else if (isZeroDaysTrial) {
                getString(R.string.zero_days_purchase_description)
            } else {
                getString(R.string.lifetime_purchase_description)
            }
        binding.descriptionOverlay.text =
            if (isThreeDaysTrial) {
                getString(R.string.three_days_purchase_description)
            } else if (isSevenDaysTrial) {
                getString(R.string.seven_days_purchase_description)
            } else if (isZeroDaysTrial) {
                getString(R.string.zero_days_purchase_description)
            } else {
                getString(R.string.lifetime_purchase_description)
            }
    }

    private fun getDaysDesc(days: Int) = when (days) {
        3 -> getString(R.string.three_days_trial)
        else -> getString(R.string.seven_days_trial)
    }
}