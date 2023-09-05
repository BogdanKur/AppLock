package com.phonelocksoft.applock.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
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
    private val serviceConfig: ServiceConfig
) {
    private val TAG = "AdsManager"
    private val interstitialAds = hashMapOf<String, InterstitialAd?>()
    private var lastInterstitialTime = 0L
    private var lastAfterUnlockInterstitialTime = 0L
    private var isInit = false
    val bannerAds = hashMapOf<String, AdView?>()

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

    fun loadInterstitial(key: String) {
        interstitialAds[key] = null
        val id =
            if (TEST_MODE) TEST_INTERSTITIAL_ID else Firebase.remoteConfig.getString("${key}_replace_code")
        val needShow =
            Firebase.remoteConfig.getBoolean("show_all_ads") && Firebase.remoteConfig.getBoolean("${key}_show")

        if (!needShow) {
            return
        }

        val adRequest: AdRequest = AdRequest.Builder().build()
        try {
            InterstitialAd.load(context, id, adRequest, object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(p0: InterstitialAd) {
                    super.onAdLoaded(p0)
                    interstitialAds[key] = p0
                    Log.d(TAG, "onAdLoaded: $key")
                }

                override fun onAdFailedToLoad(p0: LoadAdError) {
                    super.onAdFailedToLoad(p0)
                    Log.d(TAG, "onAdFailedToLoad: $key $p0")
                    interstitialAds[key] = null

                    CoroutineScope(Dispatchers.Main).launch {
                        delay(10000L)
                        loadInterstitial(key)
                    }
                }
            })
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadBanner(key: String, adSize: AdSize) {
        bannerAds[key] = null
        val id =
            if (TEST_MODE) TEST_BANNER_ID else Firebase.remoteConfig.getString("${key}_replace_code")
        val needShow =
            Firebase.remoteConfig.getBoolean("show_all_ads") && Firebase.remoteConfig.getBoolean("${key}_show")

        if (!needShow) {
            return
        }

        val adView = AdView(context)
        adView.adUnitId = id
        adView.setAdSize(adSize)
        val adRequest: AdRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)

        bannerAds[key] = adView
    }

    fun hasInterstitial(key: String): Boolean {
        val needShow =
            Firebase.remoteConfig.getBoolean("show_all_ads") && Firebase.remoteConfig.getBoolean("${key}_show")
        val timeout = Firebase.remoteConfig.getLong("fullscreen_ads_timeout")
        val afterUnlockTimeout = Firebase.remoteConfig.getLong("after_unlock_applock_app_timeout")
        return needShow && interstitialAds[key] != null && System.currentTimeMillis() >= lastInterstitialTime + timeout * 1000
                && (key != "after_unlock_applock_app" || System.currentTimeMillis() >= lastAfterUnlockInterstitialTime + afterUnlockTimeout * 1000)
    }

    fun showInterstitial(key: String, activity: Activity) {
        if (hasInterstitial(key)) {
            interstitialAds[key]!!.fullScreenContentCallback =
                object : FullScreenContentCallback() {
                    override fun onAdClicked() {
                        Log.d(TAG, "Ad was clicked.")
                    }

                    override fun onAdDismissedFullScreenContent() {
                        Log.d(TAG, "Ad dismissed fullscreen content.")
                        interstitialAds[key] = null
                        loadInterstitial(key)
                    }

                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        Log.e(TAG, "Ad failed to show fullscreen content.")
                        interstitialAds[key] = null
                        loadInterstitial(key)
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
            interstitialAds[key]!!.show(activity)
        }
    }

    fun loadAllInterstitials() {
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
    }

    fun loadAllBanners() {
        Log.d(TAG, "loadAllBanners: ")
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
        loadBanner("menu_banner", AdSize.LEADERBOARD)
    }

    fun init() {
        Log.d(TAG, "init: ")
        if (!isInit) {
            Firebase.remoteConfig.fetchAndActivate().addOnCompleteListener {
                loadAllInterstitials()
                loadAllBanners()
                isInit = true
                initializeListener()
            }
        }
    }
}