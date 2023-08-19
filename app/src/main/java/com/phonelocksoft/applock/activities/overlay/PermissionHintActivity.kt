package com.phonelocksoft.applock.activities.overlay

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ActivityPermissionHintBinding

class PermissionHintActivity : AppCompatActivity() {
    private lateinit var binding: ActivityPermissionHintBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityPermissionHintBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val uri: Uri =
            Uri.parse("android.resource://" + packageName.toString() + "/" + R.raw.select_animation)
        binding.hintView.setVideoURI(uri)
        binding.hintView.setBackgroundColor(Color.TRANSPARENT)
        binding.hintView.setZOrderOnTop(true)
        binding.hintView.setOnPreparedListener { mp -> mp.isLooping = true }
        binding.hintView.start()
        binding.hintOkBtn.setOnClickListener {
            finish()
        }
    }
}