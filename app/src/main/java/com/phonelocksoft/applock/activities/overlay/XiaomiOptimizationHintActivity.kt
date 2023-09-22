package com.phonelocksoft.applock.activities.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.doOnPreDraw
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityXiaomiOptimizationHintBinding
import com.phonelocksoft.applock.views.CustomTypefaceSpan

class XiaomiOptimizationHintActivity : AppCompatActivity() {
    private lateinit var binding: ActivityXiaomiOptimizationHintBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityXiaomiOptimizationHintBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val font = ResourcesCompat.getFont(this, R.font.regular)
        val font2 = ResourcesCompat.getFont(this, R.font.semi_bold)

        val heading = getString(R.string.choose)
        val resText = getString(R.string.no_restrictions)

        val ss = SpannableStringBuilder("$heading \"${resText}\"")
        ss.setSpan(
            CustomTypefaceSpan("", font),
            0,
            heading.length + 2,
            Spanned.SPAN_EXCLUSIVE_INCLUSIVE
        )
        ss.setSpan(
            CustomTypefaceSpan("", font2),
            heading.length + 2,
            heading.length + 2 + resText.length,
            Spanned.SPAN_EXCLUSIVE_INCLUSIVE
        )
        ss.setSpan(
            CustomTypefaceSpan("", font),
            heading.length + 2 + resText.length,
            heading.length + 2 + resText.length + 1,
            Spanned.SPAN_EXCLUSIVE_INCLUSIVE
        )
        binding.hintTitle.text = ss

        binding.hintOkBtn.setOnClickListener {
            finish()
        }
    }

    companion object {
        fun showView(activity: AppCompatActivity) {
            try {
                val wm = activity.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR or WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS

                val displayMetrics = DisplayMetrics()
                wm.defaultDisplay.getMetrics(displayMetrics)

                val height = displayMetrics.heightPixels
                val hardcodedHeight = (height * 1.5).toInt()

                val params: WindowManager.LayoutParams
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        hardcodedHeight,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        flags,
                        PixelFormat.TRANSLUCENT
                    )
                } else {
                    params = WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        hardcodedHeight,
                        WindowManager.LayoutParams.TYPE_SYSTEM_ALERT,
                        flags,
                        PixelFormat.TRANSLUCENT
                    )
                }
                val binding = ActivityXiaomiOptimizationHintBinding.inflate(activity.layoutInflater)
                binding.root.requestFocus()
                binding.root.alpha = 0f

                try {
                    wm.addView(binding.root, params)
                } catch (e: Exception) {
                    e.printStackTrace()
                    try {
                        wm.removeView(binding.root)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                    return
                }

                binding.root.doOnPreDraw {
                    binding.root.translationY = 500f
                    binding.root.alpha = 0f
                    binding.root.animate()
                        .translationY(0f)
                        .alpha(1f)
                        .setDuration(400L)
                        .start()
                }

                val font = ResourcesCompat.getFont(activity, R.font.regular)
                val font2 = ResourcesCompat.getFont(activity, R.font.semi_bold)

                val heading = activity.getString(R.string.choose)
                val resText = activity.getString(R.string.no_restrictions)

                val ss = SpannableStringBuilder("$heading \"${resText}\"")
                ss.setSpan(
                    CustomTypefaceSpan("", font),
                    0,
                    heading.length + 2,
                    Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                )
                ss.setSpan(
                    CustomTypefaceSpan("", font2),
                    heading.length + 2,
                    heading.length + 2 + resText.length,
                    Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                )
                ss.setSpan(
                    CustomTypefaceSpan("", font),
                    heading.length + 2 + resText.length,
                    heading.length + 2 + resText.length + 1,
                    Spanned.SPAN_EXCLUSIVE_INCLUSIVE
                )
                binding.hintTitle.text = ss

                binding.hintOkBtn.setOnClickListener {
                    wm.removeView(binding.root)
//                    binding.root.animate()
//                        .alpha(0f)
//                        .setDuration(200L)
//                        .withEndAction {
//                            binding.root.alpha = 0f
//                            try {
//                                wm.removeView(binding.root)
//                            } catch (e: Exception) {
//                                e.printStackTrace()
//                            }
//                        }.start()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}