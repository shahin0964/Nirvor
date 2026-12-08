package com.nirvor.app.games.net

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.nirvor.app.BuildConfig

/**
 * Manages Google AdMob Rewarded video ads ("🎬 ফ্রি কয়েন", 50% refund)
 * and Interstitial match-end ads (shown every 2 matches with no coin reward).
 */
object AdManager {
    private const val REAL_REWARDED_ID = "ca-app-pub-5241695631813558/5511465407"
    private const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"
    private const val REAL_INTERSTITIAL_ID = "ca-app-pub-5241695631813558/8030525377"
    private const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"

    private val rewardedUnitId: String
        get() = if (BuildConfig.DEBUG || AdminConfig.adTestMode) TEST_REWARDED_ID else REAL_REWARDED_ID

    private val interstitialUnitId: String
        get() = if (BuildConfig.DEBUG || AdminConfig.adTestMode) TEST_INTERSTITIAL_ID else REAL_INTERSTITIAL_ID

    private var initialized = false
    private var loading = false
    private var loadingInterstitial = false
    private var rewardedAd: RewardedAd? = null
    private var interstitialAd: InterstitialAd? = null
    private var matchCounter = 0
    private var lastErr = ""

    fun init(context: Context) {
        val app = context.applicationContext
        if (!initialized) {
            initialized = true
            runCatching { MobileAds.initialize(app) }
        }
        preload(app)
        preloadInterstitial(app)
    }

    fun preloadInterstitial(context: Context) {
        if (!AdminConfig.adsEnabled || loadingInterstitial || interstitialAd != null) return
        loadingInterstitial = true
        val app = context.applicationContext
        runCatching {
            InterstitialAd.load(
                app,
                interstitialUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        loadingInterstitial = false
                        interstitialAd = ad
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loadingInterstitial = false
                        interstitialAd = null
                    }
                },
            )
        }.onFailure { loadingInterstitial = false }
    }

    /** Shows an Interstitial ad after every 2nd match (gives no coins). Always invokes [onDone]. */
    fun maybeShowMatchEndAd(context: Context, skip: Boolean = false, onDone: () -> Unit) {
        if (skip || !AdminConfig.adsEnabled) {
            onDone()
            return
        }
        matchCounter++
        if (matchCounter % 2 != 0) {
            preloadInterstitial(context)
            onDone()
            return
        }
        val activity = context.findActivity()
        val ad = interstitialAd
        if (activity == null || ad == null) {
            preloadInterstitial(context)
            onDone()
            return
        }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial(context)
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(err: AdError) {
                preloadInterstitial(context)
                onDone()
            }
        }
        ad.show(activity)
    }

    fun preload(context: Context) {
        if (!AdminConfig.adsEnabled || loading || rewardedAd != null) return
        loading = true
        val app = context.applicationContext
        runCatching {
            RewardedAd.load(
                app,
                rewardedUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        loading = false
                        lastErr = ""
                        rewardedAd = ad
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loading = false
                        rewardedAd = null
                        lastErr = "Code ${err.code}"
                    }
                },
            )
        }.onFailure { loading = false }
    }

    fun showFreeCoinAd(
        context: Context,
        onReward: (Int) -> Unit,
        onStatus: (String) -> Unit,
    ) = showRewardedAd(context, AdminConfig.adRewardCoins.coerceIn(10, 5_000), onReward, onStatus)

    fun showRewardedAd(
        context: Context,
        rewardCoins: Int,
        onReward: (Int) -> Unit,
        onStatus: (String) -> Unit,
    ) {
        if (!AdminConfig.adsEnabled) {
            onStatus("⏸️ অ্যাড এখন সাময়িকভাবে বন্ধ আছে")
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onStatus("⚠️ অ্যাড দেখানো যাচ্ছে না")
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            init(context)
            val hint = if (lastErr.isNotEmpty()) " ($lastErr — নতুন AdMob ইউনিট চালু হতে সময় লাগে)" else ""
            onStatus("⏳ ভিডিও অ্যাড লোড হচ্ছে$hint")
            return
        }
        rewardedAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preload(context)
            }

            override fun onAdFailedToShowFullScreenContent(err: AdError) {
                preload(context)
                onStatus("⚠️ অ্যাড দেখাতে সমস্যা হয়েছে, আবার চেষ্টা করুন")
            }
        }
        ad.show(activity) {
            onReward(rewardCoins)
        }
    }

    private fun Context.findActivity(): Activity? {
        var c: Context? = this
        while (c is ContextWrapper) {
            if (c is Activity) return c
            c = c.baseContext
        }
        return null
    }
}
