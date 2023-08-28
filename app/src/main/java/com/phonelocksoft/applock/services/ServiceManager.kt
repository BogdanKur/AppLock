package com.phonelocksoft.applock.services

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.lifecycle.LifecycleService
import com.phonelocksoft.applock.receivers.AlarmReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class ServiceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val TAG = "ServiceManager"
    private val alarmManager =
        context.getSystemService(LifecycleService.ALARM_SERVICE) as AlarmManager
    private val alarmInterval = 90000
    private var pendingIntent: PendingIntent? = null
    private val prefs = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    companion object {
        fun isServiceRunning(context: Context, serviceClass: Class<*>): Boolean {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            for (service in manager.getRunningServices(Int.MAX_VALUE)) {
                if (serviceClass.name == service.service.className) {
                    return true
                }
            }
            return false
        }
    }

    fun stopService() {
        prefs.edit().putBoolean("enabled", false).apply()
        if (isServiceRunning(context, FService::class.java)) {
            val intent = Intent(context, FService::class.java)
            intent.action = FService.STOP_SERVICE
            context.startService(intent)
        }
    }

    fun startServiceIfNeeded() {
        if (prefs.getBoolean("enabled", false)) {
            startService()
        }
    }

    fun startService() {
        enableAlarmManager()
        prefs.edit().putBoolean("enabled", true).apply()

        val intent = Intent(context, FService::class.java)
        intent.action = FService.START_SERVICE
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    @SuppressLint("ScheduleExactAlarm")
    private fun enableAlarmManager() {
        try {
            pendingIntent?.let {
                alarmManager.cancel(it)
            }

            val intent = Intent(context, AlarmReceiver::class.java)
            val flags =
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

            pendingIntent = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                flags
            )
            Log.d(TAG, "enableAlarmManager: ")
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + alarmInterval,
                pendingIntent
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}