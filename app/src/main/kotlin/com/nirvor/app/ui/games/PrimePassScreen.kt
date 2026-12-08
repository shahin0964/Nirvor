package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Prize
import com.nirvor.app.games.carrom.PassMission
import com.nirvor.app.games.carrom.PrimePass
import com.nirvor.app.games.carrom.PrimeTier
import com.nirvor.app.games.carrom.SeasonTier
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.TGreen
import com.nirvor.app.ui.tools.ToolScaffold

/**
 * Full-screen 30-day Carrom Prime Pass:
 * - Left: Free Season Pass | Right: Prime (Premium / Premium Plus)
 * - 50 Reward Tiers
 * - Daily & Weekly Missions
 * - Purchase History & Reward Claim Animation
 */
@Composable
internal fun PrimePassScreen(profile: GameProfile, onBack: () -> Unit) {
    val context = LocalContext.current
    val pass = remember { PrimePass.of(context) }
    var subTab by remember { mutableIntStateOf(0) } // 0 = 50 Tiers, 1 = Missions, 2 = Purchase History
    var claimedPrize by remember { mutableStateOf<Prize?>(null) }

    ToolScaffold("👑 প্রাইম পাস", "সিজন #${bnNum(pass.seasonNumber())} · ${bnNum(pass.daysLeftInSeason())} দিন বাকি", onBack) {
        // Season Banner + Progress + Upgrade Buttons
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.r))
                .background(Brush.horizontalGradient(listOf(Color(0xFF451A03), Color(0xFF92400E), Color(0xFFB45309))))
                .padding(18.r),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RText("👑 সিজন #${bnNum(pass.seasonNumber())}", 22, FontWeight.Bold, Color(0xFFFDE047), Modifier.weight(1f))
                GlassPill("⏳ ${bnNum(pass.daysLeftInSeason())} দিন বাকি")
            }
            Spacer(Modifier.height(6.r))
            RText(
                "সক্রিয় পাস: ${pass.tier.bn} · পয়েন্ট: ${bnNum(pass.points)} / ${bnNum(PrimePass.TIERS.last().pointsNeed)}",
                15,
                FontWeight.SemiBold,
                Color.White,
            )
            Spacer(Modifier.height(10.r))
            val curTierNum = PrimePass.TIERS.count { pass.points >= it.pointsNeed }
            RText("আনলকড টায়ার: ${bnNum(curTierNum)} / ৫০", 15, FontWeight.Bold, Color(0xFFFEF08A))

            if (pass.tier != PrimeTier.PremiumPlus) {
                Spacer(Modifier.height(12.r))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
                    if (pass.tier == PrimeTier.Free) {
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.r))
                                .background(Color(0xFFFDE047))
                                .clickable {
                                    if (pass.buyPass(PrimeTier.Premium, profile)) {
                                        Toast.makeText(context, "👑 প্রিমিয়াম পাস চালু হয়েছে!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "💎 জেম কম আছে (১২০ লাগবে)", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(vertical = 10.r),
                            contentAlignment = Alignment.Center,
                        ) { RText("👑 প্রিমিয়াম · 💎১২০", 14, FontWeight.Bold, Color(0xFF451A03)) }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.r))
                            .background(Color(0xFF38BDF8))
                            .clickable {
                                if (pass.buyPass(PrimeTier.PremiumPlus, profile)) {
                                    Toast.makeText(context, "🚀 প্রিমিয়াম প্লাস + ১০ টায়ার আনলক!", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "💎 জেম কম আছে", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(vertical = 10.r),
                        contentAlignment = Alignment.Center,
                    ) {
                        val cost = if (pass.tier == PrimeTier.Premium) 110 else PrimeTier.PremiumPlus.gems
                        RText("🚀 প্লাস (+১০ টায়ার) · 💎${bnNum(cost)}", 14, FontWeight.Bold, Color(0xFF082F49))
                    }
                }
            }
        }

        // Sub-tabs: 50 Tiers | Missions | History
        GameTabs(listOf("🎁 ৫০ টায়ার", "🎯 মিশন", "🧾 হিস্ট্রি"), subTab, Color(0xFFB45309)) { subTab = it }

        when (subTab) {
            0 -> {
                // Header: Free (Left) vs Prime (Right)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.r))
                        .background(Color.White)
                        .padding(horizontal = 14.r, vertical = 10.r),
                ) {
                    RText("🆓 ফ্রি পাস", 16, FontWeight.Bold, C.Ink, Modifier.weight(1f), align = TextAlign.Center)
                    RText("টায়ার", 15, FontWeight.Bold, C.StatLabel, Modifier.width(56.r), align = TextAlign.Center)
                    RText("👑 প্রাইম", 16, FontWeight.Bold, Color(0xFFB45309), Modifier.weight(1f), align = TextAlign.Center)
                }
                PrimePass.TIERS.forEach { t ->
                    SeasonTierRow(t, pass, profile) { claimedPrize = it }
                }
            }
            1 -> {
                GameCard {
                    RText("☀️ ডেইলি মিশন (প্রতিদিন রিসেট)", 19, FontWeight.Bold, C.Ink)
                    Spacer(Modifier.height(8.r))
                    PrimePass.MISSIONS.filter { !it.isWeekly }.forEach { m ->
                        MissionRow(m, pass) {
                            if (pass.claimMission(m)) {
                                Toast.makeText(context, "⭐ +${bnNum(m.seasonPts)} সিজন পয়েন্ট!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                GameCard {
                    RText("🏆 সাপ্তাহিক মিশন (প্রতি ৭ দিনে রিসেট)", 19, FontWeight.Bold, C.Ink)
                    Spacer(Modifier.height(8.r))
                    PrimePass.MISSIONS.filter { it.isWeekly }.forEach { m ->
                        MissionRow(m, pass) {
                            if (pass.claimMission(m)) {
                                Toast.makeText(context, "⭐ +${bnNum(m.seasonPts)} সিজন পয়েন্ট!", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
            else -> {
                GameCard {
                    RText("🧾 পাস কেনার হিস্ট্রি (Purchase History)", 19, FontWeight.Bold, C.Ink)
                    Spacer(Modifier.height(10.r))
                    if (pass.purchaseHistory.isEmpty()) {
                        RText("এখনো কোনো প্রাইম পাস কেনা হয়নি।", 16, FontWeight.Normal, C.StatLabelBn)
                    } else {
                        pass.purchaseHistory.forEach { h ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.r)
                                    .clip(RoundedCornerShape(12.r))
                                    .background(C.CalBg)
                                    .padding(12.r),
                            ) { RText("👑 $h", 15, FontWeight.SemiBold, C.Ink) }
                        }
                    }
                }
            }
        }
    }

    claimedPrize?.let { PrizeDialog(listOf(it)) { claimedPrize = null } }
}

@Composable
private fun SeasonTierRow(t: SeasonTier, pass: PrimePass, profile: GameProfile, onClaim: (Prize) -> Unit) {
    val unlocked = pass.points >= t.pointsNeed
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.r))
            .background(Color.White)
            .border(1.r, if (unlocked) Color(0xFFF59E0B).copy(alpha = 0.5f) else C.TodayBorder, RoundedCornerShape(16.r))
            .padding(8.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Free Reward
        TierCell(
            prize = t.free,
            taken = pass.isTaken(t.index, false),
            ready = pass.isReady(t.index, false),
            locked = !unlocked,
            modifier = Modifier.weight(1f),
        ) { pass.claimTier(t.index, false, profile)?.let(onClaim) }

        // Center: Tier Badge
        Column(Modifier.width(56.r), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (unlocked) Color(0xFFF59E0B) else C.CalBg)
                    .padding(horizontal = 10.r, vertical = 4.r),
            ) { RText(bnNum(t.index + 1), 14, FontWeight.Bold, if (unlocked) Color.White else C.StatLabel) }
            RText("${bnNum(t.pointsNeed)}", 11, FontWeight.Medium, C.Hint)
        }

        // Right: Prime Reward
        TierCell(
            prize = t.prime,
            taken = pass.isTaken(t.index, true),
            ready = pass.isReady(t.index, true),
            locked = !unlocked || !pass.hasPrime,
            isPrime = true,
            modifier = Modifier.weight(1f),
        ) { pass.claimTier(t.index, true, profile)?.let(onClaim) }
    }
}

@Composable
private fun TierCell(
    prize: Prize,
    taken: Boolean,
    ready: Boolean,
    locked: Boolean,
    isPrime: Boolean = false,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.r))
            .background(
                when {
                    taken -> TGreen.copy(alpha = 0.12f)
                    ready -> Color(0xFFFFFBEB)
                    isPrime -> Color(0xFFFEF3C7).copy(alpha = 0.45f)
                    else -> C.CalBg
                }
            )
            .border(if (ready) 1.5.r else 0.r, if (ready) Color(0xFFF59E0B) else Color.Transparent, RoundedCornerShape(12.r))
            .clickable(enabled = ready, onClick = onClick)
            .padding(8.r),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RText(if (taken) "✅" else if (locked && isPrime) "🔒" else prize.emoji, 20, FontWeight.Normal, C.Ink)
        RText(prize.label, 12, FontWeight.SemiBold, C.Ink, maxLines = 1, align = TextAlign.Center)
    }
}

@Composable
private fun MissionRow(m: PassMission, pass: PrimePass, onClaim: () -> Unit) {
    val prog = pass.missionProgress(m)
    val done = prog >= m.target
    val claimed = pass.isMissionClaimed(m)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.r)
            .clip(RoundedCornerShape(14.r))
            .background(if (claimed) TGreen.copy(alpha = 0.1f) else C.CalBg)
            .padding(12.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            RText(m.title, 16, FontWeight.SemiBold, C.Ink)
            RText("${bnNum(prog)} / ${bnNum(m.target)} · +${bnNum(m.seasonPts)} পয়েন্ট", 13, FontWeight.Medium, Color(0xFFB45309))
        }
        SmallButton(
            if (claimed) "✔" else if (done) "নিন" else "চলছে",
            if (done && !claimed) TGreen else C.StatLabel,
            done && !claimed,
            onClick = onClaim,
        )
    }
}
