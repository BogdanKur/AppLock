package com.phonelocksoft.applock.fragments.dialog

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.DisplayMetrics
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.activityViewModels
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.databinding.FragmentRatingBinding
import com.phonelocksoft.applock.databinding.ImageCloseRatingBinding
import com.phonelocksoft.applock.databinding.ItemRatingBinding
import com.phonelocksoft.applock.databinding.LayoutStarsBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.RatingStatus
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.AndroidEntryPoint
import java.util.*
import javax.inject.Inject


@AndroidEntryPoint
class RatingFragment : DialogFragment() {
    private val TAG = "RatingFragment"
    private lateinit var binding: FragmentRatingBinding

    @Inject
    lateinit var serviceConfig: ServiceConfig

    @Inject
    lateinit var localDatabase: LocalDatabase
    lateinit var metrics: DisplayMetrics

    private val model: MainViewModel by activityViewModels()

    lateinit var ratingList: List<ItemRatingBinding>
    lateinit var stars: LayoutStarsBinding
    private var selectedRating: Int? = null

    private var version = 1L

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentRatingBinding.inflate(inflater, container, false)
        dialog?.requestWindowFeature(STYLE_NO_TITLE)
        isCancelable = false
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        localDatabase.updateRatingShowTime()

        metrics = DisplayMetrics()
        requireActivity().windowManager.defaultDisplay.getMetrics(metrics)
        model.ratingWasShown = true
        initUi()

        Firebase.analytics.logEvent("show_any_rating", null)
        Log.d("Analytics", "Log event: show_any_rating")
    }

    private fun initUi() {
        version = Firebase.remoteConfig.getLong("rating_view_variant")
        when (Firebase.remoteConfig.getLong("rating_view_variant")) {
            1L -> initVariant1()
            2L -> initVariant2()
            else -> initVariant3()
        }
    }

    private fun initVariant1() {
        binding.mainCard.isVisible = true
        binding.startCard.isVisible = false

        binding.starsMainLayout.icMainStar1.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar2.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar3.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar4.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar5.setImageResource(R.drawable.ic_star_outline_orange)

        val typeface = ResourcesCompat.getFont(requireContext(), R.font.semi_bold)
        binding.mainSmileText.typeface = typeface

        initMainCard()

        Firebase.analytics.logEvent("show_rating_v1", null)
        Log.d("Analytics", "Log event: show_rating_v1")
    }

    private fun initVariant2() {
        binding.mainCard.isVisible = true
        binding.startCard.isVisible = false

        binding.starsMainLayout.icMainStar1.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar2.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar3.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar4.setImageResource(R.drawable.ic_star_outline_blue)
        binding.starsMainLayout.icMainStar5.setImageResource(R.drawable.ic_star_outline_blue)

        val typeface = ResourcesCompat.getFont(requireContext(), R.font.regular)
        binding.mainSmileText.typeface = typeface

        initMainCard()

        Firebase.analytics.logEvent("show_rating_v2", null)
        Log.d("Analytics", "Log event: show_rating_v2")
    }

    private fun initVariant3() {
        binding.mainCard.isVisible = false
        binding.startCard.isVisible = true

        binding.noBtnStart.setOnClickListener {
            localDatabase.setRatingStatus(RatingStatus.NOT_SHOW)
            (requireActivity() as MainActivity).showNotification(
                getString(R.string.sorry_text),
                true
            )
            dismiss()

            Firebase.analytics.logEvent("сlicked_No_in_rating_v3", null)
            Log.d("Analytics", "Log event: сlicked_No_in_rating_v3")
        }

        binding.yesBtnStart.setOnClickListener {
            binding.starsMainLayout.icMainStar1.setImageResource(R.drawable.ic_star_inavtive)
            binding.starsMainLayout.icMainStar2.setImageResource(R.drawable.ic_star_inavtive)
            binding.starsMainLayout.icMainStar3.setImageResource(R.drawable.ic_star_inavtive)
            binding.starsMainLayout.icMainStar4.setImageResource(R.drawable.ic_star_inavtive)
            binding.starsMainLayout.icMainStar5.setImageResource(R.drawable.ic_star_outline_orange)

            val typeface = ResourcesCompat.getFont(requireContext(), R.font.regular)
            binding.mainSmileText.typeface = typeface

            binding.startCard.animate()
                .setInterpolator(DecelerateInterpolator())
                .setDuration(700)
                .translationX(-metrics.widthPixels.toFloat())
                .withEndAction {
                    binding.startCard.isVisible = false
                    binding.startRatingView.cancelAnimation()
                }.start()

            binding.mainCard.isVisible = true
            binding.mainCard.translationX = metrics.widthPixels.toFloat()
            binding.mainCard.animate()
                .setInterpolator(DecelerateInterpolator())
                .setDuration(700)
                .translationX(0f)
                .start()

            initMainCard()

            Firebase.analytics.logEvent("сlicked_Yes_in_rating_v3", null)
            Log.d("Analytics", "Log event: сlicked_Yes_in_rating_v3")
        }

        Firebase.analytics.logEvent("show_rating_v3", null)
        Log.d("Analytics", "Log event: show_rating_v3")
    }

    private fun closeView() {
        if (localDatabase.getRatingStatus() == RatingStatus.FIRST_SHOW) {
            when (selectedRating) {
                null -> {
                    localDatabase.setRatingStatus(RatingStatus.REPEAT_SHOW)
                }
                5 -> {
                    localDatabase.setRatingStatus(RatingStatus.REPEAT_FIVE_STARS_SHOW)
                }
                else -> {
                    localDatabase.setRatingStatus(RatingStatus.NOT_SHOW)
                }
            }
        } else {
            if (selectedRating == 5) {
                localDatabase.setRatingStatus(RatingStatus.REPEAT_FIVE_STARS_SHOW)
            } else {
                localDatabase.setRatingStatus(RatingStatus.NOT_SHOW)
            }
        }
        dismiss()

        if (version == 1L) {
            Firebase.analytics.logEvent("сlicked_close_rating_v1", null)
            Log.d("Analytics", "Log event: сlicked_close_rating_v1")
        } else if (version == 2L) {
            Firebase.analytics.logEvent("сlicked_close_rating_v2", null)
            Log.d("Analytics", "Log event: сlicked_close_rating_v2")
        }
    }

    private fun initMainCard() {
        binding.closeRatingBtn.root.setOnClickListener {
            closeView()
        }

        binding.starsMainLayout.icMainStar1.setOnClickListener {
            selectedRating = 1
            openRatingFirst(1)
        }
        binding.starsMainLayout.icMainStar2.setOnClickListener {
            selectedRating = 2
            openRatingFirst(2)
        }
        binding.starsMainLayout.icMainStar3.setOnClickListener {
            selectedRating = 3
            openRatingFirst(3)
        }
        binding.starsMainLayout.icMainStar4.setOnClickListener {
            selectedRating = 4
            openRatingFirst(4)
        }
        binding.starsMainLayout.icMainStar5.setOnClickListener {
            selectedRating = 5
            openRatingFirst(5)
        }

        binding.rateBtn.setOnClickListener { rate() }
    }

    private fun rate() {
        Firebase.analytics.logEvent("сlicked_send_rating_button_all", null)
        Log.d("Analytics", "Log event: сlicked_send_rating_button_all")

        when(selectedRating) {
            1 -> {
                Firebase.analytics.logEvent("send_1_star", null)
                Log.d("Analytics", "Log event: send_1_star")
            }
            2 -> {
                Firebase.analytics.logEvent("send_2_star", null)
                Log.d("Analytics", "Log event: send_2_star")
            }
            3 -> {
                Firebase.analytics.logEvent("send_3_star", null)
                Log.d("Analytics", "Log event: send_3_star")
            }
            4 -> {
                Firebase.analytics.logEvent("send_4_star", null)
                Log.d("Analytics", "Log event: send_4_star")
            }
            5 -> {
                Firebase.analytics.logEvent("send_5_star", null)
                Log.d("Analytics", "Log event: send_5_star")
            }
        }

        localDatabase.setRatingStatus(RatingStatus.NOT_SHOW)
        if (selectedRating == 5) {
            try {
                serviceConfig.allowedAll = true
                serviceConfig.permissionScreenMain = false
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=${requireContext().packageName}")
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            val versionName: String = try {
                val pInfo: PackageInfo =
                    requireContext().packageManager.getPackageInfo(requireContext().packageName, 0)
                pInfo.versionName
            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
                ""
            }

            val intent = Intent(Intent.ACTION_SENDTO)
            intent.data = Uri.parse("mailto:") // only email apps should handle this
            intent.putExtra(Intent.EXTRA_EMAIL, Array(1) { "keigooplay@gmail.com" })
            intent.putExtra(
                Intent.EXTRA_SUBJECT,
                "Feedback for AppLock ${Locale.getDefault().language}/${getDeviceName()}"
            )
            val text = """
                Rating - $selectedRating
                App version - $versionName
                Device - ${getDeviceName()}
                SDK version - ${Build.VERSION.SDK_INT}
                Android version - ${Build.VERSION.RELEASE}
                Language - ${Locale.getDefault().language}
                
                ----------------------------
                
                ${getString(R.string.rate_email_hint)}
            """.trimIndent() + "\n\n"
            intent.putExtra(
                Intent.EXTRA_TEXT,
                text
            )
            try {
                serviceConfig.allowedAll = true
                serviceConfig.permissionScreenMain = false
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                e.printStackTrace()
            }
        }
        dismiss()
    }

    private fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER
        val model = Build.MODEL
        return if (model.lowercase(Locale.getDefault())
                .startsWith(manufacturer.lowercase(Locale.getDefault()))
        ) {
            capitalize(model)
        } else {
            capitalize(manufacturer) + " " + model
        }
    }

    private fun capitalize(s: String?): String {
        if (s == null || s.isEmpty()) {
            return ""
        }
        val first = s[0]
        return if (Character.isUpperCase(first)) {
            s
        } else {
            Character.toUpperCase(first).toString() + s.substring(1)
        }
    }

    private fun openRatingFirst(p: Int) {
        val rootY = binding.rootLayout.getLocation().second
        val rootX = binding.rootLayout.getLocation().first
        val starsY = binding.starsMainLayout.root.getLocation().second
        val margin = starsY - rootY

        stars = LayoutStarsBinding.inflate(layoutInflater)
        stars.root.id = View.generateViewId()

        var set = ConstraintSet()
        var index = binding.rootLayout.indexOfChild(binding.mainCard)
        binding.rootLayout.addView(stars.root, index + 1)

        set.clone(binding.rootLayout)
        set.connect(
            stars.root.id,
            ConstraintSet.TOP,
            binding.rootLayout.id,
            ConstraintSet.TOP,
            margin
        )
        set.connect(
            stars.root.id,
            ConstraintSet.START,
            binding.rootLayout.id,
            ConstraintSet.START,
            0
        )

        set.connect(stars.root.id, ConstraintSet.END, binding.rootLayout.id, ConstraintSet.END, 0)
        set.applyTo(binding.rootLayout)

        val closeBtnY = binding.closeRatingBtn.root.getLocation().second
        val closeBtnX = binding.closeRatingBtn.root.getLocation().first
        val marginTopCloseBtn = closeBtnY - rootY
        val marginStartCloseBtn = closeBtnX - rootX

        val closeView = ImageCloseRatingBinding.inflate(layoutInflater)
        closeView.root.id = View.generateViewId()
        closeView.root.setOnClickListener {
            closeView()
        }
        set = ConstraintSet()
        index = binding.rootLayout.indexOfChild(binding.mainCard)
        binding.rootLayout.addView(closeView.root, index + 1)

        set.clone(binding.rootLayout)
        set.connect(
            closeView.root.id,
            ConstraintSet.TOP,
            binding.rootLayout.id,
            ConstraintSet.TOP,
            marginTopCloseBtn
        )
        set.connect(
            closeView.root.id,
            ConstraintSet.START,
            binding.rootLayout.id,
            ConstraintSet.START,
            marginStartCloseBtn
        )
        set.applyTo(binding.rootLayout)

        stars.icMainStar1.setOnClickListener {
            openRatingSecond(1)
        }
        stars.icMainStar2.setOnClickListener {
            openRatingSecond(2)
        }
        stars.icMainStar3.setOnClickListener {
            openRatingSecond(3)
        }
        stars.icMainStar4.setOnClickListener {
            openRatingSecond(4)
        }
        stars.icMainStar5.setOnClickListener {
            openRatingSecond(5)
        }

        binding.starsMainLayout.root.visibility = View.INVISIBLE
        binding.closeRatingBtn.root.visibility = View.INVISIBLE

        binding.rateCard.isVisible = true
        binding.currentRating.root.isVisible = true
        binding.animationRating.root.isVisible = false

        binding.currentRating.fillData(p)

        binding.mainCard.animate()
            .setInterpolator(DecelerateInterpolator())
            .setDuration(700)
            .translationX(-metrics.widthPixels.toFloat())
            .withEndAction {
                binding.wavesView.cancelAnimation()
                binding.threeStarsView.cancelAnimation()
                binding.arrowView.cancelAnimation()
                binding.impulseView.cancelAnimation()
            }
            .start()

        binding.currentRating.root.isVisible = true
        binding.rateCard.translationX = metrics.widthPixels.toFloat()
        binding.rateCard.animate()
            .setInterpolator(DecelerateInterpolator())
            .setDuration(700)
            .translationX(0f)
            .start()

        ratingList = listOf(binding.currentRating, binding.animationRating)
        updateStars(p)
    }

    private fun openRatingSecond(p: Int) {
        if (p == selectedRating) {
            return
        }

        binding.animationRating.root.isVisible = true

        val current = ratingList[1]
        current.fillData(p)

        val prev = ratingList[0]

        if (p > selectedRating!!) {
            current.root.translationX = metrics.widthPixels.toFloat()
            current.root.animate()
                .setInterpolator(DecelerateInterpolator())
                .setDuration(700)
                .translationX(0f)
                .start()

            prev.root.translationX = 0f
            prev.root.animate()
                .setInterpolator(DecelerateInterpolator())
                .setDuration(700)
                .translationX(-metrics.widthPixels.toFloat())
                .start()
        } else {
            current.root.translationX = -metrics.widthPixels.toFloat()
            current.root.animate()
                .setInterpolator(DecelerateInterpolator())
                .setDuration(700)
                .translationX(0f)
                .start()

            prev.root.translationX = 0f
            prev.root.animate()
                .setInterpolator(DecelerateInterpolator())
                .setDuration(700)
                .translationX(metrics.widthPixels.toFloat())
                .start()
        }

        prev.ratingView.cancelAnimation()
        prev.confettiView.cancelAnimation()
        ratingList = ratingList.reversed()
        updateStars(p)

        selectedRating = p
    }

    private fun updateStars(p: Int) {
        val fiveStarsColor = ContextCompat.getColor(requireContext(), R.color.five_stars_color)
        val inactiveColor = ContextCompat.getColor(requireContext(), R.color.inactive_star_color)
        val activeColor = ContextCompat.getColor(requireContext(), R.color.primary)

        stars.icMainStar1.setImageResource(R.drawable.ic_star_inavtive)
        stars.icMainStar2.setImageResource(R.drawable.ic_star_inavtive)
        stars.icMainStar3.setImageResource(R.drawable.ic_star_inavtive)
        stars.icMainStar4.setImageResource(R.drawable.ic_star_inavtive)
        stars.icMainStar5.setImageResource(R.drawable.ic_star_inavtive)

        if (p == 5) {
            stars.icMainStar1.setColorFilter(fiveStarsColor)
            stars.icMainStar2.setColorFilter(fiveStarsColor)
            stars.icMainStar3.setColorFilter(fiveStarsColor)
            stars.icMainStar4.setColorFilter(fiveStarsColor)
            stars.icMainStar5.setColorFilter(fiveStarsColor)
        } else {
            stars.icMainStar1.setColorFilter(
                if (p >= 1) activeColor else
                    inactiveColor
            )
            stars.icMainStar2.setColorFilter(
                if (p >= 2) activeColor else
                    inactiveColor
            )
            stars.icMainStar3.setColorFilter(
                if (p >= 3) activeColor else
                    inactiveColor
            )
            stars.icMainStar4.setColorFilter(
                if (p >= 4) activeColor else
                    inactiveColor
            )
            stars.icMainStar5.setColorFilter(
                if (p >= 5) activeColor else
                    inactiveColor
            )
        }
    }

    private fun ItemRatingBinding.fillData(p: Int) {
        when (p) {
            1 -> {
                ratingView.setAnimation(R.raw.star_1)
                ratingView.scaleX = 1.2f
                ratingView.scaleY = 1.2f
                ratingView.playAnimation()
                ratingTitle.text = getString(R.string.rate_1_title)
                ratingDesc.text = getString(R.string.rate_1_2_desc)
                binding.rateBtn.text = getString(R.string.rate)
                confettiView.isVisible = false
                topStarView.isVisible = false
                bottomStarView.isVisible = false
            }
            2 -> {
                ratingView.setAnimation(R.raw.star_2)
                ratingView.scaleX = 1.2f
                ratingView.scaleY = 1.2f
                ratingView.playAnimation()
                ratingTitle.text = getString(R.string.rate_2_title)
                ratingDesc.text = getString(R.string.rate_1_2_desc)
                binding.rateBtn.text = getString(R.string.rate)
                confettiView.isVisible = false
                topStarView.isVisible = false
                bottomStarView.isVisible = false
            }
            3 -> {
                ratingView.setAnimation(R.raw.star_3)
                ratingView.scaleX = 1f
                ratingView.scaleY = 1f
                ratingView.playAnimation()
                ratingTitle.text = getString(R.string.rate_3_title)
                ratingDesc.text = getString(R.string.rate_3_4_desc)
                binding.rateBtn.text = getString(R.string.rate)
                confettiView.isVisible = false
                topStarView.isVisible = false
                bottomStarView.isVisible = false
            }
            4 -> {
                ratingView.setAnimation(R.raw.star_4)
                ratingView.scaleX = 1f
                ratingView.scaleY = 1f
                ratingView.playAnimation()
                ratingTitle.text = getString(R.string.rate_4_title)
                ratingDesc.text = getString(R.string.rate_3_4_desc)
                binding.rateBtn.text = getString(R.string.rate)
                confettiView.isVisible = false
                topStarView.isVisible = false
                bottomStarView.isVisible = false
            }
            5 -> {
                ratingView.setAnimation(R.raw.star_5)
                ratingView.scaleX = 1f
                ratingView.scaleY = 1f
                ratingView.playAnimation()
                ratingTitle.text = getString(R.string.rate_5_title)
                ratingDesc.text = getString(R.string.rate_5_desc)
                binding.rateBtn.text = getString(R.string.rate_on_google)
                confettiView.setAnimation(R.raw.confetti)
                confettiView.isVisible = true
                confettiView.playAnimation()
                topStarView.isVisible = true
                topStarView.playAnimation()
                bottomStarView.isVisible = true
                bottomStarView.playAnimation()
            }
        }
    }

    private fun View.getLocation(): Pair<Int, Int> {
        val location = IntArray(2)
        getLocationOnScreen(location)
        val x = location[0]
        val y = location[1]
        return Pair(x, y)
    }
}