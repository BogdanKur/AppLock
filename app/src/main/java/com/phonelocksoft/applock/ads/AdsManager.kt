package com.phonelocksoft.applock.ads

import android.app.Activity
import android.content.Context
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.ServiceConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.collections.set


@Singleton
class AdsManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localDatabase: LocalDatabase,
    private val serviceConfig: ServiceConfig,
    val subManager: SubManager
) {
    private val TAG = "AdsManager"
    private val interstitialAds = hashMapOf<String, InterstitialAd?>()
    private val rewardedAds = hashMapOf<String, RewardedInterstitialAd?>()
    private var lastInterstitialTime = 0L
    private var lastAfterUnlockInterstitialTime = 0L
    private var lastMenuBannerReloadTime = 0L
    private var isInit = false

    private var fullWidthBannerSize = AdSize.BANNER

    private val adRequests = mutableListOf<String>()

    private val bannerAds = hashMapOf<String, AdView?>()

    var currentInterstitialKey = ""
    var currentBannerKey = ""

    private var initializeListener: () -> Unit = {}

    fun addInitializeListener(listener: () -> Unit) {
        if (isInit) {
            listener()
        } else {
            initializeListener = listener
        }
    }

    private fun loadRewarded(key: String) {
        val id = getRewardedId(key)

        val needShow = needShow(key)
        if (!needShow || id in adRequests) {
            return
        }

        Log.d(TAG, "loadRewarded: $id")

        rewardedAds[id] = null

        val adRequest: AdRequest = AdRequest.Builder().build()
        try {
            RewardedInterstitialAd.load(
                context,
                id,
                adRequest,
                object : RewardedInterstitialAdLoadCallback() {
                    override fun onAdLoaded(p0: RewardedInterstitialAd) {
                        super.onAdLoaded(p0)
                        rewardedAds[id] = p0
                        adRequests.remove(id)
                        Log.d(TAG, "onAdLoaded: $id")
                    }

                    override fun onAdFailedToLoad(p0: LoadAdError) {
                        super.onAdFailedToLoad(p0)
                        Log.d(TAG, "onAdFailedToLoad: $id $p0")
                        rewardedAds[id] = null
                        adRequests.remove(id)

                        CoroutineScope(Dispatchers.Main).launch {
                            delay(10000L)
                            loadRewarded(key)
                        }
                    }
                })
            adRequests.add(id)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }


    private fun loadInterstitial(key: String) {
        val id = getInterstitialId(key)

        val needShow = needShow(key)
        if (!needShow || id in adRequests) {
            return
        }

        Log.d(TAG, "loadInterstitial: $id")

        interstitialAds[id] = null

        val adRequest: AdRequest = AdRequest.Builder().build()
        try {
            InterstitialAd.load(context, id, adRequest, object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(p0: InterstitialAd) {
                    super.onAdLoaded(p0)
                    interstitialAds[id] = p0
                    adRequests.remove(id)
                    Log.d(TAG, "onAdLoaded: $id")
                }

                override fun onAdFailedToLoad(p0: LoadAdError) {
                    super.onAdFailedToLoad(p0)
                    Log.d(TAG, "onAdFailedToLoad: $id $p0")
                    interstitialAds[id] = null
                    adRequests.remove(id)

                    CoroutineScope(Dispatchers.Main).launch {
                        delay(10000L)
                        loadInterstitial(key)
                    }
                }
            })
            adRequests.add(id)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun buildBannerMapKey(id: String, adSize: AdSize): String {
        return "${id}_${adSize.width}_${adSize.height}"
    }

    private fun loadBanner(key: String, adSize: AdSize, reload: Boolean = false) {
        val id = getBannerId(key)

        val needShow = needShow(key)
        val mapKey = buildBannerMapKey(id, adSize)

        if (!needShow || bannerAds[mapKey] != null && !reload) {
            return
        }

        Log.d(TAG, "loadBanner: $mapKey")

        val adView = AdView(context)
        adView.adUnitId = id
        adView.setAdSize(adSize)
        val adRequest: AdRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)
        bannerAds[mapKey] = adView
    }

    private fun getRewardedId(key: String): String {
        return if (TEST_MODE) TEST_REWARDED_ID else Firebase.remoteConfig.getString("${key}_replace_code")
    }

    private fun getInterstitialId(key: String): String {
        return if (TEST_MODE) TEST_INTERSTITIAL_ID else Firebase.remoteConfig.getString("${key}_replace_code")
    }

    private fun getBannerId(key: String): String {
        return if (TEST_MODE) TEST_BANNER_ID else Firebase.remoteConfig.getString("${key}_replace_code")
    }

    fun getBannerAds(key: String): AdView? {
        val needShow = needShow(key)
        if (!needShow) {
            return null
        }

        val id = getBannerId(key)
        val size = getAdSize(key)
        val adView = bannerAds[buildBannerMapKey(id, size)]

        val timeout = Firebase.remoteConfig.getLong("banner_ads_reload_timeout")
        if ((System.currentTimeMillis() - lastMenuBannerReloadTime) < (timeout * 1000) && key == "menu_banner") {
            return adView
        }
        if (key == "menu_banner") {
            lastMenuBannerReloadTime = System.currentTimeMillis()
        }

        reloadBanner(key)
        return adView
    }

    fun hasRewarded(key: String): Boolean {
        val needShow = needShow(key)
        val id = getRewardedId(key)
        return needShow && rewardedAds[id] != null
    }

    fun needShow(key: String): Boolean {
        return Firebase.remoteConfig.getBoolean("show_all_ads") && Firebase.remoteConfig.getBoolean(
            "${key}_show"
        ) && !subManager.hasProAccess()
    }

    fun hasInterstitial(key: String): Boolean {
        val needShow = needShow(key)
        val timeout = Firebase.remoteConfig.getLong("fullscreen_ads_timeout")
        val afterUnlockTimeout = Firebase.remoteConfig.getLong("after_unlock_applock_app_timeout")
        val id = getInterstitialId(key)
        return needShow && interstitialAds[id] != null && (System.currentTimeMillis() >= lastInterstitialTime + timeout * 1000 || key == "ad_after_n_lockout_notifications")
                && (key != "after_unlock_applock_app" || System.currentTimeMillis() >= lastAfterUnlockInterstitialTime + afterUnlockTimeout * 1000)
    }

    fun showRewarded(
        key: String,
        activity: Activity,
        needReload: Boolean = true,
        onReward: () -> Unit
    ) {
        if (hasRewarded(key)) {
            val id = getRewardedId(key)
            rewardedAds[id]!!.fullScreenContentCallback =
                object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        Log.d(TAG, "Ad was clicked.")
                    }

                    override fun onAdDismissedFullScreenContent() {
                        Log.d(TAG, "Ad dismissed fullscreen content.")
                        rewardedAds[id] = null
                        if (needReload) {
                            loadRewarded(key)
                        }
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e(TAG, "Ad failed to show fullscreen content.")
                        rewardedAds[id] = null
                        if (needReload) {
                            loadRewarded(key)
                        }
                    }

                    override fun onAdImpression() {
                        Log.d(TAG, "Ad recorded an impression.")
                    }

                    override fun onAdShowedFullScreenContent() {
                        Log.d(TAG, "Ad showed fullscreen content.")
                    }
                }
            serviceConfig.allowedAll = true
            rewardedAds[id]!!.show(
                activity
            ) {
                onReward()
            }
        }
    }


    fun showInterstitial(key: String, activity: Activity, needReload: Boolean = true, lockAfter: Boolean = false) {
        if (hasInterstitial(key)) {
            val id = getInterstitialId(key)
            interstitialAds[id]!!.fullScreenContentCallback =
                object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        Log.d(TAG, "Ad was clicked.")
                    }

                    override fun onAdDismissedFullScreenContent() {
                        Log.d(TAG, "Ad dismissed fullscreen content.")

                        if (lockAfter) {
                            serviceConfig.allowedAll = false
                        }

                        interstitialAds[id] = null
                        if (needReload) {
                            loadRewarded(key)
                        }
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e(TAG, "Ad failed to show fullscreen content.")

                        if (lockAfter) {
                            serviceConfig.allowedAll = false
                        }

                        interstitialAds[id] = null
                        if (needReload) {
                            loadRewarded(key)
                        }
                    }

                    override fun onAdImpression() {
                        Log.d(TAG, "Ad recorded an impression.")
                    }

                    override fun onAdShowedFullScreenContent() {
                        Log.d(TAG, "Ad showed fullscreen content.")
                    }
                }
            lastInterstitialTime = System.currentTimeMillis()
            if (key == "after_unlock_applock_app") {
                lastAfterUnlockInterstitialTime = System.currentTimeMillis()
            }
            serviceConfig.allowedAll = true
            interstitialAds[id]!!.show(activity)
        }
    }

    fun loadLockedNTimes() {
        Log.d(TAG, "loadLockedNTimes: ")
        loadInterstitial("ad_after_n_lockout_notifications")
    }

    private fun loadAllRewarded() {
        Log.d(TAG, "loadAllRewarded: ")
        if (localDatabase.getIntruders().isNotEmpty()) {
            loadRewarded("ads_for_show_intruder")
        }
    }

    private fun loadAllInterstitials() {
        Log.d(TAG, "loadAllInterstitials: ")
        loadInterstitial("recommended_apps_block")
        loadInterstitial("main_page_lock")
        loadInterstitial("auto_block_apps")
        loadInterstitial("password_vibration")
        loadInterstitial("password_error_vibration")
        loadInterstitial("fingerprint")
        loadInterstitial("applock_autoload")
        loadInterstitial("disabling_optimization")
        loadInterstitial("pattern_change_confirm")
        loadInterstitial("pin_change_confirm")
        loadInterstitial("pin_change_confirm")
        loadInterstitial("delete_security")
        loadInterstitial("hide_icon")
        loadInterstitial("after_security_question")
        loadInterstitial("after_unlock_applock_app")
        loadInterstitial("ads_activation_intruder")
        loadInterstitial("ad_show_after_paywall")
    }

    private fun loadAllBanners(activity: AppCompatActivity) {
        Log.d(TAG, "loadAllBanners: ")
        fullWidthBannerSize = activity.getBannerAdSize()

        loadBanner("auto_block_apps_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("password_vibration_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("password_error_vibration_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("fingerprint_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("applock_autoload_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("disabling_optimization_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("pattern_change_confirm_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("pin_change_confirm_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("main_page_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("delete_security_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("hide_icon_banner", AdSize.MEDIUM_RECTANGLE)
        loadBanner("banner_ads_activation_intruder", AdSize.MEDIUM_RECTANGLE)
        loadBanner("menu_banner", fullWidthBannerSize)
    }

    private fun getAdSize(key: String): AdSize {
        val size = when (key) {
            "menu_banner" -> fullWidthBannerSize
            else -> AdSize.MEDIUM_RECTANGLE
        }
        return size
    }

    private fun reloadBanner(key: String) {
        val size = getAdSize(key)
        loadBanner(key, size, true)
    }

    fun init(activity: AppCompatActivity) {
        Log.d(TAG, "init: ")
        if (!isInit) {
            Firebase.remoteConfig.fetchAndActivate().addOnCompleteListener {
                loadAllInterstitials()
                loadAllBanners(activity)
                loadAllRewarded()
                isInit = true
                initializeListener()
            }
        } else {
            loadAllRewarded()
        }
    }

    companion object {
        fun Activity.getBannerAdSize(): AdSize {
            val display: Display = windowManager.defaultDisplay
            val outMetrics = DisplayMetrics()
            display.getMetrics(outMetrics)
            val widthPixels = outMetrics.widthPixels.toFloat()
            val density = outMetrics.density
            val adWidth = (widthPixels / density).toInt()
            return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, adWidth)
        }
    }
}