package com.nirvor.app.games

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import kotlin.random.Random

/** One prize of the lucky spin or a lucky box. */
/** [item]: a store thing of this game of that rarity that the player does not have yet. */
class Prize(val emoji: String, val label: String, val coins: Int = 0, val gems: Int = 0, val xp: Int = 0, val power: String = "", val powerCount: Int = 0, val vipDays: Int = 0, val frame: String = "", val item: Rarity? = null, val shard: Int = 0)

/** A frame around the player's avatar. Premium ones cost gems or come from boxes and the event pass. */
class Frame(val id: String, val name: String, val colors: List<Long>, val price: Int = 0, val gems: Boolean = false)

enum class BoxKind(val title: String, val emoji: String, val price: Int, val gems: Boolean, val rolls: Int) {
    Bronze("ব্রোঞ্জ বক্স", "📦", 300, false, 1),
    Silver("সিলভার বক্স", "🎁", 15, true, 2),
    Gold("গোল্ডেন বক্স", "💰", 40, true, 3),
}

/** One step of the weekly event pass; [premium] is the reward of the premium row. */
class Tier(val points: Int, val free: Prize, val premium: Prize)

/**
 * The extras of one game, kept apart from every other game: daily reward, lucky spin, lucky boxes,
 * VIP, avatar frames and this game's weekly event pass. Coins, gems and XP are the game's own
 * ([GameProfile]). Main thread only.
 */
class Hub internal constructor(context: Context, private val profile: GameProfile) {
    private val game = profile.game
    private val sp = context.applicationContext.getSharedPreferences("nirvor_hub_" + game.name, Context.MODE_PRIVATE)

    val coins: Int get() = profile.data.coins
    val gems: Int get() = profile.data.gems

    var dailyDay by mutableLongStateOf(sp.getLong("dailyDay", 0))
        private set
    var dailyStreak by mutableIntStateOf(sp.getInt("dailyStreak", 0))
        private set
    var spinDay by mutableLongStateOf(sp.getLong("spinDay", 0))
        private set
    var luckyShotDay by mutableLongStateOf(sp.getLong("luckyShotDay", 0))
        private set
    var boxAt by mutableLongStateOf(sp.getLong("boxAt", 0))
        private set
    var vipUntil by mutableLongStateOf(sp.getLong("vipUntil", 0))
        private set
    var frame by mutableStateOf(sp.getString("frame", "fr_none").orEmpty())
        private set
    var frames by mutableStateOf(sp.getString("frames", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet())
        private set
    var passWeek by mutableLongStateOf(sp.getLong("passWeek", 0))
        private set
    var passPoints by mutableIntStateOf(sp.getInt("passPoints", 0))
        private set
    var passPremium by mutableStateOf(sp.getBoolean("passPremium", false))
        private set
    var passTaken by mutableStateOf(sp.getString("passTaken", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet())
        private set

    init {
        newWeek()
    }

    private fun today() = LocalDate.now().toEpochDay()

    fun give(c: Int, g: Int, xp: Int = 0) {
        profile.gift(xp, c, g)
    }

    /** Pays [price] coins or gems; false when there is not enough. */
    fun pay(price: Int, inGems: Boolean): Boolean = profile.spend(price, inGems)

    // ---------------------------------------------------------------- VIP

    val vip: Boolean get() = today() <= vipUntil
    fun vipDaysLeft(): Int = (vipUntil - today() + 1).toInt().coerceAtLeast(0)

    fun addVip(days: Int) {
        vipUntil = maxOf(vipUntil, today() - 1) + days
        sp.edit().putLong("vipUntil", vipUntil).apply()
    }

    /** VIP: half as many coins again from every match. */
    fun matchCoins(base: Int) = if (vip) base * 3 / 2 else base

    // ---------------------------------------------------------------- daily reward (7 days)

    fun dailyReady(): Boolean = today() > dailyDay

    fun dailyNumber(): Int = if (today() - dailyDay <= 1) dailyStreak + 1 else 1

    /** Returns (coins, gems) given; VIP doubles them. */
    fun takeDaily(): Pair<Int, Int>? {
        if (!dailyReady()) return null
        val n = dailyNumber()
        val (c0, g0) = Economy.daily(n)
        val k = if (vip) 2 else 1
        give(c0 * k, g0 * k)
        dailyDay = today()
        dailyStreak = n
        sp.edit().putLong("dailyDay", dailyDay).putInt("dailyStreak", n).apply()
        return c0 * k to g0 * k
    }

    // ---------------------------------------------------------------- lucky spin

    fun freeSpin(): Boolean = today() > spinDay

    fun luckyShotReady(): Boolean = today() > luckyShotDay

    fun useLuckyShot() {
        luckyShotDay = today()
        sp.edit().putLong("luckyShotDay", luckyShotDay).apply()
    }

    /** Spins once (free once a day, else [SPIN_GEMS] gems). Returns the slot it stops on, or -1 when it cannot be paid. */
    fun spin(random: Random = Random.Default): Int {
        if (freeSpin()) {
            spinDay = today()
            sp.edit().putLong("spinDay", spinDay).apply()
        } else if (!pay(SPIN_GEMS, true)) return -1
        val total = SPIN.sumOf { it.second }
        var r = random.nextInt(total)
        val i = SPIN.indexOfFirst { r -= it.second; r < 0 }
        apply(SPIN[i].first)
        return i
    }

    // ---------------------------------------------------------------- lucky boxes

    fun freeBoxIn(): Long = (boxAt + com.nirvor.app.games.net.AdminConfig.freeBoxHours * 3_600_000L - System.currentTimeMillis()).coerceAtLeast(0)

    /** Opens a box; free when [free] and the wait is over. Null when it cannot be paid. */
    fun open(kind: BoxKind, free: Boolean, random: Random = Random.Default): List<Prize>? {
        if (free) {
            if (freeBoxIn() > 0) return null
            boxAt = System.currentTimeMillis()
            sp.edit().putLong("boxAt", boxAt).apply()
        } else if (!pay(kind.price, kind.gems)) return null
        val table = when (kind) {
            BoxKind.Bronze -> BRONZE
            BoxKind.Silver -> SILVER
            BoxKind.Gold -> GOLD
        }
        return List(kind.rolls) { pick(table, random) }.map { p ->
            // a frame already owned turns into gems
            apply(if (p.frame.isNotEmpty() && p.frame in frames) Prize("💎", "${p.label} (আছে) → ১০ জেম", gems = 10) else p)
        }
    }

    private fun pick(table: List<Pair<Prize, Int>>, random: Random): Prize {
        var r = random.nextInt(table.sumOf { it.second })
        return table.first { r -= it.second; r < 0 }.first
    }

    /** Gives a prize to this game and returns what was given. A power this game does not use becomes coins. */
    fun apply(p: Prize): Prize {
        if (p.shard > 0) {
            val pool = Stores.of(game).filter { it.boxOnly && !profile.owns(it) }
            val needy = pool.filter { profile.shardCount(it.id) < it.shardsNeed }
            val pick = (needy.ifEmpty { pool }).randomOrNull()
            if (pick == null) {
                give(0, 20)
                return Prize("💎", "সব মিথিক আছে! বদলে ২০ জেম", gems = 20)
            }
            val pts = Random.nextInt(1, p.shard + 1)
            val total = profile.addShard(pick.id, pts)
            return Prize("🧩", "${pick.name} +${pts} পয়েন্ট ($total/${pick.shardsNeed})")
        }
        p.item?.let { rarity ->
            // a store thing of this game: the rarity asked for, else a lower one; else gems (never box-only mythics)
            val pick = Rarity.entries.filter { it <= rarity }.reversed().firstNotNullOfOrNull { r ->
                Stores.of(game).filter { it.keepable && !it.boxOnly && it.rarity == r && !profile.owns(it) }.randomOrNull()
            }
            if (pick == null) {
                give(0, 15)
                return Prize("💎", "সব আছে! বদলে ১৫ জেম", gems = 15)
            }
            profile.grant(pick)
            return Prize(pick.emoji.ifEmpty { "🎁" }, "${pick.name} (${pick.slot.titleIn(game)}, ${pick.rarity.bn})")
        }
        val used = p.power.isEmpty() || Stores.of(game).any { it.counter == p.power }
        give(p.coins + if (used) 0 else 100 * p.powerCount, p.gems, p.xp)
        if (p.vipDays > 0) addVip(p.vipDays)
        if (p.frame.isNotEmpty()) addFrame(p.frame)
        if (p.power.isNotEmpty() && p.powerCount > 0 && used) profile.addCounter(p.power, p.powerCount)
        return p
    }

    // ---------------------------------------------------------------- frames

    fun ownsFrame(id: String) = id == FRAMES.first().id || id in frames

    fun addFrame(id: String) {
        frames = frames + id
        sp.edit().putString("frames", frames.joinToString(",")).apply()
    }

    fun wear(id: String) {
        if (!ownsFrame(id)) return
        frame = id
        sp.edit().putString("frame", id).apply()
    }

    val frameItem: Frame get() = FRAMES.firstOrNull { it.id == frame } ?: FRAMES.first()

    fun buyFrame(f: Frame): Boolean {
        if (ownsFrame(f.id) || !pay(f.price, f.gems)) return false
        addFrame(f.id)
        wear(f.id)
        return true
    }

    // ---------------------------------------------------------------- weekly event pass

    /** A new week starts a new event: points and rewards begin again. */
    fun newWeek() {
        val w = Events.weekOf(today())
        if (w == passWeek) return
        passWeek = w
        passPoints = 0
        passPremium = false
        passTaken = emptySet()
        sp.edit().putLong("passWeek", w).putInt("passPoints", 0).putBoolean("passPremium", false).putString("passTaken", "").apply()
    }

    /** Points of one match: more for a win; this game's event of the week. */
    fun addPoints(outcome: Outcome) {
        newWeek()
        val base = when (outcome) {
            Outcome.Win -> 30
            Outcome.Draw -> 18
            Outcome.Loss -> 10
        }
        passPoints += base
        sp.edit().putInt("passPoints", passPoints).apply()
    }

    fun buyPremiumPass(): Boolean {
        newWeek()
        if (passPremium || !pay(PASS_GEMS, true)) return false
        passPremium = true
        sp.edit().putBoolean("passPremium", true).apply()
        return true
    }

    private fun tierKey(i: Int, premium: Boolean) = (if (premium) "p" else "f") + i

    fun tierTaken(i: Int, premium: Boolean) = tierKey(i, premium) in passTaken

    fun tierReady(i: Int, premium: Boolean) =
        passPoints >= TIERS[i].points && !tierTaken(i, premium) && (!premium || passPremium)

    fun takeTier(i: Int, premium: Boolean): Prize? {
        newWeek()
        if (!tierReady(i, premium)) return null
        passTaken = passTaken + tierKey(i, premium)
        sp.edit().putString("passTaken", passTaken.joinToString(",")).apply()
        return apply(if (premium) TIERS[i].premium else TIERS[i].free)
    }

    companion object {
        const val SPIN_GEMS = 5
        const val PASS_GEMS = 120
        const val BOX_EVERY = 6 * 60 * 60 * 1000L

        /** The wheel, clockwise from the top, with how often each slot comes. */
        val SPIN: List<Pair<Prize, Int>> = listOf(
            Prize("🪙", "৫০ কয়েন", coins = 50) to 26,
            Prize("💎", "৩ জেম", gems = 3) to 12,
            Prize("🪙", "১৫০ কয়েন", coins = 150) to 18,
            Prize("⭐", "১০০ XP", xp = 100) to 14,
            Prize("🪙", "৩০০ কয়েন", coins = 300) to 10,
            Prize("💡", "পাওয়ার ×২", power = Counter.HINT, powerCount = 2) to 10,
            Prize("💎", "১৫ জেম", gems = 15) to 6,
            Prize("💰", "১০০০ কয়েন", coins = 1000) to 4,
        )

        private val BRONZE = listOf(
            Prize("🪙", "১০০ কয়েন", coins = 100) to 28,
            Prize("🪙", "২৫০ কয়েন", coins = 250) to 20,
            Prize("💎", "২ জেম", gems = 2) to 15,
            Prize("⭐", "৮০ XP", xp = 80) to 13,
            Prize("↩️", "চাল ফেরত ×২", power = Counter.UNDO, powerCount = 2) to 9,
            Prize("🎯", "লম্বা এইম ×২", power = Counter.AIM, powerCount = 2) to 9,
            Prize("🧩", "মিথিক পয়েন্ট", shard = 1) to 6,
        )

        private val SILVER = listOf(
            Prize("🪙", "৪০০ কয়েন", coins = 400) to 25,
            Prize("💎", "৮ জেম", gems = 8) to 18,
            Prize("⭐", "২০০ XP", xp = 200) to 14,
            Prize("⚡", "ডাবল XP ×৩", power = Counter.DOUBLE_XP, powerCount = 3) to 13,
            Prize("💡", "পরামর্শ ×৩", power = Counter.HINT, powerCount = 3) to 11,
            Prize("🎁", "রেয়ার স্টোর জিনিস", item = Rarity.Rare) to 6,
            Prize("🧩", "মিথিক পয়েন্ট", shard = 2) to 10,
            Prize("👑", "VIP ১ দিন", vipDays = 1) to 3,
        )

        private val GOLD = listOf(
            Prize("💰", "১০০০ কয়েন", coins = 1000) to 22,
            Prize("💎", "২০ জেম", gems = 20) to 18,
            Prize("⭐", "৫০০ XP", xp = 500) to 12,
            Prize("⚡", "ডাবল XP ×৫", power = Counter.DOUBLE_XP, powerCount = 5) to 11,
            Prize("🎁", "এপিক স্টোর জিনিস", item = Rarity.Epic) to 9,
            Prize("🌟", "মিথিক স্টোর জিনিস", item = Rarity.Mythic) to 4,
            Prize("🧩", "মিথিক পয়েন্ট", shard = 3) to 14,
            Prize("👑", "VIP ৩ দিন", vipDays = 3) to 6,
            Prize("💎", "৬০ জেম জ্যাকপট", gems = 60) to 4,
        )

        val FRAMES = listOf(
            Frame("fr_none", "সাধারণ", listOf(0xFFFFFFFF, 0xFFE5E7EB)),
            Frame("fr_green", "সবুজ", listOf(0xFF22C55E, 0xFF15803D), 400),
            Frame("fr_blue", "নীল", listOf(0xFF38BDF8, 0xFF1D4ED8), 700),
            Frame("fr_flag", "লাল-সবুজ", listOf(0xFF006A4E, 0xFFF42A41), 1200),
            Frame("fr_fire", "আগুন", listOf(0xFFFFB020, 0xFFE11D48), 30, gems = true),
            Frame("fr_rainbow", "রংধনু", listOf(0xFFF43F5E, 0xFFF59E0B, 0xFF22C55E, 0xFF3B82F6, 0xFFA855F7), 60, gems = true),
            Frame("fr_gold", "রাজকীয় সোনা", listOf(0xFFFFE08A, 0xFFB8860B, 0xFFFFE08A), 100, gems = true),
        )

        /** VIP for sale: days and gems. */
        val VIP = listOf(1 to 15, 7 to 80, 30 to 250)

        /** Bundles: name, gems, what they give. */
        val BUNDLES = listOf(
            Triple("🎒 স্টার্টার প্যাক", 25, Prize("🎒", "২০০০ কয়েন + ১০০ XP", coins = 2000, xp = 100)),
            Triple("🏆 চ্যাম্পিয়ন প্যাক", 90, Prize("🏆", "৫০০০ কয়েন + VIP ৩ দিন", coins = 5000, vipDays = 3)),
        )

        val TIERS = listOf(
            Tier(60, Prize("🪙", "২০০ কয়েন", coins = 200), Prize("💎", "১০ জেম", gems = 10)),
            Tier(150, Prize("⭐", "১৫০ XP", xp = 150), Prize("🎁", "৬০০ কয়েন", coins = 600)),
            Tier(270, Prize("💎", "৫ জেম", gems = 5), Prize("⚡", "ডাবল XP ×৫", power = Counter.DOUBLE_XP, powerCount = 5)),
            Tier(420, Prize("🪙", "৫০০ কয়েন", coins = 500), Prize("👑", "VIP ৩ দিন", vipDays = 3)),
            Tier(600, Prize("💎", "১০ জেম", gems = 10), Prize("🎁", "এপিক স্টোর জিনিস", item = Rarity.Epic)),
            Tier(820, Prize("⭐", "৪০০ XP", xp = 400), Prize("💎", "৪০ জেম", gems = 40)),
            Tier(1100, Prize("💰", "১৫০০ কয়েন", coins = 1500), Prize("👑", "লেজেন্ডারি স্টোর জিনিস", item = Rarity.Legendary)),
        )
    }
}
