package com.phonelocksoft.applock.fragments.dialog

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.FragmentBottomSheetIntrudersBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.IntrudersFragment
import com.phonelocksoft.applock.utils.findFragmentNavigator
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class IntrudersBottomSheetFragment : BottomSheetDialogFragment() {
    private lateinit var binding: FragmentBottomSheetIntrudersBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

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
            dismiss()
        }

        binding.seeBtn.setOnClickListener {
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
            SimpleDateFormat("dd LLLL yyyy HH:mm:ss", Locale.getDefault()).format(lastAttemptTime)
        binding.lastAttemptText.text = formatted

        val images = intruders.map { BitmapFactory.decodeFile(File(it.image).absolutePath) }
        binding.image2.isVisible = images.size >= 2
        binding.image3.isVisible = images.size >= 3
        binding.image4.isVisible = images.size >= 4
        binding.image5.isVisible = images.size >= 5
        binding.image6.isVisible = images.size >= 6

        when(images.size) {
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
            6 -> {
                binding.image1.alpha = 0.2f
                binding.image2.alpha = 0.5f
                binding.image3.alpha = 1f
                binding.image4.alpha = 1f
                binding.image5.alpha = 0.5f
                binding.image6.alpha = 0.2f
            }
        }
    }
}