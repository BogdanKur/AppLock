package com.phonelocksoft.applock.utils

import android.content.Context
import android.content.Context.VIBRATOR_SERVICE
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

fun Context.vibrate(long: Long) {
    Log.d("VibrateUtils", "vibrate: $long")

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager =
            getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator.vibrateOnce(long)
    }
    val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
    vibrator.vibrateOnce(long)
}

fun Vibrator.vibrateOnce(long: Long) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrate(VibrationEffect.createOneShot(long, VibrationEffect.DEFAULT_AMPLITUDE))
    }
    vibrate(long)
}