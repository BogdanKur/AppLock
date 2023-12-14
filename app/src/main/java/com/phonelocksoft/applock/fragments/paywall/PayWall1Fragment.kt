package com.phonelocksoft.applock.fragments.paywall

import android.animation.Animator
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.text.underline
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.adapters.PayWall1Adapter
import com.phonelocksoft.applock.adapters.PayWall1DescAdapter
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentPayWall1Binding
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs


@AndroidEntryPoint
class PayWall1Fragment : Fragment() {
    private val TAG = "PayWall1Fragment"
    private lateinit var binding: FragmentPayWall1Binding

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
        binding = FragmentPayWall1Binding.inflate(inflater, container, false)
        return binding.root
    }

    private var isYearActive = true
    private var prevPositionOffset = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor = Color.TRANSPARENT

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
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

        isYearActive = Firebase.remoteConfig.getLong("pay_wall_1_default_card") == 2L

        binding.imagePager.adapter = PayWall1Adapter()
        binding.imagePager.offscreenPageLimit = 2

        binding.descPager.adapter = PayWall1DescAdapter()
        binding.descPager.offscreenPageLimit = 2

        val initPos = Int.MAX_VALUE / 2 - (Int.MAX_VALUE / 2) % 5
        binding.imagePager.setCurrentItem(initPos, false)
        binding.descPager.setCurrentItem(initPos, false)
        updateDots(initPos % 5)

        val screenWidth = resources.displayMetrics.widthPixels
        val density = resources.displayMetrics.density
        val imageSize = (density * 97).toInt()
        val nextItemVisiblePx = (screenWidth - imageSize) / 2
        val pageTransformer =
            ViewPager2.PageTransformer { page: View, position: Float ->
                page.translationX = -(screenWidth - imageSize - (9 * density).toInt()) * position
                page.scaleX = 1 - (0.4f * abs(position))
                page.scaleY = 1 - (0.4f * abs(position))
                page.alpha = 1f - (0.7f * abs(position))
            }
        binding.imagePager.setPageTransformer(pageTransformer)
        val itemDecoration = HorizontalMarginItemDecoration(
            nextItemVisiblePx
        )
        binding.imagePager.addItemDecoration(itemDecoration)

        binding.imagePager.registerOnPageChangeCallback(object : OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                updateDots(position % 5)
            }

            override fun onPageScrolled(
                position: Int,
                positionOffset: Float,
                positionOffsetPixels: Int
            ) {
                super.onPageScrolled(position, positionOffset, positionOffsetPixels)
                if (positionOffset == 0f) {
                    binding.descPager.endFakeDrag()
                    binding.descPager.setCurrentItem(position, false)
                    prevPositionOffset = 0f
                } else {
                    val posOffset = if (position != binding.descPager.currentItem) {
                        (5 - 1) + positionOffset
                    } else {
                        positionOffset
                    }
                    binding.descPager.beginFakeDrag()
                    val offset = (posOffset - prevPositionOffset) * binding.descPager.width
                    binding.descPager.fakeDragBy(-offset)
                    prevPositionOffset = posOffset
                }
            }
        })

        val scrollJob = viewLifecycleOwner.lifecycleScope.launch {
            while (true) {
                delay(1500L)
                binding.imagePager.setCurrentItem(binding.imagePager.currentItem + 1, 500L)
            }
        }

        binding.descTouchHandler.setOnTouchListener { v, event ->
            scrollJob.cancel()
            val deltaX = ((97 + 14) * resources.displayMetrics.density).toInt()
            event.setLocation(event.x - deltaX, event.y)
            return@setOnTouchListener binding.imagePager.dispatchTouchEvent(event)
        }
        binding.imageTouchHandler.setOnTouchListener { v, event ->
            scrollJob.cancel()
            return@setOnTouchListener binding.imagePager.dispatchTouchEvent(event)
        }

        binding.monthCard.setOnClickListener {
            isYearActive = false
            syncCards()
        }
        binding.yearCard.setOnClickListener {
            isYearActive = true
            syncCards()
        }

        if (subManager.monthOffering != null && subManager.yearOffering != null) {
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
            if (Firebase.remoteConfig.getLong("pay_wall_button_text_type") == 1L) getString(R.string.continue_text) else getString(
                R.string.start_trial_period
            )
        binding.continueBtnOverlay.text =
            if (Firebase.remoteConfig.getLong("pay_wall_button_text_type") == 1L) getString(R.string.continue_text) else getString(
                R.string.start_trial_period
            )
    }

    private fun purchase() {
        serviceConfig.allowedAll = true
        Purchases.sharedInstance.purchaseWith(
            PurchaseParams.Builder(
                requireActivity(),
                if (isYearActive) subManager.yearOffering!!.googlePackage else subManager.monthOffering!!.googlePackage
            ).build(),
            onSuccess = { _, customerInfo ->
                subManager.updateCustomerInfo(customerInfo)
                subManager.logPurchaseCreated()
                if (subManager.hasProAccess()) {
                    subManager.closeSubscriptionFragment(findFragmentNavigator())
                }

                Firebase.analytics.logEvent("made_any_subscription", null)
                Log.d("Analytics", "Log event: made_any_subscription")

                if (isYearActive) {
                    Firebase.analytics.logEvent("made_1_year_subscription", null)
                    Log.d("Analytics", "Log event: made_1_year_subscription")

                    Firebase.analytics.logEvent("made_1_year_subscription_paywall_1", null)
                    Log.d("Analytics", "Log event: made_1_year_subscription_paywall_1")
                } else {
                    Firebase.analytics.logEvent("made_1_month_subscription", null)
                    Log.d("Analytics", "Log event: made_1_month_subscription")

                    Firebase.analytics.logEvent("made_1_month_subscription_paywall_1", null)
                    Log.d("Analytics", "Log event: made_1_month_subscription_paywall_1")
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
        val inactiveWidth = 1.5 * density

        val inactivePurchaseBorder =
            ContextCompat.getColor(requireContext(), R.color.inactive_purchase_border)
        val activePurchaseBorder = ContextCompat.getColor(requireContext(), R.color.primary)

        val inactivePurchaseText =
            ContextCompat.getColor(requireContext(), R.color.inactive_purchase_text)
        val activePurchaseText = ContextCompat.getColor(requireContext(), R.color.black)

        binding.monthCard.strokeWidth = (if (!isYearActive) activeWidth else inactiveWidth).toInt()
        binding.monthCard.strokeColor =
            if (!isYearActive) activePurchaseBorder else inactivePurchaseBorder

        binding.monthTitle.text = subManager.monthOffering!!.freeDays.toString()
        binding.monthDesc.text = when (subManager.monthOffering!!.freeDays) {
            3 -> getString(R.string.three_days_trial)
            else -> getString(R.string.seven_days_trial)
        }
        binding.monthCalculatedPrice.text =
            subManager.monthOffering!!.priceString + "/" + getString(
                R.string.month
            )
        binding.monthPrice.text =
            subManager.monthOffering!!.priceString + "/" + getString(
                R.string.month
            )

        binding.monthTitle.setTextColor(if (!isYearActive) activePurchaseText else inactivePurchaseText)
        binding.monthDesc.setTextColor(if (!isYearActive) activePurchaseText else inactivePurchaseText)
        binding.monthBottomText.setTextColor(if (!isYearActive) activePurchaseText else inactivePurchaseText)
        binding.monthPrice.setTextColor(if (!isYearActive) activePurchaseText else inactivePurchaseText)

        binding.yearCard.strokeWidth = (if (isYearActive) activeWidth else inactiveWidth).toInt()
        binding.yearCard.strokeColor =
            if (isYearActive) activePurchaseBorder else inactivePurchaseBorder

        binding.monthPopularText.setBackgroundColor(if (!isYearActive) activePurchaseBorder else inactivePurchaseBorder)
        binding.yearPopularText.setBackgroundColor(if (isYearActive) activePurchaseBorder else inactivePurchaseBorder)

        if (Firebase.remoteConfig.getLong("pay_wall_1_default_card") == 1L) {
            binding.monthPopularText.isVisible = true
            binding.yearPopularText.isVisible = false
        } else {
            binding.monthPopularText.isVisible = false
            binding.yearPopularText.isVisible = true
        }

        binding.yearTitle.text = subManager.yearOffering!!.freeDays.toString()
        binding.yearDesc.text = when (subManager.yearOffering!!.freeDays) {
            3 -> getString(R.string.three_days_trial)
            else -> getString(R.string.seven_days_trial)
        }
        val priceText = String.format("%.2f", subManager.yearOffering!!.price)
        val monthPrice = subManager.yearOffering!!.price / 12
        binding.yearCalculatedPrice.text =
            subManager.yearOffering!!.priceString.replace(
                priceText,
                String.format("%.2f", monthPrice)
            ) + "/" + getString(
                R.string.month
            )
        binding.yearPrice.text =
            subManager.yearOffering!!.priceString + "/" + getString(
                R.string.year
            )

        val savePercent = ((1 - monthPrice / subManager.monthOffering!!.price) * 100).toInt()
        //binding.saveText.text = getString(R.string.save).uppercase() + " ${savePercent}%"
        binding.saveText.text = "SAVE ${savePercent}%"
        binding.saveText.setTextColor(
            if (isYearActive) ContextCompat.getColor(
                requireContext(),
                R.color.save_discount_text
            ) else inactivePurchaseText
        )

        binding.yearTitle.setTextColor(if (isYearActive) activePurchaseText else inactivePurchaseText)
        binding.yearDesc.setTextColor(if (isYearActive) activePurchaseText else inactivePurchaseText)
        binding.yearBottomText.setTextColor(if (isYearActive) activePurchaseText else inactivePurchaseText)
        binding.yearPrice.setTextColor(if (isYearActive) activePurchaseText else inactivePurchaseText)

        binding.description.text =
            if (!isYearActive && subManager.monthOffering!!.freeDays == 3 || isYearActive && subManager.yearOffering!!.freeDays == 3) {
                getString(R.string.three_days_purchase_description)
            } else {
                getString(R.string.seven_days_purchase_description)
            }
        binding.descriptionOverlay.text =
            if (!isYearActive && subManager.monthOffering!!.freeDays == 3 || isYearActive && subManager.yearOffering!!.freeDays == 3) {
                getString(R.string.three_days_purchase_description)
            } else {
                getString(R.string.seven_days_purchase_description)
            }
    }

    private fun updateDots(position: Int) {
        binding.circle1.setColorFilter(
            if (position == 0) Color.parseColor("#363636") else Color.parseColor(
                "#EFEFEF"
            )
        )
        binding.circle2.setColorFilter(
            if (position == 1) Color.parseColor("#363636") else Color.parseColor(
                "#EFEFEF"
            )
        )
        binding.circle3.setColorFilter(
            if (position == 2) Color.parseColor("#363636") else Color.parseColor(
                "#EFEFEF"
            )
        )
        binding.circle4.setColorFilter(
            if (position == 3) Color.parseColor("#363636") else Color.parseColor(
                "#EFEFEF"
            )
        )
        binding.circle5.setColorFilter(
            if (position == 4) Color.parseColor("#363636") else Color.parseColor(
                "#EFEFEF"
            )
        )
    }

    class HorizontalMarginItemDecoration(private val horizontalMarginInPx: Int) :
        RecyclerView.ItemDecoration() {

        override fun getItemOffsets(
            outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State
        ) {
            outRect.right = horizontalMarginInPx
            outRect.left = horizontalMarginInPx
        }
    }

    private fun ViewPager2.setCurrentItem(
        item: Int,
        duration: Long,
        interpolator: TimeInterpolator = AccelerateDecelerateInterpolator(),
        pagePxWidth: Int = width // Default value taken from getWidth() from ViewPager2 view
    ) {
        val pxToDrag: Int = pagePxWidth * (item - currentItem)
        val animator = ValueAnimator.ofInt(0, pxToDrag)
        var previousValue = 0
        animator.addUpdateListener { valueAnimator ->
            val currentValue = valueAnimator.animatedValue as Int
            val currentPxToDrag = (currentValue - previousValue).toFloat()
            fakeDragBy(-currentPxToDrag)
            previousValue = currentValue
        }
        animator.addListener(object : Animator.AnimatorListener {
            override fun onAnimationStart(animation: Animator) {
                beginFakeDrag()
            }

            override fun onAnimationEnd(animation: Animator) {
                endFakeDrag()
            }

            override fun onAnimationCancel(animation: Animator) { /* Ignored */
            }

            override fun onAnimationRepeat(animation: Animator) { /* Ignored */
            }
        })
        animator.interpolator = interpolator
        animator.duration = duration
        animator.start()
    }

    companion object {
        fun Fragment.calculateOverlayBtnOffset(rootView: View): Int {
            val displayMetrics = requireContext().resources.displayMetrics
            val dpHeight = displayMetrics.heightPixels / displayMetrics.density
            return if (dpHeight >= 720) {
                val rootHeight = rootView.height - rootView.paddingTop - rootView.paddingBottom
                (rootHeight * 0.08).toInt()
            } else {
                (20 * displayMetrics.density).toInt()
            }
        }
    }
}