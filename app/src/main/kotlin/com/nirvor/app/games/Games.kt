package com.nirvor.app.games

/** Every game of the Game Hub. [score] is what its points are called. */
enum class GameId(val emoji: String, val title: String, val sub: String, val score: String, val colorA: Long, val colorB: Long) {
    SholoGuti("⚫", "১৬ গুটি", "গ্রামবাংলার বুদ্ধির খেলা", "গুটি খান", 0xFFB7791F, 0xFF7B4A12),
    Carrom("🎯", "ক্যারাম", "স্ট্রাইকার আর গুটি", "গুটি ফেলুন", 0xFFE08E45, 0xFFA8551D),
    KolomFight("🖊️", "কলম ফাইট", "টোকা মেরে কলম ফেলে দিন", "কলম ফেলুন", 0xFF3B82F6, 0xFF1D4ED8),
    BaghBondi("🐯", "বাঘবন্দি", "বাঘ বনাম ছাগল", "ছাগল খান বা বাঘ আটকান", 0xFFEF6C3A, 0xFFB93815),
    DagTana("✏️", "দাগ টানা", "দাগ টেনে ঘর দখল", "ঘর দখল", 0xFF22A06B, 0xFF0F6B45);

    /** Board games have undo and hint; flick games have a longer aim line. */
    val isBoard get() = this == SholoGuti || this == BaghBondi || this == DagTana

    companion object {
        fun of(name: String): GameId? = entries.firstOrNull { it.name == name }
    }
}

enum class BotLevel(val bn: String, val emoji: String, val xp: Int, val coins: Int, val gems: Int) {
    Easy("সহজ", "🌱", 20, 20, 0),
    Medium("মাঝারি", "🔥", 40, 40, 0),
    Hard("কঠিন", "💀", 80, 80, 1),
}

enum class Slot(val title: String) {
    Striker("স্ট্রাইকার"), Piece("গুটি"), Pen("কলম"), Line("দাগের ধরন"), Trail("ট্রেইল"), Pocket("পকেট ইফেক্ট"), Fx("ইফেক্ট"),
    Board("বোর্ড"), TableBg("টেবিল ব্যাকগ্রাউন্ড"), Aim("নিশানা গাইড"), Avatar("অ্যাভাটার"), Power("পাওয়ার"), Exchange("জেম → কয়েন");

    /** What this slot is called in [game]'s store. */
    fun titleIn(game: GameId): String = when {
        this == Piece && game == GameId.Carrom -> "গুটি (পাক)"
        this == Piece && game == GameId.BaghBondi -> "বাঘ-ছাগল"
        this == Piece && game == GameId.DagTana -> "দাগের রং"
        this == Board && game == GameId.KolomFight -> "টেবিল"
        this == Board && game == GameId.DagTana -> "কাগজ"
        this == Fx && game == GameId.SholoGuti -> "খাওয়ার ইফেক্ট"
        this == Fx && game == GameId.BaghBondi -> "শিকার ইফেক্ট"
        this == Fx && game == GameId.KolomFight -> "পড়ার ইফেক্ট"
        this == Fx && game == GameId.DagTana -> "ঘর দখল ইফেক্ট"
        this == Trail && game == GameId.SholoGuti -> "চালের ট্রেইল"
        this == Trail && game == GameId.KolomFight -> "টোকার ট্রেইল"
        else -> title
    }
}

/** How rare a store thing is: the colour of its card. */
enum class Rarity(val bn: String, val a: Long, val b: Long) {
    Common("সাধারণ", 0xFF9AA5B1, 0xFF5B6673),
    Rare("রেয়ার", 0xFF38BDF8, 0xFF1D4ED8),
    Epic("এপিক", 0xFFC084FC, 0xFF7E22CE),
    Mythic("মিথিক", 0xFFFB7185, 0xFFB91C1C),
    Legendary("লেজেন্ডারি", 0xFFFDE68A, 0xFFD97706),
}

/**
 * One thing in a game's store. Board / Piece / Avatar are bought once and then used; Power adds
 * [amount] to the counter [counter]; Exchange gives [amount] coins.
 */
class StoreItem(
    val id: String,
    val slot: Slot,
    val name: String,
    val emoji: String = "",
    val price: Int = 0,
    val gems: Boolean = false,
    val level: Int = 1,
    val counter: String = "",
    val amount: Int = 0,
    val note: String = "",
    val colors: List<Long> = emptyList(),
    /** Look: which design, trail or effect is drawn (see ui/games/Skins.kt). */
    val style: String = "",
    val rarity: Rarity = Rarity.Common,
    /** True when this Mythic item can ONLY be unlocked by collecting points from Lucky Boxes. */
    val boxOnly: Boolean = false,
    /** Number of Lucky Box points needed to claim when [boxOnly] is true. */
    val shardsNeed: Int = 0,
) {
    val keepable get() = slot != Slot.Power && slot != Slot.Exchange
    val hasStats get() = slot == Slot.Striker || slot == Slot.Pen
}

/** Level, XP and reward rules, the same for every game (each game keeps its own numbers). */
object Economy {
    const val START_COINS = 200
    const val START_GEMS = 10
    const val ONLINE_XP = 60
    const val ONLINE_COINS = 50
    const val ONLINE_GEMS = 1
    const val LEVEL_COINS = 100
    const val LEVEL_GEMS = 5
    const val FIRST_WIN_GEMS = 2
    private val DAILY = listOf(50 to 0, 75 to 0, 100 to 2, 125 to 0, 150 to 3, 175 to 0, 250 to 10)

    /** XP needed to go from [level] to the next. */
    fun need(level: Int): Int = 100 + 50 * (level - 1)

    /** Total XP → (level, XP inside that level). */
    fun levelOf(xp: Int): Pair<Int, Int> {
        var level = 1
        var left = xp
        while (left >= need(level)) {
            left -= need(level)
            level++
        }
        return level to left
    }

    /** Coins and gems of daily reward number [streak] (1 = first day; repeats every 7 days). */
    fun daily(streak: Int): Pair<Int, Int> = DAILY[(streak - 1).coerceAtLeast(0) % DAILY.size]
}

/** Counter names of the things a Power item adds to. */
object Counter {
    const val UNDO = "undo"
    const val HINT = "hint"
    const val DOUBLE_XP = "double_xp"
    const val AIM = "aim"
}

object Stores {
    private val C = Rarity.Common
    private val R = Rarity.Rare
    private val E = Rarity.Epic
    private val M = Rarity.Mythic
    private val L = Rarity.Legendary

    // Avatars: every game sells its own; once bought, an avatar can be worn in every game.
    private val starter = StoreItem("av_smile", Slot.Avatar, "হাসিমুখ", "🙂")
    private val carromAvatars = listOf(
        starter,
        StoreItem("av_cool", Slot.Avatar, "স্টাইলিশ", "😎", 100, rarity = R),
        StoreItem("av_champ", Slot.Avatar, "চ্যাম্পিয়ন", "🏆", 300, rarity = E),
        StoreItem("av_king", Slot.Avatar, "রাজা", "👑", 30, gems = true, level = 5, rarity = L),
    )
    private val gutiAvatars = listOf(
        starter,
        StoreItem("av_farmer", Slot.Avatar, "কৃষক", "👨‍🌾", 150, rarity = R),
        StoreItem("av_elder", Slot.Avatar, "মুরুব্বি", "👴", 250, rarity = E),
        StoreItem("av_bull", Slot.Avatar, "ষাঁড়", "🐂", 20, gems = true, level = 3, rarity = M),
    )
    private val baghAvatars = listOf(
        starter,
        StoreItem("av_lion", Slot.Avatar, "সিংহ", "🦁", 250, rarity = R),
        StoreItem("av_tiger", Slot.Avatar, "বাঘ", "🐯", 400, level = 2, rarity = E),
        StoreItem("av_wolf", Slot.Avatar, "নেকড়ে", "🐺", 25, gems = true, level = 3, rarity = M),
    )
    private val kolomAvatars = listOf(
        starter,
        StoreItem("av_student", Slot.Avatar, "ছাত্র", "🧑‍🎓", 150, rarity = R),
        StoreItem("av_ninja", Slot.Avatar, "নিনজা", "🥷", 350, rarity = E),
        StoreItem("av_eagle", Slot.Avatar, "ঈগল", "🦅", 15, gems = true, level = 3, rarity = M),
    )
    private val dagAvatars = listOf(
        starter,
        StoreItem("av_owl", Slot.Avatar, "পেঁচা", "🦉", 150, rarity = R),
        StoreItem("av_brain", Slot.Avatar, "মাথা খাটাই", "🧠", 300, rarity = E),
        StoreItem("av_robot", Slot.Avatar, "রোবট", "🤖", 25, gems = true, level = 3, rarity = M),
    )

    /** Every avatar of every game, for wearing. */
    val avatars: List<StoreItem> = (carromAvatars + gutiAvatars + baghAvatars + kolomAvatars + dagAvatars).distinctBy { it.id }

    private val xpPower = StoreItem("pw_xp", Slot.Power, "ডাবল XP ×৫", "⚡", 15, gems = true, counter = Counter.DOUBLE_XP, amount = 5, note = "পরের ৫ ম্যাচে দ্বিগুণ XP", rarity = E)

    private val flickPowers = listOf(
        StoreItem("pw_aim", Slot.Power, "লম্বা এইম ×৫", "🎯", 120, counter = Counter.AIM, amount = 5, note = "৫ ম্যাচে লম্বা এইম লাইন (বটের সাথে)", rarity = R),
        xpPower,
    )

    private val powers = listOf(
        StoreItem("pw_undo", Slot.Power, "চাল ফেরত ×৩", "↩️", 120, counter = Counter.UNDO, amount = 3, note = "ভুল চাল ফিরিয়ে নিন", rarity = R),
        StoreItem("pw_hint", Slot.Power, "পরামর্শ ×৩", "💡", 150, counter = Counter.HINT, amount = 3, note = "ভালো একটা চাল দেখাবে", rarity = R),
        xpPower,
    )

    private val exchange = listOf(
        StoreItem("ex_s", Slot.Exchange, "৩০০ কয়েন", "🪙", 10, gems = true, amount = 300),
        StoreItem("ex_l", Slot.Exchange, "১০০০ কয়েন", "💰", 30, gems = true, amount = 1000, rarity = R),
    )

    // ---------------------------------------------------------------- ক্যারাম

    /** Carrom board: playing surface, frame, line. Pucks: white, black. Striker: body, ring. */
    private val carrom = listOf(
        StoreItem("st_classic", Slot.Striker, "আইভরি", colors = listOf(0xFFFFF7E6, 0xFFC0392B), style = "classic"),
        StoreItem("st_blue", Slot.Striker, "নীল তারা", price = 200, colors = listOf(0xFF5AA9FF, 0xFFFFFFFF), style = "speed", rarity = R),
        StoreItem("st_symmetry", Slot.Striker, "সিমেট্রি", price = 300, colors = listOf(0xFFF5D0FE, 0xFF9333EA), style = "symmetry", rarity = R),
        StoreItem("st_flag", Slot.Striker, "লাল-সবুজ", price = 350, colors = listOf(0xFF006A4E, 0xFFF42A41), style = "flag", rarity = R),
        StoreItem("st_reel", Slot.Striker, "রিল", price = 450, colors = listOf(0xFFE5E7EB, 0xFF1F2937), style = "reel", rarity = R),
        StoreItem("st_rang", Slot.Striker, "রঙ্গোলি", price = 600, level = 2, colors = listOf(0xFFFFEDD5, 0xFFEA580C), style = "rang", rarity = E),
        StoreItem("st_neon", Slot.Striker, "নিয়ন", price = 700, level = 2, colors = listOf(0xFF111827, 0xFF39FF88), style = "orchid", rarity = E),
        StoreItem("st_lucky", Slot.Striker, "লাকি চার্ম", price = 20, gems = true, level = 2, colors = listOf(0xFFFFD60A, 0xFF1D4ED8), style = "lucky", rarity = E),
        StoreItem("st_ruby", Slot.Striker, "চুনি", price = 25, gems = true, level = 3, colors = listOf(0xFFE0115F, 0xFFFFD1E1), style = "symmetry", rarity = E),
        StoreItem("st_fortune", Slot.Striker, "ভাগ্যের টাকা", price = 35, gems = true, level = 3, colors = listOf(0xFF16A34A, 0xFFFDE047), style = "fortune", rarity = M),
        StoreItem("st_aura", Slot.Striker, "অরা", price = 45, gems = true, level = 4, colors = listOf(0xFF1F1F1F, 0xFFEF4444), style = "aura", rarity = M),
        StoreItem("st_galaxy", Slot.Striker, "গ্যালাক্সি", price = 60, gems = true, level = 5, colors = listOf(0xFF1E1B4B, 0xFF67E8F9), style = "galaxy", rarity = L),
        StoreItem("st_gold", Slot.Striker, "সোনার ড্রাগন", price = 80, gems = true, level = 6, colors = listOf(0xFFF2B705, 0xFF7A5600), style = "dragon", rarity = L),
        StoreItem("st_m_phoenix", Slot.Striker, "ফিনিক্স অগ্নি", colors = listOf(0xFF991B1B, 0xFFFDE047), style = "aura", rarity = M, boxOnly = true, shardsNeed = 5),
        StoreItem("st_m_thunder", Slot.Striker, "বজ্র-স্ট্রাইকার", colors = listOf(0xFF0F172A, 0xFF38BDF8), style = "orchid", rarity = M, boxOnly = true, shardsNeed = 7),
        StoreItem("st_m_void", Slot.Striker, "মহাকাশ ভয়েড", colors = listOf(0xFF2E1065, 0xFFF472B6), style = "galaxy", rarity = M, boxOnly = true, shardsNeed = 10),
        StoreItem("st_m_emperor", Slot.Striker, "সম্রাট মুকুট", colors = listOf(0xFFB45309, 0xFFFEF08A), style = "dragon", rarity = M, boxOnly = true, shardsNeed = 12),

        StoreItem("cc_classic", Slot.Piece, "সাদা-কালো", colors = listOf(0xFFF3E3C3, 0xFF2B2622), style = "rings"),
        StoreItem("cc_sea", Slot.Piece, "আকাশি-নেভি", price = 250, colors = listOf(0xFF9BD8FF, 0xFF15305E), style = "rings", rarity = R),
        StoreItem("cc_bee", Slot.Piece, "মৌমাছি", price = 400, colors = listOf(0xFF38BDF8, 0xFF1F2937), style = "bee", rarity = R),
        StoreItem("cc_candy", Slot.Piece, "ক্যান্ডি", price = 450, level = 2, colors = listOf(0xFFFFC1DA, 0xFF7C2D92), style = "flower", rarity = E),
        StoreItem("cc_gem", Slot.Piece, "রত্ন", price = 25, gems = true, level = 2, colors = listOf(0xFF34D399, 0xFF7C3AED), style = "gem", rarity = E),
        StoreItem("cc_metal", Slot.Piece, "সোনা-ইস্পাত", price = 30, gems = true, level = 3, colors = listOf(0xFFE9B949, 0xFF4B5563), style = "rings", rarity = M),
        StoreItem("cc_neon", Slot.Piece, "নিয়ন পাক", price = 45, gems = true, level = 4, colors = listOf(0xFF67E8F9, 0xFFF472B6), style = "neon", rarity = L),

        StoreItem("tr_none", Slot.Trail, "ট্রেইল নেই", style = "none"),
        StoreItem("tr_comet", Slot.Trail, "ধূমকেতু", price = 300, colors = listOf(0xFFFFFFFF, 0xFF93C5FD), style = "comet", rarity = R),
        StoreItem("tr_smoke", Slot.Trail, "ধোঁয়া", price = 400, colors = listOf(0xFF9CA3AF, 0xFF4B5563), style = "smoke", rarity = R),
        StoreItem("tr_fire", Slot.Trail, "আগুন", price = 20, gems = true, level = 2, colors = listOf(0xFFFFE066, 0xFFFF4D00), style = "fire", rarity = E),
        StoreItem("tr_spark", Slot.Trail, "ঝিকিমিকি", price = 25, gems = true, level = 2, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "sparkle", rarity = E),
        StoreItem("tr_bolt", Slot.Trail, "বিদ্যুৎ", price = 40, gems = true, level = 3, colors = listOf(0xFFE0F2FE, 0xFF38BDF8), style = "lightning", rarity = M),
        StoreItem("tr_rainbow", Slot.Trail, "রংধনু", price = 55, gems = true, level = 4, colors = listOf(0xFFF43F5E, 0xFF3B82F6), style = "rainbow", rarity = M),
        StoreItem("tr_galaxy", Slot.Trail, "গ্যালাক্সি", price = 75, gems = true, level = 5, colors = listOf(0xFFA78BFA, 0xFF1E1B4B), style = "galaxy", rarity = L),

        StoreItem("pk_none", Slot.Pocket, "ইফেক্ট নেই", style = "none"),
        StoreItem("pk_ripple", Slot.Pocket, "জেড ঢেউ", price = 350, colors = listOf(0xFF34D399, 0xFF065F46), style = "ripple", rarity = R),
        StoreItem("pk_confetti", Slot.Pocket, "কনফেটি", price = 500, level = 2, colors = listOf(0xFFF43F5E, 0xFF22C55E), style = "confetti", rarity = E),
        StoreItem("pk_fire", Slot.Pocket, "ফায়ারস্টার্টার", price = 25, gems = true, level = 2, colors = listOf(0xFFFFE066, 0xFFFF4D00), style = "fire", rarity = E),
        StoreItem("pk_plasma", Slot.Pocket, "প্লাজমা", price = 40, gems = true, level = 3, colors = listOf(0xFFF0ABFC, 0xFF6366F1), style = "plasma", rarity = M),
        StoreItem("pk_stars", Slot.Pocket, "তারার বৃষ্টি", price = 50, gems = true, level = 4, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "stars", rarity = M),
        StoreItem("pk_hole", Slot.Pocket, "ব্ল্যাক হোল", price = 80, gems = true, level = 5, colors = listOf(0xFF7C3AED, 0xFF000000), style = "blackhole", rarity = L),

        StoreItem("cb_classic", Slot.Board, "ক্লাসিক", colors = listOf(0xFFF0D2A0, 0xFF5B3216, 0xFF3A2413)),
        StoreItem("cb_birch", Slot.Board, "বার্চ কাঠ", price = 300, colors = listOf(0xFFF7E6C8, 0xFF8B5E34, 0xFF6B3F1D), rarity = R),
        StoreItem("cb_green", Slot.Board, "সবুজ ফেল্ট", price = 500, level = 2, colors = listOf(0xFF6FAE83, 0xFF1F4D36, 0xFF0F2E20), rarity = R),
        StoreItem("cb_night", Slot.Board, "মিডনাইট", price = 900, level = 3, colors = listOf(0xFF28324F, 0xFF0B0F1D, 0xFF9DB7FF), rarity = E),
        StoreItem("cb_rose", Slot.Board, "রোজউড", price = 25, gems = true, level = 2, colors = listOf(0xFFE7B690, 0xFF4A0F17, 0xFF6B1420), rarity = E),
        StoreItem("cb_royal", Slot.Board, "রাজকীয়", price = 60, gems = true, level = 5, colors = listOf(0xFFFFECB3, 0xFF7A0C2E, 0xFFB8860B), rarity = L),

        StoreItem("tg_classic", Slot.TableBg, "সাধারণ হালকা", colors = listOf(0xFFF6F7FB, 0xFFE5E7EB), style = "solid"),
        StoreItem("tg_wood", Slot.TableBg, "মেহগনি কাঠ", price = 300, colors = listOf(0xFF5A1D10, 0xFF2B0E07), style = "wood", rarity = R),
        StoreItem("tg_velvet", Slot.TableBg, "সবুজ মখমল", price = 500, level = 2, colors = listOf(0xFF064E3B, 0xFF022C22), style = "velvet", rarity = E),
        StoreItem("tg_night", Slot.TableBg, "রাতের আকাশ", price = 25, gems = true, level = 3, colors = listOf(0xFF1E1B4B, 0xFF090D16), style = "night", rarity = M),
        StoreItem("tg_royal", Slot.TableBg, "সোনালি অ্যারেনা", price = 50, gems = true, level = 4, colors = listOf(0xFF78350F, 0xFF291404), style = "gold", rarity = L),

        StoreItem("am_classic", Slot.Aim, "ক্ল্যাসিক গাইড", colors = listOf(0xFF22C55E, 0xFFEF4444), style = "classic"),
        StoreItem("am_cyan", Slot.Aim, "আকাশি লেজার", price = 250, colors = listOf(0xFF38BDF8, 0xFF2563EB), style = "laser", rarity = R),
        StoreItem("am_neon", Slot.Aim, "নিয়ন গ্লো", price = 450, level = 2, colors = listOf(0xFF4ADE80, 0xFFA855F7), style = "neon", rarity = E),
        StoreItem("am_gold", Slot.Aim, "সোনার রশ্মি", price = 20, gems = true, level = 3, colors = listOf(0xFFFDE047, 0xFFD97706), style = "gold", rarity = M),
        StoreItem("am_crimson", Slot.Aim, "ফিনিক্স লেজার", price = 35, gems = true, level = 4, colors = listOf(0xFFF43F5E, 0xFFFACC15), style = "laser", rarity = L),
    ) + carromAvatars + flickPowers + exchange

    // ---------------------------------------------------------------- ১৬ গুটি

    /** Board colours: background, frame, line. Piece colours: player 1, player 2. */
    private val guti = listOf(
        StoreItem("pc_classic", Slot.Piece, "লাল-কালো", colors = listOf(0xFFD6352B, 0xFF262B33), style = "plain"),
        StoreItem("pc_seed", Slot.Piece, "তেঁতুল বিচি", price = 200, colors = listOf(0xFF6B2F1A, 0xFFF2DDB4), style = "wood", rarity = R),
        StoreItem("pc_flag", Slot.Piece, "লাল-সবুজ", price = 350, colors = listOf(0xFFF42A41, 0xFF006A4E), style = "plain", rarity = R),
        StoreItem("pc_marble", Slot.Piece, "মার্বেল", price = 500, level = 2, colors = listOf(0xFF60A5FA, 0xFFF9A8D4), style = "marble", rarity = E),
        StoreItem("pc_sea", Slot.Piece, "নীল-কমলা", price = 600, level = 2, colors = listOf(0xFF1D7FE0, 0xFFF28C28), style = "glow", rarity = E),
        StoreItem("pc_ruby", Slot.Piece, "চুনি-পান্না", price = 25, gems = true, level = 3, colors = listOf(0xFFE0115F, 0xFF12A66A), style = "gem", rarity = M),
        StoreItem("pc_star", Slot.Piece, "তারকা", price = 40, gems = true, level = 4, colors = listOf(0xFFFACC15, 0xFF6366F1), style = "star", rarity = M),
        StoreItem("pc_royal", Slot.Piece, "সোনা-রুপা", price = 50, gems = true, level = 5, colors = listOf(0xFFE5A900, 0xFFB9C0CA), style = "gem", rarity = L),
        StoreItem("pc_m_crystal", Slot.Piece, "মিথিক স্ফটিক", colors = listOf(0xFFF43F5E, 0xFF38BDF8), style = "star", rarity = M, boxOnly = true, shardsNeed = 6),

        StoreItem("gt_none", Slot.Trail, "ট্রেইল নেই", style = "none"),
        StoreItem("gt_comet", Slot.Trail, "ধূমকেতু", price = 250, colors = listOf(0xFFFFFFFF, 0xFF93C5FD), style = "comet", rarity = R),
        StoreItem("gt_spark", Slot.Trail, "ঝিকিমিকি", price = 20, gems = true, level = 2, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "sparkle", rarity = E),
        StoreItem("gt_fire", Slot.Trail, "আগুন", price = 35, gems = true, level = 3, colors = listOf(0xFFFFE066, 0xFFFF4D00), style = "fire", rarity = M),

        StoreItem("gf_none", Slot.Fx, "ইফেক্ট নেই", style = "none"),
        StoreItem("gf_burst", Slot.Fx, "ধাক্কা", price = 300, colors = listOf(0xFFFFFFFF, 0xFFF59E0B), style = "burst", rarity = R),
        StoreItem("gf_dust", Slot.Fx, "মাটির ধুলো", price = 400, colors = listOf(0xFFD6B48A, 0xFF7A4B27), style = "ripple", rarity = R),
        StoreItem("gf_fire", Slot.Fx, "আগুনের গোলা", price = 30, gems = true, level = 2, colors = listOf(0xFFFFE066, 0xFFFF4D00), style = "fire", rarity = E),
        StoreItem("gf_bolt", Slot.Fx, "বজ্রপাত", price = 45, gems = true, level = 3, colors = listOf(0xFFE0F2FE, 0xFF38BDF8), style = "plasma", rarity = M),
        StoreItem("gf_stars", Slot.Fx, "তারার বৃষ্টি", price = 70, gems = true, level = 5, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "stars", rarity = L),

        StoreItem("bd_wood", Slot.Board, "কাঠের বোর্ড", colors = listOf(0xFFE9C48F, 0xFF8A5523, 0xFF5A3512)),
        StoreItem("bd_soil", Slot.Board, "মাটির উঠান", price = 300, colors = listOf(0xFFC99A6B, 0xFF7A4B27, 0xFFFFF3DF), rarity = R),
        StoreItem("bd_field", Slot.Board, "সবুজ মাঠ", price = 500, level = 2, colors = listOf(0xFF8CCB7E, 0xFF2F6B35, 0xFF1E4A23), rarity = R),
        StoreItem("bd_night", Slot.Board, "রাতের আকাশ", price = 900, level = 3, colors = listOf(0xFF1E2A52, 0xFF0B1230, 0xFF8FB4FF), rarity = E),
        StoreItem("bd_marble", Slot.Board, "মার্বেল", price = 25, gems = true, level = 2, colors = listOf(0xFFF3F4F6, 0xFF9CA3AF, 0xFF4B5563), rarity = E),
        StoreItem("bd_gold", Slot.Board, "রাজকীয় সোনা", price = 60, gems = true, level = 5, colors = listOf(0xFFFFE9A8, 0xFFB8860B, 0xFF7A5600), rarity = L),
    ) + gutiAvatars + powers + exchange

    // ---------------------------------------------------------------- বাঘবন্দি

    private val bagh = listOf(
        // emoji: the tiger, then the goat
        StoreItem("bp_classic", Slot.Piece, "বাঘ-ছাগল", "🐯🐐"),
        StoreItem("bp_lion", Slot.Piece, "সিংহ-ভেড়া", "🦁🐑", 250, rarity = R),
        StoreItem("bp_wolf", Slot.Piece, "নেকড়ে-খরগোশ", "🐺🐰", 400, level = 2, rarity = R),
        StoreItem("bp_cat", Slot.Piece, "বিড়াল-ইঁদুর", "🐱🐭", 600, level = 2, rarity = E),
        StoreItem("bp_dragon", Slot.Piece, "ড্রাগন-মুরগি", "🐲🐔", 25, gems = true, level = 3, rarity = M),
        StoreItem("bp_fox", Slot.Piece, "শেয়াল-হাঁস", "🦊🦆", 40, gems = true, level = 4, rarity = M),
        StoreItem("bp_trex", Slot.Piece, "ডাইনোসর-ডিম", "🦖🥚", 70, gems = true, level = 5, rarity = L),
        StoreItem("bp_m_phoenix", Slot.Piece, "ফিনিক্স-ময়ূর", "🐦‍🔥🦚", rarity = M, boxOnly = true, shardsNeed = 7),

        StoreItem("bf_none", Slot.Fx, "ইফেক্ট নেই", style = "none"),
        StoreItem("bf_claw", Slot.Fx, "থাবা", price = 300, colors = listOf(0xFFFFFFFF, 0xFFEF4444), style = "burst", rarity = R),
        StoreItem("bf_leaves", Slot.Fx, "সুন্দরবনের পাতা", price = 450, level = 2, colors = listOf(0xFF86EFAC, 0xFF15803D), style = "confetti", rarity = E),
        StoreItem("bf_fire", Slot.Fx, "বনের আগুন", price = 30, gems = true, level = 3, colors = listOf(0xFFFFE066, 0xFFFF4D00), style = "fire", rarity = M),
        StoreItem("bf_roar", Slot.Fx, "গর্জন", price = 60, gems = true, level = 5, colors = listOf(0xFFFDE68A, 0xFFB45309), style = "ripple", rarity = L),

        StoreItem("bd_wood", Slot.Board, "কাঠের বোর্ড", colors = listOf(0xFFE9C48F, 0xFF8A5523, 0xFF5A3512)),
        StoreItem("bb_village", Slot.Board, "গ্রামের মাটি", price = 300, colors = listOf(0xFFD3A77A, 0xFF7A4B27, 0xFFFFF3DF), rarity = R),
        StoreItem("bb_sundarban", Slot.Board, "সুন্দরবন", price = 500, level = 2, colors = listOf(0xFF7DBB72, 0xFF23512B, 0xFF163A1D), rarity = E),
        StoreItem("bb_night", Slot.Board, "জঙ্গলের রাত", price = 900, level = 3, colors = listOf(0xFF15324A, 0xFF07131F, 0xFF7FD1B9), rarity = E),
        StoreItem("bb_fire", Slot.Board, "আগুন", price = 25, gems = true, level = 2, colors = listOf(0xFFFFB38A, 0xFF9B2C12, 0xFF6B1A08), rarity = M),
        StoreItem("bb_gold", Slot.Board, "রাজকীয় সোনা", price = 60, gems = true, level = 5, colors = listOf(0xFFFFE9A8, 0xFFB8860B, 0xFF7A5600), rarity = L),
    ) + baghAvatars + powers + exchange

    // ---------------------------------------------------------------- কলম ফাইট

    /** Table: top, edge, line. Pen: body, cap. */
    private val kolom = listOf(
        StoreItem("pn_blue", Slot.Pen, "নীল কলম", colors = listOf(0xFF2563EB, 0xFF1E3A8A)),
        StoreItem("pn_red", Slot.Pen, "লাল কলম", price = 100, colors = listOf(0xFFDC2626, 0xFF7F1D1D)),
        StoreItem("pn_wood", Slot.Pen, "কাঠ পেন্সিল", price = 200, colors = listOf(0xFFF2B233, 0xFFE879A6), rarity = R),
        StoreItem("pn_flag", Slot.Pen, "লাল-সবুজ", price = 350, colors = listOf(0xFF006A4E, 0xFFF42A41), rarity = R),
        StoreItem("pn_marker", Slot.Pen, "মার্কার", price = 600, level = 2, colors = listOf(0xFF22C55E, 0xFF111827), rarity = E),
        StoreItem("pn_fountain", Slot.Pen, "ফাউন্টেন পেন", price = 25, gems = true, level = 3, colors = listOf(0xFF111827, 0xFFE5A900), rarity = M),
        StoreItem("pn_gold", Slot.Pen, "সোনার কলম", price = 50, gems = true, level = 4, colors = listOf(0xFFF2B705, 0xFF8A5A00), rarity = L),
        StoreItem("pn_m_laser", Slot.Pen, "লেজার পেন", colors = listOf(0xFF0F172A, 0xFFF43F5E), rarity = M, boxOnly = true, shardsNeed = 6),
        StoreItem("pn_m_dragon", Slot.Pen, "ড্রাগন পেন", colors = listOf(0xFF7C2D12, 0xFFFDE047), rarity = M, boxOnly = true, shardsNeed = 10),

        StoreItem("kt_none", Slot.Trail, "ট্রেইল নেই", style = "none"),
        StoreItem("kt_ink", Slot.Trail, "কালির দাগ", price = 300, colors = listOf(0xFF93C5FD, 0xFF1E3A8A), style = "comet", rarity = R),
        StoreItem("kt_spark", Slot.Trail, "ঝিকিমিকি", price = 20, gems = true, level = 2, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "sparkle", rarity = E),
        StoreItem("kt_bolt", Slot.Trail, "বিদ্যুৎ", price = 40, gems = true, level = 3, colors = listOf(0xFFE0F2FE, 0xFF38BDF8), style = "lightning", rarity = M),

        StoreItem("kf_none", Slot.Fx, "ইফেক্ট নেই", style = "none"),
        StoreItem("kf_splash", Slot.Fx, "কালির ছিটা", price = 350, colors = listOf(0xFF60A5FA, 0xFF1E3A8A), style = "burst", rarity = R),
        StoreItem("kf_paper", Slot.Fx, "কাগজের টুকরো", price = 500, level = 2, colors = listOf(0xFFFFFFFF, 0xFFA9C8F0), style = "confetti", rarity = E),
        StoreItem("kf_stars", Slot.Fx, "তারা ঘোরা", price = 45, gems = true, level = 4, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "stars", rarity = L),

        StoreItem("tb_bench", Slot.Board, "স্কুলের বেঞ্চ", colors = listOf(0xFFCB9560, 0xFF6B3F1D, 0xFFB57D48)),
        StoreItem("tb_desk", Slot.Board, "টিচারের টেবিল", price = 300, colors = listOf(0xFF8C5A3C, 0xFF3E2415, 0xFF774A30), rarity = R),
        StoreItem("tb_paper", Slot.Board, "খাতার পাতা", price = 500, level = 2, colors = listOf(0xFFFDFBF3, 0xFF9AA7B8, 0xFFA9C8F0), rarity = R),
        StoreItem("tb_board", Slot.Board, "ব্ল্যাকবোর্ড", price = 900, level = 3, colors = listOf(0xFF2F4F43, 0xFF7B5231, 0xFF3E6456), rarity = E),
        StoreItem("tb_ice", Slot.Board, "বরফ", price = 25, gems = true, level = 3, colors = listOf(0xFFDDF3FF, 0xFF6FB6DD, 0xFFBFE6FB), rarity = M),
    ) + kolomAvatars + flickPowers + exchange

    // ---------------------------------------------------------------- দাগ টানা

    /** Paper: page, frame, dots. Line colours: player 1, player 2. */
    private val dag = listOf(
        StoreItem("dl_classic", Slot.Piece, "নীল-লাল", colors = listOf(0xFF2563EB, 0xFFDC2626)),
        StoreItem("dl_flag", Slot.Piece, "সবুজ-লাল", price = 250, colors = listOf(0xFF006A4E, 0xFFF42A41), rarity = R),
        StoreItem("dl_sea", Slot.Piece, "আকাশি-কমলা", price = 450, level = 2, colors = listOf(0xFF0EA5E9, 0xFFF97316), rarity = R),
        StoreItem("dl_candy", Slot.Piece, "গোলাপি-বেগুনি", price = 30, gems = true, level = 3, colors = listOf(0xFFEC4899, 0xFF7C3AED), rarity = E),
        StoreItem("dl_metal", Slot.Piece, "সোনা-রুপা", price = 50, gems = true, level = 4, colors = listOf(0xFFE5A900, 0xFF94A3B8), rarity = M),

        StoreItem("ls_pen", Slot.Line, "বলপেন", style = "pen"),
        StoreItem("ls_chalk", Slot.Line, "চক", price = 250, style = "chalk", rarity = R),
        StoreItem("ls_marker", Slot.Line, "মার্কার", price = 400, style = "marker", rarity = R),
        StoreItem("ls_rope", Slot.Line, "রশি", price = 600, level = 2, style = "rope", rarity = E),
        StoreItem("ls_neon", Slot.Line, "নিয়ন", price = 35, gems = true, level = 3, style = "neon", rarity = M),
        StoreItem("ls_gold", Slot.Line, "সোনার সুতো", price = 60, gems = true, level = 5, style = "gold", rarity = L),
        StoreItem("ls_m_plasma", Slot.Line, "মিথিক প্লাজমা", style = "neon", rarity = M, boxOnly = true, shardsNeed = 5),

        StoreItem("df_none", Slot.Fx, "ইফেক্ট নেই", style = "none"),
        StoreItem("df_pop", Slot.Fx, "পপ", price = 300, colors = listOf(0xFFFFFFFF, 0xFF22C55E), style = "burst", rarity = R),
        StoreItem("df_confetti", Slot.Fx, "কনফেটি", price = 500, level = 2, colors = listOf(0xFFF43F5E, 0xFF22C55E), style = "confetti", rarity = E),
        StoreItem("df_stars", Slot.Fx, "তারার বৃষ্টি", price = 40, gems = true, level = 3, colors = listOf(0xFFFFF3B0, 0xFFF59E0B), style = "stars", rarity = M),
        StoreItem("df_plasma", Slot.Fx, "প্লাজমা", price = 65, gems = true, level = 5, colors = listOf(0xFFF0ABFC, 0xFF6366F1), style = "plasma", rarity = L),

        StoreItem("dp_note", Slot.Board, "খাতার পাতা", colors = listOf(0xFFFFFDF5, 0xFF8AA4C8, 0xFF334155)),
        StoreItem("dp_kraft", Slot.Board, "বাদামি কাগজ", price = 300, colors = listOf(0xFFE8D3B0, 0xFF8A5A2E, 0xFF4A2F14), rarity = R),
        StoreItem("dp_slate", Slot.Board, "স্লেট", price = 500, level = 2, colors = listOf(0xFF2F3E46, 0xFF6B4F2A, 0xFFE5E7EB), rarity = R),
        StoreItem("dp_grid", Slot.Board, "গ্রাফ পেপার", price = 900, level = 3, colors = listOf(0xFFEFF8FF, 0xFF2B6CB0, 0xFF1E3A5F), rarity = E),
        StoreItem("dp_neon", Slot.Board, "নিয়ন রাত", price = 25, gems = true, level = 2, colors = listOf(0xFF0B1020, 0xFF7C3AED, 0xFF67E8F9), rarity = M),
        StoreItem("dp_gold", Slot.Board, "রাজকীয় সোনা", price = 60, gems = true, level = 5, colors = listOf(0xFFFFF3C4, 0xFFB8860B, 0xFF7A5600), rarity = L),
    ) + dagAvatars + powers + exchange

    fun of(game: GameId): List<StoreItem> = when (game) {
        GameId.DagTana -> dag
        GameId.SholoGuti -> guti
        GameId.Carrom -> carrom
        GameId.KolomFight -> kolom
        GameId.BaghBondi -> bagh
    }

    /** What is owned and in use from the start: the first item of a slot. */
    fun default(game: GameId, slot: Slot): StoreItem? = of(game).firstOrNull { it.slot == slot && it.keepable }
}
