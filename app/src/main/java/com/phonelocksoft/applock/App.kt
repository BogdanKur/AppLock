package com.phonelocksoft.applock

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.google.android.gms.ads.MobileAds
import com.google.firebase.FirebaseApp
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.google.firebase.remoteconfig.ktx.remoteConfigSettings
import com.phonelocksoft.applock.services.FService
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class App : Application() {
    private val TAG = "App"

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)

        try {
            MobileAds.initialize(this)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                FService.NOTIFICATION_CHANNEL_ID,
                "User-specific notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Make sound"
            }
            channel.setShowBadge(false)
            notificationManager.createNotificationChannel(channel)
        }
    }
}