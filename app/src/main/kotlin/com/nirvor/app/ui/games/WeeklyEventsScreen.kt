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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.carrom.CarromEvents
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.TGreen

/**
 * Pure Weekly Rotating Carrom Events (no Pass):
 * 5 challenges generated automatically each week from the 25-event pool,
 * plus a Weekly Grand Bonus when all 5 are completed.
 */
@Composable
internal fun WeeklyEventsView(profile: GameProfile) {
    val context = LocalContext.current
    val events = remember { CarromEvents.of(context) }
    val active = remember(events.weekId) { events.activeChallenges() }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.r))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF1E3A8A))))
            .padding(18.r),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RText("🏆 সাপ্তাহিক ইভেন্ট", 22, FontWeight.Bold, Color.White, Modifier.weight(1f))
            GlassPill("⏳ ${bnNum(events.daysLeftInWeek())} দিন বাকি")
        }
        Spacer(Modifier.height(4.r))
        RText("প্রতি সপ্তাহে অটোমেটিক ৫টি নতুন ক্যারাম চ্যালেঞ্জ আসে! ম্যাচ খেললেই প্রোগ্রেস বাড়বে।", 14, FontWeight.Normal, Color.White.copy(alpha = 0.9f), maxLines = 2)
    }

    com.nirvor.app.games.net.AdminConfig.customFlashEvents.filter { it.active }.forEach { fe ->
        val prog = com.nirvor.app.games.net.AdminConfig.flashProgress(context, fe.id).coerceAtMost(fe.target)
        val claimed = com.nirvor.app.games.net.AdminConfig.flashClaimed(context, fe.id)
        val done = prog >= fe.target
        GameCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RText("⚡ ${fe.title}", 18, FontWeight.Bold, Color(0xFF7C3AED))
                    RText(fe.desc, 13, FontWeight.Normal, C.StatLabelBn)
                    RText("🪙 ${bnNum(fe.coins)} · 💎 ${bnNum(fe.gems)}", 13, FontWeight.SemiBold, CoinInk)
                }
                SmallButton(if (claimed) "✔" else if (done) "নিন" else "${bnNum(prog)}/${bnNum(fe.target)}", TGreen, done && !claimed) {
                    if (com.nirvor.app.games.net.AdminConfig.claimFlashEvent(context, fe, profile)) {
                        Toast.makeText(context, "🎉 🪙 +${bnNum(fe.coins)} · 💎 +${bnNum(fe.gems)}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    active.forEach { ch ->
        val prog = events.progressOf(ch)
        val done = events.isDone(ch)
        val claimed = events.isClaimed(ch)
        GameCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RText(ch.title, 18, FontWeight.Bold, C.Ink)
                    RText(ch.desc, 14, FontWeight.Normal, C.StatLabelBn, maxLines = 2)
                    Spacer(Modifier.height(6.r))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.r), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(8.r)
                                .clip(RoundedCornerShape(50))
                                .background(C.CalBg),
                        ) {
                            val frac = (prog.toFloat() / ch.target.coerceAtLeast(1)).coerceIn(0f, 1f)
                            Box(
                                Modifier
                                    .fillMaxWidth(frac)
                                    .height(8.r)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (done) TGreen else Color(0xFF0284C7)),
                            )
                        }
                        RText("${bnNum(prog)}/${bnNum(ch.target)}", 13, FontWeight.Bold, C.StatLabel)
                    }
                    Spacer(Modifier.height(6.r))
                    RText(
                        "পুরস্কার: 🪙${bnNum(ch.coins)} · 💎${bnNum(ch.gems)}" + if (ch.shard > 0) " · 🧩+${bnNum(ch.shard)} মিথিক" else "",
                        13,
                        FontWeight.SemiBold,
                        Color(0xFFB45309),
                    )
                }
                SmallButton(
                    if (claimed) "✔" else if (done) "নিন" else "চলছে",
                    if (done && !claimed) TGreen else C.StatLabel,
                    done && !claimed,
                ) {
                    events.claim(ch, profile)?.let { msg ->
                        Toast.makeText(context, "🎉 $msg", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    // Weekly Grand Bonus
    val allDone = events.allCompleted()
    val grandClaimed = events.grandClaimed
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.r))
            .background(if (allDone && !grandClaimed) Color(0xFFFFFBEB) else Color.White)
            .border(1.5.r, if (allDone && !grandClaimed) Color(0xFFF59E0B) else C.TodayBorder, RoundedCornerShape(20.r))
            .padding(16.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            RText("🎁 সাপ্তাহিক গ্র্যান্ড বোনাস", 19, FontWeight.Bold, C.Ink)
            RText("৫টি ইভেন্ট শেষ করলে: 🪙 ৫০০ কয়েন + 💎 ১৫ জেম!", 14, FontWeight.Medium, Color(0xFFB45309), maxLines = 2)
        }
        SmallButton(
            if (grandClaimed) "✔ নেওয়া হয়েছে" else if (allDone) "✨ ক্লেইম" else "${bnNum(active.count { events.isDone(it) })}/৫",
            if (allDone && !grandClaimed) Color(0xFFD97706) else C.StatLabel,
            allDone && !grandClaimed,
        ) {
            if (events.claimGrandBonus(profile)) {
                Toast.makeText(context, "🏆 গ্র্যান্ড বোনাস: +৫০০ 🪙 ও +১৫ 💎!", Toast.LENGTH_LONG).show()
            }
        }
    }
}
