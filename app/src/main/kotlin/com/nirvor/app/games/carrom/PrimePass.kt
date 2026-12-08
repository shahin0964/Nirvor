package com.nirvor.app.games.carrom

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Prize
import com.nirvor.app.games.Rarity
import com.nirvor.app.games.Stores
import java.time.LocalDate

enum class PrimeTier(val bn: String, val gems: Int, val bonusPts: Int) {
    Free("ফ্রি পাস", 0, 0),
    Premium("প্রিমিয়াম", 120, 0),
    PremiumPlus("প্রিমিয়াম প্লাস", 220, 400), // +10 tiers instantly!
}

data class SeasonTier(
    val index: Int, // 0..49 (Tier 1..50)
    val pointsNeed: Int,
    val free: Prize,
    val prime: Prize,
)

data class PassMission(
    val id: String,
    val title: String,
    val key: String, // "matches", "wins", "pockets", "queen"
    val target: Int,
    val seasonPts: Int,
    val isWeekly: Boolean,
)

/**
 * 30-Day Carrom Prime Pass:
 * - Free Season Pass (left) vs Premium / Premium Plus (right)
 * - 50 Reward Tiers
 * - Daily & Weekly Missions
 * - Season Countdown & Purchase History
 */
class PrimePass private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("nirvor_prime_pass", Context.MODE_PRIVATE)

    var seasonId by mutableLongStateOf(currentSeason())
        private set
    var points by mutableIntStateOf(0)
        private set
    var tier by mutableStateOf(PrimeTier.Free)
        private set
    var taken by mutableStateOf<Set<String>>(emptySet())
        private set
    var missionDay by mutableLongStateOf(0L)
        private set
    var missionWeek by mutableLongStateOf(0L)
        private set
    var dailyProg by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var weeklyProg by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var missionsClaimed by mutableStateOf<Set<String>>(emptySet())
        private set
    var purchaseHistory by mutableStateOf<List<String>>(emptyList())
        private set

    init {
        load()
    }

    private fun today() = LocalDate.now().toEpochDay()
    private fun currentSeason() = today() / 30L
    private fun currentWeek() = today() / 7L

    fun seasonNumber(): Int = (seasonId % 100 + 1).toInt()
    fun daysLeftInSeason(): Int = (30L - (today() % 30L)).toInt().coerceIn(1, 30)
    val hasPrime: Boolean get() = tier != PrimeTier.Free

    private fun ensurePeriods() {
        val s = currentSeason()
        val d = today()
        val w = currentWeek()
        var dirty = false
        if (s != seasonId) {
            seasonId = s
            points = 0
            tier = PrimeTier.Free
            taken = emptySet()
            dirty = true
        }
        if (d != missionDay) {
            missionDay = d
            dailyProg = emptyMap()
            missionsClaimed = missionsClaimed.filterNot { it.startsWith("d_") }.toSet()
            dirty = true
        }
        if (w != missionWeek) {
            missionWeek = w
            weeklyProg = emptyMap()
            missionsClaimed = missionsClaimed.filterNot { it.startsWith("w_") }.toSet()
            dirty = true
        }
        if (dirty) save()
    }

    fun buyPass(target: PrimeTier, profile: GameProfile): Boolean {
        ensurePeriods()
        if (target == PrimeTier.Free) return false
        if (tier == PrimeTier.PremiumPlus) return false
        if (tier == PrimeTier.Premium && target == PrimeTier.Premium) return false
        val cost = if (tier == PrimeTier.Premium && target == PrimeTier.PremiumPlus) 110 else target.gems
        if (!profile.spend(cost, true)) return false
        tier = target
        if (target == PrimeTier.PremiumPlus) {
            points += target.bonusPts
        }
        val entry = "সিজন #${seasonNumber()} · ${target.bn} (💎 $cost) · ${LocalDate.now()}"
        purchaseHistory = listOf(entry) + purchaseHistory.take(19)
        save()
        return true
    }

    fun grantPass(target: PrimeTier, source: String = "অ্যাডমিন গিফট") {
        ensurePeriods()
        if (target == PrimeTier.Free) return
        if (tier == PrimeTier.PremiumPlus) return
        if (tier == PrimeTier.Premium && target == PrimeTier.Premium) return
        tier = target
        if (target == PrimeTier.PremiumPlus) points += target.bonusPts
        val entry = "সিজন #${seasonNumber()} · ${target.bn} ($source) · ${LocalDate.now()}"
        purchaseHistory = listOf(entry) + purchaseHistory.take(19)
        save()
    }

    fun addSeasonPoints(pts: Int) {
        ensurePeriods()
        val finalPts = if (tier == PrimeTier.PremiumPlus) pts * 5 / 4 else pts
        points = (points + finalPts).coerceAtMost(TIERS.last().pointsNeed + 200)
        save()
    }

    fun recordMission(key: String, amount: Int) {
        ensurePeriods()
        val dCur = dailyProg[key] ?: 0
        val wCur = weeklyProg[key] ?: 0
        dailyProg = dailyProg + (key to dCur + amount)
        weeklyProg = weeklyProg + (key to wCur + amount)
        save()
    }

    fun missionProgress(m: PassMission): Int {
        ensurePeriods()
        val map = if (m.isWeekly) weeklyProg else dailyProg
        return (map[m.key] ?: 0).coerceAtMost(m.target)
    }

    fun isMissionClaimed(m: PassMission): Boolean {
        ensurePeriods()
        return m.id in missionsClaimed
    }

    fun claimMission(m: PassMission): Boolean {
        ensurePeriods()
        if (missionProgress(m) < m.target || m.id in missionsClaimed) return false
        missionsClaimed = missionsClaimed + m.id
        addSeasonPoints(m.seasonPts)
        save()
        return true
    }

    private fun keyOf(i: Int, prime: Boolean) = (if (prime) "p" else "f") + i

    fun isTaken(i: Int, prime: Boolean): Boolean {
        ensurePeriods()
        return keyOf(i, prime) in taken
    }

    fun isReady(i: Int, prime: Boolean): Boolean {
        ensurePeriods()
        return points >= TIERS[i].pointsNeed && !isTaken(i, prime) && (!prime || hasPrime)
    }

    fun claimTier(i: Int, prime: Boolean, profile: GameProfile): Prize? {
        ensurePeriods()
        if (!isReady(i, prime)) return null
        taken = taken + keyOf(i, prime)
        save()
        val raw = if (prime) TIERS[i].prime else TIERS[i].free
        if (i == 49 && prime) {
            // Tier 50 Prime Exclusive: grant highest mythic/legendary striker not owned yet
            val exclusive = Stores.of(profile.game).lastOrNull { it.slot == com.nirvor.app.games.Slot.Striker && !profile.owns(it) }
            if (exclusive != null) {
                profile.grant(exclusive)
                return Prize("👑", "এক্সক্লুসিভ: ${exclusive.name} (স্ট্রাইকার)!")
            }
        }
        return profile.hub.apply(raw)
    }

    private fun save() {
        sp.edit()
            .putLong("season", seasonId)
            .putInt("points", points)
            .putString("tier", tier.name)
            .putString("taken", taken.joinToString(","))
            .putLong("mDay", missionDay)
            .putLong("mWeek", missionWeek)
            .putString("dProg", dailyProg.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putString("wProg", weeklyProg.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putString("mClaimed", missionsClaimed.joinToString(","))
            .putString("history", purchaseHistory.joinToString("||"))
            .apply()
    }

    private fun load() {
        seasonId = sp.getLong("season", currentSeason())
        points = sp.getInt("points", 0)
        tier = PrimeTier.entries.firstOrNull { it.name == sp.getString("tier", "") } ?: PrimeTier.Free
        taken = sp.getString("taken", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet()
        missionDay = sp.getLong("mDay", today())
        missionWeek = sp.getLong("mWeek", currentWeek())
        dailyProg = sp.getString("dProg", "").orEmpty().split(',').filter { '=' in it }.associate { it.substringBefore('=') to (it.substringAfter('=').toIntOrNull() ?: 0) }
        weeklyProg = sp.getString("wProg", "").orEmpty().split(',').filter { '=' in it }.associate { it.substringBefore('=') to (it.substringAfter('=').toIntOrNull() ?: 0) }
        missionsClaimed = sp.getString("mClaimed", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet()
        purchaseHistory = sp.getString("history", "").orEmpty().split("||").filter { it.isNotEmpty() }
        ensurePeriods()
    }

    companion object {
        private var instance: PrimePass? = null
        fun of(context: Context): PrimePass = instance ?: PrimePass(context).also { instance = it }

        val MISSIONS = listOf(
            PassMission("d_match", "আজ ৩টি ম্যাচ খেলুন", "matches", 3, 50, isWeekly = false),
            PassMission("d_pocket", "আজ ১০টি গুটি পকেট করুন", "pockets", 10, 60, isWeekly = false),
            PassMission("d_win", "আজ ২টি ম্যাচ জিতুন", "wins", 2, 80, isWeekly = false),
            PassMission("w_match", "সপ্তাহে ১৫টি ম্যাচ খেলুন", "matches", 15, 140, isWeekly = true),
            PassMission("w_pocket", "সপ্তাহে ৫০টি গুটি পকেট করুন", "pockets", 50, 160, isWeekly = true),
            PassMission("w_win", "সপ্তাহে ৮টি ম্যাচ জিতুন", "wins", 8, 200, isWeekly = true),
            PassMission("w_queen", "সপ্তাহে ৩ বার রানি কভার করুন", "queen", 3, 180, isWeekly = true),
        )

        val TIERS: List<SeasonTier> = (1..50).map { t ->
            val pts = t * 40
            val free = when {
                t % 10 == 0 -> Prize("💎", "${t / 2} জেম", gems = t / 2)
                t % 5 == 0 -> Prize("🎁", "রেয়ার স্কিন", item = Rarity.Rare)
                t % 2 == 0 -> Prize("⭐", "${80 + t * 5} XP", xp = 80 + t * 5)
                else -> Prize("🪙", "${100 + t * 15} কয়েন", coins = 100 + t * 15)
            }
            val prime = when (t) {
                50 -> Prize("👑", "সিজন ৫০ এক্সক্লুসিভ স্ট্রাইকার!", item = Rarity.Legendary)
                40 -> Prize("🌟", "লেজেন্ডারি স্কিন", item = Rarity.Legendary)
                30 -> Prize("💎", "৫০ জেম", gems = 50)
                20 -> Prize("🌟", "মিথিক স্কিন", item = Rarity.Mythic)
                10 -> Prize("🎁", "এপিক স্ট্রাইকার/স্কিন", item = Rarity.Epic)
                else -> when {
                    t % 5 == 0 -> Prize("💎", "${10 + t / 2} জেম", gems = 10 + t / 2)
                    t % 3 == 0 -> Prize("👑", "VIP ১ দিন", vipDays = 1)
                    else -> Prize("💰", "${250 + t * 25} কয়েন", coins = 250 + t * 25)
                }
            }
            SeasonTier(t - 1, pts, free, prime)
        }
    }
}
