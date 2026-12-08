package com.nirvor.app.games.net

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nirvor.app.BuildConfig
import com.nirvor.app.games.GameId
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.PlayerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Firebase Auth said no; [code] is its error code (EMAIL_EXISTS, INVALID_LOGIN_CREDENTIALS, …). */
class AuthException(val code: String) : IOException(code) {
    /** The reason in Bangla, for the screen. */
    val bn: String
        get() = when {
            code.startsWith("EMAIL_EXISTS") -> "এই ইমেইলে আগেই অ্যাকাউন্ট আছে, লগইন করুন"
            code.startsWith("INVALID_LOGIN_CREDENTIALS") || code.startsWith("INVALID_PASSWORD") || code.startsWith("EMAIL_NOT_FOUND") ->
                "ইমেইল বা পাসওয়ার্ড ভুল"
            code.startsWith("INVALID_EMAIL") -> "ইমেইল ঠিক নেই"
            code.startsWith("WEAK_PASSWORD") -> "পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের দিন"
            code.startsWith("TOO_MANY_ATTEMPTS") -> "অনেকবার চেষ্টা হয়েছে, কিছুক্ষণ পরে আবার চেষ্টা করুন"
            code.startsWith("USER_DISABLED") -> "এই অ্যাকাউন্ট বন্ধ করা আছে"
            code.startsWith("OPERATION_NOT_ALLOWED") -> "Firebase-এ Email/Password সাইন-ইন চালু করা হয়নি"
            code.startsWith("LOGIN_AGAIN") -> "আবার লগইন করুন"
            code.startsWith("CONFIGURATION_NOT_FOUND") -> "Firebase-এ Authentication চালু করা হয়নি"
            else -> "সমস্যা হয়েছে ($code)"
        }
}

/**
 * Sign-in for online play. A player logs in or signs up with email and password; the same account
 * works on any phone. Players of older versions had a guest (anonymous) account: signing up turns
 * that guest into the new account, so nothing is lost.
 */
object Online {
    private var idToken = ""
    internal var uid = ""
        private set
    private var expiresAt = 0L

    /** The logged-in email, "" when logged out. Compose state: screens follow it. */
    var email by mutableStateOf("")
        private set

    /** Chose "অতিথি হিসেবে চালান" on the login screen: the app works, online play asks to log in. */
    var guest by mutableStateOf(false)
        private set
    private var loaded = false

    /** False in a build made without google-services.json. */
    val available: Boolean get() = BuildConfig.FIREBASE_KEY.isNotEmpty() && BuildConfig.FIREBASE_URL.isNotEmpty()

    val signedIn: Boolean get() = email.isNotEmpty()

    private fun sp(context: Context) = context.applicationContext.getSharedPreferences("nirvor_online", Context.MODE_PRIVATE)

    /** Reads the saved login once. */
    fun load(context: Context) {
        if (loaded) return
        loaded = true
        email = sp(context).getString("email", "").orEmpty()
        guest = sp(context).getBoolean("guest", false)
    }

    fun continueAsGuest(context: Context) {
        guest = true
        sp(context).edit().putBoolean("guest", true).apply()
    }

    private fun post(url: String, type: String, body: String): JSONObject {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 12_000
            doOutput = true
            setRequestProperty("Content-Type", type)
        }
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            if (code == 400) {
                val text = c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val reason = try {
                    JSONObject(text).getJSONObject("error").getString("message")
                } catch (e: Exception) {
                    "BAD_REQUEST"
                }
                // a refresh token that no longer works
                if (reason.startsWith("TOKEN_EXPIRED") || reason.startsWith("INVALID_REFRESH_TOKEN") || reason.startsWith("USER_NOT_FOUND")) throw DeniedException()
                throw AuthException(reason)
            }
            if (code !in 200..299) throw if (code in 401..403) DeniedException() else IOException("sign-in $code")
            val raw = c.inputStream.bufferedReader().use { it.readText() }
            return try {
                JSONObject(raw)
            } catch (e: org.json.JSONException) {
                throw IOException("সার্ভার থেকে সঠিক উত্তর আসেনি", e)
            }
        } finally {
            c.disconnect()
        }
    }

    private fun json(vararg pairs: Pair<String, Any>): String = JSONObject().apply { pairs.forEach { (k, v) -> put(k, v) } }.toString()

    private fun keep(context: Context, o: JSONObject, mail: String?) {
        idToken = o.optString("idToken").ifEmpty { o.optString("id_token") }
        uid = o.optString("localId").ifEmpty { o.optString("user_id") }
        val refresh = o.optString("refreshToken").ifEmpty { o.optString("refresh_token") }
        expiresAt = System.currentTimeMillis() + (o.optString("expiresIn").ifEmpty { o.optString("expires_in") }.toLongOrNull() ?: 3600) * 1000 - 300_000
        val e = sp(context).edit().putString("refresh", refresh)
        if (mail != null) {
            e.putString("email", mail).putBoolean("guest", false)
            email = mail
            guest = false
        }
        e.apply()
    }

    @Synchronized
    private fun token(context: Context): String {
        load(context)
        if (idToken.isNotEmpty() && System.currentTimeMillis() < expiresAt) return idToken
        val key = BuildConfig.FIREBASE_KEY
        val saved = sp(context).getString("refresh", null)
        if (saved != null) {
            try {
                keep(
                    context,
                    post(
                        "https://securetoken.googleapis.com/v1/token?key=$key",
                        "application/x-www-form-urlencoded",
                        "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(saved, "UTF-8"),
                    ),
                    null,
                )
                return idToken
            } catch (e: DeniedException) {
                // the account is gone or its password was changed: log in again
                logOut(context)
            }
        }
        if (signedIn) throw AuthException("LOGIN_AGAIN")
        throw NotSignedIn()
    }

    /** Online play needs a login first. */
    class NotSignedIn : IOException("not signed in")

    /** New account. A guest account of this phone becomes this account (same player id). */
    suspend fun signUp(context: Context, mail: String, password: String, player: PlayerProfile) = withContext(Dispatchers.IO) {
        val key = BuildConfig.FIREBASE_KEY
        val guest = sp(context).getString("refresh", null) != null && !signedIn
        val o = if (guest) {
            val t = try {
                token(context)
            } catch (e: IOException) {
                ""
            }
            if (t.isNotEmpty()) {
                post(
                    "https://identitytoolkit.googleapis.com/v1/accounts:update?key=$key",
                    "application/json",
                    json("idToken" to t, "email" to mail, "password" to password, "returnSecureToken" to true),
                )
            } else null
        } else null
        keep(
            context,
            o ?: post(
                "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$key",
                "application/json",
                json("email" to mail, "password" to password, "returnSecureToken" to true),
            ),
            mail,
        )
        saveProfile(context, player)
    }

    suspend fun logIn(context: Context, mail: String, password: String, player: PlayerProfile) = withContext(Dispatchers.IO) {
        keep(
            context,
            post(
                "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${BuildConfig.FIREBASE_KEY}",
                "application/json",
                json("email" to mail, "password" to password, "returnSecureToken" to true),
            ),
            mail,
        )
        // the nickname and avatar saved by this account on another phone
        try {
            val p = db(context).get("users/$uid") as? JSONObject
            val nick = p?.optString("nick").orEmpty()
            withContext(Dispatchers.Main) {
                if (nick.isNotBlank()) player.rename(nick)
                p?.optString("avatar")?.takeIf { it.isNotEmpty() }?.let { player.adopt(listOf(it), it) }
            }
        } catch (e: IOException) {
            // the profile comes next time
        }
        if (player.nick.isNotBlank()) saveProfile(context, player)
    }

    suspend fun resetPassword(mail: String) = withContext(Dispatchers.IO) {
        post(
            "https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=${BuildConfig.FIREBASE_KEY}",
            "application/json",
            json("requestType" to "PASSWORD_RESET", "email" to mail),
        )
        Unit
    }

    fun logOut(context: Context) {
        idToken = ""
        uid = ""
        expiresAt = 0
        email = ""
        guest = false
        sp(context).edit().remove("refresh").remove("email").remove("guest").apply()
    }

    internal fun db(context: Context): Rtdb {
        val app = context.applicationContext
        return Rtdb(BuildConfig.FIREBASE_URL) { token(app) }
    }

    internal fun ensureUid(context: Context): String {
        token(context.applicationContext)
        return uid
    }

    /** Nickname and avatar under users/{uid}, so they follow the account to another phone. */
    suspend fun saveProfile(context: Context, player: PlayerProfile) = withContext(Dispatchers.IO) {
        if (!signedIn || player.nick.isBlank()) return@withContext
        try {
            db(context).put(
                "users/${token(context).let { uid }}",
                JSONObject()
                    .put("nick", player.nick.take(24))
                    .put("avatar", player.avatar.take(16))
                    .put("t", JSONObject().put(".sv", "timestamp"))
                    .toString(),
            )
        } catch (e: IOException) {
            // saved next time
        }
    }

    data class LeaderboardRow(
        val uid: String,
        val nick: String,
        val avatar: String,
        val wins: Int,
        val rp: Int,
        val level: Int,
    )

    suspend fun pushScore(context: Context, profile: GameProfile) = withContext(Dispatchers.IO) {
        if (!signedIn || profile.player.nick.isBlank()) return@withContext
        try {
            val tok = token(context)
            if (tok.isEmpty() || uid.isEmpty()) return@withContext
            val d = profile.data
            db(context).put(
                "leaderboard/${profile.game.name}/$uid",
                JSONObject()
                    .put("nick", profile.player.nick.take(24))
                    .put("avatar", profile.player.avatarItem.emoji.take(16))
                    .put("wins", d.wins)
                    .put("rp", d.rp)
                    .put("level", d.level)
                    .put("t", JSONObject().put(".sv", "timestamp"))
                    .toString(),
            )
        } catch (_: Exception) {
            // best-effort leaderboard sync
        }
    }

    suspend fun fetchLeaderboard(context: Context, game: GameId): List<LeaderboardRow> = withContext(Dispatchers.IO) {
        if (!available || !signedIn) return@withContext emptyList()
        try {
            val raw = db(context).get("leaderboard/${game.name}") as? JSONObject ?: return@withContext emptyList()
            val list = ArrayList<LeaderboardRow>()
            val keys = raw.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val obj = raw.optJSONObject(id) ?: continue
                list.add(
                    LeaderboardRow(
                        uid = id,
                        nick = obj.optString("nick", "খেলোয়াড়"),
                        avatar = obj.optString("avatar", "🙂"),
                        wins = obj.optInt("wins", 0),
                        rp = obj.optInt("rp", 100),
                        level = obj.optInt("level", 1),
                    )
                )
            }
            list.sortedWith(compareByDescending<LeaderboardRow> { it.rp }.thenByDescending { it.wins }).take(50)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Signs in (when needed) and gets ready to look for an opponent. */
    suspend fun matchmaker(context: Context, game: GameId, player: PlayerProfile): Matchmaker = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        token(app)
        Matchmaker(db(app), game.name, Person(uid, player.nick.ifBlank { "খেলোয়াড়" }, player.avatarItem.emoji))
    }
}
