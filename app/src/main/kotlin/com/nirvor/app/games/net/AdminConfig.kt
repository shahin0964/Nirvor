package com.nirvor.app.games.net

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nirvor.app.BuildConfig
import com.nirvor.app.games.GameId
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.ItemStats
import com.nirvor.app.games.Rarity
import com.nirvor.app.games.Slot
import com.nirvor.app.games.StoreItem
import com.nirvor.app.games.carrom.CarromArena
import com.nirvor.app.games.carrom.PrimePass
import com.nirvor.app.games.carrom.PrimeTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class CustomStoreItem(
    val id: String,
    val game: String = "Carrom",
    val slot: Slot,
    val name: String,
    val imageUrl: String,
    val price: Int,
    val gems: Boolean,
    val aim: Int,
    val force: Int,
    val time: Int,
    val rarity: Rarity,
) {
    fun toStoreItem(): StoreItem = StoreItem(
        id = id,
        slot = slot,
        name = name,
        emoji = "✨",
        price = price,
        gems = gems,
        level = 1,
        note = "লাইভ অ্যাডমিন আইটেম",
        colors = listOf(0xFFF59E0B, 0xFF7C3AED, 0xFFFDE047),
        style = "custom",
        rarity = rarity,
    )
}

data class CustomFlashEvent(
    val id: String,
    val title: String,
    val desc: String,
    val target: Int,
    val coins: Int,
    val gems: Int,
    val active: Boolean = true,
)

/**
 * Live Firebase-backed Admin Config & Moderation controller.
 * Write access is locked both in UI and Firebase RTDB rules strictly to [ADMIN_EMAIL].
 */
object AdminConfig {
    const val ADMIN_EMAIL = "md.shahin0962@gmail.com"
    private const val PREF = "nirvor_admin_cfg"
    private val imgMem = ConcurrentHashMap<String, Bitmap>()

    val isAdmin: Boolean
        get() = Online.signedIn && Online.email.equals(ADMIN_EMAIL, ignoreCase = true)

    var noticeBanner by mutableStateOf("")
        private set
    var maintenanceMode by mutableStateOf(false)
        private set
    var maintenanceMsg by mutableStateOf("সার্ভারে আপডেটের কাজ চলছে, কিছুক্ষণ পর চেষ্টা করুন")
        private set
    var storeDiscountPct by mutableIntStateOf(0)
        private set
    var coinMultiplier by mutableIntStateOf(1)
        private set
    var xpMultiplier by mutableIntStateOf(1)
        private set
    var freeBoxHours by mutableIntStateOf(6)
        private set
    var spinMultiplier by mutableIntStateOf(1)
        private set
    var adsEnabled by mutableStateOf(true)
        private set
    var adTestMode by mutableStateOf(false)
        private set
    var adRewardCoins by mutableIntStateOf(100)
        private set
    var posterTitle by mutableStateOf("")
        private set
    var posterUrl by mutableStateOf("")
        private set
    var globalGiftId by mutableStateOf("")
        private set
    var globalGiftTitle by mutableStateOf("")
        private set
    var globalGiftCoins by mutableIntStateOf(0)
        private set
    var globalGiftGems by mutableIntStateOf(0)
        private set
    var minVersionCode by mutableIntStateOf(0)
        private set
    var updateMsg by mutableStateOf("")
        private set
    var updateUrl by mutableStateOf("")
        private set
    var arenaOverrides by mutableStateOf<Map<String, Pair<Int, Int>>>(emptyMap())
        private set
    var disabledArenas by mutableStateOf<Set<String>>(emptySet())
        private set
    var storePriceOverrides by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var disabledStoreItems by mutableStateOf<Set<String>>(emptySet())
        private set
    var disabledGames by mutableStateOf<Set<String>>(emptySet())
        private set
    var customStoreItems by mutableStateOf<List<CustomStoreItem>>(emptyList())
        private set
    var customFlashEvents by mutableStateOf<List<CustomFlashEvent>>(emptyList())
        private set
    var isBanned by mutableStateOf(false)
        private set
    var claimedGiftId by mutableStateOf("")
        private set
    var directGiftCoins by mutableIntStateOf(0)
        private set
    var directGiftGems by mutableIntStateOf(0)
        private set
    var directGiftId by mutableStateOf("")
        private set

    private var loaded = false

    private fun sp(context: Context) = context.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun loadCached(context: Context) {
        if (loaded) return
        loaded = true
        val p = sp(context)
        claimedGiftId = p.getString("claimed_gift", "").orEmpty()
        p.getString("cfg_json", null)?.let { raw ->
            runCatching { applyJson(JSONObject(raw)) }
        }
    }

    private fun applyJson(o: JSONObject) {
        noticeBanner = o.optString("notice", "")
        maintenanceMode = o.optBoolean("maint", false)
        maintenanceMsg = o.optString("maintMsg", "সার্ভারে আপডেটের কাজ চলছে, কিছুক্ষণ পর চেষ্টা করুন")
        storeDiscountPct = o.optInt("discount", 0).coerceIn(0, 75)
        coinMultiplier = o.optInt("coinX", 1).coerceIn(1, 5)
        xpMultiplier = o.optInt("xpX", 1).coerceIn(1, 5)
        freeBoxHours = o.optInt("boxHrs", 6).coerceIn(1, 24)
        spinMultiplier = o.optInt("spinX", 1).coerceIn(1, 3)
        adsEnabled = o.optBoolean("adsOn", true)
        adTestMode = o.optBoolean("adTest", false)
        adRewardCoins = o.optInt("adCoins", 100).coerceIn(10, 5_000)
        posterTitle = o.optString("posterTitle", "")
        posterUrl = o.optString("posterUrl", "")
        globalGiftId = o.optString("giftId", "")
        globalGiftTitle = o.optString("giftTitle", "")
        globalGiftCoins = o.optInt("giftCoins", 0).coerceAtLeast(0)
        globalGiftGems = o.optInt("giftGems", 0).coerceAtLeast(0)
        minVersionCode = o.optInt("minVer", 0).coerceAtLeast(0)
        updateMsg = o.optString("updMsg", "")
        updateUrl = o.optString("updUrl", "")

        val aMap = mutableMapOf<String, Pair<Int, Int>>()
        o.optJSONObject("arenas")?.let { ao ->
            val keys = ao.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val item = ao.optJSONObject(id) ?: continue
                aMap[id] = item.optInt("entry", 0) to item.optInt("prize", 0)
            }
        }
        arenaOverrides = aMap

        val disA = mutableSetOf<String>()
        o.optJSONArray("offArenas")?.let { arr ->
            for (i in 0 until arr.length()) disA.add(arr.optString(i))
        }
        disabledArenas = disA

        val sMap = mutableMapOf<String, Int>()
        o.optJSONObject("storePrices")?.let { so ->
            val keys = so.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                sMap[id] = so.optInt(id, -1).coerceAtLeast(0)
            }
        }
        storePriceOverrides = sMap

        val disS = mutableSetOf<String>()
        o.optJSONArray("offStore")?.let { arr ->
            for (i in 0 until arr.length()) disS.add(arr.optString(i))
        }
        disabledStoreItems = disS

        val disG = mutableSetOf<String>()
        o.optJSONArray("offGames")?.let { arr ->
            for (i in 0 until arr.length()) disG.add(arr.optString(i))
        }
        disabledGames = disG

        val cItems = mutableListOf<CustomStoreItem>()
        o.optJSONArray("customItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ci = arr.optJSONObject(i) ?: continue
                val slot = runCatching { Slot.valueOf(ci.optString("slot", "Striker")) }.getOrDefault(Slot.Striker)
                val rar = runCatching { Rarity.valueOf(ci.optString("rarity", "Epic")) }.getOrDefault(Rarity.Epic)
                cItems.add(
                    CustomStoreItem(
                        id = ci.optString("id"),
                        game = ci.optString("game", "Carrom"),
                        slot = slot,
                        name = ci.optString("name"),
                        imageUrl = ci.optString("url"),
                        price = ci.optInt("price", 500),
                        gems = ci.optBoolean("gems", false),
                        aim = ci.optInt("aim", 6).coerceIn(1, 10),
                        force = ci.optInt("force", 6).coerceIn(1, 10),
                        time = ci.optInt("time", 5).coerceIn(1, 10),
                        rarity = rar,
                    )
                )
            }
        }
        customStoreItems = cItems

        val cEvs = mutableListOf<CustomFlashEvent>()
        o.optJSONArray("flashEvents")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ev = arr.optJSONObject(i) ?: continue
                cEvs.add(
                    CustomFlashEvent(
                        id = ev.optString("id"),
                        title = ev.optString("title"),
                        desc = ev.optString("desc"),
                        target = ev.optInt("target", 3).coerceAtLeast(1),
                        coins = ev.optInt("coins", 300).coerceAtLeast(0),
                        gems = ev.optInt("gems", 5).coerceAtLeast(0),
                        active = ev.optBoolean("active", true),
                    )
                )
            }
        }
        customFlashEvents = cEvs
    }

    private fun toJson(): JSONObject {
        val o = JSONObject()
            .put("notice", noticeBanner)
            .put("maint", maintenanceMode)
            .put("maintMsg", maintenanceMsg)
            .put("discount", storeDiscountPct)
            .put("coinX", coinMultiplier)
            .put("xpX", xpMultiplier)
            .put("boxHrs", freeBoxHours)
            .put("spinX", spinMultiplier)
            .put("adsOn", adsEnabled)
            .put("adTest", adTestMode)
            .put("adCoins", adRewardCoins)
            .put("posterTitle", posterTitle)
            .put("posterUrl", posterUrl)
            .put("giftId", globalGiftId)
            .put("giftTitle", globalGiftTitle)
            .put("giftCoins", globalGiftCoins)
            .put("giftGems", globalGiftGems)
            .put("minVer", minVersionCode)
            .put("updMsg", updateMsg)
            .put("updUrl", updateUrl)
        val ao = JSONObject()
        arenaOverrides.forEach { (id, ep) ->
            ao.put(id, JSONObject().put("entry", ep.first).put("prize", ep.second))
        }
        o.put("arenas", ao)
        o.put("offArenas", JSONArray(disabledArenas.toList()))
        val so = JSONObject()
        storePriceOverrides.forEach { (id, price) -> so.put(id, price) }
        o.put("storePrices", so)
        o.put("offStore", JSONArray(disabledStoreItems.toList()))
        o.put("offGames", JSONArray(disabledGames.toList()))
        val ciArr = JSONArray()
        customStoreItems.forEach { ci ->
            ciArr.put(
                JSONObject()
                    .put("id", ci.id)
                    .put("game", ci.game)
                    .put("slot", ci.slot.name)
                    .put("name", ci.name)
                    .put("url", ci.imageUrl)
                    .put("price", ci.price)
                    .put("gems", ci.gems)
                    .put("aim", ci.aim)
                    .put("force", ci.force)
                    .put("time", ci.time)
                    .put("rarity", ci.rarity.name)
            )
        }
        o.put("customItems", ciArr)
        val evArr = JSONArray()
        customFlashEvents.forEach { ev ->
            evArr.put(
                JSONObject()
                    .put("id", ev.id)
                    .put("title", ev.title)
                    .put("desc", ev.desc)
                    .put("target", ev.target)
                    .put("coins", ev.coins)
                    .put("gems", ev.gems)
                    .put("active", ev.active)
            )
        }
        o.put("flashEvents", evArr)
        return o
    }

    suspend fun loadBitmap(context: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        imgMem[url]?.let { return@withContext it }
        val dir = File(context.cacheDir, "admin_imgs").apply { mkdirs() }
        val file = File(dir, url.hashCode().toString() + ".img")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let {
                imgMem[url] = it
                return@withContext it
            }
        }
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
            }
            val bytes = try {
                if (conn.responseCode in 200..299) conn.inputStream.readBytes() else null
            } finally {
                conn.disconnect()
            }
            if (bytes != null && bytes.isNotEmpty()) {
                file.writeBytes(bytes)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { imgMem[url] = it }
            } else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun sync(context: Context) = withContext(Dispatchers.IO) {
        loadCached(context)
        if (!Online.available) return@withContext
        try {
            val base = BuildConfig.FIREBASE_URL.trimEnd('/')
            val conn = (URL("$base/config.json").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            val text = try {
                if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
            } finally {
                conn.disconnect()
            }
            if (text.isNotBlank() && text != "null") {
                val obj = JSONObject(text)
                sp(context).edit().putString("cfg_json", obj.toString()).apply()
                withContext(Dispatchers.Main) { applyJson(obj) }
            }
        } catch (_: Exception) {
        }
        if (Online.signedIn) {
            try {
                val uid = Online.ensureUid(context)
                if (uid.isNotEmpty()) {
                    val db = Online.db(context)
                    val b = db.get("banned/$uid")
                    val banned = b == true
                    withContext(Dispatchers.Main) { isBanned = banned }
                    val grant = db.get("grants/$uid") as? JSONObject
                    val grantPass = grant?.optString("pass", "").orEmpty()
                    if (grantPass == "premium" || grantPass == "plus") {
                        val t = if (grantPass == "plus") PrimeTier.PremiumPlus else PrimeTier.Premium
                        withContext(Dispatchers.Main) { PrimePass.of(context).grantPass(t, "অ্যাডমিন গিফট") }
                    }
                    val dgId = grant?.optString("giftId", "").orEmpty()
                    val dgCoins = grant?.optInt("coins", 0) ?: 0
                    val dgGems = grant?.optInt("gems", 0) ?: 0
                    if (dgId.isNotEmpty() && dgId != sp(context).getString("claimed_direct", "")) {
                        withContext(Dispatchers.Main) {
                            directGiftId = dgId
                            directGiftCoins = dgCoins
                            directGiftGems = dgGems
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun hasPendingGlobalGift(): Boolean =
        globalGiftId.isNotEmpty() && globalGiftId != claimedGiftId && (globalGiftCoins > 0 || globalGiftGems > 0)

    fun hasPendingDirectGift(): Boolean =
        directGiftId.isNotEmpty() && (directGiftCoins > 0 || directGiftGems > 0)

    fun claimGlobalGift(context: Context, profile: GameProfile): Boolean {
        if (!hasPendingGlobalGift()) return false
        claimedGiftId = globalGiftId
        sp(context).edit().putString("claimed_gift", claimedGiftId).apply()
        profile.gift(0, globalGiftCoins, globalGiftGems)
        return true
    }

    fun claimDirectGift(context: Context, profile: GameProfile): Boolean {
        if (!hasPendingDirectGift()) return false
        sp(context).edit().putString("claimed_direct", directGiftId).apply()
        profile.gift(0, directGiftCoins, directGiftGems)
        directGiftId = ""
        directGiftCoins = 0
        directGiftGems = 0
        return true
    }

    fun customItemById(id: String): CustomStoreItem? = customStoreItems.firstOrNull { it.id == id }

    fun customStatsFor(id: String): ItemStats? = customItemById(id)?.let { ItemStats(it.aim, it.force, it.time) }

    fun markPromoSeen(context: Context, id: String) {
        val seen = sp(context).getStringSet("seen_promos", emptySet()).orEmpty() + id
        sp(context).edit().putStringSet("seen_promos", seen).apply()
    }

    fun latestPromoItem(context: Context): CustomStoreItem? {
        val seen = sp(context).getStringSet("seen_promos", emptySet()).orEmpty()
        return customStoreItems.lastOrNull { it.game == "Carrom" && it.id !in seen }
    }

    fun latestPromoEvent(context: Context): CustomFlashEvent? {
        val seen = sp(context).getStringSet("seen_promos", emptySet()).orEmpty()
        return customFlashEvents.lastOrNull { it.active && it.id !in seen }
    }

    fun effectivePrice(item: StoreItem): Int {
        val base = storePriceOverrides[item.id] ?: item.price
        return if (storeDiscountPct > 0 && base > 0) {
            ((base * (100 - storeDiscountPct)) / 100).coerceAtLeast(1)
        } else {
            base
        }
    }

    fun effectiveArena(a: CarromArena): CarromArena {
        val ov = arenaOverrides[a.id] ?: return a
        return a.copy(entry = ov.first.coerceAtLeast(0), prize = ov.second.coerceAtLeast(10))
    }

    // ── Flash Event local progress ─────────────────────────────────────────────

    fun recordFlashMatch(context: Context) {
        val p = sp(context)
        val ed = p.edit()
        customFlashEvents.filter { it.active }.forEach { ev ->
            val k = "fe_prog_${ev.id}"
            val cur = p.getInt(k, 0)
            if (cur < ev.target) ed.putInt(k, cur + 1)
        }
        ed.apply()
    }

    fun flashProgress(context: Context, id: String): Int = sp(context).getInt("fe_prog_$id", 0)

    fun flashClaimed(context: Context, id: String): Boolean = sp(context).getBoolean("fe_claim_$id", false)

    fun claimFlashEvent(context: Context, ev: CustomFlashEvent, profile: GameProfile): Boolean {
        if (flashClaimed(context, ev.id) || flashProgress(context, ev.id) < ev.target) return false
        sp(context).edit().putBoolean("fe_claim_${ev.id}", true).apply()
        profile.gift(30, ev.coins, ev.gems)
        return true
    }

    // ── Admin-only writes ──────────────────────────────────────────────────────

    suspend fun pushConfig(
        context: Context,
        notice: String = noticeBanner,
        maint: Boolean = maintenanceMode,
        maintMsg: String = maintenanceMsg,
        discount: Int = storeDiscountPct,
        coinX: Int = coinMultiplier,
        xpX: Int = xpMultiplier,
        boxHrs: Int = freeBoxHours,
        spinX: Int = spinMultiplier,
        adsOn: Boolean = adsEnabled,
        adTest: Boolean = adTestMode,
        adCoins: Int = adRewardCoins,
        pTitle: String = posterTitle,
        pUrl: String = posterUrl,
        giftId: String = globalGiftId,
        giftTitle: String = globalGiftTitle,
        giftCoins: Int = globalGiftCoins,
        giftGems: Int = globalGiftGems,
        minVer: Int = minVersionCode,
        updMsg: String = updateMsg,
        updUrl: String = updateUrl,
        arenas: Map<String, Pair<Int, Int>> = arenaOverrides,
        offArenas: Set<String> = disabledArenas,
        storePrices: Map<String, Int> = storePriceOverrides,
        offStore: Set<String> = disabledStoreItems,
        offGames: Set<String> = disabledGames,
        cItems: List<CustomStoreItem> = customStoreItems,
        fEvents: List<CustomFlashEvent> = customFlashEvents,
    ) = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        withContext(Dispatchers.Main) {
            noticeBanner = notice
            maintenanceMode = maint
            maintenanceMsg = maintMsg
            storeDiscountPct = discount.coerceIn(0, 75)
            coinMultiplier = coinX.coerceIn(1, 5)
            xpMultiplier = xpX.coerceIn(1, 5)
            freeBoxHours = boxHrs.coerceIn(1, 24)
            spinMultiplier = spinX.coerceIn(1, 3)
            adsEnabled = adsOn
            adTestMode = adTest
            adRewardCoins = adCoins.coerceIn(10, 5_000)
            posterTitle = pTitle
            posterUrl = pUrl
            globalGiftId = giftId
            globalGiftTitle = giftTitle
            globalGiftCoins = giftCoins.coerceAtLeast(0)
            globalGiftGems = giftGems.coerceAtLeast(0)
            minVersionCode = minVer.coerceAtLeast(0)
            updateMsg = updMsg
            updateUrl = updUrl
            arenaOverrides = arenas
            disabledArenas = offArenas
            storePriceOverrides = storePrices
            disabledStoreItems = offStore
            disabledGames = offGames
            customStoreItems = cItems
            customFlashEvents = fEvents
        }
        val json = toJson().toString()
        Online.ensureUid(context)
        Online.db(context).put("config", json)
        sp(context).edit().putString("cfg_json", json).apply()
    }

    data class RedeemCodeEntry(
        val code: String,
        val coins: Int,
        val gems: Int,
        val maxUses: Int,
        val usedCount: Int,
        val pass: String = "none",
    )

    suspend fun listRedeemCodes(context: Context): List<RedeemCodeEntry> = withContext(Dispatchers.IO) {
        if (!isAdmin) return@withContext emptyList()
        Online.ensureUid(context)
        val raw = Online.db(context).get("redeemCodes") as? JSONObject ?: return@withContext emptyList()
        val list = mutableListOf<RedeemCodeEntry>()
        val keys = raw.keys()
        while (keys.hasNext()) {
            val code = keys.next()
            val obj = raw.optJSONObject(code) ?: continue
            val used = obj.optJSONObject("redeemed")?.length() ?: 0
            list.add(
                RedeemCodeEntry(
                    code = code,
                    coins = obj.optInt("coins", 0),
                    gems = obj.optInt("gems", 0),
                    maxUses = obj.optInt("maxUses", 50),
                    usedCount = used,
                    pass = obj.optString("pass", "none"),
                )
            )
        }
        list.sortedBy { it.code }
    }

    suspend fun createRedeemCode(context: Context, rawCode: String, coins: Int, gems: Int, maxUses: Int, pass: String = "none") = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        require(code.length >= 3) { "কোড কমপক্ষে ৩ অক্ষরের দিন" }
        Online.ensureUid(context)
        val obj = JSONObject()
            .put("coins", coins.coerceAtLeast(0))
            .put("gems", gems.coerceAtLeast(0))
            .put("maxUses", maxUses.coerceIn(1, 100_000))
            .put("pass", pass)
        Online.db(context).put("redeemCodes/$code", obj.toString())
    }

    suspend fun grantPrimePassToUser(context: Context, targetUid: String, tier: String) = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        Online.ensureUid(context)
        val prev = runCatching { Online.db(context).get("grants/$targetUid") as? JSONObject }.getOrNull() ?: JSONObject()
        prev.put("pass", tier)
        Online.db(context).put("grants/$targetUid", prev.toString())
    }

    suspend fun sendDirectGiftToUser(context: Context, targetUid: String, coins: Int, gems: Int) = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        Online.ensureUid(context)
        val prev = runCatching { Online.db(context).get("grants/$targetUid") as? JSONObject }.getOrNull() ?: JSONObject()
        prev.put("giftId", "dg_${System.currentTimeMillis()}")
            .put("coins", coins.coerceAtLeast(0))
            .put("gems", gems.coerceAtLeast(0))
        Online.db(context).put("grants/$targetUid", prev.toString())
    }

    suspend fun deleteRedeemCode(context: Context, code: String) = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        Online.ensureUid(context)
        Online.db(context).delete("redeemCodes/$code")
    }

    suspend fun redeemCode(context: Context, profile: GameProfile, rawCode: String): String = withContext(Dispatchers.IO) {
        if (!Online.signedIn) return@withContext "আগে লগইন করুন"
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (code.length < 3) return@withContext "সঠিক কোড দিন"
        val uid = Online.ensureUid(context)
        if (uid.isEmpty()) return@withContext "লগইন যাচাই করা যায়নি"
        val db = Online.db(context)
        val obj = db.get("redeemCodes/$code") as? JSONObject ?: return@withContext "এই কোডটি সঠিক নয় বা মেয়াদ শেষ"
        val redeemed = obj.optJSONObject("redeemed")
        if (redeemed?.optBoolean(uid) == true) return@withContext "আপনি আগেই এই কোডটি ব্যবহার করেছেন"
        val used = redeemed?.length() ?: 0
        val maxUses = obj.optInt("maxUses", 1)
        if (used >= maxUses) return@withContext "এই কোডের ব্যবহার সীমা শেষ হয়ে গেছে"
        db.put("redeemCodes/$code/redeemed/$uid", "true")
        val coins = obj.optInt("coins", 0).coerceAtLeast(0)
        val gems = obj.optInt("gems", 0).coerceAtLeast(0)
        val pass = obj.optString("pass", "none")
        withContext(Dispatchers.Main) {
            if (coins > 0 || gems > 0) profile.gift(0, coins, gems)
            if (pass == "premium" || pass == "plus") {
                PrimePass.of(context).grantPass(if (pass == "plus") PrimeTier.PremiumPlus else PrimeTier.Premium, "রিডিম কোড $code")
            }
        }
        val passTxt = when (pass) {
            "plus" -> " + 👑 প্লাস পাস!"
            "premium" -> " + 👑 ক্যারাম পাস!"
            else -> ""
        }
        "🎉 অভিনন্দন! 🪙 +$coins · 💎 +$gems$passTxt পেয়েছেন"
    }

    suspend fun listBanned(context: Context): Set<String> = withContext(Dispatchers.IO) {
        if (!isAdmin) return@withContext emptySet()
        Online.ensureUid(context)
        val raw = Online.db(context).get("banned") as? JSONObject ?: return@withContext emptySet()
        val set = mutableSetOf<String>()
        val keys = raw.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (raw.optBoolean(k)) set.add(k)
        }
        set
    }

    suspend fun setBanned(context: Context, targetUid: String, ban: Boolean) = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        Online.ensureUid(context)
        if (ban) {
            Online.db(context).put("banned/$targetUid", "true")
        } else {
            Online.db(context).delete("banned/$targetUid")
        }
    }

    suspend fun removeLeaderboardEntry(context: Context, game: GameId, targetUid: String) = withContext(Dispatchers.IO) {
        if (!isAdmin) throw DeniedException()
        Online.ensureUid(context)
        Online.db(context).delete("leaderboard/${game.name}/$targetUid")
    }
}
