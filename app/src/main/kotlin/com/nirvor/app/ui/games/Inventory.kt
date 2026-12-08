package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.games.BuyResult
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.ItemStats
import com.nirvor.app.games.Slot
import com.nirvor.app.games.StatKind
import com.nirvor.app.games.StoreItem
import com.nirvor.app.games.Stores
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C

/**
 * Per-game inventory:
 * 1) Auto-preview of the currently equipped item in the active slot.
 * 2) Compact 3-column grid of owned items — tapping any box equips it immediately.
 * 3) Inline Aim / Force / Time coin-upgrade panel right below for Strikers & Pens.
 */
@Composable
internal fun GameInventory(profile: GameProfile) {
    val context = LocalContext.current
    val game = profile.game
    val d = profile.data
    val ownedItems = remember(game, d.owned) {
        Stores.of(game).filter { it.keepable && it.slot != Slot.Avatar && profile.owns(it) }
    }
    val slots = remember(game, ownedItems) {
        Slot.entries.filter { s -> ownedItems.any { it.slot == s } }
    }
    var cat by rememberSaveable(game) { mutableStateOf(slots.firstOrNull()?.name.orEmpty()) }
    if (slots.none { it.name == cat } && slots.isNotEmpty()) cat = slots.first().name

    val catItems = ownedItems.filter { it.slot.name == cat }
    val activeSlot = slots.firstOrNull { it.name == cat }
    val equippedItem = activeSlot?.let { profile.equipped(it) } ?: catItems.firstOrNull()

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.r)).background(gameBrush(game)).padding(horizontal = 16.r, vertical = 12.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText("🎒 ${game.title}-এর ইনভেন্টরি", 18, FontWeight.Bold, Color.White, Modifier.weight(1f))
        GlassPill("🪙 ${bnNum(d.coins)}")
        Spacer(Modifier.width(6.r))
        GlassPill("💎 ${bnNum(d.gems)}")
    }

    if (slots.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.r)) {
            slots.forEach { s ->
                val on = s.name == cat
                RText(
                    s.titleIn(game),
                    15,
                    FontWeight.SemiBold,
                    if (on) Color.White else C.StatLabel,
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (on) Color(game.colorB) else Color.White)
                        .border(1.r, if (on) Color.Transparent else C.TodayBorder, RoundedCornerShape(50))
                        .clickable { cat = s.name }
                        .padding(horizontal = 15.r, vertical = 8.r),
                )
            }
        }
    }

    // 1. Top Auto-Preview of Currently Selected/Equipped Item
    equippedItem?.let { item ->
        val ra = Color(item.rarity.a)
        val rb = Color(item.rarity.b)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.r))
                .background(Brush.horizontalGradient(listOf(ra, rb)))
                .padding(14.r),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(110.r)
                    .clip(RoundedCornerShape(18.r))
                    .background(Color.Black.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                SkinPreview(item, game, Modifier.size(110.r))
            }
            Spacer(Modifier.width(14.r))
            Column(Modifier.weight(1f)) {
                RText("✔ নির্বাচিত", 12, FontWeight.Bold, Color(0xFFBBF7D0))
                RText(item.name, 22, FontWeight.Bold, Color.White)
                RText(item.rarity.bn + if (item.boxOnly) " · 📦 মিথিক" else "", 14, FontWeight.SemiBold, Color.White.copy(alpha = 0.9f))
                if (item.hasStats) {
                    val st = profile.statsOf(item)
                    Spacer(Modifier.height(6.r))
                    RText("🎯${bnNum(st.aim)}  💪${bnNum(st.force)}  ⏱️${bnNum(st.time)}", 15, FontWeight.Bold, Color(0xFFFDE047))
                }
            }
        }
    }

    // 2. 3-Column Compact Box Grid (Tap = Auto-Select/Equip)
    catItems.chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.r)) {
            row.forEach { item ->
                val isSelected = equippedItem?.id == item.id
                val ra = Color(item.rarity.a)
                val rb = Color(item.rarity.b)
                Box(Modifier.weight(1f)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.r))
                            .background(Color.White)
                            .border(if (isSelected) 2.5.r else 1.r, if (isSelected) Color(0xFF22C55E) else C.TodayBorder, RoundedCornerShape(18.r))
                            .clickable {
                                profile.equip(item)
                            }
                            .padding(8.r),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(62.r)
                                .clip(RoundedCornerShape(14.r))
                                .background(Brush.verticalGradient(listOf(ra, rb))),
                            contentAlignment = Alignment.Center,
                        ) {
                            SkinPreview(item, game, Modifier.size(62.r))
                        }
                        Spacer(Modifier.height(6.r))
                        RText(item.name, 13, FontWeight.Bold, C.Ink, maxLines = 1, align = TextAlign.Center)
                        RText(item.rarity.bn, 11, FontWeight.Medium, rb, maxLines = 1)
                    }
                    if (isSelected) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.r)
                                .size(22.r)
                                .clip(CircleShape)
                                .background(Color(0xFF22C55E)),
                            contentAlignment = Alignment.Center,
                        ) { RText("✓", 13, FontWeight.Bold, Color.White) }
                    }
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }

    // 3. Inline Upgrade Panel right below for selected Striker / Pen
    equippedItem?.takeIf { it.hasStats }?.let { item ->
        val stats = profile.statsOf(item)
        GameCard {
            RText("⬆️ ${item.name} আপগ্রেড করুন", 19, FontWeight.Bold, C.Ink)
            Spacer(Modifier.height(8.r))
            StatKind.entries.forEach { kind ->
                val v = stats.value(kind)
                val maxed = v >= ItemStats.MAX_STAT
                val cost = ItemStats.upgradeCost(v)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.r),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RText("${kind.emoji} ${kind.title}", 14, FontWeight.SemiBold, C.Ink, Modifier.width(120.r))
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.r)) {
                        for (i in 1..ItemStats.MAX_STAT) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(8.r)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (i <= v) Color(game.colorA) else Color(0xFFE5E7EB)),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.r))
                    RText("${bnNum(v)}/${bnNum(ItemStats.MAX_STAT)}", 13, FontWeight.Bold, C.StatLabel, Modifier.width(38.r), align = TextAlign.End)
                    Spacer(Modifier.width(8.r))
                    RText(
                        if (maxed) "MAX" else "🪙 ${bnNum(cost)}",
                        13,
                        FontWeight.Bold,
                        if (maxed) Color(0xFF166534) else Color.White,
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (maxed) Color(0xFFBBF7D0) else Color(0xFFF59E0B))
                            .clickable(enabled = !maxed) {
                                val msg = when (profile.upgradeStat(item, kind)) {
                                    BuyResult.Ok -> "⬆️ ${kind.title} আপগ্রেড হয়েছে!"
                                    BuyResult.NoMoney -> "🪙 কয়েন কম আছে"
                                    BuyResult.Owned -> "✅ সর্বোচ্চ লেভেল হয়ে গেছে"
                                    else -> "আপগ্রেড করা যায়নি"
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 10.r, vertical = 5.r),
                    )
                }
            }
        }
    }
}
