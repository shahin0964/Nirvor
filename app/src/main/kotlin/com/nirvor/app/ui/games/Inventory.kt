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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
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
 * Per-game inventory: shows only items owned in [profile.game], lets the player equip them,
 * upgrade Aim / Force / Time stats with coins, and claim Mythic items once shards are full.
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
    var preview by remember { mutableStateOf<StoreItem?>(null) }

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
                    16,
                    FontWeight.SemiBold,
                    if (on) Color.White else C.StatLabel,
                    Modifier.clip(RoundedCornerShape(50))
                        .background(if (on) Color(game.colorB) else Color.White)
                        .border(1.r, if (on) Color.Transparent else C.TodayBorder, RoundedCornerShape(50))
                        .clickable { cat = s.name }
                        .padding(horizontal = 16.r, vertical = 9.r),
                )
            }
        }
    }

    ownedItems.filter { it.slot.name == cat }.forEach { item ->
        InventoryCard(
            item = item,
            profile = profile,
            onPreview = { preview = item },
            onEquip = {
                profile.equip(item)
                Toast.makeText(context, "✅ ${item.name} চালু হয়েছে", Toast.LENGTH_SHORT).show()
            },
        ) { stat ->
            val msg = when (profile.upgradeStat(item, stat)) {
                BuyResult.Ok -> "⬆️ ${stat.title} আপগ্রেড হয়েছে!"
                BuyResult.NoMoney -> "🪙 কয়েন কম আছে"
                BuyResult.Owned -> "✅ সর্বোচ্চ লেভেল হয়ে গেছে"
                else -> "আপগ্রেড করা যায়নি"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    preview?.let { item ->
        AlertDialog(
            onDismissRequest = { preview = null },
            containerColor = Color(0xFF1B1430),
            title = {
                Column {
                    RText(item.name, 25, FontWeight.Bold, Color.White)
                    RText(item.rarity.bn, 14, FontWeight.SemiBold, Color(item.rarity.a))
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(250.r)
                            .clip(RoundedCornerShape(22.r))
                            .background(Brush.verticalGradient(listOf(Color(item.rarity.a).copy(alpha = 0.55f), Color(item.rarity.b)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkinPreview(item, game, Modifier.fillMaxWidth().height(250.r))
                    }
                    if (item.hasStats) {
                        val st = profile.statsOf(item)
                        Spacer(Modifier.height(10.r))
                        RText(
                            "🎯 Aim ${bnNum(st.aim)} · 💪 Force ${bnNum(st.force)} · ⏱️ Time ${bnNum(st.time)}",
                            15,
                            FontWeight.SemiBold,
                            Color(0xFFFDE047),
                            align = TextAlign.Center,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { preview = null }) {
                    RText("বন্ধ", 18, FontWeight.Bold, Color.White)
                }
            },
        )
    }
}

@Composable
private fun InventoryCard(
    item: StoreItem,
    profile: GameProfile,
    onPreview: () -> Unit,
    onEquip: () -> Unit,
    onUpgrade: (StatKind) -> Unit,
) {
    val equipped = profile.equipped(item.slot)?.id == item.id
    val ra = Color(item.rarity.a)
    val rb = Color(item.rarity.b)
    val cardShape = if (item.hasStats) RoundedCornerShape(34.r) else RoundedCornerShape(50)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color.White)
            .border(if (equipped) 2.5.r else 1.r, if (equipped) Color(0xFF22C55E) else C.TodayBorder, cardShape)
            .padding(horizontal = 14.r, vertical = 12.r),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (item.hasStats) Modifier.clip(RoundedCornerShape(50)).background(C.CalBg).padding(horizontal = 8.r, vertical = 6.r)
                    else Modifier
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(66.r)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(ra, rb)))
                    .clickable(onClick = onPreview),
                contentAlignment = Alignment.Center,
            ) {
                SkinPreview(item, profile.game, Modifier.size(66.r))
            }
            Spacer(Modifier.width(12.r))
            Column(Modifier.weight(1f).clickable(onClick = onPreview)) {
                RText(item.name, 19, FontWeight.Bold, C.Ink)
                RText(item.rarity.bn + " · 👁️ প্রিভিউ", 13, FontWeight.SemiBold, rb)
            }
            RText(
                if (equipped) "✔ চলছে" else "ব্যবহার",
                15,
                FontWeight.Bold,
                if (equipped) Color(0xFF166534) else Color.White,
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (equipped) Color(0xFFBBF7D0) else Color(profile.game.colorB))
                    .clickable(enabled = !equipped, onClick = onEquip)
                    .padding(horizontal = 16.r, vertical = 8.r),
            )
        }
        if (item.hasStats) {
            val stats = profile.statsOf(item)
            Spacer(Modifier.height(12.r))
            StatKind.entries.forEach { kind ->
                val v = stats.value(kind)
                val maxed = v >= ItemStats.MAX_STAT
                val cost = ItemStats.upgradeCost(v)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.r),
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
                                    .background(if (i <= v) Color(profile.game.colorA) else Color(0xFFE5E7EB)),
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
                            .clickable(enabled = !maxed) { onUpgrade(kind) }
                            .padding(horizontal = 10.r, vertical = 5.r),
                    )
                }
            }
        }
    }
}
