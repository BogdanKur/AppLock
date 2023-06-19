package com.phonelocksoft.applock.utils

import android.content.Context
import android.content.Context.VIBRATOR_SERVICE
import android.media.AudioAttributes
import android.os.*
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val ONE_TIME_VIBRATION_LONG = when (Build.BRAND.lowercase()) {
    "google" -> 8L
    "samsung" -> 2L
    else -> 50L
}
const val ONE_TIME_ERROR_LONG = 100L

fun Context.vibrate(long: Long) {
    Log.d("VibrateUtils", "vibrate: $long")

    if (long == ONE_TIME_VIBRATION_LONG) {
        vibrateInternal(long)
    } else {
        vibrateInternal(long)
        CoroutineScope(Dispatchers.Main).launch {
            delay(150L)
            vibrateInternal(long)
        }
    }
}

private fun Context.vibrateInternal(long: Long) {
    Log.d("VibrateUtils", "vibrate: $long")
    try {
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
    } catch (e: Exception) {
        e.printStackTrace()
    }
}