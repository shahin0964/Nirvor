package com.nirvor.app.games.net

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.nirvor.app.BuildConfig

/**
 * Manages Google AdMob Rewarded video ads for "🎬 ফ্রি কয়েন".
 * Uses the real Ad Unit ID in release builds and Google's test ID in debug builds.
 */
object AdManager {
    private const val REAL_REWARDED_ID = "ca-app-pub-5241695631813558/5511465407"
    private const val TEST_REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    private val rewardedUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_ID else REAL_REWARDED_ID

    private var initialized = false
    private var loading = false
    private var rewardedAd: RewardedAd? = null

    fun init(context: Context) {
        val app = context.applicationContext
        if (!initialized) {
            initialized = true
            runCatching { MobileAds.initialize(app) }
        }
        preload(app)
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
                        rewardedAd = ad
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loading = false
                        rewardedAd = null
                    }
                },
            )
        }.onFailure { loading = false }
    }

    fun showFreeCoinAd(
        context: Context,
        onReward: (Int) -> Unit,
        onStatus: (String) -> Unit,
    ) {
        if (!AdminConfig.adsEnabled) {
            onStatus("⏸️ ফ্রি কয়েন অ্যাড এখন সাময়িকভাবে বন্ধ আছে")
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
            onStatus("⏳ ভিডিও অ্যাড লোড হচ্ছে, কয়েক সেকেন্ড পর আবার চাপুন")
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
        val coins = AdminConfig.adRewardCoins.coerceIn(10, 5_000)
        ad.show(activity) {
            onReward(coins)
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
