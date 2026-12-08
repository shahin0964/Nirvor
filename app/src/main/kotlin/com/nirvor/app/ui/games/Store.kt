package com.nirvor.app.ui.games

import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import com.nirvor.app.games.BuyResult
import com.nirvor.app.games.GameId
import com.nirvor.app.games.GameProfile
import com.nirvor.app.games.Prize
import com.nirvor.app.games.Rarity
import com.nirvor.app.games.Slot
import com.nirvor.app.games.StoreItem
import com.nirvor.app.games.Stores
import com.nirvor.app.islamic.bnNum
import com.nirvor.app.ui.RText
import com.nirvor.app.ui.r
import com.nirvor.app.ui.theme.C
import com.nirvor.app.ui.tools.TGreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun price(item: StoreItem) = (if (item.gems) "💎 " else "🪙 ") + bnNum(com.nirvor.app.games.net.AdminConfig.effectivePrice(item))

/**
 * One game's store, like the equipment screen of a carrom game: a row of categories that belong to
 * this game only (strikers, pucks, trails, pocket effects… for ক্যারাম), cards coloured by rarity,
 * every card with a moving demo, and a bigger demo before buying.
 */
@Composable
internal fun GameStore(profile: GameProfile) {
    val context = LocalContext.current
    val game = profile.game
    val items = remember(game, com.nirvor.app.games.net.AdminConfig.customStoreItems) {
        if (game == GameId.Carrom) Stores.of(game) + com.nirvor.app.games.net.AdminConfig.customStoreItems.map { it.toStoreItem() }
        else Stores.of(game)
    }
    val slots = remember(game) { Slot.entries.filter { s -> items.any { it.slot == s } } }
    val scope = rememberCoroutineScope()
    var cat by rememberSaveable(game) { mutableStateOf(slots.first().name) }
    var demo by remember { mutableStateOf<StoreItem?>(null) }
    var boxPrizes by remember { mutableStateOf<List<Prize>?>(null) }
    val d = profile.data

    fun act(item: StoreItem) {
        if (item.keepable && profile.owns(item)) {
            profile.equip(item)
            Toast.makeText(context, "✅ ${item.name} চালু হয়েছে", Toast.LENGTH_SHORT).show()
            return
        }
        if (item.boxOnly) {
            if (profile.claimShard(item)) {
                Toast.makeText(context, "🎉 ${item.name} ইনভেন্টরিতে যোগ হয়েছে!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "📦 এটি শুধু লাকি বক্সের পয়েন্ট (${bnNum(profile.shardCount(item.id))}/${bnNum(item.shardsNeed)}) দিয়ে পাওয়া যাবে", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val msg = when (profile.buy(item)) {
            BuyResult.Ok -> "✅ ${item.name} কেনা হয়েছে"
            BuyResult.NoMoney -> if (item.gems) "জেম কম আছে" else "কয়েন কম আছে"
            BuyResult.LowLevel -> "লেভেল ${bnNum(item.level)} লাগবে"
            BuyResult.Owned -> "আগেই কেনা আছে"
            BuyResult.BoxOnly -> "📦 এটি শুধু লাকি বক্স থেকে পাওয়া যাবে"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.r)).background(gameBrush(game)).padding(horizontal = 16.r, vertical = 12.r),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RText("${game.emoji} ${game.title}-এর স্টোর", 18, FontWeight.Bold, Color.White, Modifier.weight(1f))
        GlassPill("🪙 ${bnNum(d.coins)}")
        Spacer(Modifier.width(6.r))
        GlassPill("💎 ${bnNum(d.gems)}")
    }

    GameCard {
        var redeemText by remember { mutableStateOf("") }
        var redeeming by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.r)) {
            OutlinedTextField(
                redeemText,
                { redeemText = it.uppercase().take(16) },
                Modifier.weight(1f),
                singleLine = true,
                placeholder = { RText("🎟️ রিডিম কোড লিখুন", 13, FontWeight.Normal, C.Hint) },
            )
            SmallButton(if (redeeming) "…" else "নিন", TGreen, !redeeming && redeemText.trim().length >= 3) {
                scope.launch {
                    redeeming = true
                    val res = runCatching { com.nirvor.app.games.net.AdminConfig.redeemCode(context, profile, redeemText) }.getOrElse { "⚠️ সমস্যা হয়েছে" }
                    Toast.makeText(context, res, Toast.LENGTH_LONG).show()
                    if (res.startsWith("🎉")) redeemText = ""
                    redeeming = false
                }
            }
        }
    }

    // categories of this game only (plus Lucky Boxes & Mythic Shards)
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
        val boxOn = cat == "BOXES"
        RText(
            "📦 লাকি বক্স",
            16,
            FontWeight.SemiBold,
            if (boxOn) Color.White else C.StatLabel,
            Modifier.clip(RoundedCornerShape(50))
                .background(if (boxOn) Color(game.colorB) else Color.White)
                .border(1.r, if (boxOn) Color.Transparent else C.TodayBorder, RoundedCornerShape(50))
                .clickable { cat = "BOXES" }
                .padding(horizontal = 16.r, vertical = 9.r),
        )
    }

    if (cat == "BOXES") {
        LuckyBoxes(profile) { boxPrizes = it }
        MythicBoxProgress(profile)
    } else {
        if (com.nirvor.app.games.net.AdminConfig.storeDiscountPct > 0) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.r)).background(Color(0xFFFEF3C7)).padding(horizontal = 12.r, vertical = 8.r),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RText("⚡ স্টোর অফার: সব আইটেমে ${bnNum(com.nirvor.app.games.net.AdminConfig.storeDiscountPct)}% ছাড় চলছে!", 14, FontWeight.Bold, Color(0xFF92400E))
            }
        }
        items.filter { it.slot.name == cat && it.id !in com.nirvor.app.games.net.AdminConfig.disabledStoreItems }.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.r)) {
                row.forEach { item -> SkinCard(item, profile, Modifier.weight(1f)) { demo = item } }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        RText("কার্ডে চাপ দিলে বড় করে ডেমো দেখাবে। এখানকার সব জিনিস শুধু ${game.title}-এর।", 14, FontWeight.Normal, C.Hint, maxLines = 2)
    }
    boxPrizes?.let { PrizeDialog(it) { boxPrizes = null } }

    demo?.let { item ->
        val owned = item.keepable && profile.owns(item)
        val used = owned && profile.equipped(item.slot)?.id == item.id
        val locked = !owned && !item.boxOnly && d.level < item.level
        val shards = profile.shardCount(item.id)
        val canClaim = item.boxOnly && !owned && shards >= item.shardsNeed
        AlertDialog(
            onDismissRequest = { demo = null },
            containerColor = Color(0xFF1B1430),
            title = {
                Column {
                    RText(item.name, 25, FontWeight.Bold, Color.White)
                    RarityTag(item.rarity)
                }
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().height(250.r).clip(RoundedCornerShape(22.r))
                            .background(Brush.verticalGradient(listOf(Color(item.rarity.a).copy(alpha = 0.55f), Color(item.rarity.b))))
                            .then(if (item.rarity >= Rarity.Epic) Modifier.shine(0.3f) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkinPreview(item, game, Modifier.fillMaxWidth().height(250.r))
                        if (item.rarity >= Rarity.Mythic) Sparkles(Modifier.matchParentSize())
                    }
                    Spacer(Modifier.height(12.r))
                    RText(describe(item, game), 16, FontWeight.Normal, Color.White.copy(alpha = 0.85f), maxLines = 3, align = TextAlign.Center)
                    if (item.hasStats) {
                        Spacer(Modifier.height(8.r))
                        if (owned) {
                            val st = profile.statsOf(item)
                            RText("🎯 Aim ${bnNum(st.aim)} · 💪 Force ${bnNum(st.force)} · ⏱️ Time ${bnNum(st.time)}", 15, FontWeight.SemiBold, Color(0xFFFDE047), align = TextAlign.Center)
                        } else {
                            RText("🎯 Aim · 💪 Force · ⏱️ Time (র‍্যান্ডম বেস, ইনভেন্টরিতে কয়েন দিয়ে আপগ্রেড)", 14, FontWeight.Medium, Color(0xFFFDE047), maxLines = 2, align = TextAlign.Center)
                        }
                    }
                    if (item.boxOnly && !owned) {
                        Spacer(Modifier.height(6.r))
                        RText("📦 শুধু লাকি বক্স · 🧩 ${bnNum(shards)} / ${bnNum(item.shardsNeed)} পয়েন্ট", 15, FontWeight.Bold, Color(0xFFFDA4AF), align = TextAlign.Center)
                    }
                }
            },
            confirmButton = {
                val enabled = !used && !locked && (!item.boxOnly || owned || canClaim)
                TextButton(enabled = enabled, onClick = {
                    demo = null
                    act(item)
                }) {
                    RText(
                        when {
                            used -> "✔ চলছে"
                            owned -> "ব্যবহার করুন"
                            canClaim -> "✨ ক্লেইম করুন"
                            item.boxOnly -> "📦 লাকি বক্সে পাবেন"
                            locked -> "🔒 লেভেল ${bnNum(item.level)}"
                            else -> "কিনুন · ${price(item)}"
                        },
                        19, FontWeight.Bold, if (!enabled) Color.White.copy(alpha = 0.5f) else Color(0xFF4ADE80),
                    )
                }
            },
            dismissButton = { TextButton(onClick = { demo = null }) { RText("বন্ধ", 18, FontWeight.Medium, Color.White.copy(alpha = 0.7f)) } },
        )
    }
}

@Composable
private fun RarityTag(r: Rarity) {
    RText(
        r.bn,
        13,
        FontWeight.Bold,
        Color.White,
        Modifier.padding(top = 4.r).clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(Color(r.a), Color(r.b))))
            .padding(horizontal = 10.r, vertical = 3.r),
    )
}

private fun describe(item: StoreItem, game: GameId): String = when (item.slot) {
    Slot.Striker -> "ম্যাচে আপনার স্ট্রাইকার এই ডিজাইনে ঘুরবে।"
    Slot.Piece -> if (game == GameId.Carrom) "বোর্ডের সব গুটি এই ডিজাইনে।" else if (game == GameId.DagTana) "দুজনের দাগ আর দখল করা ঘর এই রঙে।" else "দুজনের গুটি এই ডিজাইনে।"
    Slot.Trail -> if (item.style == "none") "কোনো ট্রেইল ছাড়া।" else "চলার পেছনে এই ট্রেইল থাকবে।"
    Slot.Pocket -> if (item.style == "none") "পকেটে কোনো ইফেক্ট ছাড়া।" else "গুটি পকেটে পড়লে এই ইফেক্ট।"
    Slot.Fx -> if (item.style == "none") "কোনো ইফেক্ট ছাড়া।" else when (game) {
        GameId.SholoGuti -> "গুটি খেলে এই ইফেক্ট।"
        GameId.BaghBondi -> "বাঘ ছাগল খেলে এই ইফেক্ট।"
        GameId.KolomFight -> "কলম টেবিল থেকে পড়লে এই ইফেক্ট।"
        else -> "ঘর দখল করলে এই ইফেক্ট।"
    }
    Slot.Line -> "আপনার টানা দাগ এভাবে দেখাবে।"
    Slot.Board -> "খেলার বোর্ড/টেবিল।"
    Slot.TableBg -> "বোর্ডের চারপাশের ব্যাকগ্রাউন্ড।"
    Slot.Aim -> "নিশানা ধরার গাইড লাইন।"
    Slot.Pen -> "আপনার কলম।"
    Slot.Avatar -> "অ্যাভাটার একবার কিনলে সব খেলায় পরা যায়।"
    Slot.Power, Slot.Exchange -> item.note.ifEmpty { "এই খেলার কয়েন পাবেন।" }
}

@Composable
private fun SkinCard(item: StoreItem, profile: GameProfile, modifier: Modifier, onTap: () -> Unit) {
    val d = profile.data
    val owned = item.keepable && profile.owns(item)
    val used = owned && profile.equipped(item.slot)?.id == item.id
    val locked = !owned && !item.boxOnly && d.level < item.level
    val shards = profile.shardCount(item.id)
    val canClaim = item.boxOnly && !owned && shards >= item.shardsNeed
    val ra = Color(item.rarity.a)
    val rb = Color(item.rarity.b)
    Column(
        modifier
            .clip(RoundedCornerShape(20.r))
            .background(Brush.verticalGradient(listOf(ra, rb, darker(rb, 0.35f))))
            .then(if (item.rarity >= Rarity.Epic) Modifier.shine(0.28f, 3000) else Modifier)
            .then(if (item.rarity >= Rarity.Mythic) Modifier.glowBorder(if (item.rarity == Rarity.Legendary) GoldGlow else Rainbow, 20.r) else Modifier)
            .border(if (used) 3.r else 0.r, if (used) Color(0xFF4ADE80) else Color.Transparent, RoundedCornerShape(20.r))
            .clickable(onClick = onTap)
            .padding(10.r),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RText(item.name, 17, FontWeight.Bold, Color.White, align = TextAlign.Center)
        RText(if (item.boxOnly) "${item.rarity.bn} · 📦 বক্স" else item.rarity.bn, 12, FontWeight.SemiBold, Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(6.r))
        Box(
            Modifier.fillMaxWidth().height(120.r).clip(RoundedCornerShape(14.r)).background(Color.Black.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            SkinPreview(item, profile.game, Modifier.fillMaxWidth().height(120.r))
            if (locked) RText("🔒", 34, FontWeight.Normal, Color.White)
        }
        if (item.slot == Slot.Power) RText("আছে ${bnNum(d.counter(item.counter))}", 13, FontWeight.Medium, Color.White.copy(alpha = 0.85f), Modifier.padding(top = 4.r))
        if (item.hasStats && owned) {
            val st = profile.statsOf(item)
            RText("🎯${bnNum(st.aim)} 💪${bnNum(st.force)} ⏱️${bnNum(st.time)}", 12, FontWeight.SemiBold, Color(0xFFFDE047), Modifier.padding(top = 4.r))
        }
        Spacer(Modifier.height(8.r))
        RText(
            when {
                used -> "✔ চলছে"
                owned -> "ব্যবহার করুন"
                canClaim -> "✨ ক্লেইম (${bnNum(shards)}/${bnNum(item.shardsNeed)})"
                item.boxOnly -> "🧩 ${bnNum(shards)} / ${bnNum(item.shardsNeed)}"
                locked -> "লেভেল ${bnNum(item.level)}"
                else -> price(item)
            },
            15,
            FontWeight.Bold,
            if (used) Color(0xFF166534) else if (canClaim) Color(0xFF991B1B) else if (item.gems && !owned) Color(0xFF4C1D95) else C.Ink,
            Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                .background(if (used) Color(0xFFBBF7D0) else if (canClaim) Color(0xFFFDE047) else Color.White.copy(alpha = 0.92f))
                .padding(vertical = 7.r),
            align = TextAlign.Center,
        )
    }
}

/** The moving demo of a store thing. */
@Composable
internal fun SkinPreview(item: StoreItem, game: GameId, modifier: Modifier) {
    val customUrl = if (item.style == "custom") com.nirvor.app.games.net.AdminConfig.customItemById(item.id)?.imageUrl.orEmpty() else ""
    if (customUrl.isNotEmpty()) {
        AdminImagePreview(customUrl, modifier.bob(4f), androidx.compose.ui.layout.ContentScale.Fit)
        return
    }
    val time by rememberInfiniteTransition(label = "demo").animateFloat(
        0f, 600f, infiniteRepeatable(tween(600_000, easing = LinearEasing)), label = "demo",
    )
    val measurer = rememberTextMeasurer()
    val c = item.colors.map { Color(it) }
    Canvas(modifier) { demo(item, game, c, time, measurer) }
}

private fun DrawScope.emoji(m: TextMeasurer, text: String, at: Offset, sizePx: Float) {
    val t = m.measure(text, TextStyle(fontSize = sizePx.toSp()))
    drawText(t, topLeft = at - Offset(t.size.width / 2f, t.size.height / 2f))
}

/** A round thing standing on the table, seen a little from above. */
private fun DrawScope.standing(at: Offset, r: Float, color: Color, h: Float = r * 0.22f): Offset = pieceSide(at, r, color, h)

private fun DrawScope.demo(item: StoreItem, game: GameId, c: List<Color>, time: Float, m: TextMeasurer) {
    val w = size.width
    val h = size.height
    val mid = Offset(w / 2, h / 2)
    val r = min(w, h) * 0.2f
    val loop = (time % 2.4f) / 2.4f
    val bob = Offset(0f, sin(time * 3).toFloat() * r * 0.06f)
    when (item.slot) {
        Slot.Striker -> {
            val at = standing(mid + bob, r * 1.2f, c.getOrElse(0) { Color.White })
            strikerFace(item.style, at, r * 1.2f, c, time * 40)
        }
        Slot.Piece -> when (game) {
            GameId.Carrom -> for (i in 0..1) {
                val at = mid + Offset((i - 0.5f) * r * 2.4f, 0f) + if (i == 0) bob else -bob
                val top = standing(at, r * 0.9f, c.getOrElse(i) { Color.White })
                puckFace(item.style, top, r * 0.9f, c.getOrElse(i) { Color.White })
            }
            GameId.BaghBondi -> {
                val e = item.emoji
                val cut = if (e.isEmpty()) 0 else e.offsetByCodePoints(0, 1)
                emoji(m, e.substring(0, cut), mid + Offset(-r * 1.3f, 0f) + bob, r * 1.4f)
                emoji(m, e.substring(cut), mid + Offset(r * 1.3f, 0f) - bob, r * 1.2f)
            }
            GameId.DagTana -> for (i in 0..1) {
                val y = mid.y + (i - 0.5f) * r * 1.6f
                val a = Offset(w * 0.18f, y)
                val b = Offset(w * 0.82f, y)
                val p = ((loop * 1.4f) - i * 0.2f).coerceIn(0f, 1f)
                styledLine("pen", a, a + (b - a) * p, c.getOrElse(i) { Color.Blue }, r * 0.28f, time)
                drawCircle(Color.White, r * 0.13f, a)
                drawCircle(Color.White, r * 0.13f, b)
            }
            else -> for (i in 0..1) {
                val at = mid + Offset((i - 0.5f) * r * 2.4f, 0f) + if (i == 0) bob else -bob
                val top = standing(at, r * 0.9f, c.getOrElse(i) { Color.White }, r * 0.3f)
                gutiFace(item.style, top, r * 0.9f, c.getOrElse(i) { Color.White })
            }
        }
        Slot.Pen -> rotate(sin(time * 1.5f) * 18f, mid) {
            val a = mid - Offset(r * 2f, 0f)
            val b = mid + Offset(r * 2f, 0f)
            drawLine(Color.Black.copy(alpha = 0.25f), a + Offset(0f, r * 0.3f), b + Offset(0f, r * 0.3f), r * 0.5f, StrokeCap.Round)
            drawLine(c.getOrElse(0) { Color.Blue }, a, b, r * 0.5f, StrokeCap.Round)
            drawLine(c.getOrElse(1) { Color.DarkGray }, mid + Offset(r * 0.7f, 0f), b, r * 0.56f, StrokeCap.Round)
            drawLine(Color.White.copy(alpha = 0.5f), a + Offset(r * 0.3f, -r * 0.12f), mid, r * 0.1f, StrokeCap.Round)
            drawCircle(Color(0xFF1F2937), r * 0.12f, a - Offset(r * 0.25f, 0f))
        }
        Slot.Line -> {
            val dots = listOf(Offset(w * 0.2f, h * 0.35f), Offset(w * 0.5f, h * 0.35f), Offset(w * 0.8f, h * 0.35f), Offset(w * 0.8f, h * 0.7f), Offset(w * 0.5f, h * 0.7f))
            val p = loop * (dots.size - 1) * 1.25f
            for (i in 0 until dots.size - 1) {
                val k = (p - i).coerceIn(0f, 1f)
                if (k > 0f) styledLine(item.style, dots[i], dots[i] + (dots[i + 1] - dots[i]) * k, Color(0xFF3B82F6), r * 0.26f, time)
            }
            dots.forEach { drawCircle(Color.White, r * 0.13f, it) }
        }
        Slot.TableBg -> {
            drawRoundRect(
                Brush.verticalGradient(listOf(c.getOrElse(0) { Color.LightGray }, c.getOrElse(1) { Color.Gray })),
                Offset(w * 0.08f, h * 0.12f),
                Size(w * 0.84f, h * 0.76f),
                CornerRadius(r * 0.4f),
            )
            drawRoundRect(Color(0xFFF3D7A5), Offset(w * 0.28f, h * 0.24f), Size(w * 0.44f, h * 0.52f), CornerRadius(r * 0.2f))
        }
        Slot.Aim -> {
            val a = Offset(w * 0.2f, h * 0.72f)
            val b = Offset(w * 0.8f, h * 0.28f)
            val c1 = c.getOrElse(0) { Color.Green }
            val c2 = c.getOrElse(1) { Color.Red }
            drawLine(c1.copy(alpha = 0.25f), a, b, r * 0.42f, StrokeCap.Round)
            drawLine(Brush.linearGradient(listOf(c1, c2), a, b), a, b, r * 0.2f, StrokeCap.Round)
            drawCircle(Color.White, r * 0.35f, b, style = Stroke(r * 0.1f))
        }
        Slot.Trail -> {
            // something running round in a figure of eight
            fun pos(tau: Double) = mid + Offset(cos(tau).toFloat() * w * 0.32f, sin(tau * 2).toFloat() * h * 0.22f)
            val tau = time * 2.2
            val pts = (13 downTo 0).map { pos(tau - it * 0.07) }
            trail(item.style, pts, r * 0.5f, c, time)
            val head = pts.last()
            when (game) {
                GameId.Carrom -> strikerFace("classic", head, r * 0.5f, listOf(Color(0xFFFFF7E6), Color(0xFFC0392B)), time * 120)
                GameId.KolomFight -> drawCircle(Color(0xFF2563EB), r * 0.32f, head)
                else -> gutiFace("plain", head, r * 0.45f, Color(0xFFD6352B))
            }
        }
        Slot.Pocket -> {
            val pocket = Offset(w * 0.72f, mid.y)
            drawCircle(Color(0xFF3B2A1A), r * 0.95f, pocket)
            drawCircle(Color.Black, r * 0.78f, pocket)
            if (loop < 0.45f) {
                val k = loop / 0.45f
                val at = Offset(w * 0.15f, mid.y) + (pocket - Offset(w * 0.15f, mid.y)) * k
                puckFace("rings", at, r * 0.55f * (1 - 0.4f * k * k), Color(0xFFF3E3C3))
            } else burst(item.style, pocket, r * 1.1f, (loop - 0.45f) / 0.55f, c)
        }
        Slot.Fx -> {
            if (loop < 0.3f) {
                val top = standing(mid, r * 0.8f, Color(0xFFF7F3EA), r * 0.25f)
                when (game) {
                    GameId.BaghBondi -> emoji(m, "🐐", top, r * 1.1f)
                    GameId.KolomFight -> drawLine(Color(0xFFDC2626), top - Offset(r * 1.5f, 0f), top + Offset(r * 1.5f, 0f), r * 0.4f, StrokeCap.Round)
                    GameId.DagTana -> drawRoundRect(Color(0xFF2563EB), mid - Offset(r, r), Size(r * 2, r * 2), CornerRadius(r * 0.3f))
                    else -> gutiFace("plain", top, r * 0.8f, Color(0xFF262B33))
                }
            } else burst(item.style, mid, r * 1.2f, (loop - 0.3f) / 0.7f, c)
        }
        Slot.Board -> {
            val bw = w * 0.62f
            val bh = h * 0.7f
            val tl = mid - Offset(bw / 2, bh / 2 + h * 0.03f)
            val col = c.ifEmpty { listOf(Color.White, Color.Gray, Color.DarkGray) }
            slabEdge(tl, Size(bw, bh), bw * 0.08f, col[1], bh * 0.07f)
            drawRoundRect(col[1], tl, Size(bw, bh), CornerRadius(bw * 0.08f))
            val e = bw * 0.07f
            drawRoundRect(col[0], tl + Offset(e, e), Size(bw - e * 2, bh - e * 2), CornerRadius(bw * 0.05f))
            val inner = tl + Offset(e * 2, e * 2)
            val iw = bw - e * 4
            val ih = bh - e * 4
            if (game == GameId.Carrom) {
                for (x in 0..1) for (y in 0..1) drawCircle(Color.Black, e * 0.9f, Offset(tl.x + e * 1.6f + x * (bw - e * 3.2f), tl.y + e * 1.6f + y * (bh - e * 3.2f)))
                drawCircle(col[2], ih * 0.18f, mid - Offset(0f, h * 0.03f), style = Stroke(e * 0.25f))
            } else for (i in 0..4) {
                drawLine(col[2], inner + Offset(iw * i / 4, 0f), inner + Offset(iw * i / 4, ih), e * 0.18f)
                drawLine(col[2], inner + Offset(0f, ih * i / 4), inner + Offset(iw, ih * i / 4), e * 0.18f)
            }
        }
        Slot.Avatar -> emoji(m, item.emoji, mid + bob * 2f, r * 2.2f)
        Slot.Power, Slot.Exchange -> {
            val s = 1f + 0.08f * sin(time * 4).toFloat()
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.5f), Color.Transparent), mid, r * 2f), r * 2f, mid)
            emoji(m, item.emoji, mid, r * 1.8f * s)
        }
    }
}
