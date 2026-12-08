package com.nirvor.app.games.net

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.nirvor.app.BuildConfig
import java.security.MessageDigest

/**
 * Client-side Anti-Cheat & Tamper Guard:
 * 1) Detects repackaged/debuggable mod APKs & common hooking frameworks before online play.
 * 2) Enforces chat rate-limiting (1.5s cooldown) and basic profanity/control-char filtering.
 * 3) Provides SHA-256 integrity hashing for local profile economy values (coins, gems, xp, rp).
 */
object AntiCheat {
    private var lastChatMs = 0L
    private const val CHAT_COOLDOWN_MS = 1500L
    private const val PROFILE_PEPPER = "Nirvor_v2_Integrity_#9472"

    private val blockedWords = listOf("hack", "cheat", "modapk", "fuck", "bitch", "bastard", "madarchod", "bainchod")

    /** True when the app passes basic tamper & environment checks. */
    fun isGenuine(context: Context): Boolean {
        if (!BuildConfig.DEBUG) {
            val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            if (debuggable) return false
        }
        val hasHook = listOf(
            "de.robv.android.xposed.XposedBridge",
            "com.saurik.substrate.MS",
        ).any { cls ->
            try {
                Class.forName(cls)
                true
            } catch (_: Throwable) {
                false
            }
        }
        if (hasHook) return false

        return try {
            val pm = context.packageManager
            val hasCert = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val certs = info.signingInfo?.apkContentsSigners
                certs != null && certs.isNotEmpty()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                val sigs = info.signatures
                sigs != null && sigs.isNotEmpty()
            }
            hasCert
        } catch (_: Exception) {
            false
        }
    }

    /** Enforces 1.5s chat cooldown to prevent spam. */
    fun canSendChat(): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastChatMs < CHAT_COOLDOWN_MS) return false
        lastChatMs = now
        return true
    }

    /** Strips control characters and masks blocked words. */
    fun cleanChat(raw: String): String {
        var text = raw.filter { !it.isISOControl() }.trim().take(60)
        if (text.isEmpty()) return ""
        for (w in blockedWords) {
            text = text.replace(Regex("\\b${Regex.escape(w)}\\b", RegexOption.IGNORE_CASE), "***")
        }
        return text
    }

    /** Integrity hash for local economy values so casual SharedPreferences tampering is caught. */
    fun signEconomy(game: String, xp: Int, coins: Int, gems: Int, rp: Int): String {
        val payload = "$PROFILE_PEPPER:$game:$xp:$coins:$gems:$rp"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
