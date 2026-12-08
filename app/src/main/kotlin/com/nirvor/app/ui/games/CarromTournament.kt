package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.games.BotLevel
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Stores
import com.nirvor.app.games.carrom.CarromMode
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.RoundButton
import com.nirvor.app.ui.tools.TGreen
import com.nirvor.app.ui.tools.ToolScaffold
import kotlin.random.Random

private const val TOURNAMENT_ENTRY = 100

private data class TourneyMatch(
    val p1: String,
    val a1: String,
    val p2: String,
    val a2: String,
    val winner: Int = 0, // 0 = pending, 1 = p1, 2 = p2
)

private val tourneyPool = listOf(
    "রাফি" to "😎",
    "তানভীর" to "🦁",
    "নুসরাত" to "🦅",
    "সাকিব" to "🐯",
    "মিম" to "🙂",
    "আরিফ" to "👨‍🌾",
    "জয়" to "🐺",
    "রিয়া" to "🦊",
    "তামিম" to "🥷",
    "ফাহিম" to "🧠",
)

/**
 * Authentic 8-player Carrom Knockout Tournament:
 * Quarter-Final (8 -> 4) -> Semi-Final (4 -> 2) -> Grand Final (2 -> Champion).
 */
@Composable
internal fun CarromTournamentScreen(
    profile: GameProfile,
    playerName: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val playerAvatar = profile.player.avatarItem.emoji
    var activeRound by remember { mutableStateOf<Int?>(null) } // null = bracket view, 0/1/2 = playing round
    var stage by remember { mutableIntStateOf(-1) } // -1 = not joined, 0 = QF, 1 = SF, 2 = Final, 3 = Champion, -2 = Eliminated

    var qf by remember { mutableStateOf<List<TourneyMatch>>(emptyList()) }
    var sf by remember { mutableStateOf<List<TourneyMatch>>(emptyList()) }
    var gf by remember { mutableStateOf<TourneyMatch?>(null) }

    fun startNew() {
        if (!profile.spend(TOURNAMENT_ENTRY, false)) {
            Toast.makeText(context, "🪙 এন্ট্রির জন্য ১০০ কয়েন লাগবে", Toast.LENGTH_SHORT).show()
            return
        }
        val others = tourneyPool.shuffled().take(7)
        qf = listOf(
            TourneyMatch(playerName, playerAvatar, others[0].first, others[0].second),
            TourneyMatch(others[1].first, others[1].second, others[2].first, others[2].second),
            TourneyMatch(others[3].first, others[3].second, others[4].first, others[4].second),
            TourneyMatch(others[5].first, others[5].second, others[6].first, others[6].second),
        )
        sf = emptyList()
        gf = null
        stage = 0
    }

    fun resolveRound(won: Boolean) {
        if (!won) {
            stage = -2
            return
        }
        when (stage) {
            0 -> {
                val resolvedQf = qf.mapIndexed { idx, m ->
                    if (idx == 0) m.copy(winner = 1) else m.copy(winner = 1 + Random.nextInt(2))
                }
                qf = resolvedQf
                val w1 = if (resolvedQf[1].winner == 1) resolvedQf[1].p1 to resolvedQf[1].a1 else resolvedQf[1].p2 to resolvedQf[1].a2
                val w2 = if (resolvedQf[2].winner == 1) resolvedQf[2].p1 to resolvedQf[2].a1 else resolvedQf[2].p2 to resolvedQf[2].a2
                val w3 = if (resolvedQf[3].winner == 1) resolvedQf[3].p1 to resolvedQf[3].a1 else resolvedQf[3].p2 to resolvedQf[3].a2
                sf = listOf(
                    TourneyMatch(playerName, playerAvatar, w1.first, w1.second),
                    TourneyMatch(w2.first, w2.second, w3.first, w3.second),
                )
                profile.gift(25, 100, 0)
                Toast.makeText(context, "✅ সেমি-ফাইনালে উঠেছেন! +১০০ 🪙", Toast.LENGTH_SHORT).show()
                stage = 1
            }
            1 -> {
                val resolvedSf = sf.mapIndexed { idx, m ->
                    if (idx == 0) m.copy(winner = 1) else m.copy(winner = 1 + Random.nextInt(2))
                }
                sf = resolvedSf
                val opp = if (resolvedSf[1].winner == 1) resolvedSf[1].p1 to resolvedSf[1].a1 else resolvedSf[1].p2 to resolvedSf[1].a2
                gf = TourneyMatch(playerName, playerAvatar, opp.first, opp.second)
                profile.gift(40, 150, 0)
                Toast.makeText(context, "🔥 গ্র্যান্ড ফাইনালে উঠেছেন! +১৫০ 🪙", Toast.LENGTH_SHORT).show()
                stage = 2
            }
            2 -> {
                gf = gf?.copy(winner = 1)
                profile.gift(100, 500, 10)
                val mythic = Stores.of(profile.game).filter { it.boxOnly && !profile.owns(it) }.randomOrNull()
                if (mythic != null) profile.addShard(mythic.id, 1)
                Toast.makeText(context, "🏆 চ্যাম্পিয়ন! +৫০০ 🪙 ও +১০ 💎!", Toast.LENGTH_LONG).show()
                stage = 3
            }
        }
    }

    activeRound?.let { rIdx ->
        val opp = when (rIdx) {
            0 -> qf.firstOrNull()?.let { it.p2 to it.a2 } ?: ("রাফি" to "😎")
            1 -> sf.firstOrNull()?.let { it.p2 to it.a2 } ?: ("তানভীর" to "🦁")
            else -> gf?.let { it.p2 to it.a2 } ?: ("নুসরাত" to "🦅")
        }
        val botLvl = when (rIdx) {
            0 -> if (profile.data.level >= 4) BotLevel.Medium else BotLevel.Easy
            1 -> if (profile.data.level >= 5) BotLevel.Hard else BotLevel.Medium
            else -> BotLevel.Hard
        }
        CarromScreen(
            profile = profile,
            name = playerName,
            rival = Rival.Bot(botLvl, me = 1, nick = opp.first, avatar = opp.second),
            mode = CarromMode.Champions,
            onResult = { won -> resolveRound(won) },
        ) {
            activeRound = null
        }
        return
    }

    ToolScaffold("🏆 চ্যাম্পিয়ন্স টুর্নামেন্ট", "৮ জনের নকআউট টুর্নামেন্ট", onBack) {
        // Prize Pool Banner
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.r))
                .background(Brush.horizontalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E3A8A))))
                .padding(18.r),
        ) {
            RText("🏆 চ্যাম্পিয়ন পুরস্কার", 22, FontWeight.Bold, Color(0xFFFDE047))
            Spacer(Modifier.height(4.r))
            RText("🪙 ৫০০ কয়েন · 💎 ১০ জেম · 🧩 ১ মিথিক পয়েন্ট · ১০০ XP", 16, FontWeight.SemiBold, Color.White, maxLines = 2)
            Spacer(Modifier.height(6.r))
            RText("এন্ট্রি ফি: 🪙 ১০০ কয়েন (৩ ম্যাচ জিতলেই চ্যাম্পিয়ন)", 14, FontWeight.Normal, Color.White.copy(alpha = 0.8f))
        }

        if (stage == -1) {
            GameCard {
                RText("নতুন টুর্নামেন্ট শুরু করুন", 21, FontWeight.Bold, C.Ink)
                Spacer(Modifier.height(6.r))
                RText("কোয়ার্টার ফাইনাল → সেমি ফাইনাল → গ্র্যান্ড ফাইনাল। প্রতিটি রাউন্ড জিতে ট্রফি জিতুন!", 15, FontWeight.Normal, C.StatLabelBn, maxLines = 3)
                Spacer(Modifier.height(14.r))
                RoundButton("🏆 টুর্নামেন্টে যোগ দিন (🪙 ১০০)", TGreen, Modifier.fillMaxWidth()) { startNew() }
            }
            return@ToolScaffold
        }

        if (stage == 3) {
            GameCard {
                RText("👑 অভিনন্দন! আপনি চ্যাম্পিয়ন!", 23, FontWeight.Bold, Color(0xFFB45309), align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.r))
                RText("সবাইকে হারিয়ে গ্র্যান্ড ফাইনাল জিতেছেন!", 16, FontWeight.Medium, C.StatLabelBn, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.r))
                RoundButton("আবার খেলুন (🪙 ১০০)", TGreen, Modifier.fillMaxWidth()) { startNew() }
            }
        } else if (stage == -2) {
            GameCard {
                RText("😢 টুর্নামেন্ট থেকে বাদ পড়েছেন", 21, FontWeight.Bold, C.Danger, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.r))
                RText("হতাশ হবেন না! আবার নতুন টুর্নামেন্ট শুরু করে চ্যাম্পিয়ন হন।", 15, FontWeight.Normal, C.StatLabelBn, align = TextAlign.Center, modifier = Modifier.fillMaxWidth(), maxLines = 2)
                Spacer(Modifier.height(14.r))
                RoundButton("নতুন টুর্নামেন্ট (🪙 ১০০)", TGreen, Modifier.fillMaxWidth()) { startNew() }
            }
        }

        // Bracket Stages
        if (qf.isNotEmpty()) {
            GameCard {
                RText("১. কোয়ার্টার ফাইনাল (৮ → ৪)", 19, FontWeight.Bold, C.Ink)
                Spacer(Modifier.height(8.r))
                qf.forEachIndexed { idx, m -> BracketMatchRow(m, idx == 0 && stage == 0) }
                if (stage == 0) {
                    Spacer(Modifier.height(10.r))
                    RoundButton("⚔️ কোয়ার্টার ফাইনাল খেলুন", TGreen, Modifier.fillMaxWidth()) { activeRound = 0 }
                }
            }
        }
        if (sf.isNotEmpty()) {
            GameCard {
                RText("২. সেমি ফাইনাল (৪ → ২)", 19, FontWeight.Bold, C.Ink)
                Spacer(Modifier.height(8.r))
                sf.forEachIndexed { idx, m -> BracketMatchRow(m, idx == 0 && stage == 1) }
                if (stage == 1) {
                    Spacer(Modifier.height(10.r))
                    RoundButton("🔥 সেমি ফাইনাল খেলুন", Color(0xFF0284C7), Modifier.fillMaxWidth()) { activeRound = 1 }
                }
            }
        }
        gf?.let { m ->
            GameCard {
                RText("৩. গ্র্যান্ড ফাইনাল (চ্যাম্পিয়নশিপ)", 19, FontWeight.Bold, Color(0xFFB45309))
                Spacer(Modifier.height(8.r))
                BracketMatchRow(m, stage == 2)
                if (stage == 2) {
                    Spacer(Modifier.height(10.r))
                    RoundButton("👑 গ্র্যান্ড ফাইনাল খেলুন", Color(0xFFD97706), Modifier.fillMaxWidth()) { activeRound = 2 }
                }
            }
        }
    }
}

@Composable
private fun BracketMatchRow(m: TourneyMatch, highlight: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.r)
            .clip(RoundedCornerShape(14.r))
            .background(if (highlight) Color(0xFFECFDF5) else C.CalBg)
            .border(1.r, if (highlight) TGreen else Color.Transparent, RoundedCornerShape(14.r))
            .padding(horizontal = 12.r, vertical = 10.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText("${m.a1} ${m.p1}", 15, if (m.winner == 1) FontWeight.Bold else FontWeight.Medium, if (m.winner == 1) TGreen else C.Ink, Modifier.weight(1f))
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color.White)
                .padding(horizontal = 8.r, vertical = 2.r),
        ) { RText("VS", 12, FontWeight.Bold, C.StatLabel) }
        Spacer(Modifier.width(8.r))
        RText("${m.p2} ${m.a2}", 15, if (m.winner == 2) FontWeight.Bold else FontWeight.Medium, if (m.winner == 2) TGreen else C.Ink, Modifier.weight(1f), align = TextAlign.End)
    }
}
