package com.phonelocksoft.applock.utils

import android.content.Context
import android.content.Context.VIBRATOR_SERVICE
import android.media.AudioAttributes
import android.os.*
import android.util.Log

fun Context.vibrate(long: Long) {
    Log.d("VibrateUtils", "vibrate: $long")

    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager =
            getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator
    } else {
        getSystemService(VIBRATOR_SERVICE) as Vibrator
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrator.vibrate(
            VibrationEffect.createOneShot(long, VibrationEffect.DEFAULT_AMPLITUDE),
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
        )
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        @Suppress("DEPRECATION")
        vibrator.vibrate(
            VibrationEffect.createOneShot(long, VibrationEffect.DEFAULT_AMPLITUDE),
            AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_ALARM)
                .build()
        )
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(long)
    }
}

fun Vibrator.vibrateOnce(long: Long) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrate(VibrationEffect.createOneShot(long, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    vibrate(long)
}