package com.phonelocksoft.applock.fragments.dialog

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.bumptech.glide.load.MultiTransformation
import com.bumptech.glide.request.RequestOptions
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentBottomSheetIntrudersBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.IntrudersFragment
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.findFragmentNavigator
import dagger.hilt.android.AndroidEntryPoint
import jp.wasabeef.glide.transformations.CropSquareTransformation
import jp.wasabeef.glide.transformations.RoundedCornersTransformation
import jp.wasabeef.glide.transformations.gpu.PixelationFilterTransformation
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class IntrudersBottomSheetFragment : BottomSheetDialogFragment() {
    private lateinit var binding: FragmentBottomSheetIntrudersBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var subManager: SubManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentBottomSheetIntrudersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.closeText.setOnClickListener {
            localDatabase.setIntruderDialogEnabled(false)
            dismiss()
        }

        binding.seeBtn.setOnClickListener {
            localDatabase.setIntruderDialogEnabled(false)
            dismiss()
            findFragmentNavigator().navigate(IntrudersFragment(), slideAnim = true)
        }

        val intruders = localDatabase.getIntruders()
        if (intruders.isEmpty()) {
            dismiss()
            return
        }

        binding.title.text = "${getString(R.string.intruders)} ${intruders.size}"
        val lastAttemptTime = intruders.maxOf { it.timestamp }
        val formatted =
            SimpleDateFormat("dd MMMM yyyy HH:mm:ss", Locale.getDefault()).format(lastAttemptTime)
        binding.lastAttemptText.text = formatted

        binding.image2.isVisible = intruders.size >= 2
        binding.image3.isVisible = intruders.size >= 3
        binding.image4.isVisible = intruders.size >= 4
        binding.image5.isVisible = intruders.size >= 5
        binding.image6.isVisible = intruders.size >= 6

        when (intruders.size) {
            1 -> {
                binding.image1.alpha = 1f
            }

            2 -> {
                binding.image1.alpha = 1f
                binding.image2.alpha = 1f
            }

            3 -> {
                binding.image1.alpha = 0.5f
                binding.image2.alpha = 1f
                binding.image3.alpha = 0.5f
            }

            4 -> {
                binding.image1.alpha = 0.5f
                binding.image2.alpha = 1f
                binding.image3.alpha = 1f
                binding.image4.alpha = 0.5f
            }

            5 -> {
                binding.image1.alpha = 0.2f
                binding.image2.alpha = 0.5f
                binding.image3.alpha = 1f
                binding.image4.alpha = 0.5f
                binding.image5.alpha = 0.2f
            }

            else -> {
                binding.image1.alpha = 0.2f
                binding.image2.alpha = 0.5f
                binding.image3.alpha = 1f
                binding.image4.alpha = 1f
                binding.image5.alpha = 0.5f
                binding.image6.alpha = 0.2f
            }
        }

        val viewList = listOf(
            binding.image1,
            binding.image2,
            binding.image3,
            binding.image4,
            binding.image5,
            binding.image6,
        )

        for (i in 0 until minOf(intruders.size, 6)) {
            val imageView = viewList[i]

            val multi = if (!subManager.hasProAccess()) {
                MultiTransformation(
                    CropSquareTransformation(),
                    PixelationFilterTransformation(),
                    RoundedCornersTransformation(
                        (10 * resources.displayMetrics.density).toInt(),
                        0,
                        RoundedCornersTransformation.CornerType.ALL
                    )
                )
            } else {
                MultiTransformation(
                    CropSquareTransformation(),
                    RoundedCornersTransformation(
                        (10 * resources.displayMetrics.density).toInt(),
                        0,
                        RoundedCornersTransformation.CornerType.ALL
                    )
                )
            }

            Glide.with(imageView).load(intruders[i].image)
                .apply(RequestOptions.bitmapTransform(multi))
                .into(imageView)
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        localDatabase.setIntruderDialogEnabled(false)
    }
}