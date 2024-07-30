package com.phonelocksoft.applock.subscription

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.edit
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.main.AppListFragment
import com.phonelocksoft.applock.fragments.paywall.PayWall1Fragment
import com.phonelocksoft.applock.fragments.paywall.PayWall2Fragment
import com.phonelocksoft.applock.fragments.paywall.PayWall3Fragment
import com.phonelocksoft.applock.model.PurchaseData
import com.phonelocksoft.applock.model.PurchasePayTime
import com.phonelocksoft.applock.navigate.FragmentNavigator
import com.phonelocksoft.applock.utils.ServiceConfig
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val serviceConfig: ServiceConfig,
    private val localDatabase: LocalDatabase
) {
    private val TAG = "SubManager"

    private val prefs = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    fun hasProAccess(): Boolean = prefs.getBoolean("hasProAccess", false)
    fun hasSubscription(): Boolean = prefs.getBoolean("hasSubscription", false)

    var weekOffering: PurchaseData? = null
    var monthOffering: PurchaseData? = null
    var yearOffering: PurchaseData? = null
    var lifetimeOffering: PurchaseData? = null

    var afterControlQuestion: Boolean = false
    var afterLockedNTimes: Boolean = false

    fun updateCustomerInfo(customerInfo: CustomerInfo) {
        Log.d(TAG, "updateCustomerInfo: $customerInfo")
        prefs.edit {
            val proAccess = customerInfo.entitlements["pro_access"]?.isActive == true
            Log.d(TAG, "updateProAccess: $proAccess")
            putBoolean("hasProAccess", proAccess)
            putBoolean("hasSubscription", customerInfo.managementURL != null)
        }

        val proAccess = customerInfo.entitlements["pro_access"]
        if (proAccess?.isActive == true && proAccess.periodType == PeriodType.NORMAL) {
            if (!localDatabase.isDebitEventTracked()) {
                Firebase.analytics.logEvent("debit_any_subscription", null)
                Log.d("Analytics", "Log event: debit_any_subscription")

                val expDate = proAccess.expirationDate
                if (expDate == null) {

                } else if (expDate.time - proAccess.latestPurchaseDate.time > 2 * 31 * 24 * 60 * 60 * 1000L) {
                    Firebase.analytics.logEvent("debit_1_year_subscription", null)
                    Log.d("Analytics", "Log event: debit_1_year_subscription")
                } else {
                    Firebase.analytics.logEvent("debit_1_month_subscription", null)
                    Log.d("Analytics", "Log event: debit_1_month_subscription")
                }
            }
            localDatabase.setDebitEventTracked()
        }
    }

    fun updateCustomerInfoManually() {
        Purchases.sharedInstance.getCustomerInfoWith {
            updateCustomerInfo(it)
        }
    }

    fun syncOfferings() {
        Purchases.sharedInstance.getOfferingsWith({ error ->
            Log.d(TAG, "syncOfferings: $error")
        }, {
            try {
                val weekPackage =
                    it.current!!.availablePackages.first { it.packageType == PackageType.MONTHLY }
                val weekPrice = weekPackage.product.price.amountMicros / 1000000.0
                val weekPriceStr = weekPackage.product.price.formatted
                val weekFreeDays =
                    weekPackage.product.subscriptionOptions!!.first().freePhase?.billingPeriod?.value
                        ?: 0
                weekOffering = PurchaseData(
                    weekFreeDays,
                    PurchasePayTime.MONTH,
                    weekPrice,
                    weekPriceStr,
                    weekPackage
                )

                val monthPackage =
                    it.current!!.availablePackages.first { it.packageType == PackageType.MONTHLY }
                val monthPrice = monthPackage.product.price.amountMicros / 1000000.0
                val monthPriceStr = monthPackage.product.price.formatted
                val monthFreeDays =
                    monthPackage.product.subscriptionOptions!!.first().freePhase?.billingPeriod?.value
                        ?: 0
                monthOffering = PurchaseData(
                    monthFreeDays,
                    PurchasePayTime.MONTH,
                    monthPrice,
                    monthPriceStr,
                    monthPackage
                )

                val yearPackage =
                    it.current!!.availablePackages.first { it.packageType == PackageType.ANNUAL }
                val yearPrice = yearPackage.product.price.amountMicros / 1000000.0
                val yearPriceStr = yearPackage.product.price.formatted
                val yearFreeDays =
                    yearPackage.product.subscriptionOptions!!.first().freePhase?.billingPeriod?.value
                        ?: 0
                yearOffering = PurchaseData(
                    yearFreeDays,
                    PurchasePayTime.MONTH,
                    yearPrice,
                    yearPriceStr,
                    yearPackage
                )

                val lifeTimePackage =
                    it.current!!.availablePackages.first { it.packageType == PackageType.LIFETIME }
                val lifeTimePrice = lifeTimePackage.product.price.amountMicros / 1000000.0
                val lifeTimePriceStr = lifeTimePackage.product.price.formatted
                lifetimeOffering = PurchaseData(
                    0,
                    PurchasePayTime.LIFETIME,
                    lifeTimePrice,
                    lifeTimePriceStr,
                    lifeTimePackage
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        })
    }

    fun showSubscriptionFragment(
        fragmentNavigator: FragmentNavigator,
        afterControlQuestion: Boolean = false,
        afterLockedNTimes: Boolean = false
    ) {
        this.afterControlQuestion = afterControlQuestion
        this.afterLockedNTimes = afterLockedNTimes
        var fragmentNumber = Firebase.remoteConfig.getLong("pay_wall_number").toInt()

        if (!afterControlQuestion && fragmentNumber == 3) {
            fragmentNumber = 2
        }

        if (monthOffering?.freeDays == 0 || yearOffering?.freeDays == 0) {
            fragmentNumber = 2
        }

        val fragment = when (fragmentNumber) {
            1 -> PayWall1Fragment()
            2 -> PayWall2Fragment()
            else -> PayWall3Fragment()
        }
        fragmentNavigator.navigate(fragment, afterControlQuestion || afterLockedNTimes)
    }

    fun closeSubscriptionFragment(fragmentNavigator: FragmentNavigator) {
        if (afterControlQuestion) {
            fragmentNavigator.navigate(AppListFragment(), true)
        } else if (afterLockedNTimes) {
            context.sendBroadcast(Intent(MainActivity.ACTION_FINISH))
        } else {
            fragmentNavigator.popBackStack()
        }
    }

    fun logPurchaseCreated() {
        if (afterControlQuestion) {
            Firebase.analytics.logEvent("purchased_after_control_question", null)
            Log.d("Analytics", "Log event: purchased_after_control_question")
        } else {
            Firebase.analytics.logEvent("purchased_after_some_time", null)
            Log.d("Analytics", "Log event: purchased_after_some_time")
        }
    }

    fun openSubscriptionManagementScreen(activityContext: Context) {
        Purchases.sharedInstance.getCustomerInfoWith {
//            val url =
//                "https://play.google.com/store/account/subscriptions?sku=${it.allPurchasedProductIds.firstOrNull() ?: ""}&package=com.phonelocksoft.applock"
            val intent = Intent(Intent.ACTION_VIEW, it.managementURL)
            serviceConfig.allowedAll = true
            activityContext.startActivity(intent)
        }
    }
}