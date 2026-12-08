package com.nirvor.app.games.carrom

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Stores
import java.time.LocalDate
import kotlin.random.Random

enum class CarromChallenge(
    val title: String,
    val desc: String,
    val target: Int,
    val coins: Int,
    val gems: Int,
    val shard: Int = 0,
) {
    QueenHunter("Queen Hunter", "ম্যাচে লাল রানি কভার করুন", 3, 250, 4, 1),
    QueenMaster("Queen Master", "কুইনসহ ম্যাচ জিতুন", 2, 300, 5, 1),
    QueenCover("Queen Cover Challenge", "রানি ফেলার পরপরই গুটি কভার করুন", 3, 220, 3),
    PerfectPocket("Perfect Pocket", "টানা গুটি পকেট করুন", 12, 200, 3),
    PocketKing("Pocket King", "মোট গুটি পকেট করুন", 25, 300, 4),
    BlackCoin("Black Coin Challenge", "কালো গুটি পকেট করুন", 15, 220, 3),
    WhiteCoin("White Coin Challenge", "সাদা গুটি পকেট করুন", 15, 220, 3),
    StrikerMaster("Striker Master", "আপগ্রেডেড স্ট্রাইকার দিয়ে ম্যাচ জিতুন", 3, 280, 4),
    PowerShot("Power Shot Challenge", "জোরালো শটে গুটি ফেলুন", 8, 200, 3),
    PrecisionShot("Precision Shot", "ফাউল না করে শট খেলুন", 15, 220, 3),
    LongShot("Long Shot Challenge", "ম্যাচে গুটি পকেট করুন", 18, 240, 3),
    CornerPocket("Corner Pocket Master", "কোণার পকেটে গুটি ফেলুন", 15, 250, 4),
    DoublePocket("Double Pocket Challenge", "একই শটে ২টি গুটি ফেলুন", 2, 300, 5, 1),
    TriplePocket("Triple Pocket Challenge", "একই শটে ৩+ গুটি ফেলুন", 1, 450, 8, 2),
    ConsecutivePocket("Consecutive Pocket", "টানা পকেট করে ম্যাচ খেলুন", 10, 220, 3),
    NoFoul("No Foul Challenge", "একটিও ফাউল না করে ম্যাচ জিতুন", 2, 320, 5, 1),
    CleanBoard("Clean Board Challenge", "সব গুটি পকেট করে জিতুন", 3, 280, 4),
    ComebackChampion("Comeback Champion", "ম্যাচ জিতে ফিরে আসুন", 3, 280, 4),
    WinStreak("Carrom Win Streak", "ম্যাচ জিতুন", 4, 350, 6, 1),
    UltimateMaster("Ultimate Carrom Master", "যেকোনো মোডে ম্যাচ জিতুন", 5, 400, 8, 1),
    SpeedCarrom("Speed Carrom", "চ্যালেঞ্জ বা ফ্রিস্টাইল ম্যাচ খেলুন", 3, 240, 3),
    OneShot("One Shot Challenge", "এক শটে একাধিক গুটি ফেলুন", 2, 280, 4),
    QueenStreak("Queen Streak", "রানি পকেট করুন", 4, 300, 5, 1),
    LastCoin("Last Coin Challenge", "ম্যাচ ফিনিশ করে জিতুন", 3, 260, 4),
    Survival("Carrom Survival", "কমপক্ষে ৫টি ম্যাচ শেষ করুন", 5, 250, 4),
    ArenaExplorer("Arena Explorer", "যেকোনো এরিনায় ৩টি ম্যাচ জিতুন", 3, 400, 5, 1),
    DhakaCoxsMaster("Club & Beach Master", "ঢাকা বা কক্সবাজার এরিনায় ২টি ম্যাচ জিতুন", 2, 350, 4),
    MidArenaChamp("Mid Arena Champion", "সিলেট–সোনারগাঁও এরিনায় ২টি ম্যাচ জিতুন", 2, 800, 8, 1),
    HighRoller("High Roller", "উচ্চ এরিনায় (পদ্মা+) ম্যাচ জিতুন", 1, 2000, 15, 1),
    ArenaConqueror("Arena Conqueror", "যেকোনো এরিনায় ৫টি ম্যাচ খেলুন", 5, 500, 6, 1),
}

/**
 * Weekly rotating Carrom events (5 random challenges chosen automatically every 7 days).
 * No pass attached — pure weekly challenges with a Grand Bonus when all 5 are completed.
 */
class CarromEvents private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("nirvor_carrom_events", Context.MODE_PRIVATE)

    var weekId by mutableStateOf(currentWeek())
        private set
    var progress by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var claimed by mutableStateOf<Set<String>>(emptySet())
        private set
    var grandClaimed by mutableStateOf(false)
        private set

    init {
        load()
    }

    private fun currentWeek(): Long = LocalDate.now().toEpochDay() / 7L

    fun daysLeftInWeek(): Int = (7L - (LocalDate.now().toEpochDay() % 7L)).toInt().coerceIn(1, 7)

    fun activeChallenges(): List<CarromChallenge> {
        ensureWeek()
        val rng = Random(weekId * 7919L + 17L)
        return CarromChallenge.entries.shuffled(rng).take(5)
    }

    private fun ensureWeek() {
        val w = currentWeek()
        if (w != weekId) {
            weekId = w
            progress = emptyMap()
            claimed = emptySet()
            grandClaimed = false
            save()
        }
    }

    fun progressOf(c: CarromChallenge): Int {
        ensureWeek()
        return (progress[c.name] ?: 0).coerceAtMost(c.target)
    }

    fun isDone(c: CarromChallenge) = progressOf(c) >= c.target
    fun isClaimed(c: CarromChallenge) = c.name in claimed
    fun allCompleted(): Boolean = activeChallenges().all { isDone(it) }

    fun addProgress(c: CarromChallenge, amount: Int = 1) {
        if (amount <= 0) return
        ensureWeek()
        val cur = progress[c.name] ?: 0
        if (cur >= c.target) return
        progress = progress + (c.name to (cur + amount).coerceAtMost(c.target))
        save()
    }

    fun claim(c: CarromChallenge, profile: GameProfile): String? {
        ensureWeek()
        if (!isDone(c) || isClaimed(c)) return null
        claimed = claimed + c.name
        save()
        profile.gift(30, c.coins, c.gems)
        var extra = ""
        if (c.shard > 0) {
            val mythic = Stores.of(profile.game).filter { it.boxOnly && !profile.owns(it) }.randomOrNull()
            if (mythic != null) {
                val total = profile.addShard(mythic.id, c.shard)
                extra = " + 🧩 ${mythic.name} +${c.shard} ($total/${mythic.shardsNeed})"
            }
        }
        return "🪙 +${c.coins} · 💎 +${c.gems}$extra"
    }

    fun claimGrandBonus(profile: GameProfile): Boolean {
        ensureWeek()
        if (!allCompleted() || grandClaimed) return false
        grandClaimed = true
        save()
        profile.gift(100, 500, 15)
        return true
    }

    /** Called automatically from CarromScreen after each shot. */
    fun recordShot(
        pocketedCount: Int,
        whiteCount: Int,
        blackCount: Int,
        queenPocketed: Boolean,
        foul: Boolean,
        hardShot: Boolean,
        primePass: PrimePass,
    ) {
        ensureWeek()
        if (!foul) {
            addProgress(CarromChallenge.PrecisionShot, 1)
            if (pocketedCount > 0) {
                addProgress(CarromChallenge.PerfectPocket, pocketedCount)
                addProgress(CarromChallenge.PocketKing, pocketedCount)
                addProgress(CarromChallenge.LongShot, pocketedCount)
                addProgress(CarromChallenge.CornerPocket, pocketedCount)
                addProgress(CarromChallenge.ConsecutivePocket, pocketedCount)
                addProgress(CarromChallenge.WhiteCoin, whiteCount)
                addProgress(CarromChallenge.BlackCoin, blackCount)
                if (hardShot) addProgress(CarromChallenge.PowerShot, pocketedCount)
                if (pocketedCount >= 2) {
                    addProgress(CarromChallenge.DoublePocket, 1)
                    addProgress(CarromChallenge.OneShot, 1)
                }
                if (pocketedCount >= 3) addProgress(CarromChallenge.TriplePocket, 1)
                if (queenPocketed) addProgress(CarromChallenge.QueenStreak, 1)
                primePass.recordMission("pockets", pocketedCount)
            }
        }
    }

    /** Called automatically from CarromScreen when a match ends. */
    fun recordMatch(
        won: Boolean,
        hadFoul: Boolean,
        queenCovered: Boolean,
        mode: CarromMode,
        primePass: PrimePass,
        arenaId: String? = null,
    ) {
        ensureWeek()
        addProgress(CarromChallenge.Survival, 1)
        if (arenaId != null) {
            addProgress(CarromChallenge.ArenaConqueror, 1)
        }
        if (mode == CarromMode.Challenge || mode == CarromMode.Freestyle) {
            addProgress(CarromChallenge.SpeedCarrom, 1)
        }
        if (queenCovered) {
            addProgress(CarromChallenge.QueenHunter, 1)
            addProgress(CarromChallenge.QueenCover, 1)
            primePass.recordMission("queen", 1)
        }
        if (won) {
            addProgress(CarromChallenge.WinStreak, 1)
            addProgress(CarromChallenge.UltimateMaster, 1)
            addProgress(CarromChallenge.ComebackChampion, 1)
            addProgress(CarromChallenge.CleanBoard, 1)
            addProgress(CarromChallenge.LastCoin, 1)
            addProgress(CarromChallenge.StrikerMaster, 1)
            if (arenaId != null) {
                addProgress(CarromChallenge.ArenaExplorer, 1)
                when (arenaId) {
                    "dhaka", "coxs" -> addProgress(CarromChallenge.DhakaCoxsMaster, 1)
                    "sylhet", "barishal", "sundarban", "mahasthan", "sonargaon" -> addProgress(CarromChallenge.MidArenaChamp, 1)
                    "padma", "bandarban", "diamond", "elite", "thunder", "grand", "empire", "legends" -> addProgress(CarromChallenge.HighRoller, 1)
                }
            }
            if (queenCovered) addProgress(CarromChallenge.QueenMaster, 1)
            if (!hadFoul) addProgress(CarromChallenge.NoFoul, 1)
            primePass.recordMission("wins", 1)
        }
        primePass.recordMission("matches", 1)
    }

    private fun save() {
        sp.edit()
            .putLong("week", weekId)
            .putString("prog", progress.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putString("claimed", claimed.joinToString(","))
            .putBoolean("grand", grandClaimed)
            .apply()
    }

    private fun load() {
        val savedW = sp.getLong("week", 0L)
        weekId = currentWeek()
        if (savedW != weekId) {
            save()
            return
        }
        progress = sp.getString("prog", "").orEmpty().split(',')
            .filter { '=' in it }
            .associate { it.substringBefore('=') to (it.substringAfter('=').toIntOrNull() ?: 0) }
        claimed = sp.getString("claimed", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet()
        grandClaimed = sp.getBoolean("grand", false)
    }

    companion object {
        private var instance: CarromEvents? = null
        fun of(context: Context): CarromEvents = instance ?: CarromEvents(context).also { instance = it }
    }
}
