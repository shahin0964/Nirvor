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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.nirvor.app.games.Frame
import com.nirvor.app.games.Hub
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Prize
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.TGreen

/** Something to confirm before paying. */
private class Ask(val title: String, val price: Int, val gems: Boolean, val buy: () -> Boolean)

/** Premium part of one game's store: VIP, packs, avatar frames and gems → coins, for this game only. */
@Composable
internal fun PremiumStore(profile: GameProfile) {
    val context = LocalContext.current
    val hub = profile.hub
    var ask by remember { mutableStateOf<Ask?>(null) }
    var got by remember { mutableStateOf<Prize?>(null) }

    // VIP
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.r)).background(Brush.linearGradient(listOf(Color(0xFF2A1466), Color(0xFFB8860B)))).shine(0.3f).glowBorder(GoldGlow, 26.r)) {
    Column(Modifier.fillMaxWidth().padding(20.r)) {
        RText("👑 VIP মেম্বারশিপ", 25, FontWeight.Bold, Color.White, Modifier.bob(3f))
        Spacer(Modifier.height(6.r))
        RText("• প্রতি ম্যাচে ৫০% বেশি কয়েন\n• দৈনিক পুরস্কার দ্বিগুণ\n• অ্যাভাটারে মুকুট 👑", 16, FontWeight.Medium, Color.White.copy(alpha = 0.92f), maxLines = 4, lineHeight = 25)
        if (hub.vip) {
            Spacer(Modifier.height(8.r))
            GlassPill("চালু · বাকি ${bnNum(hub.vipDaysLeft())} দিন")
        }
        Spacer(Modifier.height(12.r))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            Hub.VIP.forEach { (days, price) ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.r)).background(Color.White.copy(alpha = 0.16f))
                        .clickable { ask = Ask("VIP ${bnNum(days)} দিন", price, true) { hub.pay(price, true).also { if (it) hub.addVip(days) } } }
                        .padding(vertical = 12.r),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RText("${bnNum(days)} দিন", 18, FontWeight.Bold, Color.White)
                    RText("💎 ${bnNum(price)}", 16, FontWeight.SemiBold, Color(0xFFFFE27A))
                }
            }
        }
    }
    Sparkles(Modifier.matchParentSize())
    }

    // packs
    RText("🎒 প্যাক", 22, FontWeight.Bold, C.Ink, Modifier.padding(top = 4.r))
    Hub.BUNDLES.forEach { (name, price, prize) ->
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.r)).background(Brush.linearGradient(listOf(Color(0xFFFFF7E0), Color(0xFFEDE4FF)))).shine(0.5f).glowBorder(Rainbow, 22.r).padding(20.r)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RText(name, 20, FontWeight.Bold, C.Ink, Modifier.bob(3f))
                    RText(prize.label, 16, FontWeight.Medium, C.StatLabelBn, maxLines = 2)
                }
                SmallButton("💎 ${bnNum(price)}", GemInk) {
                    ask = Ask(name, price, true) { hub.pay(price, true).also { if (it) { hub.apply(prize); got = prize } } }
                }
            }
        }
    }

    // frames
    RText("🖼️ অ্যাভাটার ফ্রেম", 22, FontWeight.Bold, C.Ink, Modifier.padding(top = 4.r))
    Hub.FRAMES.drop(1).chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.r)) {
            row.forEach { f ->
                val owned = hub.ownsFrame(f.id)
                val worn = hub.frame == f.id
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.r)).background(Color.White)
                        .border(if (worn) 2.5.r else 1.r, if (worn) TGreen else C.TodayBorder, RoundedCornerShape(20.r))
                        .then(if (f.gems) Modifier.shine(0.35f).glowBorder(f.colors.map { Color(it) }, 20.r) else Modifier)
                        .clickable(enabled = !worn) {
                            if (owned) hub.wear(f.id) else ask = Ask("${f.name} ফ্রেম", f.price, f.gems) { hub.buyFrame(f) }
                        }
                        .padding(12.r),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FrameChip(f, false, Modifier.spin(f.gems)) {}
                    Spacer(Modifier.height(6.r))
                    RText(f.name, 15, FontWeight.SemiBold, C.Ink, align = TextAlign.Center)
                    RText(
                        if (worn) "✔ চলছে" else if (owned) "পরুন" else (if (f.gems) "💎 " else "🪙 ") + bnNum(f.price),
                        14, FontWeight.SemiBold, if (worn) TGreen else if (f.gems) GemInk else CoinInk,
                    )
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }

    // gems → coins
    RText("💱 জেম → কয়েন", 22, FontWeight.Bold, C.Ink, Modifier.padding(top = 4.r))
    GameCard {
        listOf(10 to 300, 30 to 1000, 100 to 3800).forEach { (g, c) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.r), verticalAlignment = Alignment.CenterVertically) {
                RText("🪙 ${bnNum(c)} কয়েন", 19, FontWeight.SemiBold, C.Ink, Modifier.weight(1f))
                SmallButton("💎 ${bnNum(g)}", GemInk) { ask = Ask("${bnNum(c)} কয়েন", g, true) { hub.pay(g, true).also { if (it) hub.give(c, 0) } } }
            }
        }
    }
    RText("এই স্টোরের কয়েন-জেম আর কেনা জিনিস শুধু ${profile.game.title}-এর। জেম পাবেন লেভেল বাড়লে, দিনের প্রথম জয়ে, কঠিন বট বা অনলাইনে জিতলে, দৈনিক পুরস্কার, স্পিন, বক্স আর ইভেন্টে।", 15, FontWeight.Normal, C.Hint, maxLines = 4)

    ask?.let { a ->
        AlertDialog(
            onDismissRequest = { ask = null },
            containerColor = Color.White,
            title = { RText("${a.title} কিনবেন?", 23, FontWeight.Bold, C.Ink, maxLines = 2) },
            text = { RText("দাম ${if (a.gems) "💎" else "🪙"} ${bnNum(a.price)}", 19, FontWeight.Medium, C.StatLabel) },
            confirmButton = {
                TextButton(onClick = {
                    ask = null
                    val ok = a.buy()
                    Toast.makeText(context, if (ok) "✅ কেনা হয়েছে" else if (a.gems) "জেম কম আছে" else "কয়েন কম আছে", Toast.LENGTH_SHORT).show()
                }) { RText("কিনুন", 19, FontWeight.SemiBold, TGreen) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { RText("না", 19, FontWeight.Medium, C.Hint) } },
        )
    }
    got?.let { PrizeDialog(listOf(it)) { got = null } }
}

/** A round sample of a frame. */
@Composable
internal fun FrameChip(f: Frame, selected: Boolean, inner: Modifier = Modifier, onClick: () -> Unit) {
    val c = f.colors.map { Color(it) }
    Box(
        inner.size(60.r).clip(CircleShape)
            .background(if (selected) TGreen.copy(alpha = 0.25f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(4.r)
            .clip(CircleShape)
            .background(Brush.sweepGradient(if (c.size > 1) c + c.first() else listOf(c[0], c[0])))
            .padding(7.r)
            .clip(CircleShape)
            .background(Color.White),
    )
}
