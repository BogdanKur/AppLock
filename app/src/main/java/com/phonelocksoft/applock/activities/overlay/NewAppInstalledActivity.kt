package com.phonelocksoft.applock.activities.overlay

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.res.ResourcesCompat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.adapters.AppListAdapter
import com.phonelocksoft.applock.databinding.ActivityNewAppInstalledBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.views.CustomTypefaceSpan
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class NewAppInstalledActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNewAppInstalledBinding

    @Inject
    lateinit var localDatabase: LocalDatabase

    var nowIndex = 0
    lateinit var packageData: List<Pair<String, String>>
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: ")

        binding = ActivityNewAppInstalledBinding.inflate(layoutInflater)
        binding.root.alpha = 0f
        setContentView(binding.root)

        try {
            packageData = Gson().fromJson(
                intent.getStringExtra(PACKAGE_DATA)!!,
                object : TypeToken<List<Pair<String, String>>>() {}.type
            ) as List<Pair<String, String>>

            nowIndex = 0
            handlePackage()
        } catch (e: Exception) {
            e.printStackTrace()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        binding.root.translationY = 500f
        binding.root.alpha = 0f
        binding.root.animate()
            .translationY(0f)
            .alpha(1f)
            .setDuration(400L)
            .start()
    }

    private fun handlePackage() {
        try {
            if (nowIndex > packageData.lastIndex) {
                finish()
                return
            }

            val packageName = packageData[nowIndex].first

            try {
                val drawable =
                    packageManager.getApplicationIcon(packageName)
                val bitmap = AppListAdapter.drawableToBitmap(drawable)
                binding.appLogo.setImageBitmap(bitmap)
            } catch (e: Exception) {
                e.printStackTrace()
                nowIndex++
                handlePackage()
                return
            }

            val appName = packageData[nowIndex].second
            val heading = getString(R.string.do_you_want_to_block)

            val font = ResourcesCompat.getFont(this, R.font.regular)
            val font2 = ResourcesCompat.getFont(this, R.font.medium)

            val ss = SpannableStringBuilder("${heading} \"${appName}\"?")
            ss.setSpan(
                CustomTypefaceSpan("", font),
                0,
                heading.length + 2,
                Spanned.SPAN_EXCLUSIVE_INCLUSIVE
            )
            ss.setSpan(
                CustomTypefaceSpan("", font2),
                heading.length + 2,
                heading.length + 2 + appName.length,
                Spanned.SPAN_EXCLUSIVE_INCLUSIVE
            )
            ss.setSpan(
                CustomTypefaceSpan("", font),
                heading.length + 2 + appName.length,
                heading.length + 2 + appName.length + 2,
                Spanned.SPAN_EXCLUSIVE_INCLUSIVE
            )
            binding.blockTitle.text = ss

            binding.cancelTextAlert.setOnClickListener {
                nowIndex++
                handlePackage()
            }
            binding.yesTextAlert.setOnClickListener {
                val apps = localDatabase.getLockedApps().toMutableSet()
                apps.add(packageName)
                localDatabase.setLockedApps(apps.toList())
                nowIndex++
                handlePackage()
            }
        } catch (e: Exception) {
            finish()
        }
    }

    companion object {
        private const val TAG = "NewAppInstalledActivity"

        const val PACKAGE_NAME = "PACKAGE_NAME"
        const val APP_NAME = "APP_NAME"
        const val PACKAGE_DATA = "PACKAGE_DATA"

        fun isPackageInstalled(
            packageName: String,
            packageManager: PackageManager
        ): Boolean {
            return try {
                packageManager.getPackageInfo(packageName, 0)
                true
            } catch (e: PackageManager.NameNotFoundException) {
                false
            }
        }

        fun getNewInstalledApps(context: Context): List<Pair<String, String>> {
            val localDatabase = LocalDatabase(context)
            val apps = context.packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
                .map {
                    it.applicationInfo.packageName!!
                }.filter {
                    it != context.packageName && context.packageManager.getLaunchIntentForPackage(
                        it
                    ) != null
                }

            Log.d(TAG, "getNewInstalledApps:  TOTAL COUNT ${apps.size}")

            val prevInstalledApps = localDatabase.getInstalledApps()
            if (prevInstalledApps.isEmpty()) {
                localDatabase.setInstalledApps(apps)
                return emptyList()
            }
            val prevSet = prevInstalledApps.toSet()
            val newApps = apps.filter { it !in prevSet }
            Log.d(TAG, "getNewInstalledApps: NEW APPS ${newApps.toTypedArray().contentToString()}")
            localDatabase.setInstalledApps(apps)

            val data = mutableListOf<Pair<String, String>>()
            for (newApp in newApps) {
                try {
                    val ai = context.packageManager.getApplicationInfo(newApp, 0)
                    data.add(
                        Pair(
                            newApp,
                            context.packageManager.getApplicationLabel(ai).toString()
                        )
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            return data
        }

        fun showNewApp(context: Context, packageName: String) {
            try {
                val ai = context.packageManager.getApplicationInfo(packageName, 0)
                val label = context.packageManager.getApplicationLabel(ai).toString()

                if (LocalDatabase(context).getAutoLockNewApps()) {
                    Log.d(TAG, "checkNewApps: START ACTIVITY")

                    val flags = Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NEW_TASK
                    val data = listOf(Pair(packageName, label))
                    try {
                        context.startActivity(
                            Intent(
                                context,
                                NewAppInstalledActivity::class.java
                            ).apply {
                                this.flags = flags
                                putExtra(PACKAGE_DATA, Gson().toJson(data))
                            })
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun checkNewApps(context: Context, fromActivity: Boolean, serviceConfig: ServiceConfig? = null) {
            val newData = getNewInstalledApps(context)
            if (newData.isNotEmpty() && LocalDatabase(context).getAutoLockNewApps()) {
                Log.d(TAG, "checkNewApps: START ACTIVITY")
                val flags = if (fromActivity) {
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
                } else {
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_NEW_TASK
                }
                if (fromActivity) {
                    serviceConfig?.allowedAll = true
                }
                try {
                    context.startActivity(
                        Intent(
                            context,
                            NewAppInstalledActivity::class.java
                        ).apply {
                            this.flags = flags
                            putExtra(PACKAGE_DATA, Gson().toJson(newData))
                        })
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}