package com.phonelocksoft.applock.activities.overlay

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityXiaomiOverlayBinding

class XiaomiOverlayHintActivity : AppCompatActivity() {
    private lateinit var binding: ActivityXiaomiOverlayBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityXiaomiOverlayBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val uri: Uri =
            Uri.parse("android.resource://" + packageName.toString() + "/" + R.raw.xiaomi_pop_up_high_quality)
        binding.hintView.setVideoURI(uri)
        binding.hintView.setBackgroundColor(Color.WHITE)
        binding.hintView.setZOrderOnTop(true)
        binding.hintView.setOnPreparedListener { mp -> mp.isLooping = true }
        binding.hintView.start()
        binding.hintOkBtn.setOnClickListener {
            finish()
        }
    }
}