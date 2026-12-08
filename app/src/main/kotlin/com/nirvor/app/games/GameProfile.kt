package com.nirvor.app.games

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import kotlin.random.Random

enum class RankTier(val bn: String, val emoji: String, val minRp: Int, val color: Long) {
    Bronze("ব্রোঞ্জ", "🥉", 0, 0xFFCD7F32),
    Silver("সিলভার", "🥈", 200, 0xFF94A3B8),
    Gold("গোল্ড", "🥇", 450, 0xFFF59E0B),
    Platinum("প্লাটিনাম", "💎", 800, 0xFF38BDF8),
    Grandmaster("গ্র্যান্ডমাস্টার", "👑", 1300, 0xFFF43F5E);

    companion object {
        fun of(rp: Int): RankTier = entries.lastOrNull { rp >= it.minRp } ?: Bronze
    }
}

enum class StatKind(val title: String, val emoji: String) {
    Aim("নিশানা (Aim)", "🎯"),
    Force("শক্তি (Force)", "💪"),
    Time("সময় (Time)", "⏱️"),
}

data class ItemStats(val aim: Int = 1, val force: Int = 1, val time: Int = 1) {
    fun value(kind: StatKind) = when (kind) {
        StatKind.Aim -> aim
        StatKind.Force -> force
        StatKind.Time -> time
    }

    fun upgraded(kind: StatKind): ItemStats = when (kind) {
        StatKind.Aim -> copy(aim = (aim + 1).coerceAtMost(MAX_STAT))
        StatKind.Force -> copy(force = (force + 1).coerceAtMost(MAX_STAT))
        StatKind.Time -> copy(time = (time + 1).coerceAtMost(MAX_STAT))
    }

    companion object {
        const val MAX_STAT = 10
        fun upgradeCost(current: Int): Int = current * 150

        fun roll(rarity: Rarity, random: Random = Random.Default): ItemStats {
            val (min, max) = when (rarity) {
                Rarity.Common -> 1 to 3
                Rarity.Rare -> 2 to 4
                Rarity.Epic -> 3 to 6
                Rarity.Mythic -> 4 to 7
                Rarity.Legendary -> 5 to 8
            }
            fun r() = random.nextInt(min, max + 1)
            return ItemStats(r(), r(), r())
        }
    }
}

/** Everything saved for one game. */
data class ProfileData(
    val xp: Int = 0,
    val coins: Int = Economy.START_COINS,
    val gems: Int = Economy.START_GEMS,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val captured: Int = 0,
    val onlineWins: Int = 0,
    val owned: Set<String> = emptySet(),
    val equipped: Map<Slot, String> = emptyMap(),
    val counters: Map<String, Int> = mapOf(Counter.UNDO to 3, Counter.HINT to 3, Counter.AIM to 3),
    val dailyDay: Long = 0,
    val dailyStreak: Int = 0,
    val firstWinDay: Long = 0,
    val itemStats: Map<String, ItemStats> = emptyMap(),
    val shards: Map<String, Int> = emptyMap(),
    val rp: Int = 100,
) {
    val level get() = Economy.levelOf(xp).first
    val xpIn get() = Economy.levelOf(xp).second
    val xpNeed get() = Economy.need(level)
    val played get() = wins + losses + draws
    val rank: RankTier get() = RankTier.of(rp)
    fun counter(name: String) = counters[name] ?: 0
}

enum class Outcome { Win, Loss, Draw }

/** What a match gave, for the result window. */
class Reward(val xp: Int, val coins: Int, val gems: Int, val levelUps: Int, val firstWin: Boolean, val featured: Boolean)

enum class BuyResult { Ok, NoMoney, LowLevel, Owned, BoxOnly }

/** One game's own data (level, coins, gems, store things). Avatars and the name are shared, see [PlayerProfile]. Main thread only. */
class GameProfile private constructor(context: Context, val game: GameId) {
    val player = PlayerProfile.of(context)
    private val sp = context.applicationContext.getSharedPreferences("nirvor_game_" + game.name, Context.MODE_PRIVATE)

    /** This game's own level, XP, coins, gems and store things: every game keeps its own. */
    var data by mutableStateOf(load())
        private set

    /** This game's daily reward, spin, boxes, VIP, frames and weekly event pass. */
    val hub = Hub(context, this)

    /** Pays [price] coins or gems of this game; false when there is not enough. */
    fun spend(price: Int, inGems: Boolean): Boolean {
        val d = data
        if ((if (inGems) d.gems else d.coins) < price) return false
        save(if (inGems) d.copy(gems = d.gems - price) else d.copy(coins = d.coins - price))
        return true
    }

    fun addCounter(name: String, n: Int) {
        val d = data
        save(d.copy(counters = d.counters + (name to d.counter(name) + n)))
    }

    init {
        // v2.1.35 kept avatars inside the game
        val (mine, rest) = data.owned.partition { it.startsWith("av_") }
        val worn = data.equipped[Slot.Avatar]
        if (mine.isNotEmpty() || worn != null) {
            player.adopt(mine, worn)
            save(data.copy(owned = rest.toSet(), equipped = data.equipped - Slot.Avatar))
        }
    }

    fun equipped(slot: Slot): StoreItem? {
        if (slot == Slot.Avatar) return player.avatarItem
        val id = data.equipped[slot]
        return Stores.of(game).firstOrNull { it.id == id && it.slot == slot } ?: Stores.default(game, slot)
    }

    fun owns(item: StoreItem): Boolean =
        if (item.slot == Slot.Avatar) player.ownsAvatar(item.id) else item.id in data.owned || Stores.default(game, item.slot)?.id == item.id

    fun statsOf(item: StoreItem): ItemStats {
        data.itemStats[item.id]?.let { return it }
        if (Stores.default(game, item.slot)?.id == item.id) return ItemStats(1, 1, 1)
        return ItemStats(1, 1, 1)
    }

    fun equippedStats(slot: Slot): ItemStats {
        val item = equipped(slot) ?: return ItemStats(1, 1, 1)
        return statsOf(item)
    }

    fun shardCount(itemId: String): Int = data.shards[itemId] ?: 0

    fun addShard(itemId: String, amount: Int): Int {
        val d = data
        val next = (d.shards[itemId] ?: 0) + amount
        save(d.copy(shards = d.shards + (itemId to next)))
        return next
    }

    fun claimShard(item: StoreItem): Boolean {
        if (!item.boxOnly || owns(item) || shardCount(item.id) < item.shardsNeed) return false
        val d = data
        val stats = d.itemStats[item.id] ?: ItemStats.roll(item.rarity)
        save(
            d.copy(
                owned = d.owned + item.id,
                equipped = d.equipped + (item.slot to item.id),
                itemStats = if (item.hasStats) d.itemStats + (item.id to stats) else d.itemStats,
            )
        )
        return true
    }

    fun upgradeStat(item: StoreItem, kind: StatKind): BuyResult {
        if (!item.hasStats || !owns(item)) return BuyResult.LowLevel
        val d = data
        val curStats = statsOf(item)
        val curVal = curStats.value(kind)
        if (curVal >= ItemStats.MAX_STAT) return BuyResult.Owned
        val cost = ItemStats.upgradeCost(curVal)
        if (d.coins < cost) return BuyResult.NoMoney
        save(
            d.copy(
                coins = d.coins - cost,
                itemStats = d.itemStats + (item.id to curStats.upgraded(kind)),
            )
        )
        return BuyResult.Ok
    }

    fun buy(item: StoreItem): BuyResult {
        val d = data
        if (item.boxOnly) return BuyResult.BoxOnly
        if (item.keepable && owns(item)) return BuyResult.Owned
        if (d.level < item.level) return BuyResult.LowLevel
        val cost = com.nirvor.app.games.net.AdminConfig.effectivePrice(item)
        if ((if (item.gems) d.gems else d.coins) < cost) return BuyResult.NoMoney
        var n = if (item.gems) d.copy(gems = d.gems - cost) else d.copy(coins = d.coins - cost)
        n = when (item.slot) {
            Slot.Power -> n.copy(counters = n.counters + (item.counter to n.counter(item.counter) + item.amount))
            Slot.Exchange -> n.copy(coins = n.coins + item.amount)
            Slot.Avatar -> {
                player.adopt(listOf(item.id), item.id)
                n
            }
            else -> {
                val stats = if (item.hasStats && item.id !in n.itemStats) n.itemStats + (item.id to (com.nirvor.app.games.net.AdminConfig.customStatsFor(item.id) ?: ItemStats.roll(item.rarity))) else n.itemStats
                n.copy(owned = n.owned + item.id, equipped = n.equipped + (item.slot to item.id), itemStats = stats)
            }
        }
        save(n)
        return BuyResult.Ok
    }

    /** A store thing won in a box or the event pass. */
    fun grant(item: StoreItem) {
        if (item.slot == Slot.Avatar) player.adopt(listOf(item.id), null)
        else if (item.keepable && !owns(item)) {
            val d = data
            val stats = if (item.hasStats && item.id !in d.itemStats) d.itemStats + (item.id to ItemStats.roll(item.rarity)) else d.itemStats
            save(d.copy(owned = d.owned + item.id, itemStats = stats))
        }
    }

    fun equip(item: StoreItem) {
        if (item.slot == Slot.Avatar) player.adopt(emptyList(), item.id)
        else if (item.keepable && owns(item)) save(data.copy(equipped = data.equipped + (item.slot to item.id)))
    }

    /** Uses one of [counter]; false when there is none left. */
    fun use(counter: String): Boolean {
        val left = data.counter(counter)
        if (left <= 0) return false
        save(data.copy(counters = data.counters + (counter to left - 1)))
        return true
    }

    // The daily reward of this game (see [Hub]).
    fun dailyReady(): Boolean = hub.dailyReady()

    fun dailyNumber(): Int = hub.dailyNumber()

    fun takeDaily(): Pair<Int, Int>? = hub.takeDaily()

    /**
     * Writes a match against a bot ([bot]) or an online player ([bot] = null) and gives its reward.
     * [short]: it ended almost at once, so there is no real reward and no event progress.
     */
    fun finish(outcome: Outcome, bot: BotLevel?, score: Int, short: Boolean, arenaPrize: Int = 0): Reward {
        val d = data
        val today = LocalDate.now().toEpochDay()
        val featured = !short && Events.featured(today) == game
        val first = !short && outcome == Outcome.Win && today > d.firstWinDay
        val winXp = bot?.xp ?: Economy.ONLINE_XP
        val winCoins = if (arenaPrize > 0) arenaPrize else bot?.coins ?: Economy.ONLINE_COINS
        val xp = if (short) 0 else when (outcome) {
            Outcome.Win -> winXp
            Outcome.Draw -> winXp / 2
            Outcome.Loss -> if (bot == null) 15 else 8
        } * com.nirvor.app.games.net.AdminConfig.xpMultiplier
        val baseCoins = if (short) 0 else when (outcome) {
            Outcome.Win -> winCoins
            Outcome.Draw -> winCoins / 2
            Outcome.Loss -> if (arenaPrize > 0) 0 else if (bot == null) 10 else 5
        } * com.nirvor.app.games.net.AdminConfig.coinMultiplier
        val coins = hub.matchCoins(if (featured) baseCoins * 2 else baseCoins)
        val gems = if (!short && outcome == Outcome.Win) bot?.gems ?: Economy.ONLINE_GEMS else 0
        val boosted = d.counter(Counter.DOUBLE_XP) > 0 && xp > 0
        val gotXp = if (boosted) xp * 2 else xp
        val streak = if (outcome == Outcome.Win) d.streak + 1 else 0
        val won = if (outcome == Outcome.Win) 1 else 0
        val rpDelta = if (short) 0 else when (outcome) {
            Outcome.Win -> if (bot == null) 35 else 25
            Outcome.Draw -> 5
            Outcome.Loss -> -12
        }
        val ups = add(
            d.copy(
                wins = d.wins + won,
                losses = d.losses + if (outcome == Outcome.Loss) 1 else 0,
                draws = d.draws + if (outcome == Outcome.Draw) 1 else 0,
                onlineWins = d.onlineWins + if (bot == null) won else 0,
                streak = streak,
                bestStreak = maxOf(d.bestStreak, streak),
                captured = d.captured + score,
                counters = if (boosted) d.counters + (Counter.DOUBLE_XP to d.counter(Counter.DOUBLE_XP) - 1) else d.counters,
                firstWinDay = if (first) today else d.firstWinDay,
                rp = (d.rp + rpDelta).coerceAtLeast(0),
            ),
            gotXp,
            coins,
            gems + if (first) Economy.FIRST_WIN_GEMS else 0,
        )
        if (!short) {
            player.events.record(game, outcome, bot, score, streak)
            hub.addPoints(outcome)
        }
        return Reward(
            gotXp,
            coins + ups * Economy.LEVEL_COINS,
            gems + ups * Economy.LEVEL_GEMS + if (first) Economy.FIRST_WIN_GEMS else 0,
            ups,
            first,
            featured,
        )
    }

    /** Gives XP, coins and gems (with the level-up presents); returns how many levels were gained. */
    private fun add(d: ProfileData, xp: Int, coins: Int, gems: Int): Int {
        val ups = Economy.levelOf(d.xp + xp).first - d.level
        save(
            d.copy(
                xp = d.xp + xp,
                coins = d.coins + coins + ups * Economy.LEVEL_COINS,
                gems = d.gems + gems + ups * Economy.LEVEL_GEMS,
            )
        )
        return ups
    }

    fun gift(xp: Int, coins: Int, gems: Int): Int = add(data, xp, coins, gems)

    // ---------------------------------------------------------------- saving

    private fun save(d: ProfileData) {
        data = d
        sp.edit()
            .putInt("xp", d.xp).putInt("coins", d.coins).putInt("gems", d.gems)
            .putInt("wins", d.wins).putInt("losses", d.losses).putInt("draws", d.draws)
            .putInt("streak", d.streak).putInt("best", d.bestStreak).putInt("captured", d.captured).putInt("onlineWins", d.onlineWins)
            .putString("owned", d.owned.joinToString(","))
            .putString("equipped", d.equipped.entries.joinToString(",") { "${it.key.name}=${it.value}" })
            .putString("counters", d.counters.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putString("itemStats", d.itemStats.entries.joinToString(",") { "${it.key}=${it.value.aim}:${it.value.force}:${it.value.time}" })
            .putString("shards", d.shards.entries.joinToString(",") { "${it.key}=${it.value}" })
            .putInt("rp", d.rp)
            .putString("sig", com.nirvor.app.games.net.AntiCheat.signEconomy(game.name, d.xp, d.coins, d.gems, d.rp))
            .putLong("dailyDay", d.dailyDay).putInt("dailyStreak", d.dailyStreak).putLong("firstWin", d.firstWinDay)
            .apply()
    }

    private fun pairs(key: String): List<Pair<String, String>>? =
        sp.getString(key, null)?.split(',')?.filter { '=' in it }?.map { it.substringBefore('=') to it.substringAfter('=') }

    private fun load(): ProfileData {
        val z = ProfileData()
        val parsedStats = pairs("itemStats").orEmpty().mapNotNull { (k, v) ->
            val p = v.split(':')
            if (p.size == 3) {
                val a = p[0].toIntOrNull()?.coerceIn(1, ItemStats.MAX_STAT) ?: 2
                val f = p[1].toIntOrNull()?.coerceIn(1, ItemStats.MAX_STAT) ?: 2
                val t = p[2].toIntOrNull()?.coerceIn(1, ItemStats.MAX_STAT) ?: 2
                k to ItemStats(a, f, t)
            } else null
        }.toMap()
        val parsedShards = pairs("shards").orEmpty().mapNotNull { (k, v) ->
            v.toIntOrNull()?.let { k to it }
        }.toMap()
        val rawXp = sp.getInt("xp", z.xp)
        val rawCoins = sp.getInt("coins", z.coins)
        val rawGems = sp.getInt("gems", z.gems)
        val rawRp = sp.getInt("rp", z.rp)
        val savedSig = sp.getString("sig", null)
        val tampered = savedSig != null && savedSig != com.nirvor.app.games.net.AntiCheat.signEconomy(game.name, rawXp, rawCoins, rawGems, rawRp)
        return ProfileData(
            xp = if (tampered) z.xp else rawXp,
            coins = if (tampered) z.coins else rawCoins,
            gems = if (tampered) z.gems else rawGems,
            wins = sp.getInt("wins", 0),
            losses = sp.getInt("losses", 0),
            draws = sp.getInt("draws", 0),
            streak = sp.getInt("streak", 0),
            bestStreak = sp.getInt("best", 0),
            captured = sp.getInt("captured", 0),
            onlineWins = sp.getInt("onlineWins", 0),
            owned = sp.getString("owned", "").orEmpty().split(',').filter { it.isNotEmpty() }.toSet(),
            equipped = pairs("equipped").orEmpty().mapNotNull { (k, v) -> Slot.entries.firstOrNull { it.name == k }?.let { it to v } }.toMap(),
            counters = z.counters + pairs("counters").orEmpty().associate { (k, v) -> k to (v.toIntOrNull() ?: 0) },
            dailyDay = sp.getLong("dailyDay", 0),
            dailyStreak = sp.getInt("dailyStreak", 0),
            firstWinDay = sp.getLong("firstWin", 0),
            itemStats = parsedStats,
            shards = parsedShards,
            rp = if (tampered) z.rp else rawRp,
        )
    }

    companion object {
        private val all = HashMap<GameId, GameProfile>()

        fun of(context: Context, game: GameId): GameProfile = all.getOrPut(game) { GameProfile(context, game) }
    }
}
