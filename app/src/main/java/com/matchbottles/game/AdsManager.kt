package com.matchbottles.game

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Ads are deliberately test-only in debug builds. Release builds use the publisher's
 * supplied ad-unit IDs. Reward is granted only from OnUserEarnedRewardListener.
 */
class AdsManager(private val context: Context) {
    companion object {
        private const val REWARDED_LIVE = "ca-app-pub-7659571551811657/3407193586"
        private const val INTERSTITIAL_LIVE = "ca-app-pub-7659571551811657/7819055198"
        private const val REWARDED_TEST = "ca-app-pub-3940256099942544/5224354917"
        private const val INTERSTITIAL_TEST = "ca-app-pub-3940256099942544/1033173712"
    }

    private val rewardedUnit get() = if (BuildConfig.DEBUG) REWARDED_TEST else REWARDED_LIVE
    private val interstitialUnit get() = if (BuildConfig.DEBUG) INTERSTITIAL_TEST else INTERSTITIAL_LIVE
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var initialized = false

    fun initialize() {
        if (initialized) return
        initialized = true
        MobileAds.initialize(context) {
            loadRewarded()
            loadInterstitial()
        }
    }

    fun loadRewarded() {
        RewardedAd.load(context, rewardedUnit, AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) { rewardedAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { rewardedAd = null }
            })
    }

    fun showRewarded(activity: Activity, onReward: () -> Unit, onUnavailable: () -> Unit, onClosed: () -> Unit = {}) {
        val ad = rewardedAd
        if (ad == null) {
            loadRewarded()
            onUnavailable()
            return
        }
        rewardedAd = null
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadRewarded(); onClosed() }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                loadRewarded(); onClosed()
            }
        }
        ad.show(activity) {
            if (!earned) {
                earned = true
                onReward()
            }
        }
    }

    fun loadInterstitial() {
        InterstitialAd.load(context, interstitialUnit, AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) { interstitialAd = ad }
                override fun onAdFailedToLoad(error: LoadAdError) { interstitialAd = null }
            })
    }

    fun showInterstitial(activity: Activity) {
        val ad = interstitialAd
        if (ad == null) {
            loadInterstitial()
            return
        }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { loadInterstitial() }
            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) { loadInterstitial() }
        }
        ad.show(activity)
    }
}
